package io.github.rameshkumark24.nagarraja.save;

import java.io.DataInputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;

/**
 * The save's files, in the app's private storage: the game, the temporary file a save writes first, two backups, and
 * broken/ for damaged files. Adapted from SaveFolder and FileSaveFiles in the owner's Bazaar Boss game.
 */
public final class SaveFolder {

    /** The save and its backups, in the order a launch tries them. */
    public enum Slot {
        GAME("game.txt"), BACKUP_1("backup1.txt"), BACKUP_2("backup2.txt");

        private final String fileName;

        Slot(String fileName) {
            this.fileName = fileName;
        }
    }

    /** Far above a real save's few kilobytes. Anything bigger is damaged, and isn't read into memory. */
    private static final long MAX_BYTES = 1024 * 1024;

    private final File folder;

    /** @param filesDir the app's private files folder */
    public SaveFolder(File filesDir) {
        this.folder = new File(filesDir, "save");
    }

    File file(Slot slot) {
        return new File(folder, slot.fileName);
    }

    /** Where a save is written before it replaces the old one. A leftover one is never loaded. */
    File temp(Slot slot) {
        return new File(folder, slot.fileName + ".tmp");
    }

    void make() throws IOException {
        if (!folder.isDirectory() && !folder.mkdirs()) {
            throw new IOException("couldn't make " + folder);
        }
    }

    byte[] read(Slot slot) throws IOException {
        File file = file(slot);
        long length = file.length();
        if (length > MAX_BYTES) {
            throw new IOException(file.getName() + " is " + length + " bytes, far too big to be a save");
        }
        byte[] bytes = new byte[(int) length];
        try (DataInputStream in = new DataInputStream(new FileInputStream(file))) {
            in.readFully(bytes);
        }
        return bytes;
    }

    /** Puts bytes in a slot: a temporary file, forced onto the storage, then swapped in with one rename. */
    void write(Slot slot, byte[] bytes, SaveSteps steps) throws IOException {
        make();
        steps.writeTemp(temp(slot), bytes);
        steps.replace(temp(slot), file(slot));
    }

    /** Deletes the game, its backups, any unfinished save and the damaged files kept aside. */
    void deleteAll() throws IOException {
        File broken = new File(folder, "broken");
        for (File inside : new File[] {broken, folder}) {
            File[] files = inside.listFiles();
            if (files == null) {
                continue;
            }
            for (File file : files) {
                if (!file.delete() && file.exists()) {
                    throw new IOException("couldn't delete " + file.getName());
                }
            }
        }
    }

    /** Moves a damaged file aside, so nothing loads it again but it can still be looked at. */
    void moveToBroken(Slot slot) throws IOException {
        File broken = new File(folder, "broken");
        if (!broken.isDirectory() && !broken.mkdirs()) {
            throw new IOException("couldn't make " + broken);
        }
        File target = new File(broken, slot.fileName);
        for (int n = 2; target.exists(); n++) {
            target = new File(broken, slot.fileName + "." + n);
        }
        if (!file(slot).renameTo(target)) {
            throw new IOException("couldn't move " + slot.fileName + " into broken/");
        }
    }

    /** The two disk steps of a save, kept apart so tests can stop between them. */
    public static class SaveSteps {

        void writeTemp(File temp, byte[] bytes) throws IOException {
            try (FileOutputStream out = new FileOutputStream(temp)) {
                out.write(bytes);
                out.getFD().sync();
            }
        }

        void replace(File temp, File target) throws IOException {
            // On Android a rename replaces the old file in one step. Windows, where tests run, needs Files.move.
            if (!temp.renameTo(target)) {
                throw new IOException("couldn't put " + target.getName() + " in place");
            }
        }
    }
}
