package io.github.rameshkumark24.nagarraja.rules;

/** One player's own numbers. Only {@link Rules} and the save file change them. */
public final class Player {

    final String name;
    final boolean bot;
    int position;
    int cash;
    /** Tries left to roll a double, or 0 when the player isn't in jail. */
    int jailTries;
    boolean bankrupt;

    Player(String name, boolean bot) {
        this.name = name;
        this.bot = bot;
    }

    public String name() {
        return name;
    }

    public boolean isBot() {
        return bot;
    }

    public int position() {
        return position;
    }

    public int cash() {
        return cash;
    }

    public boolean inJail() {
        return jailTries > 0;
    }

    public int jailTries() {
        return jailTries;
    }

    public boolean isBankrupt() {
        return bankrupt;
    }
}
