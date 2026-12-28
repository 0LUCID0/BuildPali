package dev.buildpali.core.logic.edit.operation;

import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Verifies {@link ClientUpdateBudget} limits and {@link ChunkUpdatePacer} closest-first ordering, per-tick chunk/byte
 * caps, light-busy deferral with bounded wait, and unwatched chunk dropping.
 */
class ChunkUpdatePacerTest {

    @Test
    void cuboidUpdatesMatchIndividualPacketPositionsAcrossSparseAndDenseOverlaps() {
        ChunkUpdatePacer.SectionDelta delta = new ChunkUpdatePacer.SectionDelta();
        Set<Short> expected = new HashSet<>();
        delta.addLocal((short) 4095);
        expected.add((short) 4095);
        int[][] boxes = {{1, 3, 2, 1, 5, 2}, {0, 1, 1, 8, 14, 8}, {4, 5, 4, 15, 15, 15}};
        for (int[] box : boxes) {
            delta.addBox(box[0], box[1], box[2], box[3], box[4], box[5]);
            for (int x = box[0]; x <= box[3]; x++)
                for (int z = box[2]; z <= box[5]; z++)
                    for (int y = box[1]; y <= box[4]; y++) expected.add((short) (x << 8 | z << 4 | y));
            Set<Short> actual = new HashSet<>();
            delta.forEachLocal(actual::add);
            assertEquals(expected, actual);
            assertEquals(expected.size(), delta.size());
        }
        delta.addBox(0, 0, 0, 15, 15, 15);
        assertTrue(delta.isFull());
    }

    @Test
    void budgetClampsAndEstimatesSectionBytes() {
        assertEquals(ClientUpdateBudget.MIN_CHUNKS_PER_TICK, ClientUpdateBudget.clampChunks(0));
        assertEquals(ClientUpdateBudget.MAX_CHUNKS_PER_TICK, ClientUpdateBudget.clampChunks(999));
        assertEquals(12, ClientUpdateBudget.clampChunks(12));

        assertEquals(ClientUpdateBudget.MIN_BYTES_PER_TICK, ClientUpdateBudget.clampBytes(100));
        assertEquals(ClientUpdateBudget.MAX_BYTES_PER_TICK, ClientUpdateBudget.clampBytes(Integer.MAX_VALUE));
        assertEquals(131_072, ClientUpdateBudget.clampBytes(131_072));

        assertEquals(0L, ClientUpdateBudget.estimateSectionBytes(0, false));
        assertEquals(12L, ClientUpdateBudget.estimateSectionBytes(1, false));
        assertEquals(12L + 4096L * 3L, ClientUpdateBudget.estimateSectionBytes(10, true));
    }

    @Test
    void sectionDeltaDeduplicatesPromotesAndMergesFull() {
        ChunkUpdatePacer.SectionDelta delta = new ChunkUpdatePacer.SectionDelta();
        delta.addLocal((short) 5);
        delta.addLocal((short) 5);
        delta.addLocal((short) 100);
        assertEquals(2, delta.size());
        assertFalse(delta.isFull());

        // Promote from small array (> 32) to bitset
        for (int i = 0; i < 100; i++) {
            delta.addLocal((short) i);
        }
        assertEquals(101, delta.size());
        assertFalse(delta.isFull());

        Set<Short> visited = new HashSet<>();
        delta.forEachLocal(visited::add);
        assertEquals(101, visited.size());
        assertTrue(visited.contains((short) 100));

        delta.markFull();
        assertTrue(delta.isFull());
        assertEquals(4096, delta.size());
        delta.addLocal((short) 7);
        assertEquals(4096, delta.size());
    }

