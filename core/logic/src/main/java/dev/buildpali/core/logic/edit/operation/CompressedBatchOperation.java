package dev.buildpali.core.logic.edit.operation;

import dev.buildpali.api.edit.operation.BatchOperation;
import dev.buildpali.api.world.Block;
import dev.buildpali.api.world.BlockPos3i;
import dev.buildpali.api.world.impl.SimpleBlock;
import dev.buildpali.core.logic.util.Lz4BlockCodec;
import dev.buildpali.core.logic.util.Lz4BlockCodec.FastByteReader;
import dev.buildpali.core.logic.util.Lz4BlockCodec.FastByteWriter;

import java.io.IOException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

/**
 * Compresses batch operations to reduce memory usage.
 * Uses block-state palette deduplication, run-length + coordinate-delta encoding,
 * and pure-Java LZ4 block compression.
 */
public class CompressedBatchOperation implements BatchOperation {

    private final String batchId;
    private final String sourceId;
    private final int priority;
    private final int blockCount;

    // LZ4-framed compressed data
    private final byte[] compressedData;
    private boolean cancelled = false;

    // Cached decompressed data (lazy)
    private transient List<BlockChange> cachedChanges;

    /**
     * Creates a compressed batch from an existing batch.
     */
    public static CompressedBatchOperation compress(BatchOperation source) throws IOException {
        return new CompressedBatchOperation(source);
    }

    private CompressedBatchOperation(BatchOperation source) throws IOException {
        this.batchId = source.getBatchId();
        this.sourceId = source.getSourceId();
        this.priority = source.getPriority();
        this.blockCount = source.getBlockCount();
        this.compressedData = compressChanges(source.getBlockChanges());
    }

    @Override
    public String getBatchId() {
        return batchId;
    }

    @Override
    public int getBlockCount() {
        return blockCount;
    }

    @Override
    public int getPriority() {
        return priority;
    }

    @Override
    public boolean isCancelled() {
        return cancelled;
    }

    @Override
    public void cancel() {
        this.cancelled = true;
    }

    @Override
    public String getSourceId() {
        return sourceId;
    }

    @Override
    public void addBlockChange(BlockPos3i pos, Block block) {
        throw new UnsupportedOperationException("Cannot add changes to compressed batch");
    }

    @Override
    public Iterable<BlockChange> getBlockChanges() {
        if (cachedChanges == null) {
            try {
                cachedChanges = decompressChanges(compressedData);
            } catch (IOException e) {
                throw new RuntimeException("Failed to decompress batch data", e);
            }
        }
        return cachedChanges;
    }

    /**
     * Gets the compression ratio (original size / compressed size).
     */
    public double getCompressionRatio() {
        // Estimate: each block change is ~20 bytes uncompressed
        int estimatedOriginal = blockCount * 20;
        return (double) estimatedOriginal / Math.max(1, compressedData.length);
    }

    /**
     * Gets the compressed data size in bytes.
     */
    public int getCompressedSize() {
        return compressedData.length;
    }

    /**
     * Releases cached decompressed data to save memory.
     */
    public void releaseCache() {
        cachedChanges = null;
    }

    private byte[] compressChanges(Iterable<BlockChange> changes) {
        List<Block> palette = new ArrayList<>();
        Map<BlockKey, Integer> paletteIndex = new HashMap<>();
        FastByteWriter runsWriter = new FastByteWriter(Math.max(64, blockCount * 3));

        int totalEncoded = 0;
        int runCount = 0;
        int currentPaletteIdx = -1;
        int currentRunLen = 0;

        // Reusable primitive coordinate buffers for the active run (avoids boxing/list churn)
        int[] runX = new int[64];
        int[] runY = new int[64];
        int[] runZ = new int[64];

        // Delta state across the whole batch (sequential runs stay spatially close)
        int[] prevPos = new int[3];

        for (BlockChange change : changes) {
            int idx = internBlock(change.getBlock(), palette, paletteIndex);
            if (currentPaletteIdx != -1 && idx != currentPaletteIdx) {
                writeRun(runsWriter, currentPaletteIdx, currentRunLen, runX, runY, runZ, prevPos);
                runCount++;
                currentRunLen = 0;
            }
            currentPaletteIdx = idx;

            if (currentRunLen == runX.length) {
                int nextCap = runX.length << 1;
                runX = java.util.Arrays.copyOf(runX, nextCap);
                runY = java.util.Arrays.copyOf(runY, nextCap);
                runZ = java.util.Arrays.copyOf(runZ, nextCap);
            }
            BlockPos3i pos = change.getPosition();
            runX[currentRunLen] = pos.getX();
            runY[currentRunLen] = pos.getY();
            runZ[currentRunLen] = pos.getZ();
            currentRunLen++;
            totalEncoded++;
        }

        if (currentRunLen > 0) {
            writeRun(runsWriter, currentPaletteIdx, currentRunLen, runX, runY, runZ, prevPos);
            runCount++;
        }

        FastByteWriter out = new FastByteWriter(64 + runsWriter.size());
        out.writeVarInt(totalEncoded);
        out.writeVarInt(palette.size());
        for (Block block : palette) {
            out.writeString(block.getId());
            Map<String, String> props = block.getProperties();
            if (props == null || props.isEmpty()) {
                out.writeVarInt(0);
            } else {
                out.writeVarInt(props.size());
                for (Map.Entry<String, String> entry : props.entrySet()) {
                    out.writeString(entry.getKey());
                    out.writeString(entry.getValue());
                }
            }
        }
        out.writeVarInt(runCount);
        byte[] runsBuf = runsWriter.buffer();
        int runsLen = runsWriter.size();
        // Append runs payload and LZ4-frame the combined stream
        byte[] combined = new byte[out.size() + runsLen];
        System.arraycopy(out.buffer(), 0, combined, 0, out.size());
        System.arraycopy(runsBuf, 0, combined, out.size(), runsLen);
        return Lz4BlockCodec.compressFrame(combined, combined.length);
    }

