package io.github.rameshkumark24.nagarraja.rules;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Arrays;
import java.util.EnumSet;
import java.util.List;
import org.junit.jupiter.api.Test;

/** Every rule of M1. Dice are loaded by searching for a seed that rolls what the test needs. */
class RulesTest {

    private static final int MADURAI = 1;
    private static final int KISMAT = 2;
    private static final int PATNA = 3;
    private static final int BUS_STAND = 4;
    private static final int BHOPAL = 6;
    private static final int TOLL = 9;
    private static final int RAILWAY = 16;
    private static final int POLICE = 19;
    private static final int AIRPORT = 23;
    private static final int MUMBAI = 27;

    private static GameState game(int players) {
        Rules.Seat[] seats = new Rules.Seat[players];
        for (int i = 0; i < players; i++) {
            seats[i] = new Rules.Seat("P" + i, false);
        }
        GameState state = Rules.newGame(Arrays.asList(seats), 1);
        for (Player player : state.players) {
            player.cash = Rules.START_CASH;
        }
        return state;
    }

    /** Makes the next roll come out as these two dice. */
    private static void load(GameState state, int first, int second) {
        for (long seed = 0; ; seed++) {
            state.dice = seed;
            if (Dice.roll(state) == first && Dice.roll(state) == second) {
                state.dice = seed;
                return;
            }
        }
    }

    private static List<Event> roll(GameState state, int first, int second) {
        load(state, first, second);
        return Rules.apply(state, Action.ROLL);
    }

    private static boolean has(List<Event> events, Event.Type type) {
        return events.stream().anyMatch(event -> event.type() == type);
    }

    /** Stands the current player so that a roll of 3 (1 and 2) lands on this space. */
    private static void standBefore(GameState state, int space) {
        state.players.get(state.current).position = (space - 3 + Board.SIZE) % Board.SIZE;
    }

    @Test
    void theBoardHas28SpacesWith16CitiesAnd3Lines() {
        assertEquals(28, Board.SIZE);
        int cities = 0;
        int lines = 0;
        for (int i = 0; i < Board.SIZE; i++) {
            Space space = Board.at(i);
            assertEquals(i, space.index());
            cities += space.kind() == Space.Kind.CITY ? 1 : 0;
            lines += space.kind() == Space.Kind.TRANSPORT ? 1 : 0;
            assertEquals(space.canBeOwned(), space.price() > 0, space.toString());
        }
        assertEquals(16, cities);
        assertEquals(3, lines);
        assertEquals(Space.Kind.JAIL, Board.at(Board.JAIL).kind());
    }

    @Test
    void aNewGameStartsOnAnUnownedBoardAndLaterPlayersGetALittleMore() {
        Rules.Seat seat = new Rules.Seat("P", false);
        GameState state = Rules.newGame(Arrays.asList(seat, seat, seat, seat), 1);
        for (int i = 0; i < 4; i++) {
            assertEquals(Rules.START_CASH + 500 * i, state.player(i).cash());
            assertEquals(0, state.player(i).position());
        }
        for (int i = 0; i < Board.SIZE; i++) {
            assertEquals(GameState.NOBODY, state.owner(i));
        }
        assertEquals(EnumSet.of(Action.ROLL), Rules.allowed(state));
        assertThrows(IllegalArgumentException.class, () -> game(1));
        assertThrows(IllegalArgumentException.class, () -> game(5));
    }

    @Test
    void landingOnAnUnownedCityOffersBuyOrSkip() {
        GameState state = game(2);
        roll(state, 1, 2);
        assertEquals(PATNA, state.player(0).position());
        assertEquals(EnumSet.of(Action.BUY, Action.SKIP), Rules.allowed(state));
    }

    @Test
    void buyingCostsThePriceAndNetWorthStaysTheSame() {
        GameState state = game(2);
        roll(state, 1, 2);
        Rules.apply(state, Action.BUY);
        assertEquals(0, state.owner(PATNA));
        assertEquals(Rules.START_CASH - 1200, state.player(0).cash());
        assertEquals(Rules.START_CASH, state.netWorth(0));
        assertEquals(Phase.END, state.phase());
    }

