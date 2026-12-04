package dev.buildpali.core.logic.shape;

import dev.buildpali.api.region.PolygonRegion;
import dev.buildpali.api.world.BlockPos3i;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.Arrays;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Pins that a lasso polygon holds its edges and inside within its Y range, cuts off corners, and needs three points.
 */
class PolygonRegionTest {

    private static List<int[]> pts(int... xz) {
        int[][] out = new int[xz.length / 2][];
        for (int i = 0; i < out.length; i++) out[i] = new int[]{xz[2 * i], xz[2 * i + 1]};
        return Arrays.asList(out);
    }

    @Test
    @DisplayName("a lasso square holds its corners, edges and inside, nothing outside")
    void square() {
        PolygonRegion r = new PolygonRegion(pts(0, 0, 4, 0, 4, 4, 0, 4), 10, 12);
        assertTrue(r.contains(BlockPos3i.of(0, 10, 0)), "clicked corner");
        assertTrue(r.contains(BlockPos3i.of(4, 12, 4)), "far corner, top");
        assertTrue(r.contains(BlockPos3i.of(2, 11, 0)), "on an edge");
        assertTrue(r.contains(BlockPos3i.of(2, 11, 2)), "inside");
        assertFalse(r.contains(BlockPos3i.of(5, 11, 2)), "outside");
        assertFalse(r.contains(BlockPos3i.of(2, 13, 2)), "above the Y range");
        int n = 0;
        for (BlockPos3i ignored : r.positions()) n++;
        assertEquals(25 * 3, n, "5x5 columns, 3 high");
    }

    @Test
    @DisplayName("a triangle leaves out the corner it cuts off")
    void triangle() {
        PolygonRegion r = new PolygonRegion(pts(0, 0, 10, 0, 0, 10), 0, 0);
        assertTrue(r.contains(BlockPos3i.of(1, 0, 1)));
        assertTrue(r.contains(BlockPos3i.of(5, 0, 5)), "on the diagonal");
        assertFalse(r.contains(BlockPos3i.of(8, 0, 8)), "past the diagonal");
        int n = 0;
        for (BlockPos3i p : r.positions()) {
            assertTrue(r.contains(p));
            n++;
        }
        assertTrue(n > 50 && n < 70, "about half of the 11x11 box: " + n);
    }

    @Test
    @DisplayName("fewer than three points is refused")
    void needsThree() {
        assertThrows(IllegalArgumentException.class, () -> new PolygonRegion(pts(0, 0, 1, 1), 0, 0));
    }
}
