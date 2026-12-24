package io.github.rameshkumark24.nagarraja.save;

import io.github.rameshkumark24.nagarraja.rules.GameState;
import io.github.rameshkumark24.nagarraja.rules.SaveCodec;
import io.github.rameshkumark24.nagarraja.save.SaveFolder.SaveSteps;
import io.github.rameshkumark24.nagarraja.save.SaveFolder.Slot;
import java.io.File;
import java.io.IOException;

/**
 * Saves after every move, on its own thread so the game never stutters. A newer move replaces one still waiting.
 * "Saved" is reported only once the bytes are on the storage. When the app is hidden, the game waits for the last
 * save with {@link #awaitIdle}. Adapted from SaveWriter in the owner's Bazaar Boss game.
 */
public final class SaveWriter {

    /** Hears how each save went, on the writer's thread. */
    public interface Listener {
        void saved();

        void saveFailed(IOException problem);
    }

    private final SaveFolder folder;
    private final SaveSteps steps;
    private final Listener listener;
    private final Object lock = new Object();
    private byte[] waiting;
    private boolean backUpFirst;
    private boolean deleteFirst;
    private boolean writing;
    private boolean closed;

    public SaveWriter(SaveFolder folder, Listener listener) {
        this(folder, new SaveSteps(), listener);
    }

    SaveWriter(SaveFolder folder, SaveSteps steps, Listener listener) {
        this.folder = folder;
        this.steps = steps;
        this.listener = listener;
        Thread thread = new Thread(this::run, "NagarRaja-SaveWriter");
        thread.setDaemon(true);
        thread.start();
    }

    /**
     * Saves the game as it is now. The caller may change the state straight after.
     *
     * @param newTurn keep the save on disk as a backup first, so a damaged file costs a turn or two, never the game
     */
    public void save(GameState state, boolean newTurn) {
        byte[] bytes = SaveCodec.encode(state);
        synchronized (lock) {
            if (closed) {
                throw new IllegalStateException("The writer is closed");
            }
            waiting = bytes;
            backUpFirst |= newTurn;
            lock.notifyAll();
        }
    }

    /** Deletes the game and its backups. A game saved after this is kept. */
    public void delete() {
        synchronized (lock) {
            if (closed) {
                throw new IllegalStateException("The writer is closed");
            }
            deleteFirst = true;
            backUpFirst = false;
            waiting = null;
            lock.notifyAll();
        }
    }

    /** Waits until everything is on the storage, for at most this long. True if it is. */
    public boolean awaitIdle(long timeoutMs) {
        long deadline = System.nanoTime() + timeoutMs * 1_000_000L;
        synchronized (lock) {
            while (waiting != null || deleteFirst || writing) {
                long left = (deadline - System.nanoTime()) / 1_000_000L;
                if (left <= 0) {
                    return false;
                }
                try {
                    lock.wait(left);
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                    return false;
                }
            }
            return true;
        }
    }

    /** Stops the thread after the last waiting save. */
    public void close() {
        synchronized (lock) {
            closed = true;
            lock.notifyAll();
        }
    }

    private void run() {
        while (true) {
            byte[] bytes;
            boolean backUp;
            boolean delete;
            synchronized (lock) {
                while (waiting == null && !deleteFirst) {
                    if (closed) {
                        return;
                    }
                    try {
                        lock.wait();
                    } catch (InterruptedException e) {
                        return;
                    }
                }
                bytes = waiting;
                backUp = backUpFirst;
                delete = deleteFirst;
                waiting = null;
                backUpFirst = false;
                deleteFirst = false;
                writing = true;
            }
            IOException problem = null;
            try {
                if (delete) {
                    folder.deleteAll();
                }
                if (backUp) {
                    backUp();
                }
                if (bytes != null) {
                    folder.write(Slot.GAME, bytes, steps);
                }
            } catch (IOException e) {
                problem = e;
            } catch (RuntimeException e) {
                // The writer must outlive a surprise. The player is told that nothing was saved.
                problem = new IOException(e);
            }
            synchronized (lock) {
                writing = false;
                lock.notifyAll();
            }
            if (problem == null) {
                if (bytes != null) {
                    listener.saved();
                }
            } else {
                listener.saveFailed(problem);
            }
        }
    }

    /** Backup 1 becomes backup 2, then the save becomes backup 1. A failure here must not stop the real save. */
    private void backUp() {
        try {
            copy(Slot.BACKUP_1, Slot.BACKUP_2);
            copy(Slot.GAME, Slot.BACKUP_1);
        } catch (IOException e) {
            // The older backups are still there, and the save itself goes on.
            return;
        }
    }

    private void copy(Slot from, Slot to) throws IOException {
        File source = folder.file(from);
        if (source.isFile()) {
            folder.write(to, folder.read(from), steps);
        }
    }
}