    @Test
    void drainsClosestWatchedChunksFirstWithinChunkAndByteCaps() {
        ChunkUpdatePacer pacer = new ChunkUpdatePacer();
        // Queue far, mid, near, extra-near, and unwatched chunks on tick 1
        pacer.markSectionFull(10, 0, 5, 1L);
        pacer.markSectionFull(3, 0, 5, 1L);
        pacer.markSectionFull(1, 0, 5, 1L);
        pacer.markSectionFull(2, 0, 5, 1L);
        pacer.markSectionFull(99, 99, 5, 1L); // unwatched

        Map<Long, Integer> watchers = new HashMap<>();
        watchers.put(chunkKey(1, 0), 1);
        watchers.put(chunkKey(2, 0), 2);
        watchers.put(chunkKey(3, 0), 1);
        watchers.put(chunkKey(10, 0), 1);

        ChunkUpdatePacer.WatcherQuery query = new ChunkUpdatePacer.WatcherQuery() {
            @Override
            public int watcherCount(int cx, int cz) {
                return watchers.getOrDefault(chunkKey(cx, cz), 0);
            }

            @Override
            public long minSquaredChunkDistance(int cx, int cz) {
                // Player 1 at (0, 0), player 2 at (3, 0) -> min distance for (3,0) is 0!
                long d1 = (long) cx * cx + (long) cz * cz;
                long d2 = (long) (cx - 3) * (cx - 3) + (long) cz * cz;
                return Math.min(d1, d2);
            }
        };

        List<String> flushedOrder = new ArrayList<>();
        // Cap 2 chunks per tick
        ChunkUpdatePacer.DrainResult r1 = pacer.drainTick(
            2L, (cx, cz) -> false, 2, ClientUpdateBudget.MAX_BYTES_PER_TICK, 6, query,
            c -> flushedOrder.add(c.cx() + "," + c.cz()));
        assertEquals(2, r1.chunksFlushed());
        assertEquals(2, r1.chunksRemaining()); // unwatched (99,99) was dropped!
        // Closest are (3,0) at dist 0 and (1,0) at dist 1
        assertEquals(Arrays.asList("3,0", "1,0"), flushedOrder);

        ChunkUpdatePacer.DrainResult r2 = pacer.drainTick(
            3L, (cx, cz) -> false, 16, ClientUpdateBudget.MAX_BYTES_PER_TICK, 6, query,
            c -> flushedOrder.add(c.cx() + "," + c.cz()));
        assertEquals(2, r2.chunksFlushed());
        assertEquals(0, r2.chunksRemaining());
        // Remaining (2,0) dist 1, then (10,0) dist 49
        assertEquals(Arrays.asList("3,0", "1,0", "2,0", "10,0"), flushedOrder);
    }

    @Test
    void enforcesByteCapAndAllowsSingleOversizedChunkThrough() {
        ChunkUpdatePacer pacer = new ChunkUpdatePacer();
        // One whole-chunk packet fills MIN_BYTES_PER_TICK, so two watchers make every chunk larger than the cap:
        // the first chunk is always flushed, the second waits for the next tick.
        for (int cx = 0; cx < 3; cx++) {
            for (int si = 2; si <= 4; si++) {
                pacer.markSectionFull(cx, 0, si, 10L);
            }
        }
        ChunkUpdatePacer.WatcherQuery query = new ChunkUpdatePacer.WatcherQuery() {
            @Override public int watcherCount(int cx, int cz) { return 2; }
            @Override public long minSquaredChunkDistance(int cx, int cz) { return cx; }
        };

        List<Integer> ticks = new ArrayList<>();
        for (int t = 0; t < 3; t++) {
            ChunkUpdatePacer.DrainResult r = pacer.drainTick(
                10L + t, (cx, cz) -> false, 16, ClientUpdateBudget.MIN_BYTES_PER_TICK, 6, query,
                c -> ticks.add(c.cx()));
            assertEquals(1, r.chunksFlushed());
            assertEquals(3, r.sectionsFlushed());
            assertTrue(r.bytesEstimated() > ClientUpdateBudget.MIN_BYTES_PER_TICK);
        }
        assertEquals(0, pacer.pendingChunkCount());
        assertEquals(Arrays.asList(0, 1, 2), ticks);
    }

    @Test
    void defersWhileLightIsBusyUpToWaitCapThenFlushes() {
        ChunkUpdatePacer pacer = new ChunkUpdatePacer();
        pacer.markSectionFull(0, 0, 1, 100L);

        ChunkUpdatePacer.WatcherQuery query = new ChunkUpdatePacer.WatcherQuery() {
            @Override public int watcherCount(int cx, int cz) { return 1; }
            @Override public long minSquaredChunkDistance(int cx, int cz) { return 0L; }
        };
        List<Integer> flushed = new ArrayList<>();

        // Ticks 101..105 while light is busy: held back
        for (long t = 101L; t <= 105L; t++) {
            ChunkUpdatePacer.DrainResult r = pacer.drainTick(
                t, (cx, cz) -> true, 16, ClientUpdateBudget.DEFAULT_BYTES_PER_TICK, 6, query,
                c -> flushed.add(c.cx()));
            assertEquals(0, r.chunksFlushed());
            assertEquals(1, r.chunksRemaining());
        }

        // Tick 106: reaches maxLightWaitTicks (6), so released even if light is still busy
        ChunkUpdatePacer.DrainResult released = pacer.drainTick(
            106L, (cx, cz) -> true, 16, ClientUpdateBudget.DEFAULT_BYTES_PER_TICK, 6, query,
            c -> flushed.add(c.cx()));
        assertEquals(1, released.chunksFlushed());
        assertEquals(0, released.chunksRemaining());
        assertEquals(1, flushed.size());
    }

    @Test
    void sendsLitChunksWhileOthersStillWaitForTheirLight() {
        ChunkUpdatePacer pacer = new ChunkUpdatePacer();
        for (int cx = 0; cx < 4; cx++) pacer.markSectionFull(cx, 0, 1, 1L);
        ChunkUpdatePacer.WatcherQuery query = new ChunkUpdatePacer.WatcherQuery() {
            @Override public int watcherCount(int cx, int cz) { return 1; }
            @Override public long minSquaredChunkDistance(int cx, int cz) { return cx; }
        };
        List<Integer> flushed = new ArrayList<>();

        pacer.drainTick(2L, (cx, cz) -> cx < 2, 16, ClientUpdateBudget.DEFAULT_BYTES_PER_TICK, 6, query,
            c -> flushed.add(c.cx()));
        assertEquals(Arrays.asList(2, 3), flushed);
        assertEquals(2, pacer.pendingChunkCount());
    }

