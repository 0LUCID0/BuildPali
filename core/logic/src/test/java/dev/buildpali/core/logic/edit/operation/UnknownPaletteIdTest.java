package dev.buildpali.core.logic.edit.operation;

import dev.buildpali.api.edit.operation.BatchOperation;
import dev.buildpali.api.io.WorldAccess;
import dev.buildpali.api.world.Block;
import dev.buildpali.api.world.BlockPos3i;
import dev.buildpali.core.logic.pos.PackedPos;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicLong;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** A block id the palette does not know is counted as failed and writes nothing (it used to write air). */
class UnknownPaletteIdTest {

    @Test
    void unknownIdFailsWithoutWriting() {
        List<BlockPos3i> written = new ArrayList<>();
        WorldAccess world = new WorldAccess() {
            @Override public String getWorldName() { return "test"; }
            @Override public Block getBlock(BlockPos3i pos) { return null; }
            @Override public void setBlock(BlockPos3i pos, Block block) { written.add(pos); }
            @Override public void flush() { }
        };
        BatchOperation batch = new BatchOperation() {
            @Override public String getBatchId() { return "b"; }
            @Override public String getSourceId() { return "p"; }
            @Override public int getBlockCount() { return 1; }
            @Override public int getPriority() { return 0; }
            @Override public boolean isCancelled() { return false; }
            @Override public void cancel() { }
            @Override public Iterable<BlockChange> getBlockChanges() { return new ArrayList<>(); }
            @Override public void addBlockChange(BlockPos3i pos, Block block) { }
        };
        QueuedBatch qb = new QueuedBatch(batch, new long[] {PackedPos.pack(-5, 64, -7)}, new int[] {Integer.MAX_VALUE});
        AtomicInteger success = new AtomicInteger(), failure = new AtomicInteger();
        BatchBlockWriter.processBlockRange(world, qb, 0, 1, Long.MAX_VALUE, success, failure, new AtomicLong(), null, null, null);
        assertTrue(written.isEmpty(), "wrote " + written);
        assertEquals(0, success.get());
        assertEquals(1, failure.get());
    }
}
