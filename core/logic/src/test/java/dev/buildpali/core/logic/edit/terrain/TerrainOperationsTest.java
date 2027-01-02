package dev.buildpali.core.logic.edit.terrain;

import dev.buildpali.api.world.Block;
import dev.buildpali.api.world.BlockPos3i;
import dev.buildpali.api.world.impl.SimpleBlock;
import java.util.HashMap;
import java.util.Map;
import java.util.Random;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/** Checks the terrain operations over a selection's box: the whole height searched, the edge fade, and each result. */
class TerrainOperationsTest {

    private final Map<BlockPos3i, Block> world = new HashMap<>();

    private final TerrainCells cells = new TerrainCells() {
        @Override public Block get(BlockPos3i pos) { return world.get(pos); }
        @Override public void set(BlockPos3i pos, Block block) { if (block == null) world.remove(pos); else world.put(pos, block); }
        @Override public boolean inBounds(BlockPos3i pos) { return true; }
    };

    private static Block b(String id) { return new SimpleBlock("minecraft:" + id); }

    private TerrainPaint paint(String id) { return pos -> world.put(pos, b(id)); }

    /** Ground of stone with a grass top at {@code h} over x, z 0..8. */
    private void flat(int h) {
        world.clear();
        for (int x = 0; x <= 8; x++) for (int z = 0; z <= 8; z++)
            for (int y = 50; y <= h; y++) world.put(BlockPos3i.of(x, y, z), b(y == h ? "grass_block" : "stone"));
    }

    private int top(int x, int z) {
        for (int y = 200; y >= 0; y--) if (world.containsKey(BlockPos3i.of(x, y, z))) return y;
        return -1;
    }

    private String id(int x, int y, int z) {
        Block bl = world.get(BlockPos3i.of(x, y, z));
        return bl == null ? "air" : bl.getId().substring("minecraft:".length());
    }

    private static TerrainArea box(int edge) { return TerrainArea.box(0, 40, 0, 8, 120, 8, edge); }

    @Test
    void aBrushCircleWeakensTowardItsRimAndASphereToo() {
        double[] rim = new double[1];
        TerrainArea.circle(0, 0, 4, 0.5, 10, 0).forEachColumn((x, z, w) -> { if (x == 4 && z == 0) rim[0] = w; });
        assertEquals(0.5, rim[0], 1e-9);
        int[] cellsSeen = {0};
        TerrainArea.sphere(0, 0, 0, 2, 1.0).forEachCell((x, y, z, w) -> {
            cellsSeen[0]++;
            if (x == 0 && y == 0 && z == 0) assertEquals(1.0, w);
        });
        assertEquals(81, cellsSeen[0], "cells whose centre is within 2.5");
    }

    @Test
    void flattenBringsEveryColumnToTheHeightAndAnEdgeLeavesTheBorderPartWay() {
        flat(60);
        for (int y = 61; y <= 80; y++) world.put(BlockPos3i.of(4, y, 4), b("dirt"));   // a pillar to shave
        TerrainFlatten.apply(box(0), cells, 64);
        assertEquals(64, top(4, 4), "the 20-block pillar was found and shaved");
        assertEquals(64, top(0, 0));
        assertEquals("grass_block", id(0, 64, 0), "filled with the column's top block");
        flat(60);
        TerrainFlatten.apply(box(1), cells, 64);
        assertEquals(62, top(0, 4), "border column: half way");
        assertEquals(64, top(4, 4));
    }

    @Test
    void erosionOnlyTakesExposedTopsAndPassesSeeThePassBefore() {
        flat(60);
        int first = TerrainErosion.apply(box(0), cells, 1, new Random(1));
        assertTrue(first > 0);
        for (int x = 0; x <= 8; x++) for (int z = 0; z <= 8; z++) assertTrue(top(x, z) >= 59, "one pass takes at most the top block");
        flat(60);
        TerrainErosion.apply(box(0), cells, 5, new Random(1));
        int deeper = 0;
        for (int x = 0; x <= 8; x++) for (int z = 0; z <= 8; z++) if (top(x, z) < 59) deeper++;
        assertTrue(deeper > 0, "later passes reached blocks the earlier ones uncovered");
        flat(60);
        int even = TerrainErosion.apply(box(0), cells, 1, new Random(1));
        flat(60);
        int faded = TerrainErosion.apply(box(4), cells, 1, new Random(1));
        assertTrue(faded < even, "an edge weakens the border: " + faded + " of " + even);
    }

