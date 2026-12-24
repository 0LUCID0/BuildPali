package dev.buildpali.core.platform.fabric.v1_21_1.util;

import it.unimi.dsi.fastutil.longs.LongArrayList;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.ChunkPos;
import net.minecraft.util.math.ChunkSectionPos;
import org.junit.jupiter.api.Test;

import java.util.HashMap;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Verifies {@link VanillaBulkRelighter} outside-face boundary collection, Y-bound clamping, and null-world guards.
 */
class VanillaBulkRelighterTest {

    @Test
    void columnEndsSeedSkyAcrossTransitionsAndSkipInteriorSections() {
        LongOpenHashSet handled = new LongOpenHashSet();
        LongOpenHashSet opaque = new LongOpenHashSet();
        for (int sy = -3; sy <= 2; sy++) {
            long key = ChunkSectionPos.asLong(-1, sy, 3);
            handled.add(key);
            if (sy < 0) opaque.add(key);
        }
        it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap<VanillaBulkRelighter.BoundaryChunk> chunks =
            new it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap<>();
        VanillaBulkRelighter.addColumnEnds(chunks, handled, opaque);
        long chunk = ChunkPos.toLong(-1, 3);
        LongOpenHashSet cells = new LongOpenHashSet();
        chunks.get(chunk).forEachCell(chunk, -64, 319, pos -> assertTrue(cells.add(pos.asLong())));
        assertEquals(8 * 256, cells.size());
        for (int y : new int[]{-48, -33, -16, -1, 0, 15, 32, 47}) {
            assertTrue(cells.contains(BlockPos.asLong(-16, y, 48)));
        }
    }

    @Test
    void singleSectionCollectsAllSixOutsideFaces() {
        LongOpenHashSet sections = new LongOpenHashSet();
        sections.add(ChunkSectionPos.asLong(0, 4, 0));

        Map<Long, LongArrayList> byChunk = collectOutsideFaceCells(sections, -64, 319);
        assertEquals(5, byChunk.size());
        assertEquals(512, byChunk.get(ChunkPos.toLong(0, 0)).size());
        assertEquals(256, byChunk.get(ChunkPos.toLong(-1, 0)).size());
        assertEquals(256, byChunk.get(ChunkPos.toLong(1, 0)).size());
        assertEquals(256, byChunk.get(ChunkPos.toLong(0, -1)).size());
        assertEquals(256, byChunk.get(ChunkPos.toLong(0, 1)).size());
        assertEquals(1536, totalCells(byChunk));
    }

    @Test
    void twoByTwoByTwoCubeSkipsAllInteriorSeamsWithoutDuplicates() {
        LongOpenHashSet sections = new LongOpenHashSet();
        for (int cx = 0; cx <= 1; cx++) {
            for (int sy = 4; sy <= 5; sy++) {
                for (int cz = 0; cz <= 1; cz++) {
                    sections.add(ChunkSectionPos.asLong(cx, sy, cz));
                }
            }
        }

        Map<Long, LongArrayList> byChunk = collectOutsideFaceCells(sections, -64, 319);
        assertEquals(6 * 4 * 256, totalCells(byChunk));

        for (LongArrayList list : byChunk.values()) {
            for (int i = 0; i < list.size(); i++) {
                long p = list.getLong(i);
                int x = BlockPos.unpackLongX(p);
                int y = BlockPos.unpackLongY(p);
                int z = BlockPos.unpackLongZ(p);
                boolean inside = x >= 0 && x <= 31 && y >= 64 && y <= 95 && z >= 0 && z <= 31;
                assertFalse(inside, "outside boundary check must not include interior cell " + x + "," + y + "," + z);
            }
        }
    }

    @Test
    void tenByTenByTenCubeCollectsExactOuterSurfaceOnly() {
        LongOpenHashSet sections = new LongOpenHashSet();
        for (int cx = 0; cx < 10; cx++) {
            for (int sy = 0; sy < 10; sy++) {
                for (int cz = 0; cz < 10; cz++) {
                    sections.add(ChunkSectionPos.asLong(cx, sy, cz));
                }
            }
        }

        Map<Long, LongArrayList> byChunk = collectOutsideFaceCells(sections, -64, 319);
        assertEquals(6 * 100 * 256, totalCells(byChunk));

        LongOpenHashSet dedupCheck = new LongOpenHashSet();
        for (LongArrayList list : byChunk.values()) {
            for (int i = 0; i < list.size(); i++) {
                long p = list.getLong(i);
                assertTrue(dedupCheck.add(p), "duplicate boundary cell emitted");
                int x = BlockPos.unpackLongX(p);
                int y = BlockPos.unpackLongY(p);
                int z = BlockPos.unpackLongZ(p);
                boolean inside = x >= 0 && x <= 159 && y >= 0 && y <= 159 && z >= 0 && z <= 159;
                assertFalse(inside, "cube cell mistakenly scheduled: " + x + "," + y + "," + z);
            }
        }
    }

    @Test
    void clampsTopAndBottomFacesToWorldYBounds() {
        LongOpenHashSet sections = new LongOpenHashSet();
        sections.add(ChunkSectionPos.asLong(0, 0, 0));

        Map<Long, LongArrayList> byChunk = collectOutsideFaceCells(sections, 0, 15);
        assertFalse(byChunk.containsKey(ChunkPos.toLong(0, 0)), "out-of-bounds bottom and top faces should be skipped");
        assertEquals(4 * 256, totalCells(byChunk));
    }

    @Test
    void handlesNullWorldGracefully() {
        assertFalse(VanillaBulkRelighter.isEligible(null, SideEffects.State.ON));
        assertFalse(VanillaBulkRelighter.hasPending(null));
        VanillaBulkRelighter.markOpaqueZero(null, 0, 0, 0);
        VanillaBulkRelighter.markSkyFifteen(null, 0, 0, 0);
        VanillaBulkRelighter.clearAll();
        assertTrue(collectOutsideFaceCells(new LongOpenHashSet(), -64, 319).isEmpty());
    }

    @Test
    void convergingFacesVisitSharedEdgesAndCornersOnlyOnce() {
        LongOpenHashSet sections = new LongOpenHashSet();
        sections.add(ChunkSectionPos.asLong(-1, 0, 0));
        sections.add(ChunkSectionPos.asLong(0, -1, 0));
        sections.add(ChunkSectionPos.asLong(0, 0, -1));
        LongArrayList cells = collectOutsideFaceCells(sections, -64, 319).get(ChunkPos.toLong(0, 0));
        LongOpenHashSet center = new LongOpenHashSet();
        for (long cell : cells) {
            int y = BlockPos.unpackLongY(cell);
            if (y >= 0 && y < 16) {
                assertTrue(BlockPos.unpackLongX(cell) == 0 || y == 0 || BlockPos.unpackLongZ(cell) == 0);
                assertTrue(center.add(cell));
            }
        }
        assertEquals(3 * 256 - 3 * 16 + 1, center.size());
    }

    private static Map<Long, LongArrayList> collectOutsideFaceCells(LongOpenHashSet sections, int minY, int maxY) {
        Map<Long, LongArrayList> cells = new HashMap<>();
        VanillaBulkRelighter.collectOutsideFaces(sections, minY, maxY).forEach((key, boundary) -> {
            LongArrayList list = new LongArrayList();
            boundary.forEachCell(key, minY, maxY, pos -> list.add(pos.asLong()));
            cells.put(key, list);
        });
        return cells;
    }

    private static int totalCells(Map<Long, LongArrayList> byChunk) {
        int sum = 0;
        for (LongArrayList list : byChunk.values()) {
            sum += list.size();
        }
        return sum;
    }
}
