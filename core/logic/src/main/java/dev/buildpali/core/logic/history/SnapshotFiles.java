package dev.buildpali.core.logic.history;

import dev.buildpali.api.world.BlockPos3i;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.BufferedInputStream;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.DirectoryStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.zip.GZIPInputStream;
import java.util.zip.GZIPOutputStream;

/**
 * The files named snapshots are kept in, one per snapshot in a folder per player: a short head to list them by, then the
 * packed blocks, read only when a snapshot is put back.
 */
final class SnapshotFiles {

    private static final Logger LOGGER = LoggerFactory.getLogger("buildpali-history");
    private static final int MAGIC = 0x42505331; // "BPS1"

    /** A file's head. */
    static final class Head {
        Path file;
        String playerId;
        String name;
        /** The dimension its blocks were taken in. */
        String world;
        long time;
        int count;
    }

    private SnapshotFiles() {}

    static Path file(Path dir, String playerId, String name) {
        return dir.resolve(HistoryStore.safeName(playerId)).resolve(HistoryStore.safeName(name) + ".bps");
    }

    static void write(Path file, String playerId, String name, String world, long time,
                      Map<BlockPos3i, String> blocks) throws IOException {
        SealedFile.write(file, raw -> {
            DataOutputStream head = new DataOutputStream(raw);
            head.writeInt(MAGIC);
            BinaryChangeSetCodec.writeString(head, playerId);
            BinaryChangeSetCodec.writeString(head, name);
            BinaryChangeSetCodec.writeString(head, world);
            head.writeLong(time);
            head.writeInt(blocks.size());
            head.flush();
            GZIPOutputStream packed = new GZIPOutputStream(raw, 65_536);
            DataOutputStream out = new DataOutputStream(new java.io.BufferedOutputStream(packed, 65_536));
            Map<String, Integer> states = new LinkedHashMap<>();
            for (String state : blocks.values()) states.putIfAbsent(state, states.size());
            out.writeInt(states.size());
            for (String state : states.keySet()) BinaryChangeSetCodec.writeString(out, state);
            for (Map.Entry<BlockPos3i, String> e : blocks.entrySet()) {
                out.writeInt(e.getKey().getX());
                out.writeInt(e.getKey().getY());
                out.writeInt(e.getKey().getZ());
                out.writeInt(states.get(e.getValue()));
            }
            out.flush();
            packed.finish();
        });
    }

    static Map<BlockPos3i, String> blocks(Path file) throws IOException {
        try (InputStream raw = SealedFile.open(file)) {
            int count = head(file, new DataInputStream(raw)).count;
            DataInputStream in = new DataInputStream(new BufferedInputStream(new GZIPInputStream(raw, 65_536), 65_536));
            String[] states = new String[in.readInt()];
            for (int i = 0; i < states.length; i++) states[i] = BinaryChangeSetCodec.readString(in);
            Map<BlockPos3i, String> blocks = new LinkedHashMap<>();
            for (int i = 0; i < count; i++) {
                BlockPos3i p = new BlockPos3i(in.readInt(), in.readInt(), in.readInt());
                blocks.put(p, states[in.readInt()]);
            }
            return blocks;
        }
    }

    /** The heads of every player's snapshots; a file that is none is left where it is. */
    static List<Head> list(Path dir) {
        List<Head> all = new ArrayList<>();
        if (!Files.isDirectory(dir)) return all;
        try (DirectoryStream<Path> players = Files.newDirectoryStream(dir)) {
            for (Path player : players) {
                if (!Files.isDirectory(player)) continue;
                try (DirectoryStream<Path> files = Files.newDirectoryStream(player, "*.bps")) {
                    for (Path file : files) {
                        try (DataInputStream in = new DataInputStream(new BufferedInputStream(Files.newInputStream(file)))) {
                            all.add(head(file, in));
                        } catch (IOException | RuntimeException e) {
                            LOGGER.warn("Could not read the snapshot {}", file, e);
                        }
                    }
                }
            }
        } catch (IOException e) {
            LOGGER.error("Could not list the snapshots in {}", dir, e);
        }
        return all;
    }

    private static Head head(Path file, DataInputStream in) throws IOException {
        if (in.readInt() != MAGIC) throw new IOException("Not a snapshot: " + file);
        Head h = new Head();
        h.file = file;
        h.playerId = BinaryChangeSetCodec.readString(in);
        h.name = BinaryChangeSetCodec.readString(in);
        h.world = BinaryChangeSetCodec.readString(in);
        h.time = in.readLong();
        h.count = in.readInt();
        return h;
    }
}
