package dev.buildpali.core.logic.history;

import dev.buildpali.api.io.SafeFiles;
import dev.buildpali.api.world.Block;
import dev.buildpali.api.world.BlockPos3i;
import dev.buildpali.api.world.impl.SimpleBlock;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.BufferedInputStream;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.nio.file.DirectoryStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * The folder a world's undo steps are kept in: one folder per source with a file per step and the list that ties them
 * together, so that a restart or a sudden stop finds either a whole step or none.
 */
final class HistoryStore {

    private static final Logger LOGGER = LoggerFactory.getLogger("buildpali-history");
    private static final int MAGIC = 0x42504849; // "BPHI"
    /** Of the list; the steps' own format is part of it, since a list is no use with steps that can't be read. */
    private static final int VERSION = 1000 + BinaryChangeSetCodec.VERSION;
    private static final String LIST = "steps.bpi";

    /** One kept step: what the list says of it without opening its file. */
    static final class Step {
        long seq;
        /** The step before it; 0 for the first. */
        long parent;
        long order;
        long time;
        long bytes;
        int size;
        int[] bounds;
        String id;
        String description;
        String file;
        /** See HistoryServiceImpl.Node.beforeAt; null when there is none. */
        Map<BlockPos3i, Block> beforeAt;
    }

    /** One source's steps, a step's parent before it, and the one it stands at (0: before the first). */
    static final class Saved {
        String sourceId;
        long cursor;
        final List<Step> steps = new ArrayList<>();
    }

    private final Path dir;

    HistoryStore(Path dir) {
        this.dir = dir;
    }

    Path dir() {
        return dir;
    }

    Path stepFile(String sourceId, long seq, String id) {
        return folder(sourceId).resolve(seq + "_" + safeName(id) + ".bph");
    }

    /** Beside a step's file: what its cells held before it, where that is no longer what the step recorded. */
    static Path beforeFile(Path stepFile) {
        String name = stepFile.getFileName().toString();
        return stepFile.resolveSibling(name.substring(0, name.indexOf('_')) + ".before");
    }

    private Path folder(String sourceId) {
        return dir.resolve(safeName(sourceId));
    }

    /** A file name for any text; two texts never share one. */
    static String safeName(String raw) {
        String text = raw == null ? "" : raw;
        StringBuilder sb = new StringBuilder(text.length());
        for (int i = 0; i < text.length() && i < 60; i++) {
            char ch = text.charAt(i);
            boolean plain = (ch >= 'a' && ch <= 'z') || (ch >= '0' && ch <= '9') || ch == '-' || ch == '_';
            sb.append(plain ? ch : '_');
        }
        if (sb.toString().equals(text) && !text.isEmpty()) return text;
        return sb + "-" + UUID.nameUUIDFromBytes(text.getBytes(java.nio.charset.StandardCharsets.UTF_8)).toString().substring(0, 8);
    }

    /** Writes {@code saved} over the source's list. */
    void save(Saved saved) throws IOException {
        SafeFiles.write(folder(saved.sourceId).resolve(LIST), raw -> {
            DataOutputStream out = new DataOutputStream(raw);
            out.writeInt(MAGIC);
            out.writeInt(VERSION);
            BinaryChangeSetCodec.writeString(out, saved.sourceId);
            out.writeLong(saved.cursor);
            out.writeInt(saved.steps.size());
            for (Step s : saved.steps) {
                out.writeLong(s.seq);
                out.writeLong(s.parent);
                out.writeLong(s.order);
                out.writeLong(s.time);
                out.writeLong(s.bytes);
                out.writeInt(s.size);
                out.writeBoolean(s.bounds != null);
                if (s.bounds != null) for (int b : s.bounds) out.writeInt(b);
                BinaryChangeSetCodec.writeString(out, s.id);
                BinaryChangeSetCodec.writeString(out, s.description);
                BinaryChangeSetCodec.writeString(out, s.file);
            }
            out.flush();
        });
    }

    /** Writes what {@code stepFile}'s cells held before it, where that changed since it was recorded. */
    static void saveBefore(Path stepFile, Map<BlockPos3i, Block> beforeAt) throws IOException {
        ChangeSetImpl cells = new ChangeSetImpl("", "").madeIn(null);   // its step, beside it, says the world
        Block none = SimpleBlock.of("minecraft:air"), any = SimpleBlock.of("buildpali:any");   // only the before is read back
        beforeAt.forEach((p, b) -> cells.recordBlockChange(p, b != null ? b : none, any));
        BinaryChangeSetCodec.write(beforeFile(stepFile), cells);
    }

