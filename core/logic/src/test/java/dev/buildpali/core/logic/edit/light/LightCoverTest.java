package dev.buildpali.core.logic.edit.light;

import dev.buildpali.api.world.BlockPos3i;
import dev.buildpali.core.logic.edit.light.LightGrid.Mount;
import dev.buildpali.core.logic.edit.light.LightGrid.Side;
import org.junit.jupiter.api.Test;

import java.util.BitSet;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/** Light placement on fixed shapes: fewest sources where the optimum is known, every target lit, the game's light rule. */
class LightCoverTest {

    private static final int TORCH = 14;

    /** A grid whose every cell starts as open air a source can take; tests carve solids into it. */
    private static LightGrid air(int sx, int sy, int sz) {
        LightGrid g = new LightGrid(0, 0, 0, sx, sy, sz, 0, 0, 0, sx - 1, sy - 1, sz - 1);
        for (int x = 0; x < sx; x++)
            for (int y = 0; y < sy; y++)
                for (int z = 0; z < sz; z++)
                    g.set(x, y, z, 0, LightGrid.OPEN | LightGrid.ON_OK, 0);
        return g;
    }

    private static void solid(LightGrid g, int x, int y, int z) {
        g.set(x, y, z, 15, LightGrid.FLUSH_OK, 0);
    }

    /** Marks every open cell with a solid cell below it as spawnable (a floor cell). */
    private static void floors(LightGrid g) {
        for (int i = 0; i < g.size(); i++) {
            if (!g.open(i)) continue;
            int below = g.index(g.x(i), g.y(i) - 1, g.z(i));
            if (below >= 0 && !g.open(below)) g.set(g.x(i), g.y(i), g.z(i), 0, g.flags(i) | LightGrid.SPAWN, g.light(i));
        }
    }

    /** A 1x1 tunnel of {@code n} cells along X, closed by stone on every side. */
    private static LightGrid corridor(int n) {
        LightGrid g = air(n + 2, 3, 3);
        for (int x = 0; x < n + 2; x++)
            for (int y = 0; y < 3; y++)
                for (int z = 0; z < 3; z++)
                    if (x == 0 || x == n + 1 || y != 1 || z != 1) solid(g, x, y, z);
        return g;
    }

    private static void assertAllLit(LightGrid g, BitSet targets, LightCover.Result r, int lum, int target) {
        byte[] lit = LightCover.predictedLight(g, r.sources(), lum);
        for (int i = targets.nextSetBit(0); i >= 0; i = targets.nextSetBit(i + 1)) {
            if (r.uncoverableCells().contains(BlockPos3i.of(g.x(i), g.y(i), g.z(i)))) continue;
            assertTrue(lit[i] >= target, "dark target at " + g.x(i) + "," + g.y(i) + "," + g.z(i) + " level " + lit[i]);
        }
    }

    @Test
    void corridorNeedsTheKnownMinimum() {
        // a torch lights 2*(14-1)+1 = 27 cells of a straight tunnel; 100 cells need ceil(100/27) = 4
        LightGrid g = corridor(100);
        BitSet t = g.targets(Side.BOTH, false, 1);
        assertEquals(100, t.cardinality());
        LightCover.Result r = LightCover.solve(g, t, g.candidates(Side.BOTH, Mount.ON), TORCH, 1);
        assertEquals(4, r.sources().size(), "sources " + r.sources());
        assertEquals(0, r.uncoverable());
        assertEquals(4, r.lowerBound());
        assertAllLit(g, t, r, TORCH, 1);
    }

    @Test
    void higherTargetShortensReach() {
        // target 8 leaves a reach of 6: 13 cells per torch, 100 cells need 8
        LightGrid g = corridor(100);
        BitSet t = g.targets(Side.BOTH, false, 8);
        LightCover.Result r = LightCover.solve(g, t, g.candidates(Side.BOTH, Mount.ON), TORCH, 8);
        assertEquals(8, r.sources().size());
        assertAllLit(g, t, r, TORCH, 8);
    }

