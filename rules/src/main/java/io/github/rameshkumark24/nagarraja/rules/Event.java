package io.github.rameshkumark24.nagarraja.rules;

/** Something that happened, for the screen to show. */
public final class Event {

    public enum Type {
        ROLLED, MOVED, PASSED_START, BOUGHT, SKIPPED, CANNOT_AFFORD, PAID_RENT, PAID_FEE, SENT_TO_JAIL,
        STAYED_IN_JAIL, LEFT_JAIL, PAID_FINE, ROLL_AGAIN, BANKRUPT, TIME_UP, GAME_OVER
    }

    private final Type type;
    private final int player;
    private final int other;
    private final int space;
    private final int amount;

    Event(Type type, int player, int other, int space, int amount) {
        this.type = type;
        this.player = player;
        this.other = other;
        this.space = space;
        this.amount = amount;
    }

    public Type type() {
        return type;
    }

    public int player() {
        return player;
    }

    /** The player who received the rent, or -1. */
    public int other() {
        return other;
    }

    public int space() {
        return space;
    }

    public int amount() {
        return amount;
    }

    @Override
    public String toString() {
        return type + " player=" + player + " other=" + other + " space=" + space + " amount=" + amount;
    }
}
