package io.github.rameshkumark24.nagarraja.save;

import io.github.rameshkumark24.nagarraja.rules.GameState;
import io.github.rameshkumark24.nagarraja.rules.SaveCodec;
import io.github.rameshkumark24.nagarraja.save.SaveFolder.Slot;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

/**
 * Finds the game to continue: the save, then the two backups. A damaged file is moved aside and never crashes the
 * app. A file from a newer version is left exactly as it is.
 */
public final class SaveLoader {

    public enum Kind {
        /** There is no game to continue. */
        NOTHING,
        /** The last game, exactly as it was. */
        LOADED,
        /** The save was damaged, so this is a backup from one or two turns earlier. */
        RESTORED,
        /** A newer version of the app wrote the save. */
        NEWER,
        /** There were files, but none could be read. */
        DAMAGED
    }

    public static final class Result {
        public final Kind kind;
        /** The game, or null. */
        public final GameState state;
        /** What went wrong, for a report. */
        public final String problem;

        Result(Kind kind, GameState state, String problem) {
            this.kind = kind;
            this.state = state;
            this.problem = problem;
        }
    }

    private SaveLoader() {
    }

    public static Result load(SaveFolder folder) {
        List<Slot> damaged = new ArrayList<>();
        StringBuilder problem = new StringBuilder();
        for (Slot slot : Slot.values()) {
            if (!folder.file(slot).isFile()) {
                continue;
            }
            try {
                GameState state = SaveCodec.decode(folder.read(slot));
                setAside(folder, damaged, problem);
                return new Result(slot == Slot.GAME ? Kind.LOADED : Kind.RESTORED, state, problem.toString());
            } catch (SaveCodec.NewerException e) {
                return new Result(Kind.NEWER, null, slot + ": " + e.getMessage());
            } catch (SaveCodec.DamagedException | IOException e) {
                damaged.add(slot);
                problem.append(slot).append(": ").append(e.getMessage()).append("; ");
            }
        }
        setAside(folder, damaged, problem);
        return new Result(damaged.isEmpty() ? Kind.NOTHING : Kind.DAMAGED, null, problem.toString());
    }

    private static void setAside(SaveFolder folder, List<Slot> damaged, StringBuilder problem) {
        for (Slot slot : damaged) {
            try {
                folder.moveToBroken(slot);
            } catch (IOException e) {
                problem.append(e.getMessage()).append("; ");
            }
        }
    }
}