    @Test
    void skippingIsFreeAndLeavesTheCityUnowned() {
        GameState state = game(2);
        roll(state, 1, 2);
        List<Event> events = Rules.apply(state, Action.SKIP);
        assertEquals(GameState.NOBODY, state.owner(PATNA));
        assertEquals(Rules.START_CASH, state.player(0).cash());
        assertTrue(has(events, Event.Type.SKIPPED));
        assertEquals(Phase.END, state.phase());
    }

    @Test
    void aCityThatCostsTooMuchIsNotOffered() {
        GameState state = game(2);
        state.players.get(0).cash = 1199;
        assertTrue(has(roll(state, 1, 2), Event.Type.CANNOT_AFFORD));
        assertEquals(Phase.END, state.phase());
    }

    @Test
    void theLastRupeeCanBuyACity() {
        GameState state = game(2);
        state.players.get(0).cash = 1200;
        roll(state, 1, 2);
        Rules.apply(state, Action.BUY);
        assertEquals(0, state.player(0).cash());
        assertFalse(state.player(0).isBankrupt());
    }

    @Test
    void rentGoesFromTheVisitorToTheOwner() {
        GameState state = game(2);
        state.owners[PATNA] = 1;
        assertTrue(has(roll(state, 1, 2), Event.Type.PAID_RENT));
        assertEquals(Rules.START_CASH - 300, state.player(0).cash());
        assertEquals(Rules.START_CASH + 300, state.player(1).cash());
    }

    @Test
    void yourOwnCityIsFreeToVisit() {
        GameState state = game(2);
        state.owners[PATNA] = 0;
        roll(state, 1, 2);
        assertEquals(Rules.START_CASH, state.player(0).cash());
        assertEquals(Phase.END, state.phase());
    }

    @Test
    void transportRentDoublesWithEachLineItsOwnerHas() {
        GameState state = game(2);
        state.owners[BUS_STAND] = 1;
        assertEquals(500, Rules.rent(state, BUS_STAND));
        state.owners[RAILWAY] = 1;
        assertEquals(1000, Rules.rent(state, BUS_STAND));
        state.owners[AIRPORT] = 0;
        assertEquals(1000, Rules.rent(state, RAILWAY), "another player's line doesn't count");
        assertEquals(500, Rules.rent(state, AIRPORT));
        state.owners[AIRPORT] = 1;
        assertEquals(2000, Rules.rent(state, AIRPORT));
        assertEquals(0, Rules.rent(state, MADURAI));
    }

    @Test
    void passingStartAndLandingOnItBothPayTheBonus() {
        GameState state = game(2);
        state.players.get(0).position = MUMBAI;
        assertTrue(has(roll(state, 1, 2), Event.Type.PASSED_START));
        assertEquals(KISMAT, state.player(0).position());
        assertEquals(Rules.START_CASH + Rules.START_BONUS, state.player(0).cash());

        GameState exact = game(2);
        standBefore(exact, 0);
        roll(exact, 1, 2);
        assertEquals(0, exact.player(0).position());
        assertEquals(Rules.START_CASH + Rules.START_BONUS, exact.player(0).cash());
    }

    @Test
    void aFeeGoesToTheBank() {
        GameState state = game(2);
        standBefore(state, TOLL);
        roll(state, 1, 2);
        assertEquals(Rules.START_CASH - 1000, state.player(0).cash());
        assertEquals(Rules.START_CASH, state.player(1).cash());
    }

    @Test
    void visitingJailDoesNotLockYouIn() {
        GameState state = game(2);
        standBefore(state, Board.JAIL);
        roll(state, 1, 2);
        assertFalse(state.player(0).inJail());
        assertEquals(Phase.END, state.phase());
    }

    @Test
    void thePoliceSpaceSendsYouToJailWithoutTheStartBonus() {
        GameState state = game(2);
        standBefore(state, POLICE);
        assertTrue(has(roll(state, 1, 2), Event.Type.SENT_TO_JAIL));
        assertEquals(Board.JAIL, state.player(0).position());
        assertTrue(state.player(0).inJail());
        assertEquals(Rules.START_CASH, state.player(0).cash());
        assertEquals(EnumSet.of(Action.END_TURN), Rules.allowed(state));
    }

