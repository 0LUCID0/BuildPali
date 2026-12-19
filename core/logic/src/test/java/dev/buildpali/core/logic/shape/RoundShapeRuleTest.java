package dev.buildpali.core.logic.shape;

import dev.buildpali.api.region.CylinderRegion;
import dev.buildpali.api.region.EllipsoidRegion;
import dev.buildpali.api.region.SphereRegion;
import dev.buildpali.api.shape.Shape;
import dev.buildpali.api.world.BlockPos3i;
import org.junit.jupiter.api.Test;

import java.util.ArrayDeque;
import java.util.HashSet;
import java.util.Set;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Checks the one block rule of round shapes: sizes and counts, even widths, closed shells, and smoothness metrics.
 *
 * <p>Parts:
 * <ul>
 *   <li>size rule: block counts, widths for odd and even diameters, symmetry, dome and cone ends;</li>
 *   <li>shells: closed face to face, open where a shape says so, the same blocks as {@code contains};</li>
 *   <li>smoothness: no isolated blocks, no pits or pimples on the top surface, nested layers, one run per line;</li>
 *   <li>regions: selection regions hold the same blocks as the shapes.</li>
 * </ul>
 */
class RoundShapeRuleTest {

    private static Set<Long> cells(Shape s) {
        return s.generatePositions().map(RoundShapeRuleTest::key).collect(Collectors.toSet());
    }

    private static long key(BlockPos3i p) {
        return key(p.getX(), p.getY(), p.getZ());
    }

    private static long key(int x, int y, int z) {
        return ((long) (x + 2048) << 40) | ((long) (y + 2048) << 20) | (z + 2048);
    }

    private static int[] extent(Shape s) {
        Shape.ShapeBounds b = s.getBounds();
        int[] e = {Integer.MAX_VALUE, Integer.MAX_VALUE, Integer.MAX_VALUE,
            Integer.MIN_VALUE, Integer.MIN_VALUE, Integer.MIN_VALUE};
        s.generatePositions().forEach(p -> {
            e[0] = Math.min(e[0], p.getX()); e[1] = Math.min(e[1], p.getY()); e[2] = Math.min(e[2], p.getZ());
            e[3] = Math.max(e[3], p.getX()); e[4] = Math.max(e[4], p.getY()); e[5] = Math.max(e[5], p.getZ());
        });
        assertTrue(e[0] >= b.getMinX() && e[3] <= b.getMaxX(), "blocks stay inside the bounds");
        return e;
    }

    // ---- size rule -------------------------------------------------------------------------------------------

    @Test
    void sphereCountsMatchTheBlockCentreRule() {
        // Blocks whose centre is within r + 0.5: the counts FAWE places for //sphere at these radii.
        assertEquals(2553, new SphereShape(8, false).generatePositions().count());
        assertEquals(477921, new SphereShape(48, false).generatePositions().count());
        assertEquals(19, new SphereShape(1, false).generatePositions().count());
        assertEquals(1, new SphereShape(0, false).generatePositions().count());
    }

    @Test
    void widthIsTwoRPlusOneAndEvenWidthsSitOnTheCorner() {
        for (int width = 1; width <= 24; width++) {
            double r = (width - 1) / 2.0;
            int[] e = extent(new SphereShape(r, false));
            for (int axis = 0; axis < 3; axis++) {
                assertEquals(width, e[axis + 3] - e[axis] + 1, "sphere width " + width + " axis " + axis);
            }
            // Odd widths centre on the block, even ones on the corner toward +X/+Y/+Z.
            assertEquals(-(width - 1) / 2, e[0], "lowest block of width " + width);
            int[] c = extent(new CylinderShape(r, 3, false));
            assertEquals(width, c[3] - c[0] + 1, "cylinder width " + width);
            assertEquals(3, c[4] - c[1] + 1, "cylinder height");
            int[] q = extent(new CircleShape(r, "y", false));
            assertEquals(width, q[5] - q[2] + 1, "circle width " + width);
        }
    }

