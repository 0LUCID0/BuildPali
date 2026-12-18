package dev.buildpali.core.logic.history;

import dev.buildpali.api.world.Block;
import dev.buildpali.core.logic.edit.operation.BulkBlockWriter;

import java.util.Arrays;
import java.util.Map;

/**
 * Adaptive compressed snapshot of one 16x16x16 world section in Y-Z-X order for section-level edit history.
 */
final class CompressedSection {

    static final int SECTION_SIZE = 4096;
    private static final int INDEX_MASK = 0xFFF;

    private final Block[] palette;
    private final int[] rleRuns;
    private final byte[] rawBytes;
    private final short[] rawShorts;
    private volatile boolean hashComputed;
    private volatile long cachedHash;

    private CompressedSection(Block[] palette, int[] rleRuns, byte[] rawBytes, short[] rawShorts) {
        this.palette = palette;
        this.rleRuns = rleRuns;
        this.rawBytes = rawBytes;
        this.rawShorts = rawShorts;
    }

    static CompressedSection uniform(Block block) {
        return new CompressedSection(new Block[]{ block }, null, null, null);
    }

    static CompressedSection encode(Block[] palette, short[] indicesOrNull) {
        if (palette == null || palette.length == 0) {
            throw new IllegalArgumentException("palette must not be empty");
        }
        if (indicesOrNull == null || palette.length == 1) {
            int idx = indicesOrNull == null ? 0 : (indicesOrNull[0] & 0xFFFF);
            if (indicesOrNull != null && indicesOrNull.length != SECTION_SIZE) {
                throw new IllegalArgumentException("indices length must be 4096, got " + indicesOrNull.length);
            }
            if (indicesOrNull == null || allEqual(indicesOrNull, idx)) {
                return uniform(palette[idx]);
            }
        }
        if (indicesOrNull.length != SECTION_SIZE) {
            throw new IllegalArgumentException("indices length must be 4096, got " + indicesOrNull.length);
        }

        int rawSize = palette.length <= 256 ? SECTION_SIZE : SECTION_SIZE * 2;
        int firstIdx = indicesOrNull[0] & 0xFFFF;
        int runs = 1;
        int prevIdx = firstIdx;
        int maxIdx = firstIdx;
        for (int i = 1; i < SECTION_SIZE; i++) {
            int cur = indicesOrNull[i] & 0xFFFF;
            if (cur != prevIdx) {
                // Once RLE cannot win, the raw copy needs no further run or maximum tracking.
                if (++runs * 4 >= rawSize) break;
                prevIdx = cur;
            }
            if (cur > maxIdx) maxIdx = cur;
        }
        if (runs == 1) {
            return uniform(palette[firstIdx]);
        }

        Block[] paletteCopy = Arrays.copyOf(palette, palette.length);
        if (maxIdx <= INDEX_MASK && runs * 4 < rawSize) {
            int[] encodedRuns = new int[runs];
            int out = 0;
            int current = firstIdx;
            int count = 1;
            for (int i = 1; i < SECTION_SIZE; i++) {
                int next = indicesOrNull[i] & 0xFFFF;
                if (next == current) {
                    count++;
                } else {
                    encodedRuns[out++] = (count << 12) | (current & INDEX_MASK);
                    current = next;
                    count = 1;
                }
            }
            encodedRuns[out] = (count << 12) | (current & INDEX_MASK);
            return new CompressedSection(paletteCopy, encodedRuns, null, null);
        }

        if (paletteCopy.length <= 256) {
            byte[] bytes = new byte[SECTION_SIZE];
            for (int i = 0; i < SECTION_SIZE; i++) {
                bytes[i] = (byte) indicesOrNull[i];
            }
            return new CompressedSection(paletteCopy, null, bytes, null);
        }

        return new CompressedSection(paletteCopy, null, null, Arrays.copyOf(indicesOrNull, SECTION_SIZE));
    }

    private static boolean allEqual(short[] indices, int expected) {
        for (int i = 1; i < SECTION_SIZE; i++) {
            if ((indices[i] & 0xFFFF) != expected) {
                return false;
            }
        }
        return true;
    }

    boolean isUniform() {
        return rleRuns == null && rawBytes == null && rawShorts == null;
    }

    Block[] palette() {
        return Arrays.copyOf(palette, palette.length);
    }

    Block blockAt(int lx, int ly, int lz) {
        return blockAtIndex(((ly & 15) << 8) | ((lz & 15) << 4) | (lx & 15));
    }

    Block blockAtIndex(int target) {
        if (isUniform()) {
            return palette[0];
        }
        if (rleRuns != null) {
            int pos = 0;
            for (int run : rleRuns) {
                pos += run >>> 12;
                if (target < pos) {
                    return palette[run & INDEX_MASK];
                }
            }
            return palette[0];
        }
        if (rawBytes != null) {
            return palette[rawBytes[target] & 0xFF];
        }
        return palette[rawShorts[target] & 0xFFFF];
    }

