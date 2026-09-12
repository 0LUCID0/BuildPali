package dev.buildpali.core.logic.brush;

import dev.buildpali.api.world.BlockPos3i;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

/** FastAsyncWorldEdit's catenary brush: the rope's curve and the blocks it fills. */
class CatenaryBrushTest {

    private static double length(List<double[]> pts) {
        double len = 0;
        for (int i = 1; i < pts.size(); i++) {
            double[] a = pts.get(i - 1), b = pts.get(i);
            len += Math.sqrt((b[0] - a[0]) * (b[0] - a[0]) + (b[1] - a[1]) * (b[1] - a[1]) + (b[2] - a[2]) * (b[2] - a[2]));
        }
        return len;
    }

    private static double lowest(List<double[]> pts) {
        double y = Double.MAX_VALUE;
        for (double[] p : pts) y = Math.min(y, p[1]);
        return y;
    }

    @Test
    void theRopeRunsFromOneEndToTheOtherAndIsAsLongAsTheSlackSays() {
        BlockPos3i a = BlockPos3i.of(0, 10, 0), b = BlockPos3i.of(20, 14, 0);
        List<double[]> pts = CatenaryBrush.curve(a, b, 1.5);
        assertArrayEquals(new double[]{0, 10, 0}, pts.get(0), 1e-6);
        assertArrayEquals(new double[]{20, 14, 0}, pts.get(pts.size() - 1), 1e-6);
        double chord = Math.sqrt(20 * 20 + 4 * 4);
        assertEquals(chord * 1.5, length(pts), 0.05 * chord);
    }

    @Test
    void levelEndsSagInTheMiddleAndMoreSlackSagsMore() {
        BlockPos3i a = BlockPos3i.of(0, 10, 0), b = BlockPos3i.of(0, 10, 16);
        double sag12 = 10 - lowest(CatenaryBrush.curve(a, b, 1.2));
        double sag20 = 10 - lowest(CatenaryBrush.curve(a, b, 2.0));
        assertTrue(sag12 > 2, "sag " + sag12);
        assertTrue(sag20 > sag12 + 1, "sag " + sag20 + " vs " + sag12);
        // symmetric: the lowest point is halfway along
        List<double[]> pts = CatenaryBrush.curve(a, b, 1.2);
        double[] low = pts.get(0);
        for (double[] p : pts) if (p[1] < low[1]) low = p;
        assertEquals(8, low[2], 0.5);
    }

    @Test
    void noSlackIsTheStraightLine() {
        List<double[]> pts = CatenaryBrush.curve(BlockPos3i.of(0, 0, 0), BlockPos3i.of(10, 10, 0), 1.0);
        for (double[] p : pts) assertEquals(p[0], p[1], 1e-9);
    }

    @Test
    void theBlocksAreContiguousAndATubeCanBeHollow() {
        List<double[]> pts = CatenaryBrush.curve(BlockPos3i.of(0, 10, 0), BlockPos3i.of(12, 10, 0), 1.3);
        Set<BlockPos3i> line = CatenaryBrush.cells(pts, 0, false);
        for (BlockPos3i q : line) {
            boolean touches = q.equals(BlockPos3i.of(0, 10, 0));
            for (BlockPos3i o : line) {
                int d = Math.abs(o.getX() - q.getX()) + Math.abs(o.getY() - q.getY()) + Math.abs(o.getZ() - q.getZ());
                if (d > 0 && Math.max(Math.abs(o.getX() - q.getX()), Math.max(Math.abs(o.getY() - q.getY()), Math.abs(o.getZ() - q.getZ()))) == 1) touches = true;
            }
            assertTrue(touches, "gap at " + q);
        }
        Set<BlockPos3i> tube = CatenaryBrush.cells(pts, 2, false);
        Set<BlockPos3i> shell = CatenaryBrush.cells(pts, 2, true);
        assertTrue(shell.size() < tube.size());
        assertTrue(tube.containsAll(shell));
        // the rope's own line runs inside the hollow tube, not in its wall
        BlockPos3i mid = null;
        for (BlockPos3i q : line) if (q.getX() == 6) mid = q;
        assertNotNull(mid);
        assertFalse(shell.contains(mid));
    }
}