    @Test
    void aDoubleRollsAgainAndTheThirdOneGoesToJail() {
        GameState state = game(2);
        assertTrue(has(roll(state, 1, 1), Event.Type.ROLL_AGAIN));
        assertEquals(0, state.current());
        assertEquals(Phase.ROLL, state.phase());
        roll(state, 6, 6);
        assertEquals(14, state.player(0).position());
        assertEquals(Phase.ROLL, state.phase());
        assertTrue(has(roll(state, 2, 2), Event.Type.SENT_TO_JAIL));
        assertEquals(Phase.END, state.phase());
    }

    @Test
    void aDoubleOntoThePoliceSpaceEndsTheTurn() {
        GameState state = game(2);
        state.players.get(0).position = POLICE - 4;
        roll(state, 2, 2);
        assertTrue(state.player(0).inJail());
        assertEquals(Phase.END, state.phase());
    }

    @Test
    void payingTheFineOpensTheJailAndThenYouRoll() {
        GameState state = game(2);
        state.players.get(0).position = Board.JAIL;
        state.players.get(0).jailTries = Rules.JAIL_TRIES;
        assertEquals(EnumSet.of(Action.ROLL, Action.PAY_FINE), Rules.allowed(state));
        Rules.apply(state, Action.PAY_FINE);
        assertFalse(state.player(0).inJail());
        assertEquals(Rules.START_CASH - Rules.JAIL_FINE, state.player(0).cash());
        assertEquals(EnumSet.of(Action.ROLL), Rules.allowed(state));
        roll(state, 1, 2);
        assertEquals(Board.JAIL + 3, state.player(0).position());
    }

    @Test
    void aDoubleOpensTheJailButGivesNoExtraRoll() {
        GameState state = game(2);
        state.players.get(0).position = Board.JAIL;
        state.players.get(0).jailTries = Rules.JAIL_TRIES;
        assertTrue(has(roll(state, 1, 1), Event.Type.LEFT_JAIL));
        assertEquals(Board.JAIL + 2, state.player(0).position());
        assertEquals(Rules.START_CASH, state.player(0).cash());
        Rules.apply(state, Action.SKIP);
        assertEquals(Phase.END, state.phase());
    }

    @Test
    void theThirdFailedTryPaysTheFineAndMoves() {
        GameState state = game(2);
        state.players.get(0).position = Board.JAIL;
        state.players.get(0).jailTries = Rules.JAIL_TRIES;
        for (int stay = 0; stay < 2; stay++) {
            assertTrue(has(roll(state, 1, 2), Event.Type.STAYED_IN_JAIL));
            assertEquals(Board.JAIL, state.player(0).position());
            Rules.apply(state, Action.END_TURN);
            roll(state, 1, 2);
            state.phase = Phase.END;
            Rules.apply(state, Action.END_TURN);
        }
        assertTrue(has(roll(state, 1, 2), Event.Type.PAID_FINE));
        assertFalse(state.player(0).inJail());
        assertEquals(Board.JAIL + 3, state.player(0).position());
        assertEquals(Rules.START_CASH - Rules.JAIL_FINE, state.player(0).cash());
    }

    @Test
    void aPlayerWithoutTheFineCanOnlyRoll() {
        GameState state = game(2);
        state.players.get(0).jailTries = Rules.JAIL_TRIES;
        state.players.get(0).cash = Rules.JAIL_FINE - 1;
        assertEquals(EnumSet.of(Action.ROLL), Rules.allowed(state));
    }

    @Test
    void aBankruptPlayerPaysWhatTheyHaveAndTheirCitiesAreFreeAgain() {
        GameState state = game(3);
        state.owners[PATNA] = 1;
        state.owners[BHOPAL] = 0;
        state.players.get(0).cash = 100;
        assertTrue(has(roll(state, 1, 2), Event.Type.BANKRUPT));
        assertTrue(state.player(0).isBankrupt());
        assertEquals(Rules.START_CASH + 100, state.player(1).cash());
        assertEquals(GameState.NOBODY, state.owner(BHOPAL));
        assertEquals(1, state.owner(PATNA));
        assertFalse(state.isOver(), "two players are left");
        Rules.apply(state, Action.END_TURN);
        assertEquals(1, state.current());
    }

