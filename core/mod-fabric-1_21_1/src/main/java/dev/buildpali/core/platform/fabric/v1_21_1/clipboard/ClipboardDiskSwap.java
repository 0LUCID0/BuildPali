package dev.buildpali.core.platform.fabric.v1_21_1.clipboard;

import dev.buildpali.core.logic.clipboard.PlayerClipboardRecord;

import dev.buildpali.api.io.SafeFiles;
import dev.buildpali.core.logic.util.Lz4BlockCodec;
import dev.buildpali.core.logic.util.Lz4BlockCodec.FastByteReader;
import dev.buildpali.core.logic.util.Lz4BlockCodec.FastByteWriter;

import java.io.ByteArrayInputStream;
import java.io.DataInputStream;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.zip.GZIPInputStream;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Handles saving and loading clipboard records to and from compressed disk files.
 * Uses VarInt palette indices, ZigZag delta-encoded positions, and pure-Java LZ4 framing,
 * with transparent read fallback for legacy {@code .clip.gz} swap files.
 */
public class ClipboardDiskSwap {

    private static final Logger LOG = LoggerFactory.getLogger("buildpali-clipboard");

    private final Path swapDirectory;

    public ClipboardDiskSwap(Path swapDirectory) {
        this.swapDirectory = swapDirectory;
        try {
            Files.createDirectories(swapDirectory);
        } catch (IOException e) {
            LOG.error("Could not create the clipboard swap folder {}", swapDirectory, e);
        }
    }

    public Path getSwapFile(String playerId) {
        return swapDirectory.resolve(playerId + ".clip.bp");
    }

    private Path getLegacySwapFile(String playerId) {
        return swapDirectory.resolve(playerId + ".clip.gz");
    }

    /** Whether it is on disk: when it is not (a full disk), the caller has to keep it in memory. */
    public boolean swapToDisk(String playerId, PlayerClipboardRecord data) {
        try {
            byte[] encoded = encodeRecord(data);
            SafeFiles.write(getSwapFile(playerId), encoded);
            data.blockCount = data.positions.length;
            return true;
        } catch (IOException e) {
            LOG.error("Could not write the clipboard of {} to disk; it stays in memory", playerId, e);
            return false;
        }
    }

    public void loadFromDisk(String playerId, PlayerClipboardRecord data) {
        Path file = getSwapFile(playerId);
        if (!Files.exists(file)) {
            file = getLegacySwapFile(playerId);
            if (!Files.exists(file)) {
                return;
            }
        }

        try {
            byte[] bytes = Files.readAllBytes(file);
            if (Lz4BlockCodec.isFrame(bytes)) {
                decodeRecord(bytes, data);
            } else if (isGzip(bytes)) {
                loadLegacyGzip(bytes, data);
            } else {
                throw new IOException("Unrecognized clipboard swap format in " + file.getFileName());
            }
        } catch (IOException e) {
            LOG.error("Could not read the clipboard of {} from disk", playerId, e);
        }
    }

    public void deleteSwapFile(String playerId) {
        try {
            Files.deleteIfExists(getSwapFile(playerId));
            Files.deleteIfExists(getLegacySwapFile(playerId));
        } catch (IOException failure) {
            LOG.debug("Could not delete the clipboard swap file of {}", playerId, failure);
        }
    }

    static byte[] encodeRecord(PlayerClipboardRecord data) {
        int paletteSize = data.palette.length;
        int count = data.positions.length;
        FastByteWriter out = new FastByteWriter(64 + paletteSize * 24 + count * 3);

        out.writeVarInt(paletteSize);
        for (String s : data.palette) {
            out.writeString(s);
        }

        out.writeVarInt(count);
        long prevPos = 0L;
        for (int i = 0; i < count; i++) {
            long pos = data.positions[i];
            out.writeZigZagVarLong(pos - prevPos);
            out.writeVarInt(data.paletteIndices[i]);
            prevPos = pos;
        }

        return out.toFramedBytes();
    }

    static void decodeRecord(byte[] framed, PlayerClipboardRecord data) throws IOException {
        byte[] raw = Lz4BlockCodec.decompressFrame(framed);
        FastByteReader in = new FastByteReader(raw);

        int paletteSize = in.readVarInt();
        String[] palette = new String[paletteSize];
        for (int i = 0; i < paletteSize; i++) {
            palette[i] = in.readString();
        }

        int count = in.readVarInt();
        long[] positions = new long[count];
        int[] indices = new int[count];
        long prevPos = 0L;
        for (int i = 0; i < count; i++) {
            prevPos += in.readZigZagVarLong();
            positions[i] = prevPos;
            indices[i] = in.readVarInt();
        }

        data.palette = palette;
        data.positions = positions;
        data.paletteIndices = indices;
        data.blockCount = count;
    }

    private static boolean isGzip(byte[] bytes) {
        return bytes.length >= 2 && (bytes[0] & 0xFF) == 0x1F && (bytes[1] & 0xFF) == 0x8B;
    }

    private static void loadLegacyGzip(byte[] bytes, PlayerClipboardRecord data) throws IOException {
        try (DataInputStream dis = new DataInputStream(new GZIPInputStream(new ByteArrayInputStream(bytes)))) {
            int paletteSize = dis.readInt();
            data.palette = new String[paletteSize];
            for (int i = 0; i < paletteSize; i++) {
                data.palette[i] = dis.readUTF();
            }

            int count = dis.readInt();
            data.positions = new long[count];
            data.paletteIndices = new int[count];
            for (int i = 0; i < count; i++) {
                data.positions[i] = dis.readLong();
                data.paletteIndices[i] = dis.readInt();
            }
            data.blockCount = count;
        }
    }
}