    @Test
    void ellipsoidTakesEachAxisWidthOnItsOwn() {
        int[] e = extent(new EllipsoidShape(4.5, 2.5, 7, false));
        assertEquals(10, e[3] - e[0] + 1);
        assertEquals(6, e[4] - e[1] + 1);
        assertEquals(15, e[5] - e[2] + 1);
    }

    @Test
    void shapesAreSymmetricAboutTheirCentre() {
        for (double r : new double[]{3, 4.5, 7, 11.5, 16}) {
            Set<Long> s = cells(new SphereShape(r, false));
            double o = (r * 2 + 1) % 2 == 0 ? 1 : 0;   // even width: mirror about the corner
            for (BlockPos3i p : new SphereShape(r, false).generatePositions().collect(Collectors.toList())) {
                int mx = (int) (o - p.getX()), my = (int) (o - p.getY()), mz = (int) (o - p.getZ());
                assertTrue(s.contains(key(mx, p.getY(), p.getZ())), "mirror x of " + p + " r=" + r);
                assertTrue(s.contains(key(p.getX(), my, p.getZ())), "mirror y of " + p + " r=" + r);
                assertTrue(s.contains(key(p.getX(), p.getY(), mz)), "mirror z of " + p + " r=" + r);
                assertTrue(s.contains(key(p.getZ(), p.getY(), p.getX())), "diagonal of " + p + " r=" + r);
            }
        }
    }

    @Test
    void domeBaseStaysOnTheCentreLayer() {
        int[] odd = extent(new DomeShape(5, false));
        assertEquals(0, odd[1]);
        assertEquals(5, odd[4]);
        int[] even = extent(new DomeShape(4.5, false));
        assertEquals(0, even[1], "even dome: base on layer 0");
        assertEquals(4, even[4], "even dome: half of a 10-wide sphere is 5 layers");
        int[] down = extent(new DomeShape(4.5, false, "down"));
        assertEquals(0, down[4]);
        assertEquals(-4, down[1]);
    }

    @Test
    void coneTipKeepsTheMiddleBlocks() {
        assertEquals(1, new ConeShape(4, 6, false).generatePositions().filter(p -> p.getY() == 5).count());
        assertEquals(4, new ConeShape(4.5, 6, false).generatePositions().filter(p -> p.getY() == 5).count());
    }

    @Test
    void diameterOneIsOneBlockAndNegativeIsRefused() {
        assertEquals(1, new CylinderShape(0, 1, false).generatePositions().count());
        assertThrows(RuntimeException.class, () -> new SphereShape(-1, false));
    }

    // ---- shells ----------------------------------------------------------------------------------------------

    /** No face-connected path leads from outside the shape to a solid block that is not on the shell. */
    private static void assertClosed(Shape solid, Shape shell, String what) {
        Set<Long> fill = cells(solid);
        Set<Long> wall = cells(shell);
        assertTrue(fill.containsAll(wall), what + ": shell blocks are solid blocks");
        Shape.ShapeBounds b = solid.getBounds();
        int x0 = b.getMinX() - 1, y0 = b.getMinY() - 1, z0 = b.getMinZ() - 1;
        int x1 = b.getMaxX() + 1, y1 = b.getMaxY() + 1, z1 = b.getMaxZ() + 1;
        Set<Long> seen = new HashSet<>();
        ArrayDeque<int[]> queue = new ArrayDeque<>();
        queue.add(new int[]{x0, y0, z0});
        seen.add(key(x0, y0, z0));
        int[][] steps = {{1, 0, 0}, {-1, 0, 0}, {0, 1, 0}, {0, -1, 0}, {0, 0, 1}, {0, 0, -1}};
        while (!queue.isEmpty()) {
            int[] c = queue.poll();
            for (int[] d : steps) {
                int x = c[0] + d[0], y = c[1] + d[1], z = c[2] + d[2];
                if (x < x0 || y < y0 || z < z0 || x > x1 || y > y1 || z > z1) continue;
                long k = key(x, y, z);
                if (wall.contains(k) || !seen.add(k)) continue;
                assertFalse(fill.contains(k), what + ": the inside leaks at " + x + "," + y + "," + z);
                queue.add(new int[]{x, y, z});
            }
        }
    }

