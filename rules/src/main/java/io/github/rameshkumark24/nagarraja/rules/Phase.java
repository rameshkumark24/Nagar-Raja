package io.github.rameshkumark24.nagarraja.rules;

/** What the game is waiting for. */
public enum Phase {
    /** The player rolls, or first pays the fine if they are in jail. */
    ROLL,
    /** The player stands on an unowned place they can afford: buy it, or skip for free. */
    BUY,
    /** Nothing left to do but hand over to the next player. */
    END,
    /** The game is finished. */
    OVER
}
