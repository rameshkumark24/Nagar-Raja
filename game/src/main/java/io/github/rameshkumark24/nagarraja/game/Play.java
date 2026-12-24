package io.github.rameshkumark24.nagarraja.game;

import io.github.rameshkumark24.nagarraja.rules.Action;
import io.github.rameshkumark24.nagarraja.rules.Board;
import io.github.rameshkumark24.nagarraja.rules.Bot;
import io.github.rameshkumark24.nagarraja.rules.Event;
import io.github.rameshkumark24.nagarraja.rules.GameState;
import io.github.rameshkumark24.nagarraja.rules.Phase;
import io.github.rameshkumark24.nagarraja.rules.Player;
import io.github.rameshkumark24.nagarraja.rules.Rules;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Deque;
import java.util.List;
import java.util.Set;

/**
 * One game being played: the pace, the bot's turns, the clock and the saving. It draws nothing, so whole games can be
 * tested without a phone.
 *
 * <p>A move is finished and saved the moment it is made. What the player sees (dice tumbling, tokens walking) plays
 * afterwards, so closing the app in the middle of it loses nothing.
 */
final class Play {

    static final float TUMBLE = 0.6f;
    private static final float DICE_REST = 0.35f;
    private static final float STEP = 0.13f;
    private static final float LINE = 0.35f;
    private static final float BOT_THINKS = 0.7f;
    private static final float TURN_ENDS = 1.1f;
    private static final float RESULT_WAITS = 1.4f;
    /** Thinking time is saved too, so a crash gives back half a minute at most. */
    private static final float CLOCK_SAVE = 30;
    private static final int LINES = 3;

    interface Saver {
        void save(GameState state, boolean newTurn);
    }

    private final GameState state;
    private final Saver saver;
    private final boolean withBot;

    private final Deque<Event> coming = new ArrayDeque<>();
    private Event playing;
    private float playingFor;
    private float waiting;
    private float sinceSave;
    private float uncountedMs;
    private boolean newRoll;

    private final List<Event> lines = new ArrayList<>();
    private final int[] positions;
    private final int[] cash;
    private final int[] owners = new int[Board.SIZE];
    private int firstDie;
    private int secondDie;

    Play(GameState state, Saver saver) {
        this.state = state;
        this.saver = saver;
        this.positions = new int[state.players().size()];
        this.cash = new int[state.players().size()];
        boolean bot = false;
        for (Player player : state.players()) {
            bot |= player.isBot();
        }
        this.withBot = bot;
        if (!state.rolls().isEmpty()) {
            showDice(state.rolls().get(state.rolls().size() - 1) % 100);
        }
        showEverything();
    }

    GameState state() {
        return state;
    }

    boolean withBot() {
        return withBot;
    }

    /** What the person holding the phone may choose now. Empty while something is moving or the bot plays. */
    Set<Action> choices() {
        if (isMoving() || state.isOver() || state.player(state.current()).isBot()
                || withBot && state.phase() == Phase.END) {
            return Collections.emptySet();
        }
        return Rules.allowed(state);
    }

    /** Makes a move. A tap that comes too late, or twice, does nothing. */
    boolean choose(Action action) {
        if (!choices().contains(action)) {
            return false;
        }
        act(action);
        return true;
    }

    private void act(Action action) {
        List<Event> events = Rules.apply(state, action);
        save(action == Action.END_TURN);
        coming.addAll(events);
        waiting = 0;
        if (action == Action.ROLL) {
            newRoll = true;
        }
    }

    private void save(boolean newTurn) {
        sinceSave = 0;
        saver.save(state, newTurn);
    }

