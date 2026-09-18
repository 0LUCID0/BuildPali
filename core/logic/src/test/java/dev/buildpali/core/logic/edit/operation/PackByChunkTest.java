package dev.buildpali.core.logic.edit.operation;

import dev.buildpali.api.edit.operation.BatchOperation;
import dev.buildpali.api.world.Block;
import dev.buildpali.api.world.BlockPos3i;
import dev.buildpali.api.world.impl.SimpleBlock;
import dev.buildpali.core.logic.palette.GlobalBlockPalette;
import dev.buildpali.core.logic.pos.PackedPos;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/** An edit's changes packed per chunk as the queue runs them. */
class PackByChunkTest {

    private static BatchOperation.BlockChange change(int x, int y, int z, Block b) {
        final BlockPos3i p = new BlockPos3i(x, y, z);
        return new BatchOperation.BlockChange() {
            @Override public BlockPos3i getPosition() { return p; }
            @Override public Block getBlock() { return b; }
        };
    }

    @Test
    void chunksInTheOrderTheyCameEachWithItsOwnPositionsAndBlocks() {
        Block stone = SimpleBlock.of("minecraft:stone");
        Block dirt = SimpleBlock.of("minecraft:dirt");
        List<BatchOperation.BlockChange> changes = new ArrayList<>();
        for (int x = -20; x < 20; x++) {
            for (int z = 0; z < 3; z++) changes.add(change(x, 64, z, x % 2 == 0 ? stone : dirt));
        }
        List<BatchOperation> batches = ChunkBatcher.packByChunk(changes, "src", 0);
        assertEquals(4, batches.size(), "x -20..19 lies in chunks -2, -1, 0 and 1");
        int total = 0;
        int lastChunk = Integer.MIN_VALUE;
        for (BatchOperation b : batches) {
            PackedBatchOperation p = (PackedBatchOperation) b;
            total += p.getBlockCount();
            int cx = PackedPos.unpackX(p.positions[0]) >> 4;
            assertTrue(cx > lastChunk, "first-come order");
            lastChunk = cx;
            for (int i = 0; i < p.positions.length; i++) {
                int x = PackedPos.unpackX(p.positions[i]);
                assertEquals(cx, x >> 4, "one chunk per batch");
                // the palette is global: another test may have put its own "minecraft:stone" object there first
                assertEquals((x % 2 == 0 ? stone : dirt).getId(), GlobalBlockPalette.getBlock(p.ids[i]).getId());
            }
            // the object view, for code that walks changes
            BatchOperation.BlockChange first = b.getBlockChanges().iterator().next();
            assertEquals(PackedPos.unpackZ(p.positions[0]), first.getPosition().getZ());
        }
        assertEquals(120, total);
        assertThrows(UnsupportedOperationException.class, () -> batches.get(0).addBlockChange(new BlockPos3i(0, 0, 0), stone));
    }
}