    @Test
    void floorBeatsASquareGridAndNearsTheIdealTiling() {
        // an open floor 60x60 under a ceiling 2 high: a square grid needs spacing 13 for reach 13, ceil(60/13)^2 = 25;
        // diamonds tile the plane about twice as densely, and the best diamond tiling of this floor is the reference
        int n = 60;
        LightGrid g = air(n, 4, n);
        for (int x = 0; x < n; x++)
            for (int z = 0; z < n; z++) {
                solid(g, x, 0, z);
                solid(g, x, 3, z);
            }
        floors(g);
        BitSet t = g.targets(Side.BOTH, true, 1);
        assertEquals(n * n, t.cardinality());
        BitSet cand = (BitSet) t.clone();
        LightCover.Result r = LightCover.solve(g, t, cand, TORCH, 1);
        assertEquals(0, r.uncoverable());
        assertAllLit(g, t, r, TORCH, 1);
        int tiling = bestDiamondTiling(n, TORCH - 1);
        assertEquals(17, tiling);
        assertTrue(r.sources().size() < 25, "no better than a square grid: " + r.sources().size());
        assertTrue(r.sources().size() <= tiling * 1.25, r.sources().size() + " sources against a tiling of " + tiling);
        assertTrue(r.lowerBound() <= r.sources().size());
    }

    /**
     * Fewest sources of the diamond lattice (radius {@code reach}, vectors (r, r+1) and (r+1, -r)) that light an
     * {@code n x n} floor, over every offset, with sources outside the floor moved onto its edge.
     */
    private static int bestDiamondTiling(int n, int reach) {
        int best = Integer.MAX_VALUE;
        for (int ox = 0; ox < 2 * reach + 2; ox++)
            for (int oz = 0; oz < 2 * reach + 2; oz++) {
                java.util.Set<Long> placed = new java.util.HashSet<>();
                for (int a = -10; a <= 10; a++)
                    for (int b = -10; b <= 10; b++) {
                        int x = ox + a * reach + b * (reach + 1), z = oz + a * (reach + 1) - b * reach;
                        int dx = Math.max(0, Math.max(-x, x - (n - 1))), dz = Math.max(0, Math.max(-z, z - (n - 1)));
                        if (dx + dz <= reach)
                            placed.add(((long) Math.max(0, Math.min(n - 1, x)) << 32) | Math.max(0, Math.min(n - 1, z)));
                    }
                boolean all = true;
                for (int x = 0; x < n && all; x++)
                    for (int z = 0; z < n && all; z++) {
                        boolean lit = false;
                        for (long p : placed)
                            if (Math.abs((int) (p >> 32) - x) + Math.abs((int) p - z) <= reach) { lit = true; break; }
                        all = lit;
                    }
                if (all) best = Math.min(best, placed.size());
            }
        return best;
    }

    @Test
    void movingApartKeepsCoverageAndWidensSpacing() {
        int n = 60;
        LightGrid g = air(n, 4, n);
        for (int x = 0; x < n; x++)
            for (int z = 0; z < n; z++) {
                solid(g, x, 0, z);
                solid(g, x, 3, z);
            }
        floors(g);
        BitSet t = g.targets(Side.BOTH, true, 1);
        BitSet cand = (BitSet) t.clone();
        LightCover.Result plain = LightCover.solve(g, t, cand, TORCH, 1, false);
        LightCover.Result spread = LightCover.solve(g, t, cand, TORCH, 1);
        assertEquals(plain.sources().size(), spread.sources().size(), "moving never adds or drops a source");
        assertAllLit(g, t, spread, TORCH, 1);
        assertTrue(spacing(spread.sources()) >= spacing(plain.sources()),
            "closest pair " + spacing(spread.sources()) + " against " + spacing(plain.sources()));
    }

    /** Smallest taxicab distance between two sources. */
    private static int spacing(List<BlockPos3i> s) {
        int best = Integer.MAX_VALUE;
        for (int a = 0; a < s.size(); a++)
            for (int b = a + 1; b < s.size(); b++) {
                BlockPos3i p = s.get(a), q = s.get(b);
                best = Math.min(best, Math.abs(p.getX() - q.getX()) + Math.abs(p.getY() - q.getY()) + Math.abs(p.getZ() - q.getZ()));
            }
        return best;
    }

