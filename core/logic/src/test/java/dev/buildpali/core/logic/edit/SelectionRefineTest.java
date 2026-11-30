package dev.buildpali.core.logic.edit;

import dev.buildpali.api.region.BlockSetRegion;
import dev.buildpali.api.region.CuboidRegion;
import dev.buildpali.api.region.Region;
import dev.buildpali.api.region.SphereRegion;
import dev.buildpali.api.world.BlockPos3i;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Reshaping a selection: grow, shrink, smooth, distort, bounding box, convex hull. */
class SelectionRefineTest {

    private static int count(Region r) {
        if (r == null) return 0;
        int n = 0;
        for (BlockPos3i ignored : r.positions()) n++;
        return n;
    }

    private static Region box(int x0, int y0, int z0, int x1, int y1, int z1) {
        return new CuboidRegion(BlockPos3i.of(x0, y0, z0), BlockPos3i.of(x1, y1, z1));
    }

    @Test
    void growOneAddsTheFaceNeighbours() {
        Region one = new BlockSetRegion(java.util.Collections.singletonList(BlockPos3i.of(0, 0, 0)));
        assertEquals(7, count(SelectionRefine.grow(one, 1)), "a block and its six faces");
        Region two = SelectionRefine.grow(one, 2);
        assertTrue(two.contains(BlockPos3i.of(1, 1, 1)), "the second step reaches the corners: rounded, not a diamond");
        assertFalse(two.contains(BlockPos3i.of(2, 2, 0)), "nor a box");
    }

    @Test
    void shrinkUndoesGrowOnABox() {
        Region b = box(0, 0, 0, 9, 9, 9);
        Region s = SelectionRefine.shrink(b, 1);
        assertEquals(8 * 8 * 8, count(s), "one layer off every side");
        assertFalse(s.contains(BlockPos3i.of(0, 5, 5)));
        assertTrue(s.contains(BlockPos3i.of(1, 1, 1)));
        assertNull(SelectionRefine.shrink(box(0, 0, 0, 2, 2, 2), 2), "nothing left");
    }

    @Test
    void smoothRemovesASpikeAndKeepsTheBody() {
        List<BlockPos3i> cells = new ArrayList<BlockPos3i>();
        for (BlockPos3i p : box(0, 0, 0, 9, 9, 9).positions()) cells.add(p);
        for (int y = 10; y < 14; y++) cells.add(BlockPos3i.of(5, y, 5));   // a one-block spike on top
        Region s = SelectionRefine.smooth(new BlockSetRegion(cells), 2, 0.5);
        assertFalse(s.contains(BlockPos3i.of(5, 13, 5)), "the spike's tip goes");
        assertTrue(s.contains(BlockPos3i.of(5, 5, 5)), "the middle stays");
        assertFalse(s.contains(BlockPos3i.of(0, 0, 0)), "a corner rounds off");
    }

    @Test
    void distortIsRepeatableAndChangesTheShape() {
        Region sphere = new SphereRegion(BlockPos3i.of(0, 0, 0), 8);
        Region a = SelectionRefine.distort(sphere, 6, 3, 42L);
        Region b = SelectionRefine.distort(sphere, 6, 3, 42L);
        assertEquals(count(a), count(b), "the same seed, the same result");
        boolean differs = false;
        for (BlockPos3i p : sphere.positions()) if (!a.contains(p)) { differs = true; break; }
        if (!differs) for (BlockPos3i p : a.positions()) if (!sphere.contains(p)) { differs = true; break; }
        assertTrue(differs, "the edge moved");
        assertTrue(a.contains(BlockPos3i.of(0, 0, 0)), "the middle is too deep for the noise to reach");
    }

    @Test
    void noiseStaysInRange() {
        for (int i = 0; i < 1000; i++) {
            double v = SelectionRefine.noise(i * 0.37, i * 0.11, i * 0.53, 7L);
            assertTrue(v >= -1 && v <= 1);
        }
        assertNotEquals(SelectionRefine.noise(0.5, 0.5, 0.5, 1L), SelectionRefine.noise(0.5, 0.5, 0.5, 2L));
    }

    @Test
    void boundingBoxIsTheBoxRound() {
        Region l = new BlockSetRegion(java.util.Arrays.asList(BlockPos3i.of(0, 0, 0), BlockPos3i.of(4, 2, 6)));
        Region b = SelectionRefine.boundingBox(l);
        assertTrue(b instanceof CuboidRegion);
        assertEquals(5 * 3 * 7, count(b));
    }

    @Test
    void convexHullFillsADent() {
        // an L in one layer: the hull fills the triangle between its arms
        List<BlockPos3i> cells = new ArrayList<BlockPos3i>();
        for (int x = 0; x < 10; x++) cells.add(BlockPos3i.of(x, 0, 0));
        for (int z = 0; z < 10; z++) cells.add(BlockPos3i.of(0, 0, z));
        Region h = SelectionRefine.convexHull(new BlockSetRegion(cells));
        assertTrue(h.contains(BlockPos3i.of(3, 0, 3)), "inside the triangle");
        assertFalse(h.contains(BlockPos3i.of(8, 0, 8)), "past the diagonal stays out");
        Region b = box(0, 0, 0, 4, 4, 4);
        assertEquals(125, count(SelectionRefine.convexHull(b)), "a box is its own hull");
    }

    @Test
    void tooBigIsRefused() {
        Region huge = box(0, 0, 0, 299, 299, 299);
        assertThrows(SelectionRefine.TooBigException.class, () -> SelectionRefine.grow(huge, 1));
    }
}
