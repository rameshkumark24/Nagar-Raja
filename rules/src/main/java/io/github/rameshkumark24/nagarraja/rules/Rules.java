package io.github.rameshkumark24.nagarraja.rules;

import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;

/**
 * The game's rules. The screen asks what is allowed, applies one action, shows the events, and saves the state.
 * Nothing here knows about graphics, files or real time.
 */
public final class Rules {

    public static final int MIN_PLAYERS = 2;
    public static final int MAX_PLAYERS = 4;
    public static final long GAME_MS = 20 * 60 * 1000L;

    public static final int START_CASH = 15000;
    /**
     * Each later player starts with this much more, because the first player gets the first pick of cities. Without
     * it, seat 1 wins 34% of four-player bot games and seat 4 wins 17%. With it, every seat wins 24% to 26%.
     */
    public static final int LATER_SEAT_CASH = 500;
    public static final int START_BONUS = 2000;
    public static final int JAIL_FINE = 1000;
    static final int JAIL_TRIES = 3;
    static final int DOUBLES_TO_JAIL = 3;
    static final int CITY_RENT_DIVISOR = 4;
    static final int TRANSPORT_PRICE = 2000;
    static final int TRANSPORT_RENT = 500;

    private Rules() {
    }

    /** Who sits down to play. */
    public static final class Seat {
        final String name;
        final boolean bot;

        public Seat(String name, boolean bot) {
            this.name = name;
            this.bot = bot;
        }
    }

    public static GameState newGame(List<Seat> seats, long seed) {
        return newGame(seats, seed, GAME_MS);
    }

    static GameState newGame(List<Seat> seats, long seed, long limitMs) {
        if (seats.size() < MIN_PLAYERS || seats.size() > MAX_PLAYERS) {
            throw new IllegalArgumentException("2 to 4 players, not " + seats.size());
        }
        GameState state = new GameState();
        for (Seat seat : seats) {
            Player player = new Player(seat.name, seat.bot);
            player.cash = START_CASH + LATER_SEAT_CASH * state.players.size();
            state.players.add(player);
        }
        state.dice = seed;
        state.limitMs = limitMs;
        return state;
    }

    /** What the current player may do now. Empty once the game is over. */
    public static Set<Action> allowed(GameState state) {
        Player player = state.players.get(state.current);
        switch (state.phase) {
            case ROLL:
                return player.inJail() && player.cash >= JAIL_FINE
                        ? EnumSet.of(Action.ROLL, Action.PAY_FINE) : EnumSet.of(Action.ROLL);
            case BUY:
                return EnumSet.of(Action.BUY, Action.SKIP);
            case END:
                return EnumSet.of(Action.END_TURN);
            default:
                return EnumSet.noneOf(Action.class);
        }
    }

    /** Does one action and says what happened. Refuses anything {@link #allowed} doesn't list. */
    public static List<Event> apply(GameState state, Action action) {
        if (!allowed(state).contains(action)) {
            throw new IllegalStateException(action + " isn't allowed in " + state.phase);
        }
        List<Event> events = new ArrayList<>();
        switch (action) {
            case ROLL:
                roll(state, events);
                break;
            case PAY_FINE:
                Player prisoner = state.players.get(state.current);
                prisoner.cash -= JAIL_FINE;
                prisoner.jailTries = 0;
                add(events, state, Event.Type.PAID_FINE, JAIL_FINE);
                add(events, state, Event.Type.LEFT_JAIL, 0);
                break;
            case BUY:
                buy(state, events);
                break;
            case SKIP:
                add(events, state, Event.Type.SKIPPED, 0);
                finishMove(state, events);
                break;
            default:
                endTurn(state, events);
                break;
        }
        return events;
    }

    /**
     * Counts playing time. The screen calls it only while the game is open and not paused, so a closed game's clock
     * stands still. Time never ends a game by itself: the round is always finished first.
     */
    public static List<Event> addTime(GameState state, long ms) {
        List<Event> events = new ArrayList<>();
        if (state.isOver() || ms <= 0) {
            return events;
        }
        boolean before = state.isFinalRound();
        state.playedMs += ms;
        if (!before && state.isFinalRound()) {
            add(events, state, Event.Type.TIME_UP, 0);
        }
        return events;
    }

    /** The rent a visitor pays on this space now, or 0. */
    public static int rent(GameState state, int space) {
        int owner = state.owners[space];
        if (owner == GameState.NOBODY) {
            return 0;
        }
        Space place = Board.at(space);
        if (place.kind() != Space.Kind.TRANSPORT) {
            return place.amount();
        }
        int lines = 0;
        for (int i = 0; i < Board.SIZE; i++) {
            if (state.owners[i] == owner && Board.at(i).kind() == Space.Kind.TRANSPORT) {
                lines++;
            }
        }
        // One line 500, two 1,000, three 2,000.
        return place.amount() << (lines - 1);
    }

