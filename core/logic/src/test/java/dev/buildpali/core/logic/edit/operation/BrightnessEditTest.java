package dev.buildpali.core.logic.edit.operation;

import dev.buildpali.api.edit.operation.BatchOperation;
import dev.buildpali.api.edit.operation.BatchQueue;
import dev.buildpali.api.io.WorldAccess;
import dev.buildpali.api.world.Block;
import dev.buildpali.api.world.BlockPos3i;
import dev.buildpali.api.world.impl.SimpleBlock;
import dev.buildpali.core.logic.command.worldedit.WorldEditCommands;
import dev.buildpali.core.logic.edit.mask.Mask;
import dev.buildpali.core.logic.edit.mask.MaskBinding;
import dev.buildpali.core.logic.edit.mask.MaskParser;
import dev.buildpali.core.logic.edit.mask.ReadDistance;
import org.junit.jupiter.api.Test;

import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

/** An edit that places lamps where it is dark takes the cells that were dark before it, not those its own lamps left dark. */
class BrightnessEditTest {

    private static final Block LAMP = SimpleBlock.of("minecraft:glowstone");

    /** Written at once, and lit at once: one lamp anywhere lights everything. */
    private static final class LitWorld implements WorldAccess, BatchQueue {
        final Map<BlockPos3i, Block> blocks = new HashMap<>();

        @Override public Block getBlock(BlockPos3i p) { return blocks.get(BlockPos3i.of(p.getX(), p.getY(), p.getZ())); }
        @Override public void setBlock(BlockPos3i p, Block b) { blocks.put(BlockPos3i.of(p.getX(), p.getY(), p.getZ()), b); }
        @Override public int getBlockLight(BlockPos3i p) { return blocks.isEmpty() ? 0 : 15; }
        @Override public String getWorldName() { return "lit"; }
        @Override public void flush() { }
        @Override public CompletableFuture<BatchResult> submit(BatchOperation batch) {
            int n = 0;
            for (BatchOperation.BlockChange c : batch.getBlockChanges()) {
                setBlock(c.getPosition(), c.getBlock());
                n++;
            }
            return CompletableFuture.completedFuture(new BatchResultImpl(batch.getBatchId(), n, 0, 0, false));
        }
        @Override public int cancelAllForSource(String sourceId) { return 0; }
        @Override public int stopAllForSource(String sourceId) { return 0; }
        @Override public boolean cancelBatch(String batchId) { return false; }
        @Override public int getQueueSize() { return 0; }
        @Override public int getActiveCount() { return 0; }
        @Override public BatchStats getStatsForSource(String sourceId) { return null; }
        @Override public void setMaxConcurrent(int maxConcurrent) { }
        @Override public void setRateLimit(int blocksPerSecond) { }
    }

    /** Lamps in every dark cell of a 20-block cube, as the commands do it. */
    private static AsyncEditSession lampsWhereDark(LitWorld world, int heldLimit) {
        AsyncEditSession session = new AsyncEditSession("p", world).setBufferSize(500).setHeldWritesLimit(heldLimit);
        WorldAccess reads = session.preEditView(world);
        Mask dark = MaskBinding.bind(MaskParser.parse("brightness(0..4)"), reads, null, null, null, "p");
        session.declareReads(ReadDistance.of(dark));
        for (int i = 0; i < 8000; i++) {
            BlockPos3i pos = BlockPos3i.of(i % 20, i / 20 % 20, i / 400);
            if (dark.test(pos, "minecraft:air")) session.setBlock(pos, LAMP);
        }
        return session;
    }

    @Test
    void anEditsOwnLampsDoNotChangeWhichCellsWereDark() throws Exception {
        LitWorld world = new LitWorld();
        lampsWhereDark(world, 100_000).commit().get(20, TimeUnit.SECONDS);
        assertEquals(8000, world.blocks.size());
    }

    @Test
    void pastTheHoldLimitItIsRefusedWithNothingWritten() {
        LitWorld world = new LitWorld();   // old light is not remembered, so going on would read the lamps already placed
        assertThrows(HeldWritesLimitException.class, () -> lampsWhereDark(world, 2000));
        assertEquals(0, world.blocks.size());
    }

    @Test
    void replaceTakesTheBrightnessMask() throws Exception {
        LitWorld world = new LitWorld();
        assertEquals(true, command(world, BlockPos3i.of(0, 0, 0), BlockPos3i.of(3, 3, 3), "brightness(5..15)"));
        assertEquals(0, world.blocks.size(), "nothing was lit");
        assertEquals(true, command(world, BlockPos3i.of(0, 0, 0), BlockPos3i.of(3, 3, 3), "brightness(0..4)"));
        assertEquals(64, world.blocks.size());
    }

    private static boolean command(LitWorld world, BlockPos3i a, BlockPos3i b, String from) throws Exception {
        WorldEditCommands commands = new WorldEditCommands(new AsyncEditSession("p", world), SimpleBlock::of, world);
        commands.setSelection(a, b);
        return commands.execute("replace " + from + " glowstone").get(20, TimeUnit.SECONDS).isSuccess();
    }
}
