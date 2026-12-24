package io.github.rameshkumark24.nagarraja.sim;

import io.github.rameshkumark24.nagarraja.rules.Action;
import io.github.rameshkumark24.nagarraja.rules.Bot;
import io.github.rameshkumark24.nagarraja.rules.GameState;
import io.github.rameshkumark24.nagarraja.rules.Rules;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;

/** Plays thousands of games between equal bots and reports how they went. */
public final class Simulator {

    /** A person's turn is assumed to take this long, until real games are timed. */
    static final long TURN_MS = 25_000;
    /** Far beyond any real game: reaching it means the game is stuck. */
    static final int STUCK_AFTER = 20_000;

    private Simulator() {
    }

    /** What happened over many games with the same number of players. */
    static final class Report {
        final int players;
        int games;
        int stuck;
        int longestActions;
        int endedByBankruptcy;
        int earlyBankruptcy;
        int sharedWins;
        final double[] winsBySeat;
        long rounds;
        long minutesTimesTen;
        final List<Integer> margins = new ArrayList<>();

        Report(int players) {
            this.players = players;
            this.winsBySeat = new double[players];
        }

        String text() {
            StringBuilder seats = new StringBuilder();
            for (double wins : winsBySeat) {
                seats.append(String.format(Locale.ROOT, " %.1f%%", 100 * wins / games));
            }
            margins.sort(null);
            return String.format(Locale.ROOT,
                    "%d players, %d games: %d stuck | longest %d moves | average %.1f minutes, %.1f rounds | "
                            + "wins by seat%s | %.1f%% ended by bankruptcy | someone out before minute 12 in %.1f%% | "
                            + "middle winning margin %d%% | shared wins %d",
                    players, games, stuck, longestActions, minutesTimesTen / 10.0 / games, (double) rounds / games,
                    seats, 100.0 * endedByBankruptcy / games, 100.0 * earlyBankruptcy / games,
                    margins.isEmpty() ? 0 : margins.get(margins.size() / 2), sharedWins);
        }
    }

    static Report play(int players, int games, long firstSeed) {
        Report report = new Report(players);
        Rules.Seat[] seats = new Rules.Seat[players];
        for (int i = 0; i < players; i++) {
            seats[i] = new Rules.Seat("Bot " + (i + 1), true);
        }
        for (int game = 0; game < games; game++) {
            GameState state = Rules.newGame(Arrays.asList(seats), firstSeed + game);
            report.games++;
            int actions = 0;
            boolean early = false;
            while (!state.isOver() && actions < STUCK_AFTER) {
                Action action = Bot.choose(state);
                if (action == Action.END_TURN) {
                    Rules.addTime(state, TURN_MS);
                }
                Rules.apply(state, action);
                actions++;
                early |= state.playersLeft() < players && state.playedMs() < 12 * 60_000L;
            }
            report.longestActions = Math.max(report.longestActions, actions);
            if (!state.isOver() || state.richest().isEmpty()) {
                report.stuck++;
                continue;
            }
            count(report, state, early);
        }
        return report;
    }

    private static void count(Report report, GameState state, boolean early) {
        List<Integer> winners = state.richest();
        for (int winner : winners) {
            report.winsBySeat[winner] += 1.0 / winners.size();
        }
        report.sharedWins += winners.size() > 1 ? 1 : 0;
        report.endedByBankruptcy += state.playersLeft() == 1 ? 1 : 0;
        report.earlyBankruptcy += early ? 1 : 0;
        report.rounds += state.round();
        report.minutesTimesTen += state.playedMs() / 6000;
        int best = state.netWorth(winners.get(0));
        int second = 0;
        for (int i = 0; i < report.players; i++) {
            if (i != winners.get(0)) {
                second = Math.max(second, state.player(i).isBankrupt() ? 0 : state.netWorth(i));
            }
        }
        report.margins.add((int) (100L * (best - second) / best));
    }

    public static void main(String[] args) {
        int games = args.length > 0 ? Integer.parseInt(args[0]) : 10_000;
        for (int players = Rules.MIN_PLAYERS; players <= Rules.MAX_PLAYERS; players++) {
            System.out.println(play(players, games, 1).text());
        }
    }
}