    @Test
    void scatterAtFullDensityPutsOneOnEveryColumnAndNoneAtZero() {
        flat(60);
        assertEquals(81, TerrainScatter.apply(box(0), cells, paint("poppy"), TerrainScatter.Cells.GROUND, 1.0, new Random(2)));
        assertEquals("poppy", id(3, 61, 5));
        flat(60);
        assertEquals(0, TerrainScatter.apply(box(0), cells, paint("poppy"), TerrainScatter.Cells.GROUND, 0.0, new Random(2)));
    }

    @Test
    void scatterOverEveryCellPaintsInsideTheBoxAndThinsAtTheEdge() {
        world.clear();
        int inner = TerrainScatter.apply(TerrainArea.box(0, 0, 0, 20, 0, 20, 0), cells, paint("moss_block"), TerrainScatter.Cells.ALL, 0.5, new Random(3));
        world.clear();
        int faded = TerrainScatter.apply(TerrainArea.box(0, 0, 0, 20, 0, 20, 10), cells, paint("moss_block"), TerrainScatter.Cells.ALL, 0.5, new Random(3));
        assertTrue(inner > 100);
        assertTrue(faded < inner * 0.8, "the edge thinned it: " + faded + " of " + inner);
        for (BlockPos3i p : world.keySet()) assertTrue(p.getX() >= 0 && p.getX() <= 20 && p.getY() == 0);
    }

    @Test
    void aFullScatterOverEveryCellLeavesNoneOutButInTheFadingEdge() {
        world.clear();
        int[] ball = {0};
        TerrainArea.sphere(0, 0, 0, 6, 0).forEachCell((x, y, z, w) -> ball[0]++);
        assertEquals(ball[0], TerrainScatter.apply(TerrainArea.sphere(0, 0, 0, 6, 0), cells, paint("stone"), TerrainScatter.Cells.ALL, 1.0, new Random(4)));
        world.clear();
        TerrainScatter.apply(TerrainArea.sphere(0, 0, 0, 6, 0).fading(2), cells, paint("stone"), TerrainScatter.Cells.ALL, 1.0, new Random(4));
        int[] missing = {0, 0};
        TerrainArea.sphere(0, 0, 0, 6, 0).forEachCell((x, y, z, w) -> {
            if (!world.containsKey(BlockPos3i.of(x, y, z))) missing[Math.sqrt(x * x + y * y + z * z) <= 4 ? 0 : 1]++;
        });
        assertEquals(0, missing[0], "every cell up to the edge is painted");
        assertTrue(missing[1] > 0, "the last 2 blocks thin out");
    }

    @Test
    void anEdgeAsWideAsTheRadiusFadesFromTheMiddle() {
        TerrainArea.sphere(0, 0, 0, 5, 0).fading(9).forEachCell((x, y, z, w) ->
            assertEquals(1 - Math.sqrt(x * x + y * y + z * z) / 5, w, 1e-9));
        TerrainArea.circle(0, 0, 5, 10, 0).fading(2).forEachColumn((x, z, w) -> {
            if (z == 0) assertEquals(Math.abs(x) <= 3 ? 1 : (5 - Math.abs(x)) / 2.0, w, 1e-9);
        });
    }

    @Test
    void layerRepaintsTheTopDepthBlocksOfEachColumn() {
        flat(60);
        assertEquals(81 * 3, TerrainLayer.apply(box(0), cells, paint("sand"), paint("sand"), paint("sand"), 0, 3, null));
        assertEquals("sand", id(2, 60, 2));
        assertEquals("sand", id(2, 58, 2));
        assertEquals("stone", id(2, 57, 2));
    }

    @Test
    void gravityDropsFloatingBlocksInTheBox() {
        flat(60);
        world.put(BlockPos3i.of(2, 90, 2), b("sand"));
        TerrainGravity.apply(TerrainArea.box(0, 50, 0, 8, 120, 8, 0), cells);   // from the ground up (fall compacts to the box bottom)
        assertEquals("sand", id(2, 61, 2));
        assertEquals("air", id(2, 90, 2));
    }

    @Test
    void fillGapsFillsAOneBlockDentFromItsNeighbours() {
        flat(60);
        world.remove(BlockPos3i.of(4, 60, 4));
        TerrainMorph.apply(box(0), cells, 5, 1, 2, 1);
        assertEquals("grass_block", id(4, 60, 4));
    }
}