    short[] unpackIndicesOrNull() {
        if (isUniform()) {
            return null;
        }
        short[] out = new short[SECTION_SIZE];
        if (rleRuns != null) {
            int pos = 0;
            for (int run : rleRuns) {
                int count = run >>> 12;
                short idx = (short) (run & INDEX_MASK);
                Arrays.fill(out, pos, pos + count, idx);
                pos += count;
            }
            return out;
        }
        if (rawBytes != null) {
            for (int i = 0; i < SECTION_SIZE; i++) {
                out[i] = (short) (rawBytes[i] & 0xFF);
            }
            return out;
        }
        System.arraycopy(rawShorts, 0, out, 0, SECTION_SIZE);
        return out;
    }

    long contentHash() {
        if (hashComputed) {
            return cachedHash;
        }
        long[] palHash = new long[palette.length];
        for (int i = 0; i < palette.length; i++) {
            palHash[i] = blockHash(palette[i]);
        }
        long h = 0x9E3779B97F4A7C15L;
        if (isUniform()) {
            long bh = palHash[0];
            for (int i = 0; i < SECTION_SIZE; i++) {
                h = mix64(h ^ bh);
            }
        } else if (rleRuns != null) {
            for (int run : rleRuns) {
                int count = run >>> 12;
                long bh = palHash[run & INDEX_MASK];
                for (int k = 0; k < count; k++) {
                    h = mix64(h ^ bh);
                }
            }
        } else if (rawBytes != null) {
            for (int i = 0; i < SECTION_SIZE; i++) {
                h = mix64(h ^ palHash[rawBytes[i] & 0xFF]);
            }
        } else {
            for (int i = 0; i < SECTION_SIZE; i++) {
                h = mix64(h ^ palHash[rawShorts[i] & 0xFFFF]);
            }
        }
        cachedHash = h;
        hashComputed = true;
        return h;
    }

    int encodingKind() {
        if (rleRuns != null) return 1;
        if (rawBytes != null) return 2;
        if (rawShorts != null) return 3;
        return 0;
    }

    Block[] paletteRaw() {
        return palette;
    }

    int[] rleRunsRaw() {
        return rleRuns;
    }

    byte[] rawBytesRaw() {
        return rawBytes;
    }

    short[] rawShortsRaw() {
        return rawShorts;
    }

    static CompressedSection fromDecoded(Block[] palette, int[] rleRuns, byte[] rawBytes, short[] rawShorts) {
        if (palette == null || palette.length == 0) {
            throw new IllegalArgumentException("palette must not be empty");
        }
        return new CompressedSection(palette, rleRuns, rawBytes, rawShorts);
    }

    int estimatedBytes() {
        int bytes = 32 + palette.length * 8;
        if (rleRuns != null) {
            bytes += 16 + rleRuns.length * 4;
        } else if (rawBytes != null) {
            bytes += 16 + rawBytes.length;
        } else if (rawShorts != null) {
            bytes += 16 + rawShorts.length * 2;
        }
        return bytes;
    }

    boolean sameBlocks(CompressedSection other) {
        if (this == other) {
            return true;
        }
        if (isUniform() && other.isUniform()) {
            return BulkBlockWriter.sameBlock(palette[0], other.palette[0]);
        }
        for (int i = 0; i < SECTION_SIZE; i++) {
            if (!BulkBlockWriter.sameBlock(blockAtIndex(i), other.blockAtIndex(i))) {
                return false;
            }
        }
        return true;
    }

    private static long blockHash(Block b) {
        if (b == null) {
            return 0L;
        }
        long h = 0x517CC1B727220A95L;
        String id = b.getId();
        if (id != null) {
            h = mix64(h ^ id.hashCode());
        }
        Map<String, String> props = b.getProperties();
        if (props != null && !props.isEmpty()) {
            long propSum = 0L;
            for (Map.Entry<String, String> e : props.entrySet()) {
                long kh = e.getKey() != null ? mix64(e.getKey().hashCode()) : 0L;
                long vh = e.getValue() != null ? mix64(e.getValue().hashCode()) : 0L;
                propSum += mix64(kh ^ (vh * 0x9E3779B97F4A7C15L));
            }
            h = mix64(h ^ propSum ^ props.size());
        }
        String dataKey = b.getDataKey();
        if (dataKey != null) {
            h = mix64(h ^ dataKey.hashCode());
        }
        return h;
    }

    private static long mix64(long z) {
        z = (z ^ (z >>> 30)) * 0xBF58476D1CE4E5B9L;
        z = (z ^ (z >>> 27)) * 0x94D049BB133111EBL;
        return z ^ (z >>> 31);
    }
}