    /** A hollow sphere shell of radius {@code r} (cells whose centre is within r+0.5 and not within r-0.5). */
    private static LightGrid hollowSphere(int r) {
        int s = 2 * r + 9, c = s / 2;
        LightGrid g = air(s, s, s);
        for (int x = 0; x < s; x++)
            for (int y = 0; y < s; y++)
                for (int z = 0; z < s; z++) {
                    double d = Math.sqrt((x - c) * (x - c) + (y - c) * (y - c) + (z - c) * (z - c));
                    if (d <= r + 0.5 && d > r - 0.5) solid(g, x, y, z);
                }
        return g;
    }

    /** Open cells on {@code side} that touch the build. */
    private static BitSet surface(LightGrid g, Side side) {
        BitSet all = g.targets(side, false, 1), out = new BitSet();
        int[] nb = new int[6];
        for (int i = all.nextSetBit(0); i >= 0; i = all.nextSetBit(i + 1)) {
            int k = g.neighbours(i, nb);
            for (int j = 0; j < k; j++) if (!g.open(nb[j])) { out.set(i); break; }
        }
        return out;
    }

    @Test
    void hollowSphereSplitsInsideFromOutsideAndConvexCostsMore() {
        // radius 8: the open interior (15 across) is within a torch's reach, so light crossing it lights the far side
        int radius = 8;
        LightGrid g = hollowSphere(radius);
        int c = (2 * radius + 9) / 2;
        assertEquals(LightGrid.SIDE_IN, g.sides()[g.index(c, c, c)]);
        assertEquals(LightGrid.SIDE_OUT, g.sides()[g.index(0, 0, 0)]);

        // sources stand on the surface (a torch needs a face), as the platform's placement check gives
        BitSet in = surface(g, Side.INSIDE), out = surface(g, Side.OUTSIDE);
        LightCover.Result rin = LightCover.solve(g, in, (BitSet) in.clone(), TORCH, 1);
        LightCover.Result rout = LightCover.solve(g, out, (BitSet) out.clone(), TORCH, 1);
        assertEquals(0, rin.uncoverable());
        assertEquals(0, rout.uncoverable());
        assertAllLit(g, in, rin, TORCH, 1);
        assertAllLit(g, out, rout, TORCH, 1);
        // light crosses the open interior but cannot wrap around the outside: one source lights more inside, though the
        // inside surface is smaller, and the outside needs more sources
        assertTrue(rin.bestCover() > rout.bestCover(), "one source lights " + rin.bestCover() + " inside, "
            + rout.bestCover() + " outside");
        assertTrue(rout.sources().size() > rin.sources().size(), "outside " + rout.sources().size() + "/"
            + out.cardinality() + " inside " + rin.sources().size() + "/" + in.cardinality());
        for (BlockPos3i p : rin.sources())
            assertEquals(LightGrid.SIDE_IN, g.sides()[g.index(p.getX(), p.getY(), p.getZ())]);
    }

    @Test
    void flushSourcesSitInTheShell() {
        LightGrid g = hollowSphere(10);
        BitSet in = surface(g, Side.INSIDE);
        LightCover.Result r = LightCover.solve(g, in, g.candidates(Side.INSIDE, Mount.FLUSH), 15, 1);
        assertEquals(0, r.uncoverable());
        assertAllLit(g, in, r, 15, 1);
        for (BlockPos3i p : r.sources()) assertFalse(g.open(g.index(p.getX(), p.getY(), p.getZ())));
    }

    @Test
    void sealedPocketIsReportedNotSkipped() {
        // a closed 1-cell pocket inside stone: no candidate on the outside reaches it
        LightGrid g = air(7, 7, 7);
        for (int x = 2; x <= 4; x++)
            for (int y = 2; y <= 4; y++)
                for (int z = 2; z <= 4; z++)
                    if (x != 3 || y != 3 || z != 3) solid(g, x, y, z);
        BitSet t = g.targets(Side.BOTH, false, 1);
        LightCover.Result r = LightCover.solve(g, t, g.candidates(Side.OUTSIDE, Mount.ON), TORCH, 1);
        assertEquals(1, r.uncoverable());
        assertEquals(java.util.Arrays.asList(BlockPos3i.of(3, 3, 3)), r.uncoverableCells());
    }

