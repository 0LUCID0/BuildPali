package dev.buildpali.core.logic.shape;

import dev.buildpali.api.world.BlockPos3i;
import org.junit.jupiter.api.Test;

import java.util.Arrays;
import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

/** Axiom's modelling surfaces through control points. */
class SurfaceGeneratorTest {

    private static BlockPos3i p(int x, int y, int z) {
        return BlockPos3i.of(x, y, z);
    }

    @Test
    void flatFillsTheOutlineOnTheirPlane() {
        List<BlockPos3i> square = Arrays.asList(p(0, 5, 0), p(7, 5, 0), p(7, 5, 7), p(0, 5, 7));
        Set<BlockPos3i> s = SurfaceGenerator.generate("flat", square, 1, 1_000_000);
        for (BlockPos3i b : s) assertEquals(5, b.getY(), "off the plane: " + b);
        assertEquals(64, s.size(), "the 8x8 square, filled");
        assertTrue(s.contains(p(3, 5, 4)));
    }

    @Test
    void flatWorksOnATiltedPlaneWithoutHoles() {
        // a wall leaning 45° (y = x), 6 wide along z
        List<BlockPos3i> pts = Arrays.asList(p(0, 0, 0), p(6, 6, 0), p(6, 6, 6), p(0, 0, 6));
        Set<BlockPos3i> s = SurfaceGenerator.generate("flat", pts, 1, 1_000_000);
        for (BlockPos3i b : s) assertTrue(Math.abs(b.getY() - b.getX()) <= 1, "off the slope: " + b);
        for (int x = 0; x <= 6; x++) assertTrue(s.contains(p(x, x, 3)), "a hole at x=" + x);
    }

    @Test
    void smartPassesThroughEveryPoint() {
        List<BlockPos3i> pts = Arrays.asList(p(0, 0, 0), p(10, 0, 0), p(10, 0, 10), p(0, 0, 10), p(5, 4, 5));
        Set<BlockPos3i> s = SurfaceGenerator.generate("smart", pts, 1, 1_000_000);
        for (BlockPos3i q : pts) {
            boolean near = false;
            for (int d = -1; d <= 1 && !near; d++) near = s.contains(p(q.getX(), q.getY() + d, q.getZ()));
            assertTrue(near, "not through " + q);
        }
        // a dome, not a plane: the middle is high, the corners low
        int midTop = Integer.MIN_VALUE;
        for (BlockPos3i b : s) if (b.getX() == 5 && b.getZ() == 5) midTop = Math.max(midTop, b.getY());
        assertTrue(midTop >= 3, "the middle rises: " + midTop);
    }

    @Test
    void theGridSurfacesUseAGridOfPoints() {
        assertArrayEquals(new int[]{3, 3}, SurfaceGenerator.grid(9));
        assertArrayEquals(new int[]{2, 3}, SurfaceGenerator.grid(6));
        assertArrayEquals(new int[]{2, 2}, SurfaceGenerator.grid(4));
        assertNull(SurfaceGenerator.grid(5));
        assertNull(SurfaceGenerator.grid(7));
    }

    @Test
    void catmullRomGoesThroughItsControlPointsAndBezierThroughItsCorners() {
        List<BlockPos3i> net = Arrays.asList(
            p(0, 0, 0), p(5, 0, 0), p(10, 0, 0),
            p(0, 0, 5), p(5, 6, 5), p(10, 0, 5),
            p(0, 0, 10), p(5, 0, 10), p(10, 0, 10));
        Set<BlockPos3i> cr = SurfaceGenerator.generate("catmull", net, 1, 1_000_000);
        for (BlockPos3i q : net) assertTrue(cr.contains(q), "Catmull-Rom misses " + q);
        Set<BlockPos3i> bz = SurfaceGenerator.generate("bezier", net, 1, 1_000_000);
        assertTrue(bz.contains(p(0, 0, 0)) && bz.contains(p(10, 0, 10)), "Bézier through its corners");
        assertFalse(bz.contains(p(5, 6, 5)), "Bézier is pulled toward the middle point, not through it");
        int top = Integer.MIN_VALUE;
        for (BlockPos3i b : bz) if (b.getX() == 5 && b.getZ() == 5) top = Math.max(top, b.getY());
        assertTrue(top >= 1 && top < 6, "pulled up part way: " + top);
    }

    @Test
    void thicknessStacksAlongTheNormal() {
        List<BlockPos3i> square = Arrays.asList(p(0, 5, 0), p(4, 5, 0), p(4, 5, 4), p(0, 5, 4));
        Set<BlockPos3i> s = SurfaceGenerator.generate("flat", square, 3, 1_000_000);
        assertTrue(s.contains(p(2, 4, 2)) && s.contains(p(2, 5, 2)) && s.contains(p(2, 6, 2)));
        assertEquals(75, s.size());
    }

    @Test
    void tooFewPointsMakeNothing() {
        assertTrue(SurfaceGenerator.generate("smart", Arrays.asList(p(0, 0, 0), p(1, 1, 1)), 1, 1_000_000).isEmpty());
    }
}