    @Test
    void theLastPlayerLeftWinsAtOnce() {
        GameState state = game(2);
        state.owners[PATNA] = 1;
        state.players.get(0).cash = 0;
        assertTrue(has(roll(state, 1, 2), Event.Type.GAME_OVER));
        assertTrue(state.isOver());
        assertEquals(Arrays.asList(1), state.richest());
        assertTrue(Rules.allowed(state).isEmpty());
    }

    @Test
    void turnsPassInOrderAndSkipBankruptPlayers() {
        GameState state = game(4);
        state.players.get(1).bankrupt = true;
        state.phase = Phase.END;
        Rules.apply(state, Action.END_TURN);
        assertEquals(2, state.current());
        state.phase = Phase.END;
        Rules.apply(state, Action.END_TURN);
        state.phase = Phase.END;
        assertEquals(1, state.round());
        Rules.apply(state, Action.END_TURN);
        assertEquals(0, state.current());
        assertEquals(2, state.round());
    }

    @Test
    void whenTimeIsUpTheRoundIsFinishedSoEveryoneGetsEqualTurns() {
        GameState state = game(3);
        assertTrue(Rules.addTime(state, Rules.GAME_MS - 1).isEmpty());
        assertFalse(state.isFinalRound());
        assertTrue(has(Rules.addTime(state, 1), Event.Type.TIME_UP));
        assertTrue(state.isFinalRound());
        assertTrue(Rules.addTime(state, 1000).isEmpty(), "the time is up only once");
        for (int player = 0; player < 3; player++) {
            assertFalse(state.isOver());
            assertEquals(player, state.current());
            state.phase = Phase.END;
            Rules.apply(state, Action.END_TURN);
        }
        assertTrue(state.isOver());
    }

    @Test
    void theNextPlayerIsKnownBeforeTheTurnEnds() {
        GameState state = game(3);
        assertEquals(1, Rules.nextPlayer(state));
        state.players.get(1).bankrupt = true;
        assertEquals(2, Rules.nextPlayer(state));
        state.current = 2;
        assertEquals(0, Rules.nextPlayer(state));
        state.playedMs = state.limitMs;
        assertEquals(GameState.NOBODY, Rules.nextPlayer(state), "the last turn of the final round");
    }

    /** Each space touches the one before it, no two share a place, and the four corners are corners. */
    @Test
    void theBoardIsAClosedRing() {
        java.util.Set<Integer> places = new java.util.HashSet<>();
        for (int i = 0; i < Board.SIZE; i++) {
            int next = (i + 1) % Board.SIZE;
            int step = Math.abs(Board.column(i) - Board.column(next)) + Math.abs(Board.row(i) - Board.row(next));
            assertEquals(1, step, "from " + i);
            assertTrue(places.add(Board.row(i) * Board.COLUMNS + Board.column(i)));
            boolean corner = Board.column(i) % (Board.COLUMNS - 1) == 0 && Board.row(i) % (Board.ROWS - 1) == 0;
            assertEquals(corner, EnumSet.of(Space.Kind.START, Space.Kind.JAIL, Space.Kind.REST, Space.Kind.POLICE)
                    .contains(Board.at(i).kind()), Board.at(i).toString());
        }
    }

    /** Every move is tried at every moment of 300 games: only the listed ones work, the rest change nothing. */
    @Test
    void illegalMovesAreRefusedAtEveryMoment() {
        java.util.Random random = new java.util.Random(5);
        int refused = 0;
        for (int seed = 0; seed < 300; seed++) {
            GameState state = Rules.newGame(Arrays.asList(new Rules.Seat("A", false), new Rules.Seat("B", false),
                    new Rules.Seat("C", false)), seed);
            while (true) {
                java.util.Set<Action> allowed = Rules.allowed(state);
                for (Action action : EnumSet.complementOf(EnumSet.copyOf(
                        allowed.isEmpty() ? EnumSet.noneOf(Action.class) : allowed))) {
                    byte[] before = SaveCodec.encode(state);
                    assertThrows(IllegalStateException.class, () -> Rules.apply(state, action));
                    org.junit.jupiter.api.Assertions.assertArrayEquals(before, SaveCodec.encode(state));
                    refused++;
                }
                if (allowed.isEmpty()) {
                    break;
                }
                Rules.apply(state, new java.util.ArrayList<>(allowed).get(random.nextInt(allowed.size())));
                Rules.addTime(state, 9000);
            }
        }
        assertTrue(refused > 10_000, "tried " + refused);
    }