    @Test
    void theDefaultByteCapLetsTheFullChunkRateThrough() {
        ChunkUpdatePacer pacer = new ChunkUpdatePacer();
        for (int cx = 0; cx < ClientUpdateBudget.DEFAULT_CHUNKS_PER_TICK; cx++) {
            pacer.markSectionRangeFull(cx, 0, 0, 9, 1L);
        }
        ChunkUpdatePacer.WatcherQuery query = new ChunkUpdatePacer.WatcherQuery() {
            @Override public int watcherCount(int cx, int cz) { return 1; }
            @Override public long minSquaredChunkDistance(int cx, int cz) { return cx; }
        };
        ChunkUpdatePacer.DrainResult r = pacer.drainTick(2L, (cx, cz) -> false, ClientUpdateBudget.DEFAULT_CHUNKS_PER_TICK,
            ClientUpdateBudget.DEFAULT_BYTES_PER_TICK, 6, query, c -> {});
        assertEquals(0, r.chunksRemaining());
    }

    @Test
    void multipliesEstimatedBytesByWatchingPlayerCount() {
        ChunkUpdatePacer pacer = new ChunkUpdatePacer();
        // 1 full section = 12 + 12288 = 12,300 bytes per player -> 24,600 bytes across 2 watchers
        pacer.markSectionFull(0, 0, 1, 1L);
        pacer.markSectionFull(1, 0, 1, 1L);
        ChunkUpdatePacer.WatcherQuery query = new ChunkUpdatePacer.WatcherQuery() {
            @Override public int watcherCount(int cx, int cz) { return 2; }
            @Override public long minSquaredChunkDistance(int cx, int cz) { return cx; }
        };

        ChunkUpdatePacer.DrainResult r = pacer.drainTick(
            1L, (cx, cz) -> false, 16, 30_000, 6, query, c -> {});
        // Second chunk would reach 49,200 > 30,000, so only chunk (0,0) fits in tick 1
        assertEquals(1, r.chunksFlushed());
        assertEquals(24_600L, r.bytesEstimated());
        assertEquals(1, r.chunksRemaining());
    }

    @Test
    void capsMultiSectionEstimateAndEnablesFullChunkDelivery() {
        ChunkUpdatePacer pacer = new ChunkUpdatePacer();
        // Single full section: not full chunk, keeps per-section byte estimate
        pacer.markSectionFull(0, 0, 1, 1L);
        // Two sparse sections below 4096 total cells: not full chunk
        pacer.markLocalBlock(1, 0, 1, (short) 0, 1L);
        pacer.markLocalBlock(1, 0, 2, (short) 0, 1L);
        // Two full sections: switches to whole-chunk packet estimate
        pacer.markSectionFull(2, 0, 1, 1L);
        pacer.markSectionFull(2, 0, 2, 1L);
        // Ten full sections (typical 4M fill column): also capped at FULL_CHUNK_PACKET_BYTES
        for (int cx = 3; cx < 13; cx++) {
            for (int si = 1; si <= 10; si++) {
                pacer.markSectionFull(cx, 0, si, 1L);
            }
        }

        List<ChunkUpdatePacer.PendingChunk> flushed = new ArrayList<>();
        ChunkUpdatePacer.WatcherQuery query = new ChunkUpdatePacer.WatcherQuery() {
            @Override public int watcherCount(int cx, int cz) { return 1; }
            @Override public long minSquaredChunkDistance(int cx, int cz) { return cx; }
        };

        ChunkUpdatePacer.DrainResult r = pacer.drainTick(
            2L, (cx, cz) -> false, 16, ClientUpdateBudget.DEFAULT_BYTES_PER_TICK, 6, query, flushed::add);
        assertFalse(flushed.get(0).shouldSendFullChunk());
        assertEquals(ClientUpdateBudget.estimateSectionBytes(4096, true), flushed.get(0).estimatedBytes());
        assertFalse(flushed.get(1).shouldSendFullChunk());
        assertTrue(flushed.get(2).shouldSendFullChunk());
        assertEquals(ClientUpdateBudget.FULL_CHUNK_PACKET_BYTES, flushed.get(2).estimatedBytes());
        // With the whole-chunk estimate instead of 123,000 B/chunk, >= 10 multi-section chunks fit in 262,144 B/tick
        assertTrue(r.chunksFlushed() >= 10);
    }

    private static long chunkKey(int cx, int cz) {
        return ((long) cx << 32) | (cz & 0xFFFFFFFFL);
    }
}
