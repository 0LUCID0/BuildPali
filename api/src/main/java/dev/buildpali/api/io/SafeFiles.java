package dev.buildpali.api.io;

import java.io.BufferedOutputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.FileSystemException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;

/**
 * Replaces a saved file only once the new one is whole on disk, and keeps one that cannot be read, so that a crash, a full
 * disk or a typing mistake never costs what was saved. staticAudit refuses other writes to saved files.
 */
public final class SafeFiles {

    /** Writes the new content; what it throws leaves the old file as it was. */
    public interface Content {
        void writeTo(OutputStream out) throws IOException;
    }

    /** Writers of the same file wait for each other: they share its temporary file. */
    private static final Object[] LOCKS = new Object[64];

    private static final int MOVE_TRIES = 5;
    private static final long MOVE_WAIT_MS = 20;

    static {
        for (int i = 0; i < LOCKS.length; i++) LOCKS[i] = new Object();
    }

    private SafeFiles() {}

    /** Writes {@code file} (and the folders to it): afterwards it holds all of {@code content}, or on an error what it held before. */
    public static void write(Path file, Content content) throws IOException {
        Path target = file.toAbsolutePath().normalize();
        if (Files.isSymbolicLink(target)) target = target.toRealPath();   // the file it points to, not the link itself
        Files.createDirectories(target.getParent());
        Path tmp = target.resolveSibling(target.getFileName() + ".tmp");
        synchronized (LOCKS[(target.hashCode() & 0x7fffffff) % LOCKS.length]) {
            boolean done = false;
            try {
                try (FileOutputStream file0 = new FileOutputStream(tmp.toFile())) {
                    OutputStream out = new BufferedOutputStream(new Unclosed(file0));
                    content.writeTo(out);
                    out.flush();
                    file0.getFD().sync();   // else a power cut can leave the new name on an empty file
                }
                replace(tmp, target);
                done = true;
            } finally {
                if (!done) Files.deleteIfExists(tmp);
            }
        }
    }

    public static void write(Path file, byte[] content) throws IOException {
        write(file, out -> out.write(content));
    }

    /** Writes text as UTF-8. */
    public static void write(Path file, String content) throws IOException {
        write(file, content.getBytes(StandardCharsets.UTF_8));
    }

    /**
     * Moves a file that could not be read aside, to {@code <name>.broken} (or {@code .broken2}, ...), before something saves
     * over it; the new path, or null when there is no such file or it cannot be moved.
     */
    public static Path keepBroken(Path file) {
        if (!Files.isRegularFile(file)) return null;
        for (int i = 1; i < 1000; i++) {
            Path kept = file.resolveSibling(file.getFileName() + ".broken" + (i == 1 ? "" : String.valueOf(i)));
            if (Files.exists(kept)) continue;
            try {
                return Files.move(file, kept);
            } catch (IOException e) {
                return null;
            }
        }
        return null;
    }

    private static void replace(Path tmp, Path target) throws IOException {
        for (int i = 1; ; i++) {
            try {
                Files.move(tmp, target, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
                return;
            } catch (AtomicMoveNotSupportedException e) {
                Files.move(tmp, target, StandardCopyOption.REPLACE_EXISTING);
                return;
            } catch (FileSystemException e) {   // Windows: another program (a virus scanner) has it open for a moment
                if (i == MOVE_TRIES) throw e;
                try {
                    Thread.sleep(MOVE_WAIT_MS);
                } catch (InterruptedException stop) {
                    Thread.currentThread().interrupt();
                    throw e;
                }
            }
        }
    }

    /** Content writers close their stream (a zip or text writer has to); the file stays open until it is on disk. */
    private static final class Unclosed extends OutputStream {
        private final OutputStream out;

        Unclosed(OutputStream out) {
            this.out = out;
        }

        @Override public void write(int b) throws IOException {
            out.write(b);
        }

        @Override public void write(byte[] b, int off, int len) throws IOException {
            out.write(b, off, len);
        }

        @Override public void flush() throws IOException {
            out.flush();
        }
    }
}