    /** Moves everything on by this much time. Called only while the board is open and not paused. */
    void update(float seconds) {
        countTime(seconds);
        float left = seconds;
        while (left > 0 && isMoving()) {
            if (playing == null) {
                playing = coming.poll();
                playingFor = 0;
                start(playing);
            }
            float needed = length(playing) - playingFor;
            if (needed > left) {
                playingFor += left;
                return;
            }
            left -= Math.max(0, needed);
            finish(playing);
            playing = null;
        }
        if (isMoving()) {
            return;
        }
        waiting += left;
        if (state.isOver()) {
            return;
        }
        if (state.player(state.current()).isBot()) {
            if (waiting >= BOT_THINKS) {
                act(Bot.choose(state));
            }
        } else if (withBot && state.phase() == Phase.END && waiting >= TURN_ENDS) {
            // Against a bot nobody has to take the phone, so the turn ends by itself.
            act(Action.END_TURN);
        }
    }

    private void countTime(float seconds) {
        if (state.isOver()) {
            return;
        }
        uncountedMs += seconds * 1000;
        long whole = (long) uncountedMs;
        uncountedMs -= whole;
        for (Event event : Rules.addTime(state, whole)) {
            addLine(event);
        }
        sinceSave += seconds;
        if (sinceSave >= CLOCK_SAVE) {
            save(false);
        }
    }

    private static float length(Event event) {
        switch (event.type()) {
            case ROLLED:
                return TUMBLE + DICE_REST;
            case MOVED:
                return event.amount() * STEP + LINE;
            case GAME_OVER:
                return 0;
            default:
                return LINE;
        }
    }

    private void start(Event event) {
        switch (event.type()) {
            case ROLLED:
                newRoll = false;
                showDice(event.amount());
                break;
            case MOVED:
            case GAME_OVER:
                break;
            default:
                addLine(event);
                break;
        }
    }

    private void finish(Event event) {
        switch (event.type()) {
            case MOVED:
                positions[event.player()] = event.space();
                if (hasNoOtherLine(event)) {
                    addLine(event);
                }
                break;
            case PASSED_START:
                cash[event.player()] += event.amount();
                break;
            case SENT_TO_JAIL:
                positions[event.player()] = event.space();
                break;
            default:
                break;
        }
        if (coming.isEmpty()) {
            showEverything();
        }
    }

    /** Spaces where nothing is bought or paid still say what they are. */
    private static boolean hasNoOtherLine(Event moved) {
        switch (Board.at(moved.space()).kind()) {
            case KISMAT:
            case REST:
            case JAIL:
                return true;
            default:
                return false;
        }
    }

    private void addLine(Event event) {
        lines.add(event);
        if (lines.size() > LINES) {
            lines.remove(0);
        }
    }

    private void showDice(int both) {
        firstDie = both / 10;
        secondDie = both % 10;
    }

    private void showEverything() {
        for (int i = 0; i < positions.length; i++) {
            positions[i] = state.player(i).position();
            cash[i] = state.player(i).cash();
        }
        for (int i = 0; i < owners.length; i++) {
            owners[i] = state.owner(i);
        }
    }

    boolean isMoving() {
        return playing != null || !coming.isEmpty();
    }

    /** The dice are still tumbling, so their faces mustn't be shown yet. */
    boolean isTumbling() {
        return newRoll || playing != null && playing.type() == Event.Type.ROLLED && playingFor < TUMBLE;
    }

    /** How far through the tumble, from 0 to 1. */
    float tumble() {
        return newRoll ? 0 : Math.min(1, playingFor / TUMBLE);
    }

    /** 0 before the first roll. */
    int firstDie() {
        return firstDie;
    }

    int secondDie() {
        return secondDie;
    }

    /** Where this player's token stands on screen, as a space plus how far it is towards the next one. */
    float position(int player) {
        if (playing != null && playing.type() == Event.Type.MOVED && playing.player() == player) {
            return positions[player] + Math.min(playing.amount(), playingFor / STEP);
        }
        return positions[player];
    }

    int cash(int player) {
        return cash[player];
    }

    int owner(int space) {
        return owners[space];
    }

    /** The last few things that happened, oldest first. */
    List<Event> lines() {
        return lines;
    }

    /** The game has ended and the last move has been seen. */
    boolean isFinished() {
        return state.isOver() && !isMoving() && waiting >= RESULT_WAITS;
    }

    /** Skips the wait, for a finished game that is opened again. */
    void showResultNow() {
        waiting = RESULT_WAITS;
    }
}