    @Test
    void shellsAreClosedFaceToFace() {
        for (double r : new double[]{1, 2, 3.5, 6, 9.5, 17}) {
            assertClosed(new SphereShape(r, false), new SphereShape(r, true), "sphere " + r);
            assertClosed(new EllipsoidShape(r, r / 2 + 1, r + 2, false), new EllipsoidShape(r, r / 2 + 1, r + 2, true),
                "ellipsoid " + r);
            assertClosed(new CylinderShape(r, 5, false), new CylinderShape(r, 5, true), "cylinder " + r);
            assertClosed(new ConeShape(r, 7, false), new ConeShape(r, 7, true), "cone " + r);
            assertClosed(new TorusShape(r + 4, Math.min(r, 3), false), new TorusShape(r + 4, Math.min(r, 3), true),
                "torus " + r);
        }
    }

    @Test
    void hollowDomeIsOpenBelowAndHollowCircleIsItsRing() {
        DomeShape dome = new DomeShape(6, true);
        assertFalse(cells(dome).contains(key(0, 0, 0)), "no floor under a hollow dome");
        assertTrue(cells(dome).contains(key(0, 6, 0)), "its top is there");
        Set<Long> ring = cells(new CircleShape(6, "y", true));
        assertFalse(ring.contains(key(0, 0, 0)));
        assertTrue(ring.contains(key(6, 0, 0)));
        assertTrue(ring.size() < cells(new CircleShape(6, "y", false)).size() / 2);
    }

    @Test
    void containsAgreesWithTheBlocksGiven() {
        Shape[] shapes = {new SphereShape(5.5, true), new CylinderShape(4, 6, true, "x"), new ConeShape(5, 8, false, "z"),
            new DomeShape(4.5, true, "east"), new TorusShape(6, 2, false), new CircleShape(5, "x", true)};
        for (Shape s : shapes) {
            Set<Long> got = cells(s);
            Shape.ShapeBounds b = s.getBounds();
            for (int x = b.getMinX(); x <= b.getMaxX(); x++)
                for (int y = b.getMinY(); y <= b.getMaxY(); y++)
                    for (int z = b.getMinZ(); z <= b.getMaxZ(); z++)
                        assertEquals(got.contains(key(x, y, z)), s.contains(new BlockPos3i(x, y, z)),
                            s.getShapeType() + " at " + x + "," + y + "," + z);
        }
    }

    // ---- smoothness metrics ----------------------------------------------------------------------------------

    @Test
    void noIsolatedBlocks() {
        for (double r = 1; r <= 24; r += 0.5) {
            Set<Long> s = cells(new SphereShape(r, false));
            for (long k : s) {
                int x = (int) (k >> 40) - 2048, y = (int) ((k >> 20) & 0xFFFFF) - 2048, z = (int) (k & 0xFFFFF) - 2048;
                int empty = 0;
                if (!s.contains(key(x + 1, y, z))) empty++;
                if (!s.contains(key(x - 1, y, z))) empty++;
                if (!s.contains(key(x, y + 1, z))) empty++;
                if (!s.contains(key(x, y - 1, z))) empty++;
                if (!s.contains(key(x, y, z + 1))) empty++;
                if (!s.contains(key(x, y, z - 1))) empty++;
                assertTrue(empty < 5, "isolated block at " + x + "," + y + "," + z + " r=" + r);
            }
        }
    }