    private static void roll(GameState state, List<Event> events) {
        Player player = state.players.get(state.current);
        int first = Dice.roll(state);
        int second = Dice.roll(state);
        boolean isDouble = first == second;
        state.rolls.add(state.current * 100 + first * 10 + second);
        add(events, state, Event.Type.ROLLED, first * 10 + second);

        if (player.inJail()) {
            if (isDouble) {
                player.jailTries = 0;
                add(events, state, Event.Type.LEFT_JAIL, 0);
            } else {
                player.jailTries--;
                if (player.jailTries > 0) {
                    add(events, state, Event.Type.STAYED_IN_JAIL, player.jailTries);
                    state.phase = Phase.END;
                    return;
                }
                // The last try failed: the fine is due, then the player moves.
                add(events, state, Event.Type.PAID_FINE, JAIL_FINE);
                if (!charge(state, JAIL_FINE, GameState.NOBODY, events)) {
                    return;
                }
                add(events, state, Event.Type.LEFT_JAIL, 0);
            }
            // A double that opens the jail doesn't give another roll.
        } else if (isDouble) {
            state.doublesInARow++;
            if (state.doublesInARow == DOUBLES_TO_JAIL) {
                goToJail(state, events);
                return;
            }
        } else {
            state.doublesInARow = 0;
        }
        move(state, first + second, events);
    }

    private static void move(GameState state, int steps, List<Event> events) {
        Player player = state.players.get(state.current);
        int target = player.position + steps;
        player.position = target % Board.SIZE;
        add(events, state, Event.Type.MOVED, steps);
        if (target >= Board.SIZE) {
            player.cash += START_BONUS;
            add(events, state, Event.Type.PASSED_START, START_BONUS);
        }
        land(state, events);
    }

    private static void land(GameState state, List<Event> events) {
        Player player = state.players.get(state.current);
        Space space = Board.at(player.position);
        if (space.kind() == Space.Kind.POLICE) {
            goToJail(state, events);
            return;
        }
        if (space.kind() == Space.Kind.FEE) {
            add(events, state, Event.Type.PAID_FEE, space.amount());
            if (!charge(state, space.amount(), GameState.NOBODY, events)) {
                return;
            }
        } else if (space.canBeOwned()) {
            int owner = state.owners[player.position];
            if (owner == GameState.NOBODY) {
                if (player.cash >= space.price()) {
                    state.phase = Phase.BUY;
                    return;
                }
                add(events, state, Event.Type.CANNOT_AFFORD, space.price());
            } else if (owner != state.current) {
                int rent = rent(state, player.position);
                events.add(new Event(Event.Type.PAID_RENT, state.current, owner, player.position, rent));
                if (!charge(state, rent, owner, events)) {
                    return;
                }
            }
        }
        // Kismat spaces do nothing until the cards arrive in M2.
        finishMove(state, events);
    }

    private static void buy(GameState state, List<Event> events) {
        Player player = state.players.get(state.current);
        Space space = Board.at(player.position);
        player.cash -= space.price();
        state.owners[player.position] = state.current;
        add(events, state, Event.Type.BOUGHT, space.price());
        finishMove(state, events);
    }

    /** After a move is settled: a double rolls again, anything else ends the turn. */
    private static void finishMove(GameState state, List<Event> events) {
        if (state.doublesInARow > 0) {
            state.phase = Phase.ROLL;
            add(events, state, Event.Type.ROLL_AGAIN, 0);
        } else {
            state.phase = Phase.END;
        }
    }

    private static void goToJail(GameState state, List<Event> events) {
        Player player = state.players.get(state.current);
        player.position = Board.JAIL;
        player.jailTries = JAIL_TRIES;
        state.doublesInARow = 0;
        state.phase = Phase.END;
        add(events, state, Event.Type.SENT_TO_JAIL, 0);
    }

    /**
     * Takes money from the current player. In M1 a player who can't pay hands over what they have and is bankrupt;
     * selling, the bank loan and the rest of the rescue come in M2. False if they went bankrupt.
     */
    private static boolean charge(GameState state, int amount, int to, List<Event> events) {
        Player player = state.players.get(state.current);
        int paid = Math.min(amount, player.cash);
        player.cash -= paid;
        if (to != GameState.NOBODY) {
            state.players.get(to).cash += paid;
        }
        if (paid == amount) {
            return true;
        }
        player.bankrupt = true;
        player.jailTries = 0;
        for (int space = 0; space < Board.SIZE; space++) {
            if (state.owners[space] == state.current) {
                state.owners[space] = GameState.NOBODY;
            }
        }
        state.doublesInARow = 0;
        add(events, state, Event.Type.BANKRUPT, amount - paid);
        if (state.playersLeft() == 1) {
            finish(state, events);
        } else {
            state.phase = Phase.END;
        }
        return false;
    }

    /** Who plays after the current player, or {@link GameState#NOBODY} if ending this turn ends the game. */
    public static int nextPlayer(GameState state) {
        int next = state.current;
        do {
            next = (next + 1) % state.players.size();
        } while (state.players.get(next).bankrupt);
        return next <= state.current && state.isFinalRound() ? GameState.NOBODY : next;
    }

    private static void endTurn(GameState state, List<Event> events) {
        int next = nextPlayer(state);
        if (next == GameState.NOBODY) {
            finish(state, events);
            return;
        }
        if (next <= state.current) {
            state.round++;
        }
        state.current = next;
        state.doublesInARow = 0;
        state.phase = Phase.ROLL;
    }

    private static void finish(GameState state, List<Event> events) {
        state.phase = Phase.OVER;
        add(events, state, Event.Type.GAME_OVER, 0);
    }

    private static void add(List<Event> events, GameState state, Event.Type type, int amount) {
        int space = state.players.get(state.current).position;
        events.add(new Event(type, state.current, GameState.NOBODY, space, amount));
    }
}