    private static void writeRun(
        FastByteWriter out,
        int paletteIdx,
        int len,
        int[] xs,
        int[] ys,
        int[] zs,
        int[] prevPos
    ) {
        int prevX = prevPos[0];
        int prevY = prevPos[1];
        int prevZ = prevPos[2];
        out.writeVarInt(paletteIdx);
        out.writeVarInt(len);
        for (int i = 0; i < len; i++) {
            int x = xs[i];
            int y = ys[i];
            int z = zs[i];
            int dx = x - prevX;
            int dy = y - prevY;
            int dz = z - prevZ;
            int mask = ((dx != 0) ? 1 : 0) | ((dy != 0) ? 2 : 0) | ((dz != 0) ? 4 : 0);
            out.writeByte(mask);
            if ((mask & 1) != 0) out.writeZigZagVarInt(dx);
            if ((mask & 2) != 0) out.writeZigZagVarInt(dy);
            if ((mask & 4) != 0) out.writeZigZagVarInt(dz);
            prevX = x;
            prevY = y;
            prevZ = z;
        }
        prevPos[0] = prevX;
        prevPos[1] = prevY;
        prevPos[2] = prevZ;
    }

    private List<BlockChange> decompressChanges(byte[] compressed) throws IOException {
        byte[] raw = Lz4BlockCodec.decompressFrame(compressed);
        FastByteReader in = new FastByteReader(raw);

        int totalEncoded = in.readVarInt();
        int paletteSize = in.readVarInt();
        Block[] palette = new Block[paletteSize];
        for (int i = 0; i < paletteSize; i++) {
            String id = in.readString();
            int propCount = in.readVarInt();
            if (propCount == 0) {
                palette[i] = SimpleBlock.of(id);
            } else {
                Map<String, String> props = new HashMap<>(propCount * 2);
                for (int p = 0; p < propCount; p++) {
                    props.put(in.readString(), in.readString());
                }
                palette[i] = SimpleBlock.of(id, props);
            }
        }

        int runCount = in.readVarInt();
        List<BlockChange> changes = new ArrayList<>(totalEncoded);
        int prevX = 0;
        int prevY = 0;
        int prevZ = 0;

        for (int r = 0; r < runCount; r++) {
            int pIdx = in.readVarInt();
            if (pIdx < 0 || pIdx >= paletteSize) {
                throw new IOException("Invalid palette index: " + pIdx);
            }
            Block block = palette[pIdx];
            int len = in.readVarInt();
            for (int i = 0; i < len; i++) {
                int mask = in.readByte();
                if ((mask & 1) != 0) prevX += in.readZigZagVarInt();
                if ((mask & 2) != 0) prevY += in.readZigZagVarInt();
                if ((mask & 4) != 0) prevZ += in.readZigZagVarInt();
                changes.add(new SimpleBlockChange(BlockPos3i.of(prevX, prevY, prevZ), block));
            }
        }

        return changes;
    }

    private static int internBlock(Block block, List<Block> palette, Map<BlockKey, Integer> paletteIndex) {
        BlockKey key = new BlockKey(block.getId(), block.getProperties());
        Integer existing = paletteIndex.get(key);
        if (existing != null) {
            return existing;
        }
        int nextIdx = palette.size();
        palette.add(block);
        paletteIndex.put(key, nextIdx);
        return nextIdx;
    }

    private static final class BlockKey {
        private final String id;
        private final Map<String, String> sortedProps;
        private final int hash;

        BlockKey(String id, Map<String, String> props) {
            this.id = id;
            this.sortedProps = (props == null || props.isEmpty())
                ? Collections.<String, String>emptyMap()
                : new TreeMap<>(props);
            this.hash = 31 * id.hashCode() + this.sortedProps.hashCode();
        }

        @Override
        public boolean equals(Object o) {
            if (this == o) return true;
            if (!(o instanceof BlockKey)) return false;
            BlockKey other = (BlockKey) o;
            return id.equals(other.id) && sortedProps.equals(other.sortedProps);
        }

        @Override
        public int hashCode() {
            return hash;
        }
    }

    private static class SimpleBlockChange implements BlockChange {
        private final BlockPos3i position;
        private final Block block;

        SimpleBlockChange(BlockPos3i position, Block block) {
            this.position = position;
            this.block = block;
        }

        @Override
        public BlockPos3i getPosition() {
            return position;
        }

        @Override
        public Block getBlock() {
            return block;
        }
    }
}