    @Test
    void topSurfaceHasNoPitsOrPimplesAndLayersNest() {
        for (double r = 1; r <= 32; r += 0.5) {
            SphereShape s = new SphereShape(r, false);
            int[] e = extent(s);
            int w = e[3] - e[0] + 1;
            int[][] top = new int[w][w];
            for (int[] row : top) java.util.Arrays.fill(row, Integer.MIN_VALUE);
            s.generatePositions().forEach(p -> {
                int i = p.getX() - e[0], j = p.getZ() - e[2];
                top[i][j] = Math.max(top[i][j], p.getY());
            });
            for (int i = 1; i < w - 1; i++) {
                for (int j = 1; j < w - 1; j++) {
                    if (top[i][j] == Integer.MIN_VALUE) continue;
                    int a = top[i - 1][j], b = top[i + 1][j], c = top[i][j - 1], d = top[i][j + 1];
                    if (a == Integer.MIN_VALUE || b == Integer.MIN_VALUE || c == Integer.MIN_VALUE || d == Integer.MIN_VALUE) {
                        continue;
                    }
                    assertFalse(top[i][j] < Math.min(Math.min(a, b), Math.min(c, d)), "pit r=" + r + " at " + i + "," + j);
                    assertFalse(top[i][j] > Math.max(Math.max(a, b), Math.max(c, d)), "pimple r=" + r + " at " + i + "," + j);
                }
            }
            // Each upper layer's footprint lies inside the one below: no single-layer band sticks out.
            Set<Long> c = cells(s);
            for (long k : c) {
                int x = (int) (k >> 40) - 2048, y = (int) ((k >> 20) & 0xFFFFF) - 2048, z = (int) (k & 0xFFFFF) - 2048;
                if (y > e[1] + (e[4] - e[1]) / 2) {
                    assertTrue(c.contains(key(x, y - 1, z)), "overhang r=" + r + " at " + x + "," + y + "," + z);
                }
            }
        }
    }

    @Test
    void everyAxisLineMeetsTheShapeInOneRun() {
        Shape[] shapes = {new SphereShape(13.5, false), new EllipsoidShape(9, 4, 6.5, false),
            new ConeShape(8, 12, false), new DomeShape(10, false), new CylinderShape(7.5, 4, false, "z")};
        for (Shape s : shapes) {
            Set<Long> c = cells(s);
            Shape.ShapeBounds b = s.getBounds();
            for (int x = b.getMinX(); x <= b.getMaxX(); x++) {
                for (int z = b.getMinZ(); z <= b.getMaxZ(); z++) {
                    int runs = 0;
                    boolean in = false;
                    for (int y = b.getMinY(); y <= b.getMaxY(); y++) {
                        boolean now = c.contains(key(x, y, z));
                        if (now && !in) runs++;
                        in = now;
                    }
                    assertTrue(runs <= 1, s.getShapeType() + ": two runs in the column " + x + "," + z);
                }
            }
        }
    }

    // ---- regions ---------------------------------------------------------------------------------------------

    @Test
    void selectionRegionsHoldTheShapesBlocks() {
        for (int r = 0; r <= 12; r++) {
            Set<Long> shape = cells(new SphereShape(r, false));
            Set<Long> region = new HashSet<>();
            new SphereRegion(BlockPos3i.ZERO, r).positions().forEach(p -> region.add(key(p)));
            assertEquals(shape, region, "sphere region r=" + r);
            assertEquals(shape.size(), new SphereRegion(BlockPos3i.ZERO, r).getVolume());

            Set<Long> cyl = cells(new CylinderShape(r, 3, false));
            Set<Long> cylRegion = new HashSet<>();
            new CylinderRegion(BlockPos3i.ZERO, r, 3).positions().forEach(p -> cylRegion.add(key(p)));
            assertEquals(cyl, cylRegion, "cylinder region r=" + r);
        }
        Set<Long> ell = cells(new EllipsoidShape(5, 3, 8, false));
        Set<Long> ellRegion = new HashSet<>();
        new EllipsoidRegion(BlockPos3i.ZERO, 5, 3, 8).positions().forEach(p -> ellRegion.add(key(p)));
        assertEquals(ell, ellRegion);
        assertEquals(ell.size(), new EllipsoidRegion(BlockPos3i.ZERO, 5, 3, 8).getVolume());
    }
}
