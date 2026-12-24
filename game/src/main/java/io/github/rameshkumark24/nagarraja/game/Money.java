package io.github.rameshkumark24.nagarraja.game;

/** Rupees the way India writes them: ₹1,25,000. */
final class Money {

    private Money() {
    }

    static String of(int rupees) {
        String digits = Integer.toString(Math.abs(rupees));
        StringBuilder text = new StringBuilder(digits);
        for (int at = digits.length() - 3; at > 0; at -= 2) {
            text.insert(at, ',');
        }
        return (rupees < 0 ? "-₹" : "₹") + text;
    }
}
