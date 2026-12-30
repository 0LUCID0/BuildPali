package dev.buildpali.api.io;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.io.OutputStreamWriter;
import java.io.Writer;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** A save that stops half way (a full disk) leaves the file as it was, and a file that cannot be read is kept. */
class SafeFilesTest {

    @TempDir
    Path dir;

    private static String text(Path file) throws IOException {
        return new String(Files.readAllBytes(file), StandardCharsets.UTF_8);
    }

    private List<String> names() throws IOException {
        List<String> out = new ArrayList<>();
        try (Stream<Path> files = Files.list(dir)) {
            files.forEach(f -> out.add(f.getFileName().toString()));
        }
        out.sort(null);
        return out;
    }

    @Test
    void aFullDiskLeavesTheOldFile() throws IOException {
        Path file = dir.resolve("aliases.json");
        SafeFiles.write(file, "old");
        assertThrows(IOException.class, () -> SafeFiles.write(file, out -> {
            out.write(new byte[100_000]);
            throw new IOException("There is not enough space on the disk");
        }));
        assertEquals("old", text(file));
        assertEquals(Arrays.asList("aliases.json"), names());
    }

    @Test
    void theNewContentReplacesTheOldAndFoldersAreMade() throws IOException {
        Path file = dir.resolve("a/b/c.txt");
        SafeFiles.write(file, "a longer first version");
        SafeFiles.write(file, out -> {
            try (Writer w = new OutputStreamWriter(out, StandardCharsets.UTF_8)) {   // closes it, as a zip writer does
                w.write("둘째");
            }
        });
        assertEquals("둘째", text(file));
        assertFalse(Files.exists(dir.resolve("a/b/c.txt.tmp")));
    }

    @Test
    void writersOfTheSameFileDoNotMix() throws Exception {
        Path file = dir.resolve("shared.txt");
        List<Thread> threads = new ArrayList<>();
        List<Throwable> failed = java.util.Collections.synchronizedList(new ArrayList<>());
        for (char c = 'a'; c < 'e'; c++) {
            byte[] content = new String(new char[50_000]).replace('\0', c).getBytes(StandardCharsets.UTF_8);
            Thread t = new Thread(() -> {
                try {
                    for (int i = 0; i < 10; i++) SafeFiles.write(file, content);
                } catch (Throwable e) {
                    failed.add(e);
                }
            });
            threads.add(t);
            t.start();
        }
        for (Thread t : threads) t.join();
        assertTrue(failed.isEmpty(), failed.toString());
        String now = text(file);
        assertEquals(50_000, now.length());
        assertEquals("", now.replace(now.substring(0, 1), ""));
    }

    @Test
    void aBrokenFileIsKeptBesideEarlierOnes() throws IOException {
        Path file = dir.resolve("config.json");
        for (int i = 1; i <= 2; i++) {
            Files.write(file, ("{broken " + i).getBytes(StandardCharsets.UTF_8));
            Path kept = SafeFiles.keepBroken(file);
            assertEquals("{broken " + i, text(kept));
        }
        assertEquals(Arrays.asList("config.json.broken", "config.json.broken2"), names());
        assertNull(SafeFiles.keepBroken(file));
    }
}