    /** Forgets the source: its list (the steps' files are deleted with the steps) and its folder when nothing else is in it. */
    void forget(String sourceId) {
        Path folder = folder(sourceId);
        delete(folder.resolve(LIST));
        try {
            Files.deleteIfExists(folder);
        } catch (IOException notEmpty) {
            // a new step of the same source is there already
        }
    }

    /**
     * Every source's steps as last saved. A step whose file is missing or cut short is left out and the ones around it
     * joined; files no list names (a stop between a step and its list) are deleted.
     */
    List<Saved> load() {
        if (!Files.isDirectory(dir)) return Collections.emptyList();
        List<Saved> all = new ArrayList<>();
        try (DirectoryStream<Path> folders = Files.newDirectoryStream(dir)) {
            for (Path folder : folders) {
                if (!Files.isDirectory(folder)) continue;
                Saved saved = read(folder);
                clean(folder, saved);
                if (saved != null && !saved.steps.isEmpty()) all.add(saved);
            }
        } catch (IOException e) {
            LOGGER.error("Could not read the undo history in {}", dir, e);
        }
        return all;
    }

    private static Saved read(Path folder) {
        Path list = folder.resolve(LIST);
        if (!Files.isRegularFile(list)) return null;
        Saved saved = new Saved();
        Map<Long, Long> missing = new HashMap<>();   // a step left out -> the one before it
        try (DataInputStream in = new DataInputStream(new BufferedInputStream(Files.newInputStream(list)))) {
            if (in.readInt() != MAGIC || in.readInt() != VERSION) {
                LOGGER.warn("The undo history in {} is of another format and is forgotten", folder);
                return null;
            }
            saved.sourceId = BinaryChangeSetCodec.readString(in);
            saved.cursor = in.readLong();
            int count = in.readInt();
            for (int i = 0; i < count; i++) {
                Step s = new Step();
                s.seq = in.readLong();
                s.parent = in.readLong();
                s.order = in.readLong();
                s.time = in.readLong();
                s.bytes = in.readLong();
                s.size = in.readInt();
                if (in.readBoolean()) {
                    s.bounds = new int[6];
                    for (int k = 0; k < 6; k++) s.bounds[k] = in.readInt();
                }
                s.id = BinaryChangeSetCodec.readString(in);
                s.description = BinaryChangeSetCodec.readString(in);
                s.file = BinaryChangeSetCodec.readString(in);
                while (missing.containsKey(s.parent)) s.parent = missing.get(s.parent);
                Path file = folder.resolve(s.file);
                if (!Files.isRegularFile(file) || Files.size(file) != s.bytes) {
                    LOGGER.warn("Undo step {} is missing or cut short and is left out", file);
                    missing.put(s.seq, s.parent);
                    continue;
                }
                s.beforeAt = readBefore(file);
                saved.steps.add(s);
            }
        } catch (IOException | RuntimeException e) {
            LOGGER.error("Could not read {}: this undo history is forgotten", list, e);
            return null;
        }
        while (missing.containsKey(saved.cursor)) saved.cursor = missing.get(saved.cursor);
        return saved;
    }

    private static Map<BlockPos3i, Block> readBefore(Path stepFile) {
        Path file = beforeFile(stepFile);
        if (!Files.isRegularFile(file)) return null;
        Map<BlockPos3i, Block> before = new HashMap<>();
        try {
            ((ChangeSetImpl) BinaryChangeSetCodec.read(file)).getBlockChangesInternal().forEach((p, ch) -> before.put(p, ch.getBefore()));
            return before;
        } catch (IOException | RuntimeException e) {
            LOGGER.warn("Could not read {}: the step puts back what it recorded itself", file, e);
            return null;
        }
    }

    /** Deletes the step files in {@code folder} that {@code saved} (null: nothing) does not name. */
    private static void clean(Path folder, Saved saved) throws IOException {
        Set<String> kept = new HashSet<>();
        if (saved != null) {
            kept.add(LIST);
            for (Step s : saved.steps) {
                kept.add(s.file);
                kept.add(beforeFile(folder.resolve(s.file)).getFileName().toString());
            }
        }
        try (DirectoryStream<Path> files = Files.newDirectoryStream(folder)) {
            for (Path f : files) {
                String name = f.getFileName().toString().toLowerCase(Locale.ROOT);
                boolean ours = name.endsWith(".bph") || name.endsWith(".before") || name.endsWith(".bpi") || name.endsWith(".tmp");
                if (ours && !kept.contains(f.getFileName().toString())) delete(f);
            }
        }
    }

    static void delete(Path file) {
        try {
            Files.deleteIfExists(file);
        } catch (IOException e) {
            LOGGER.debug("Could not delete {}", file, e);
        }
    }
}
