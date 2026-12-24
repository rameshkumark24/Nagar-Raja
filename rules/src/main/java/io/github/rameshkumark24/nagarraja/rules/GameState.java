package io.github.rameshkumark24.nagarraja.rules;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/** A whole game at one moment. Everything that matters is here, so saving it saves the game. */
public final class GameState {

    public static final int NOBODY = -1;

    final List<Player> players = new ArrayList<>();
    /** Who owns each space, or {@link #NOBODY}. */
    final int[] owners = new int[Board.SIZE];
    /** Every roll so far, each as player × 100 + first die × 10 + second die. */
    final List<Integer> rolls = new ArrayList<>();
    long dice;
    int current;
    Phase phase = Phase.ROLL;
    int doublesInARow;
    int round = 1;
    long playedMs;
    long limitMs;

    GameState() {
        for (int i = 0; i < owners.length; i++) {
            owners[i] = NOBODY;
        }
    }

    public List<Player> players() {
        return Collections.unmodifiableList(players);
    }

    public Player player(int index) {
        return players.get(index);
    }

    public int owner(int space) {
        return owners[space];
    }

    /** Whose turn it is. */
    public int current() {
        return current;
    }

    public Phase phase() {
        return phase;
    }

    public int round() {
        return round;
    }

    public long playedMs() {
        return playedMs;
    }

    public long leftMs() {
        return Math.max(0, limitMs - playedMs);
    }

    /** The clock has run out: the players finish this round, then the richest wins. */
    public boolean isFinalRound() {
        return playedMs >= limitMs;
    }

    public boolean isOver() {
        return phase == Phase.OVER;
    }

    /** The roll history, oldest first. */
    public List<Integer> rolls() {
        return Collections.unmodifiableList(rolls);
    }

    /** Cash plus the price of everything owned. */
    public int netWorth(int player) {
        int worth = players.get(player).cash;
        for (int space = 0; space < owners.length; space++) {
            if (owners[space] == player) {
                worth += Board.at(space).price();
            }
        }
        return worth;
    }

    /** The richest players still in the game: one winner, or several on an exact tie. */
    public List<Integer> richest() {
        List<Integer> best = new ArrayList<>();
        int most = Integer.MIN_VALUE;
        for (int i = 0; i < players.size(); i++) {
            if (players.get(i).bankrupt) {
                continue;
            }
            int worth = netWorth(i);
            if (worth > most) {
                best.clear();
                most = worth;
            }
            if (worth == most) {
                best.add(i);
            }
        }
        return best;
    }

    public int playersLeft() {
        int left = 0;
        for (Player player : players) {
            if (!player.bankrupt) {
                left++;
            }
        }
        return left;
    }
}
