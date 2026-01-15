package dev.buildpali.core.logic.edit.operation;

import dev.buildpali.api.edit.operation.BatchOperation;
import dev.buildpali.api.world.Block;
import dev.buildpali.api.world.BlockPos3i;
import dev.buildpali.api.world.impl.SimpleBlock;

import java.io.*;
import java.util.*;
import java.util.zip.GZIPInputStream;
import java.util.zip.GZIPOutputStream;

/**
 * Compresses batch operations to reduce memory usage.
 * Uses run-length encoding and GZIP compression for large batches.
 */
public class CompressedBatchOperation implements BatchOperation {

    private final String batchId;
    private final String sourceId;
    private final int priority;
    private final int blockCount;

    // Compressed data
    private byte[] compressedData;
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
        return (double) estimatedOriginal / compressedData.length;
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

    private byte[] compressChanges(Iterable<BlockChange> changes) throws IOException {
        ByteArrayOutputStream byteOut = new ByteArrayOutputStream();

        try (GZIPOutputStream gzipOut = new GZIPOutputStream(byteOut);
             DataOutputStream dataOut = new DataOutputStream(gzipOut)) {

            // Apply run-length encoding for consecutive identical blocks
            Block lastBlock = null;
            List<BlockPos3i> positions = new ArrayList<>();

            for (BlockChange change : changes) {
                Block currentBlock = change.getBlock();

                if (lastBlock != null && !blocksEqual(lastBlock, currentBlock)) {
                    // Write run
                    writeRun(dataOut, lastBlock, positions);
                    positions.clear();
                }

                positions.add(change.getPosition());
                lastBlock = currentBlock;
            }

            // Write final run
            if (!positions.isEmpty()) {
                writeRun(dataOut, lastBlock, positions);
            }
        }

        return byteOut.toByteArray();
    }

    private List<BlockChange> decompressChanges(byte[] compressed) throws IOException {
        List<BlockChange> changes = new ArrayList<>();

        try (ByteArrayInputStream byteIn = new ByteArrayInputStream(compressed);
             GZIPInputStream gzipIn = new GZIPInputStream(byteIn);
             DataInputStream dataIn = new DataInputStream(gzipIn)) {

            while (dataIn.available() > 0) {
                // Read block identifier
                String blockId = dataIn.readUTF();
                Block block = reconstructBlock(blockId);

                // Read positions
                int posCount = dataIn.readInt();
                for (int i = 0; i < posCount; i++) {
                    int x = dataIn.readInt();
                    int y = dataIn.readInt();
                    int z = dataIn.readInt();
                    BlockPos3i pos = BlockPos3i.of(x, y, z);
                    changes.add(new SimpleBlockChange(pos, block));
                }
            }
        }

        return changes;
    }

    private void writeRun(DataOutputStream out, Block block, List<BlockPos3i> positions)
            throws IOException {
        // Write block identifier
        out.writeUTF(getBlockIdentifier(block));

        // Write number of positions
        out.writeInt(positions.size());

        // Write each position
        for (BlockPos3i pos : positions) {
            out.writeInt(pos.getX());
            out.writeInt(pos.getY());
            out.writeInt(pos.getZ());
        }
    }

    private boolean blocksEqual(Block a, Block b) {
        return getBlockIdentifier(a).equals(getBlockIdentifier(b));
    }

    private String getBlockIdentifier(Block block) {
        // Simple identifier - can be enhanced with NBT data
        return block.getId();
    }

    private Block reconstructBlock(String identifier) {
        // Reconstruct block from identifier
        // This is a simplified version - real implementation would handle NBT
        return SimpleBlock.of(identifier);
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