    @Test
    void blockedFaceStopsLightWhereDistanceWouldNot() {
        // a 20-cell tunnel with a face blocked (a slab-like seam) between x=10 and x=11: one torch reaches it all by
        // distance, but light cannot cross the seam
        LightGrid g = corridor(20);
        BitSet t = g.targets(Side.BOTH, false, 1);
        assertEquals(1, LightCover.solve(g, t, g.candidates(Side.BOTH, Mount.ON), TORCH, 1).sources().size());
        g.blockFace(10, 1, 1, 0);
        LightCover.Result r = LightCover.solve(g, t, g.candidates(Side.BOTH, Mount.ON), TORCH, 1);
        assertEquals(2, r.sources().size());
        assertAllLit(g, t, r, TORCH, 1);
    }

    @Test
    void opacityCostsMoreThanOnePerStep() {
        // light entering a cell of opacity 3 loses 3: at 13 next to it, it is 10 inside and 9 past it
        LightGrid g = corridor(20);
        g.set(3, 1, 1, 3, LightGrid.OPEN, 0);
        byte[] lit = LightCover.predictedLight(g, java.util.Arrays.asList(BlockPos3i.of(1, 1, 1)), TORCH);
        assertEquals(13, lit[g.index(2, 1, 1)]);
        assertEquals(10, lit[g.index(3, 1, 1)]);
        assertEquals(9, lit[g.index(4, 1, 1)]);
        assertEquals(0, lit[g.index(2, 0, 1)], "stone stays dark");
    }

    @Test
    void openAirFallsByTaxicabDistance() {
        LightGrid g = air(31, 31, 31);
        byte[] lit = LightCover.predictedLight(g, java.util.Arrays.asList(BlockPos3i.of(15, 15, 15)), TORCH);
        for (int[] o : new int[][]{{3, 0, 0}, {2, 2, 2}, {5, 4, 4}, {7, 7, 0}})
            assertEquals(TORCH - (o[0] + o[1] + o[2]), lit[g.index(15 + o[0], 15 + o[1], 15 + o[2])]);
        assertEquals(0, lit[g.index(15 + 7, 15 + 7, 15)], "14 steps away is dark");
    }

    @Test
    void existingLightLeavesCellsOut() {
        LightGrid g = corridor(10);
        for (int x = 1; x <= 5; x++) g.set(x, 1, 1, 0, LightGrid.OPEN | LightGrid.ON_OK, 4);
        assertEquals(5, g.targets(Side.BOTH, false, 1).cardinality());
        assertEquals(10, g.targets(Side.BOTH, false, 5).cardinality());
    }

    @Test
    void noSourceCanBeDropped() {
        LightGrid g = hollowSphere(12);
        BitSet in = surface(g, Side.INSIDE);
        LightCover.Result r = LightCover.solve(g, in, g.candidates(Side.INSIDE, Mount.ON), TORCH, 1);
        for (BlockPos3i drop : r.sources()) {
            List<BlockPos3i> rest = r.sources().stream().filter(p -> !p.equals(drop)).collect(java.util.stream.Collectors.toList());
            byte[] lit = LightCover.predictedLight(g, rest, TORCH);
            boolean dark = false;
            for (int i = in.nextSetBit(0); i >= 0 && !dark; i = in.nextSetBit(i + 1)) dark = lit[i] < 1;
            assertTrue(dark, "source " + drop + " was not needed");
        }
    }

    @Test
    void sameInputSameResult() {
        LightGrid a = hollowSphere(9), b = hollowSphere(9);
        LightCover.Result ra = LightCover.solve(a, surface(a, Side.BOTH), a.candidates(Side.BOTH, Mount.ON), TORCH, 1);
        LightCover.Result rb = LightCover.solve(b, surface(b, Side.BOTH), b.candidates(Side.BOTH, Mount.ON), TORCH, 1);
        assertEquals(ra, rb);
    }

    @Test
    void sphereSurfaceSplitsIntoConvexOutsideAndConcaveInside() {
        LightGrid g = hollowSphere(8);
        byte[] none = new byte[g.size()];
        SurfaceEvenness.Report out = SurfaceEvenness.measure(g, surface(g, Side.OUTSIDE), none);
        SurfaceEvenness.Report in = SurfaceEvenness.measure(g, surface(g, Side.INSIDE), none);
        assertTrue(out.convex().cells() > out.concave().cells() * 4, "outside " + out);
        assertTrue(in.concave().cells() > in.convex().cells() * 4, "inside " + in);
    }
}
