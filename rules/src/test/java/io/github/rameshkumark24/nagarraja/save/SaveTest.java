package io.github.rameshkumark24.nagarraja.save;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.rameshkumark24.nagarraja.rules.Bot;
import io.github.rameshkumark24.nagarraja.rules.GameState;
import io.github.rameshkumark24.nagarraja.rules.Rules;
import io.github.rameshkumark24.nagarraja.rules.SaveCodec;
import io.github.rameshkumark24.nagarraja.save.SaveFolder.SaveSteps;
import io.github.rameshkumark24.nagarraja.save.SaveFolder.Slot;
import io.github.rameshkumark24.nagarraja.save.SaveLoader.Kind;
import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.StandardCopyOption;
import java.util.Arrays;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class SaveTest {

    /** Where the phone dies. */
    private enum Death {
        BEFORE_WRITING, HALF_WRITTEN, WRITTEN_NOT_SWAPPED, AFTER_THE_SWAP
    }

    /** Real files, except that Windows needs Files.move to replace one, and that it can die on cue. */
    private static final class TestSteps extends SaveSteps {
        volatile Death death;
        volatile String dyingFile;

        @Override
        void writeTemp(File temp, byte[] bytes) throws IOException {
            boolean dying = death != null && temp.getName().equals(dyingFile + ".tmp");
            if (dying && death == Death.BEFORE_WRITING) {
                throw new IOException("died");
            }
            super.writeTemp(temp, dying && death == Death.HALF_WRITTEN ? Arrays.copyOf(bytes, bytes.length / 2) : bytes);
            if (dying && death != Death.AFTER_THE_SWAP) {
                throw new IOException("died");
            }
        }

        @Override
        void replace(File temp, File target) throws IOException {
            Files.move(temp.toPath(), target.toPath(), StandardCopyOption.REPLACE_EXISTING,
                    StandardCopyOption.ATOMIC_MOVE);
            if (death == Death.AFTER_THE_SWAP && target.getName().equals(dyingFile)) {
                throw new IOException("died");
            }
        }
    }

    @TempDir
    File dir;

    private SaveFolder folder;
    private final TestSteps steps = new TestSteps();
    private final AtomicInteger saved = new AtomicInteger();
    private final AtomicInteger failed = new AtomicInteger();

    @BeforeEach
    void makeFolder() {
        folder = new SaveFolder(dir);
    }

    private SaveWriter writer() {
        return new SaveWriter(folder, steps, new SaveWriter.Listener() {
            @Override
            public void saved() {
                saved.incrementAndGet();
            }

            @Override
            public void saveFailed(IOException problem) {
                failed.incrementAndGet();
            }
        });
    }

    private static GameState game() {
        return Rules.newGame(Arrays.asList(new Rules.Seat("Me", false), new Rules.Seat("Bot", true)), 9);
    }

    private static void play(GameState state) {
        Rules.apply(state, Bot.choose(state));
    }

    private void put(Slot slot, byte[] bytes) throws IOException {
        folder.make();
        Files.write(folder.file(slot).toPath(), bytes);
    }

    @Test
    void withNoFilesThereIsNothingToContinue() {
        assertEquals(Kind.NOTHING, SaveLoader.load(folder).kind);
    }

    @Test
    void aSavedGameLoadsExactly() {
        SaveWriter writer = writer();
        GameState state = game();
        for (int i = 0; i < 25; i++) {
            play(state);
            writer.save(state, false);
        }
        assertTrue(writer.awaitIdle(5000));
        writer.close();
        SaveLoader.Result result = SaveLoader.load(folder);
        assertEquals(Kind.LOADED, result.kind);
        assertArrayEquals(SaveCodec.encode(state), SaveCodec.encode(result.state));
        assertEquals(0, failed.get());
        assertTrue(saved.get() >= 1);
    }

    /** At every step of a save, a dead phone leaves the move before or the move after. Never nothing, never a mix. */
    @Test
    void dyingAtAnyStepOfASaveNeverLosesAFinishedMove() {
        for (Death death : Death.values()) {
            for (boolean newTurn : new boolean[] {false, true}) {
                for (Slot dying : newTurn ? Slot.values() : new Slot[] {Slot.GAME}) {
                    folder = new SaveFolder(new File(dir, death + "-" + newTurn + "-" + dying));
                    steps.death = null;
                    SaveWriter writer = writer();
                    GameState state = game();
                    for (int i = 0; i < 3; i++) {
                        play(state);
                        writer.save(state, true);
                        assertTrue(writer.awaitIdle(5000));
                    }
                    byte[] before = SaveCodec.encode(state);
                    steps.dyingFile = folder.file(dying).getName();
                    steps.death = death;
                    play(state);
                    writer.save(state, newTurn);
                    assertTrue(writer.awaitIdle(5000));
                    writer.close();

                    SaveLoader.Result result = SaveLoader.load(folder);
                    String where = death + " " + newTurn + " " + dying;
                    assertEquals(Kind.LOADED, result.kind, where + ": " + result.problem);
                    byte[] loaded = SaveCodec.encode(result.state);
                    boolean keptBefore = Arrays.equals(before, loaded);
                    boolean keptAfter = Arrays.equals(SaveCodec.encode(state), loaded);
                    assertTrue(keptBefore || keptAfter, where + ": neither before nor after");
                }
            }
        }
    }

    @Test
    void aDamagedSaveFallsBackToTheNewestGoodBackup() throws IOException {
        GameState state = game();
        byte[] older = SaveCodec.encode(state);
        play(state);
        byte[] newer = SaveCodec.encode(state);
        put(Slot.GAME, new byte[] {1, 2, 3});
        put(Slot.BACKUP_1, newer);
        put(Slot.BACKUP_2, older);
        SaveLoader.Result result = SaveLoader.load(folder);
        assertEquals(Kind.RESTORED, result.kind);
        assertArrayEquals(newer, SaveCodec.encode(result.state));
        assertFalse(folder.file(Slot.GAME).exists(), "the damaged file is out of the way");
        assertTrue(new File(dir, "save/broken/game.txt").isFile(), "but kept for a report");
    }

    @Test
    void whenEverythingIsDamagedTheAppSaysSoAndDoesNotCrash() throws IOException {
        for (Slot slot : Slot.values()) {
            put(slot, new byte[0]);
        }
        SaveLoader.Result result = SaveLoader.load(folder);
        assertEquals(Kind.DAMAGED, result.kind);
        assertNull(result.state);
        assertEquals(Kind.NOTHING, SaveLoader.load(folder).kind, "the next launch starts clean");
    }

    @Test
    void theBackupsAreTheTurnsBefore() throws Exception {
        SaveWriter writer = writer();
        GameState state = game();
        byte[][] documents = new byte[3][];
        for (int i = 0; i < 3; i++) {
            play(state);
            documents[i] = SaveCodec.encode(state);
            writer.save(state, true);
            assertTrue(writer.awaitIdle(5000));
        }
        writer.close();
        assertArrayEquals(documents[2], folder.read(Slot.GAME));
        assertArrayEquals(documents[1], folder.read(Slot.BACKUP_1));
        assertArrayEquals(documents[0], folder.read(Slot.BACKUP_2));
    }

    @Test
    void deletingLeavesNoFilesAndAGameSavedAfterwardsIsKept() throws Exception {
        SaveWriter writer = writer();
        GameState state = game();
        for (int i = 0; i < 3; i++) {
            play(state);
            writer.save(state, true);
            assertTrue(writer.awaitIdle(5000));
        }
        put(Slot.BACKUP_2, new byte[] {1});
        folder.moveToBroken(Slot.BACKUP_2);
        writer.delete();
        assertTrue(writer.awaitIdle(5000));
        assertEquals(0, new File(dir, "save").list().length, "nothing of the player's is left");
        assertEquals(Kind.NOTHING, SaveLoader.load(folder).kind);

        GameState next = game();
        writer.delete();
        writer.save(next, false);
        assertTrue(writer.awaitIdle(5000));
        writer.close();
        assertArrayEquals(SaveCodec.encode(next), SaveCodec.encode(SaveLoader.load(folder).state));
    }

    @Test
    void aFailedSaveIsReportedAndTheNextOneWorks() {
        SaveWriter writer = writer();
        GameState state = game();
        steps.dyingFile = "game.txt";
        steps.death = Death.BEFORE_WRITING;
        writer.save(state, false);
        assertTrue(writer.awaitIdle(5000));
        steps.death = null;
        play(state);
        writer.save(state, false);
        assertTrue(writer.awaitIdle(5000));
        writer.close();
        assertEquals(1, failed.get());
        assertEquals(Kind.LOADED, SaveLoader.load(folder).kind);
    }
}
