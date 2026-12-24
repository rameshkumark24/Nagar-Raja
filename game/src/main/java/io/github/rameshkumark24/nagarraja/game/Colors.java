package io.github.rameshkumark24.nagarraja.game;

/** The plain colours of M1, as 0xAARRGGBB. The real look comes in M3. */
final class Colors {

    static final int PAGE = 0xFF14213D;
    static final int PANEL = 0xFF22335C;
    static final int PANEL_LIGHT = 0xFF33477A;
    static final int CREAM = 0xFFFFF6E0;
    static final int CORNER = 0xFFFFD98A;
    static final int INK = 0xFF1B1B1B;
    static final int INK_SOFT = 0xFF5A5247;
    static final int WHITE = 0xFFFFFFFF;
    static final int WHITE_SOFT = 0xFFC9D2E8;
    static final int GOLD = 0xFFFCA311;
    static final int GREEN = 0xFF1E8E4E;
    static final int RED = 0xFFC62828;
    static final int DIM = 0xB0000000;

    private static final int[] PLAYERS = {0xFF1565C0, 0xFFD84315, 0xFF2E7D32, 0xFF7B1FA2};
    private static final int[] PLAYERS_LIGHT = {0xFFBBD9FA, 0xFFFFCDBB, 0xFFC5E6C7, 0xFFE3C6EC};

    private Colors() {
    }

    static int player(int index) {
        return PLAYERS[index];
    }

    static int playerLight(int index) {
        return PLAYERS_LIGHT[index];
    }
}
