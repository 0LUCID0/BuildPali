package dev.buildpali.core.logic.edit.operation;

import dev.buildpali.api.concurrency.Scheduler;
import dev.buildpali.api.history.ChangeSet;
import dev.buildpali.api.history.EditEvents;
import dev.buildpali.api.io.WorldAccess;
import dev.buildpali.api.world.Block;
import dev.buildpali.api.world.BlockPos3i;
import dev.buildpali.api.world.impl.SimpleBlock;
import dev.buildpali.core.logic.history.ChangeSetImpl;
import dev.buildpali.core.logic.history.HistoryServiceImpl;
import dev.buildpali.core.logic.pos.PackedPos;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Verifies off-thread {@link BulkBlockWriter#prepareBulk} dispatch in {@link BatchQueueImpl}, mixed-section compressed
 * history routing through {@link HistoryAwareBatchQueue}, and {@link EditEvents#sectionReplaced} notifications.
 */
class OffThreadSectionPrepareTest {

    private static final Block AIR = SimpleBlock.of("minecraft:air");
    private static final Block STONE = SimpleBlock.of("minecraft:stone");
    private static final Block DIRT = SimpleBlock.of("minecraft:dirt");
    private static final Block DIAMOND = SimpleBlock.of("minecraft:diamond_block");

    private static final class PumpScheduler implements Scheduler {
        @Override public CompletableFuture<Void> runAsync(Runnable task) { task.run(); return CompletableFuture.completedFuture(null); }
        @Override public CompletableFuture<Void> runSync(Runnable task) { task.run(); return CompletableFuture.completedFuture(null); }
        @Override public CompletableFuture<Void> runLater(Runnable task, int delayTicks) { task.run(); return CompletableFuture.completedFuture(null); }
        @Override public void runRepeating(Runnable task, int intervalTicks) { }
        @Override public CompletableFuture<Void> runAsyncCpu(Runnable task) { task.run(); return CompletableFuture.completedFuture(null); }
    }

    @Test
    void batchQueuePreparesMixedSectionOffPumpThreadAndRecordsMixedHistory() throws Exception {
        HistoryServiceImpl history = new HistoryServiceImpl(8);
        MixedPrepWorld world = new MixedPrepWorld();
        HistoryAwareBatchQueue queue = new HistoryAwareBatchQueue(new PumpScheduler(), world, history, true);
        AsyncEditSession session = new AsyncEditSession("player-mix", queue);

        for (int ly = 0; ly < 16; ly++) {
            for (int lz = 0; lz < 16; lz++) {
                for (int lx = 0; lx < 16; lx++) {
                    Block target = ((lx + ly + lz) & 1) == 0 ? STONE : DIRT;
                    session.setBlock(BlockPos3i.of(lx, ly, lz), target);
                }
            }
        }
        session.commit().get(10, TimeUnit.SECONDS);

        assertEquals(1, world.prepareCalls.get(), "prepareBulk must run once on worker thread");
        assertEquals(1, world.preparedWriteCalls.get(), "writeBulkPrepared must receive prepared payload");
        assertNotNull(world.lastPreparedSeen.get());
        assertNotEquals(Thread.currentThread().getName(), world.prepareThreadName.get(),
            "prepareBulk runs on BatchQueue worker thread rather than caller thread");
        assertEquals(STONE, world.getBlock(BlockPos3i.of(0, 0, 0)));
        assertEquals(DIRT, world.getBlock(BlockPos3i.of(1, 0, 0)));

        List<ChangeSet> undos = history.undoList("player-mix", 1);
        assertEquals(1, undos.size());
        ChangeSetImpl cs = (ChangeSetImpl) undos.get(0);
        assertEquals(4096, cs.size());
        assertEquals(AIR, cs.getBlockChangesInternal().get(BlockPos3i.of(0, 0, 0)).getBefore());
        assertEquals(DIRT, cs.getBlockChangesInternal().get(BlockPos3i.of(1, 0, 0)).getAfter());

        // Optimistic undo when world still matches mixed after-state
        cs.revert(world);
        assertEquals(1, world.sectionReverts.get());
        assertEquals(AIR, world.getBlock(BlockPos3i.of(0, 0, 0)));
        assertEquals(AIR, world.getBlock(BlockPos3i.of(1, 0, 0)));

        // Optimistic redo
        cs.apply(world);
        assertEquals(1, world.sectionApplies.get());
        assertEquals(STONE, world.getBlock(BlockPos3i.of(0, 0, 0)));
        assertEquals(DIRT, world.getBlock(BlockPos3i.of(1, 0, 0)));

        // External edit inside the section -> fallback preserves diamond block
        BlockPos3i external = BlockPos3i.of(7, 8, 9);
        world.setBlock(external, DIAMOND);
        cs.revert(world);
        assertEquals(1, world.cellFallbackReverts.get());
        assertEquals(DIAMOND, world.getBlock(external));
        assertEquals(AIR, world.getBlock(BlockPos3i.of(0, 0, 0)));
    }

    @Test
    void editEventsBroadcastsAndUnregistersSectionReplaced() {
        List<String> events = new ArrayList<String>();
        EditEvents.Listener listener = new EditEvents.Listener() {
            @Override
            public void sectionReplaced(String worldName, int sectionX, int sectionY, int sectionZ, int changedBlocks) {
                events.add(worldName + ":" + sectionX + "," + sectionY + "," + sectionZ + "=" + changedBlocks);
            }
        };
        EditEvents.addListener(listener);
        try {
            EditEvents.sectionReplaced("minecraft:overworld", 1, 4, -2, 3900);
            assertEquals(1, events.size());
            assertEquals("minecraft:overworld:1,4,-2=3900", events.get(0));
        } finally {
            EditEvents.removeListener(listener);
        }
        EditEvents.sectionReplaced("minecraft:overworld", 1, 4, -2, 10);
        assertEquals(1, events.size(), "removed listener must not receive further sectionReplaced events");
    }

    private static final class MixedPrepWorld implements WorldAccess, BulkBlockWriter {
        final Block[] section = new Block[4096];
        final AtomicInteger prepareCalls = new AtomicInteger();
        final AtomicInteger preparedWriteCalls = new AtomicInteger();
        final AtomicInteger sectionReverts = new AtomicInteger();
        final AtomicInteger sectionApplies = new AtomicInteger();
        final AtomicInteger cellFallbackReverts = new AtomicInteger();
        final AtomicReference<Object> lastPreparedSeen = new AtomicReference<Object>();
        final AtomicReference<String> prepareThreadName = new AtomicReference<String>();

        MixedPrepWorld() {
            Arrays.fill(section, AIR);
        }

        private static int idx(int x, int y, int z) {
            return ((y & 15) << 8) | ((z & 15) << 4) | (x & 15);
        }

        @Override public boolean writesInBulk() { return true; }

        @Override
        public Object prepareBulk(long[] positions, int[] ids, Block[] palette, int from, int to) {
            prepareCalls.incrementAndGet();
            prepareThreadName.set(Thread.currentThread().getName());
            short[] afterIdx = new short[4096];
            Block[] compact = new Block[]{ STONE, DIRT };
            for (int i = from; i < to; i++) {
                long p = positions[i];
                int lx = PackedPos.unpackX(p) & 15;
                int ly = PackedPos.unpackY(p) & 15;
                int lz = PackedPos.unpackZ(p) & 15;
                Block b = palette[ids[i]];
                afterIdx[(ly << 8) | (lz << 4) | lx] = (short) (BulkBlockWriter.sameBlock(b, STONE) ? 0 : 1);
            }
            return new PreparedMixed(compact, afterIdx);
        }

        @Override
        public int writeBulk(long[] positions, int[] ids, Block[] palette, int from, int to, ChangeSink changes) {
            return writeBulkPrepared(positions, ids, palette, from, to, changes, null);
        }

        @Override
        public int writeBulkPrepared(long[] positions, int[] ids, Block[] palette, int from, int to,
                                     ChangeSink changes, Object prepared) {
            preparedWriteCalls.incrementAndGet();
            lastPreparedSeen.set(prepared);
            PreparedMixed mix = (PreparedMixed) prepared;
            Block[] beforePal = new Block[]{ AIR };
            for (int i = 0; i < 4096; i++) {
                section[i] = mix.afterPalette[mix.afterIndices[i] & 0xFFFF];
            }
            if (changes != null) {
                changes.sectionChangedMixed(0, 0, 0, beforePal, null, mix.afterPalette, mix.afterIndices, 4096);
            }
            return to - from;
        }

        @Override
        public boolean revertSection(int sectionX, int sectionY, int sectionZ,
                                     Block[] beforePalette, short[] beforeIndicesOrNull,
                                     Block[] afterPalette, short[] afterIndicesOrNull) {
            if (matches(afterPalette, afterIndicesOrNull)) {
                sectionReverts.incrementAndGet();
                writeAll(beforePalette, beforeIndicesOrNull);
                return true;
            }
            cellFallbackReverts.incrementAndGet();
            for (int i = 0; i < 4096; i++) {
                Block before = beforeIndicesOrNull == null ? beforePalette[0] : beforePalette[beforeIndicesOrNull[i] & 0xFFFF];
                Block expectedAfter = afterIndicesOrNull == null ? afterPalette[0] : afterPalette[afterIndicesOrNull[i] & 0xFFFF];
                if (BulkBlockWriter.sameBlock(section[i], expectedAfter)) {
                    section[i] = before;
                }
            }
            return true;
        }

        @Override
        public boolean applySection(int sectionX, int sectionY, int sectionZ,
                                    Block[] beforePalette, short[] beforeIndicesOrNull,
                                    Block[] afterPalette, short[] afterIndicesOrNull) {
            if (matches(beforePalette, beforeIndicesOrNull)) {
                sectionApplies.incrementAndGet();
                writeAll(afterPalette, afterIndicesOrNull);
                return true;
            }
            writeAll(afterPalette, afterIndicesOrNull);
            return true;
        }

        private boolean matches(Block[] pal, short[] idx) {
            for (int i = 0; i < 4096; i++) {
                Block exp = idx == null ? pal[0] : pal[idx[i] & 0xFFFF];
                if (!BulkBlockWriter.sameBlock(section[i], exp)) return false;
            }
            return true;
        }

        private void writeAll(Block[] pal, short[] idx) {
            if (idx == null) {
                Arrays.fill(section, pal[0]);
                return;
            }
            for (int i = 0; i < 4096; i++) {
                section[i] = pal[idx[i] & 0xFFFF];
            }
        }

        @Override public Block getBlock(BlockPos3i pos) { return section[idx(pos.getX(), pos.getY(), pos.getZ())]; }
        @Override public void setBlock(BlockPos3i pos, Block block) { section[idx(pos.getX(), pos.getY(), pos.getZ())] = block; }
        @Override public String getWorldName() { return "test"; }
        @Override public void flush() { }
    }

    private static final class PreparedMixed {
        final Block[] afterPalette;
        final short[] afterIndices;

        PreparedMixed(Block[] afterPalette, short[] afterIndices) {
            this.afterPalette = afterPalette;
            this.afterIndices = afterIndices;
        }
    }
}
