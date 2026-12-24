package io.github.rameshkumark24.nagarraja.rules;

/**
 * The dice. The whole generator is one number (SplitMix64), kept in the save file, so a reopened game rolls exactly
 * what it would have rolled: closing the app can't change a roll.
 */
final class Dice {

    private Dice() {
    }

    static int roll(GameState state) {
        state.dice += 0x9E3779B97F4A7C15L;
        long z = state.dice;
        z = (z ^ (z >>> 30)) * 0xBF58476D1CE4E5B9L;
        z = (z ^ (z >>> 27)) * 0x94D049BB133111EBL;
        z = z ^ (z >>> 31);
        return 1 + (int) Long.remainderUnsigned(z, 6);
    }
}
