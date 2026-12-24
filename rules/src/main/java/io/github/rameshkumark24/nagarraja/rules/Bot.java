package io.github.rameshkumark24.nagarraja.rules;

import java.util.Set;

/** M1's one bot. It buys what it can, but keeps enough cash for the dearest rent one roll ahead. */
public final class Bot {

    private static final int FARTHEST_ROLL = 12;
    private static final int POCKET_MONEY = 500;

    private Bot() {
    }

    public static Action choose(GameState state) {
        Set<Action> allowed = Rules.allowed(state);
        if (allowed.isEmpty()) {
            throw new IllegalStateException("The game is over");
        }
        Player me = state.player(state.current());
        if (allowed.contains(Action.BUY)) {
            int left = me.cash() - Board.at(me.position()).price();
            return left >= dearestBillAhead(state, me.position()) ? Action.BUY : Action.SKIP;
        }
        if (allowed.contains(Action.PAY_FINE)) {
            // Out early while there is plenty to buy. Later, jail is a place where no rent is due.
            boolean rich = me.cash() - Rules.JAIL_FINE >= dearestBillAhead(state, Board.JAIL);
            return rich && unownedPlaces(state) * 3 > placesToOwn() ? Action.PAY_FINE : Action.ROLL;
        }
        return allowed.iterator().next();
    }

    /** The most one roll could cost from here. */
    private static int dearestBillAhead(GameState state, int from) {
        int dearest = POCKET_MONEY;
        for (int step = 2; step <= FARTHEST_ROLL; step++) {
            int space = (from + step) % Board.SIZE;
            int owner = state.owner(space);
            int bill = 0;
            if (Board.at(space).kind() == Space.Kind.FEE) {
                bill = Board.at(space).amount();
            } else if (owner != GameState.NOBODY && owner != state.current()) {
                bill = Rules.rent(state, space);
            }
            dearest = Math.max(dearest, bill);
        }
        return dearest;
    }

    private static int unownedPlaces(GameState state) {
        int count = 0;
        for (int space = 0; space < Board.SIZE; space++) {
            if (Board.at(space).canBeOwned() && state.owner(space) == GameState.NOBODY) {
                count++;
            }
        }
        return count;
    }

    private static int placesToOwn() {
        int count = 0;
        for (int space = 0; space < Board.SIZE; space++) {
            if (Board.at(space).canBeOwned()) {
                count++;
            }
        }
        return count;
    }
}
