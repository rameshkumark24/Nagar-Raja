package io.github.rameshkumark24.nagarraja.game;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.rameshkumark24.nagarraja.rules.Action;
import io.github.rameshkumark24.nagarraja.rules.Board;
import io.github.rameshkumark24.nagarraja.rules.GameState;
import io.github.rameshkumark24.nagarraja.rules.Phase;
import io.github.rameshkumark24.nagarraja.rules.Rules;
import io.github.rameshkumark24.nagarraja.rules.SaveCodec;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Random;
import org.junit.jupiter.api.Test;

/** Whole games played through the same class the screen uses, at 30 pictures a second, without a phone. */
class PlayTest {

    private static final float FRAME = 1 / 30f;

    private byte[] saved;
    private int saves;

    private void save(GameState state, boolean newTurn) {
        saved = SaveCodec.encode(state);
        saves++;
    }

    private Play start(boolean bot, long seed) {
        return new Play(Rules.newGame(Arrays.asList(new Rules.Seat("you", false),
                new Rules.Seat(bot ? "bot" : "player2", bot)), seed), this::save);
    }

    private static Action pick(Play play, Random random) {
        List<Action> choices = new ArrayList<>(play.choices());
        return choices.isEmpty() ? null : choices.get(random.nextInt(choices.size()));
    }

    /** The screen may lag behind the rules while things move, but must agree with them once they stop. */
    private static void assertScreenIsRight(Play play) {
        if (play.isMoving()) {
            return;
        }
        for (int i = 0; i < 2; i++) {
            assertEquals(play.state().player(i).position(), (int) play.position(i));
            assertEquals(play.state().player(i).cash(), play.cash(i));
        }
        for (int i = 0; i < Board.SIZE; i++) {
            assertEquals(play.state().owner(i), play.owner(i));
        }
    }

    @Test
    void everyGameCanBePlayedToItsResult() {
        for (int seed = 0; seed < 60; seed++) {
            Random random = new Random(seed);
            Play play = start(seed % 2 == 0, seed);
            float thinking = 0;
            int frames = 0;
            while (!play.isFinished()) {
                assertTrue(++frames < 40 * 60 * 30, "stuck in " + play.state().phase());
                play.update(FRAME);
                assertScreenIsRight(play);
                if (!play.choices().isEmpty() && (thinking += FRAME) > 2) {
                    thinking = 0;
                    assertTrue(play.choose(pick(play, random)));
                }
            }
            assertTrue(play.state().isOver());
            assertTrue(play.choices().isEmpty());
        }
    }

    @Test
    void everyMoveIsSavedBeforeAnythingMovesOnScreen() {
        Random random = new Random(3);
        Play play = start(false, 9);
        for (int i = 0; i < 200 && !play.state().isOver(); i++) {
            int before = saves;
            assertTrue(play.choose(pick(play, random)));
            assertEquals(before + 1, saves);
            assertEquals(new String(SaveCodec.encode(play.state())), new String(saved));
            while (play.isMoving()) {
                play.update(FRAME);
            }
        }
    }

    /** The app is killed and reopened every quarter of a second of a whole game: every roll stays the same. */
    @Test
    void aGameKilledAgainAndAgainRollsTheSameDice() throws Exception {
        for (int seed = 0; seed < 10; seed++) {
            Play open = start(true, seed);
            while (!open.isFinished()) {
                open.update(FRAME);
                playFirstChoice(open);
            }
            Play killed = start(true, seed);
            save(killed.state(), true);
            int kills = 0;
            while (!killed.isFinished() && kills < 20_000) {
                for (int frame = 0; frame < 8; frame++) {
                    killed.update(FRAME);
                    playFirstChoice(killed);
                }
                GameState before = killed.state();
                List<Integer> rolls = new ArrayList<>(before.rolls());
                killed = new Play(SaveCodec.decode(saved), this::save);
                kills++;
                assertEquals(rolls, killed.state().rolls(), "no roll is lost");
                assertEquals(before.phase(), killed.state().phase());
                assertEquals(before.current(), killed.state().current());
                // The bot needs a moment to think, so let it move once.
                for (int frame = 0; frame < 40; frame++) {
                    killed.update(FRAME);
                }
            }
            int same = Math.min(open.state().rolls().size(), killed.state().rolls().size());
            assertTrue(same > 20, "a real game, not " + same + " rolls");
            assertEquals(open.state().rolls().subList(0, same), killed.state().rolls().subList(0, same));
        }
    }

    private static void playFirstChoice(Play play) {
        if (!play.choices().isEmpty()) {
            play.choose(play.choices().contains(Action.BUY) ? Action.BUY : Action.ROLL);
        }
    }

    @Test
    void aLateOrDoubleTapDoesNothing() {
        Play play = start(true, 4);
        assertTrue(play.choose(Action.ROLL));
        assertFalse(play.choose(Action.ROLL));
        assertEquals(1, play.state().rolls().size());
        assertTrue(play.choices().isEmpty(), "no buttons while the dice tumble");
    }

    @Test
    void theClockRunsOnlyWhileTheBoardIsOpenAndThinkingTimeIsSaved() throws Exception {
        Play play = start(false, 1);
        for (int i = 0; i < 30 * 31; i++) {
            play.update(FRAME);
        }
        assertEquals(Rules.GAME_MS - 31_000, play.state().leftMs(), 20);
        GameState reopened = SaveCodec.decode(saved);
        assertEquals(Rules.GAME_MS - 30_000, reopened.leftMs(), 60);
        long left = new Play(reopened, this::save).state().leftMs();
        assertEquals(reopened.leftMs(), left, "time doesn't pass while the game is closed");
    }

    @Test
    void theDiceAreHiddenUntilTheyStop() {
        Play play = start(false, 1);
        play.choose(Action.ROLL);
        assertTrue(play.isTumbling());
        play.update(Play.TUMBLE - 0.1f);
        assertTrue(play.isTumbling());
        play.update(0.2f);
        assertFalse(play.isTumbling());
        assertEquals(play.state().rolls().get(0).intValue(), play.firstDie() * 10 + play.secondDie());
    }

    @Test
    void onOnePhoneTheTurnWaitsForTheHandOver() {
        Play play = start(false, 1);
        while (play.state().phase() != Phase.END) {
            playFirstChoice(play);
            play.update(FRAME);
        }
        int player = play.state().current();
        for (int i = 0; i < 300; i++) {
            play.update(FRAME);
        }
        assertEquals(player, play.state().current());
        assertTrue(play.choose(Action.END_TURN));
        assertEquals(1 - player, play.state().current());
    }
}
