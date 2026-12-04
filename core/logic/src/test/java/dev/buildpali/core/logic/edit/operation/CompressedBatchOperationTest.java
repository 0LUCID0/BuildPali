package dev.buildpali.core.logic.edit.operation;

import dev.buildpali.api.edit.operation.BatchOperation;
import dev.buildpali.api.world.Block;
import dev.buildpali.api.world.BlockPos3i;
import dev.buildpali.api.world.impl.SimpleBlock;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Pins that compressed batches decode losslessly, keeping block properties and extreme coordinates, at over 20x on a cuboid.
 */
class CompressedBatchOperationTest {

    @Test
    void roundTripsEmptyAndSingleBlockBatches() throws IOException {
        ListBatch emptySrc = new ListBatch("b-empty", "s1", 1, Collections.<BatchOperation.BlockChange>emptyList());
        CompressedBatchOperation empty = CompressedBatchOperation.compress(emptySrc);
        assertEquals(0, empty.getBlockCount());
        assertFalse(Double.isNaN(empty.getCompressionRatio()));
        List<BatchOperation.BlockChange> emptyOut = collect(empty.getBlockChanges());
        assertTrue(emptyOut.isEmpty());

        List<BatchOperation.BlockChange> one = Collections.<BatchOperation.BlockChange>singletonList(
            new Entry(BlockPos3i.of(-100, 64, 250), SimpleBlock.of("minecraft:stone"))
        );
        CompressedBatchOperation single = CompressedBatchOperation.compress(new ListBatch("b-one", "s1", 2, one));
        List<BatchOperation.BlockChange> singleOut = collect(single.getBlockChanges());
        assertEquals(1, singleOut.size());
        assertEquals(BlockPos3i.of(-100, 64, 250), singleOut.get(0).getPosition());
        assertEquals("minecraft:stone", singleOut.get(0).getBlock().getId());
    }

    @Test
    void preservesBlockPropertiesAndExtremeCoordinates() throws IOException {
        Map<String, String> stairProps = new HashMap<>();
        stairProps.put("facing", "east");
        stairProps.put("half", "top");
        Block stair = SimpleBlock.of("minecraft:oak_stairs", stairProps);
        Block stone = SimpleBlock.of("minecraft:stone");

        List<BatchOperation.BlockChange> input = new ArrayList<>();
        input.add(new Entry(BlockPos3i.of(Integer.MIN_VALUE, -64, Integer.MAX_VALUE), stair));
        input.add(new Entry(BlockPos3i.of(Integer.MAX_VALUE, 319, Integer.MIN_VALUE), stone));
        input.add(new Entry(BlockPos3i.of(0, 0, 0), stair));

        CompressedBatchOperation compressed = CompressedBatchOperation.compress(
            new ListBatch("b-prop", "src", 5, input)
        );
        compressed.releaseCache();

        List<BatchOperation.BlockChange> out = collect(compressed.getBlockChanges());
        assertEquals(input.size(), out.size());
        for (int i = 0; i < input.size(); i++) {
            assertEquals(input.get(i).getPosition(), out.get(i).getPosition());
            assertEquals(input.get(i).getBlock().getId(), out.get(i).getBlock().getId());
            assertEquals(input.get(i).getBlock().getProperties(), out.get(i).getBlock().getProperties());
        }
    }

    @Test
    void compressesLargeCuboidBatchTightlyAndLosslessly() throws IOException {
        Block stone = SimpleBlock.of("minecraft:stone");
        Block granite = SimpleBlock.of("minecraft:granite");
        Block air = SimpleBlock.of("minecraft:air");

        List<BatchOperation.BlockChange> input = new ArrayList<>(64 * 64 * 16);
        for (int y = 0; y < 16; y++) {
            for (int z = 0; z < 64; z++) {
                for (int x = 0; x < 64; x++) {
                    Block b = (y > 12) ? air : (((x + z) & 7) == 0 ? granite : stone);
                    input.add(new Entry(BlockPos3i.of(1000 + x, 64 + y, -500 + z), b));
                }
            }
        }

        CompressedBatchOperation compressed = CompressedBatchOperation.compress(
            new ListBatch("b-cuboid", "fill", 1, input)
        );
        assertTrue(compressed.getCompressedSize() < input.size() / 4,
            "Expected high compression on 65k cuboid, got " + compressed.getCompressedSize() + " bytes");
        assertTrue(compressed.getCompressionRatio() > 20.0);

        List<BatchOperation.BlockChange> out = collect(compressed.getBlockChanges());
        assertEquals(input.size(), out.size());
        for (int i = 0; i < input.size(); i++) {
            assertEquals(input.get(i).getPosition(), out.get(i).getPosition());
            assertEquals(input.get(i).getBlock().getId(), out.get(i).getBlock().getId());
        }
    }

    private static List<BatchOperation.BlockChange> collect(Iterable<BatchOperation.BlockChange> it) {
        List<BatchOperation.BlockChange> list = new ArrayList<>();
        for (BatchOperation.BlockChange c : it) {
            list.add(c);
        }
        return list;
    }

    private static final class Entry implements BatchOperation.BlockChange {
        private final BlockPos3i pos;
        private final Block block;

        Entry(BlockPos3i pos, Block block) {
            this.pos = pos;
            this.block = block;
        }

        @Override
        public BlockPos3i getPosition() {
            return pos;
        }

        @Override
        public Block getBlock() {
            return block;
        }
    }

    private static final class ListBatch implements BatchOperation {
        private final String batchId;
        private final String sourceId;
        private final int priority;
        private final List<BlockChange> changes;

        ListBatch(String batchId, String sourceId, int priority, List<BlockChange> changes) {
            this.batchId = batchId;
            this.sourceId = sourceId;
            this.priority = priority;
            this.changes = changes;
        }

        @Override
        public String getBatchId() {
            return batchId;
        }

        @Override
        public int getBlockCount() {
            return changes.size();
        }

        @Override
        public int getPriority() {
            return priority;
        }

        @Override
        public boolean isCancelled() {
            return false;
        }

        @Override
        public void cancel() {}

        @Override
        public String getSourceId() {
            return sourceId;
        }

        @Override
        public void addBlockChange(BlockPos3i pos, Block block) {
            throw new UnsupportedOperationException();
        }

        @Override
        public Iterable<BlockChange> getBlockChanges() {
            return changes;
        }
    }
}
