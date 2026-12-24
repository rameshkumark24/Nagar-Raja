package io.github.rameshkumark24.nagarraja.sim;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class SimulatorTest {

    /** The promise in docs/PLAN.md: 10,000 bot games, and every one reaches a winner. */
    @ParameterizedTest(name = "{0} players")
    @ValueSource(ints = {2, 3, 4})
    void tenThousandGamesAllReachAWinner(int players) {
        Simulator.Report report = Simulator.play(players, 10_000, 1);
        System.out.println(report.text());
        assertEquals(10_000, report.games);
        assertEquals(0, report.stuck, "stuck games");
        double wins = 0;
        for (double seat : report.winsBySeat) {
            assertEquals(10_000.0 / players, seat, 300, "no seat may win 3 points more or less than its share");
            wins += seat;
        }
        assertEquals(10_000, wins, 0.001, "every game has a winner");
        assertTrue(report.longestActions < Simulator.STUCK_AFTER / 10, "no game is even close to stuck");
    }
}