    /** Closing the app can't change the dice: a game reopened before every move rolls the same as one left open. */
    @Test
    void closingTheGameCannotChangeTheNextRoll() throws Exception {
        for (int seed = 0; seed < 50; seed++) {
            List<Rules.Seat> seats = Arrays.asList(new Rules.Seat("A", true), new Rules.Seat("B", true));
            GameState open = Rules.newGame(seats, seed);
            GameState closed = Rules.newGame(seats, seed);
            while (!open.isOver()) {
                closed = SaveCodec.decode(SaveCodec.encode(closed));
                assertEquals(open.leftMs(), closed.leftMs(), "the time left is the same too");
                Rules.apply(open, Bot.choose(open));
                Rules.apply(closed, Bot.choose(closed));
                assertEquals(open.rolls(), closed.rolls());
                Rules.addTime(open, 9000);
                Rules.addTime(closed, 9000);
            }
        }
    }

    /** Bots play by the same rules and can't see the dice before they are rolled. */
    @Test
    void theBotNeverPeeksAtTheDice() {
        GameState state = Rules.newGame(Arrays.asList(new Rules.Seat("A", true), new Rules.Seat("B", true)), 77);
        while (!state.isOver()) {
            Action choice = Bot.choose(state);
            long dice = state.dice;
            for (long other = 1; other <= 5; other++) {
                state.dice = dice * 31 + other;
                assertEquals(choice, Bot.choose(state));
            }
            state.dice = dice;
            Rules.apply(state, choice);
            Rules.addTime(state, 9000);
        }
    }

    @Test
    void theRichestWinsCountingCitiesAndATieIsShared() {
        GameState state = game(3);
        state.players.get(0).cash = 9000;
        state.players.get(1).cash = 5000;
        state.owners[MUMBAI] = 1;
        state.players.get(2).cash = 9500;
        assertEquals(Arrays.asList(1, 2), state.richest());
        state.players.get(0).cash = 9501;
        assertEquals(Arrays.asList(0), state.richest());
    }

    @Test
    void anActionThatIsNotAllowedIsRefusedAndChangesNothing() {
        GameState state = game(2);
        byte[] before = SaveCodec.encode(state);
        for (Action action : EnumSet.of(Action.BUY, Action.SKIP, Action.END_TURN, Action.PAY_FINE)) {
            assertThrows(IllegalStateException.class, () -> Rules.apply(state, action));
        }
        org.junit.jupiter.api.Assertions.assertArrayEquals(before, SaveCodec.encode(state));
    }

    @Test
    void theDiceAreFair() {
        GameState state = game(2);
        int[] faces = new int[7];
        int[] sums = new int[13];
        int rolls = 360_000;
        for (int i = 0; i < rolls; i++) {
            int first = Dice.roll(state);
            int second = Dice.roll(state);
            faces[first]++;
            faces[second]++;
            sums[first + second]++;
        }
        for (int face = 1; face <= 6; face++) {
            assertEquals(rolls / 3.0, faces[face], rolls / 3.0 * 0.02, "face " + face);
        }
        assertEquals(rolls / 6.0, sums[7], rolls / 6.0 * 0.03);
        assertEquals(rolls / 36.0, sums[2], rolls / 36.0 * 0.06);
        assertEquals(rolls / 36.0, sums[12], rolls / 36.0 * 0.06);
    }

    @Test
    void everyRollIsInTheHistory() {
        GameState state = game(2);
        roll(state, 1, 2);
        Rules.apply(state, Action.SKIP);
        Rules.apply(state, Action.END_TURN);
        roll(state, 6, 5);
        assertEquals(Arrays.asList(12, 165), state.rolls());
    }
}
