package dev.buildpali.core.logic.history;

import dev.buildpali.api.io.SafeFiles;

import java.io.BufferedInputStream;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.EOFException;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.zip.CRC32;
import java.util.zip.CheckedOutputStream;

/** A history file with a checksum at its end, so that one whose content was spoiled is refused instead of read as something else. */
final class SealedFile {

    private static final int SEAL_BYTES = 8;

    private SealedFile() {}

    static void write(Path file, SafeFiles.Content content) throws IOException {
        SafeFiles.write(file, raw -> {
            CheckedOutputStream summed = new CheckedOutputStream(raw, new CRC32());
            content.writeTo(summed);
            summed.flush();
            DataOutputStream seal = new DataOutputStream(raw);
            seal.writeLong(summed.getChecksum().getValue());
            seal.flush();
        });
    }

    /** The content, which the checksum was found to fit; the checksum itself follows it in the stream. */
    static InputStream open(Path file) throws IOException {
        check(file);
        return new BufferedInputStream(Files.newInputStream(file), 65_536);
    }

    private static void check(Path file) throws IOException {
        long left = Files.size(file) - SEAL_BYTES;
        if (left < 0) throw new IOException("Too short: " + file);
        CRC32 sum = new CRC32();
        try (DataInputStream in = new DataInputStream(new BufferedInputStream(Files.newInputStream(file)))) {
            byte[] part = new byte[65_536];
            while (left > 0) {
                int n = in.read(part, 0, (int) Math.min(part.length, left));
                if (n < 0) throw new EOFException("Cut short: " + file);
                sum.update(part, 0, n);
                left -= n;
            }
            if (in.readLong() != sum.getValue()) throw new IOException("Its content was changed or damaged: " + file);
        }
    }
}
