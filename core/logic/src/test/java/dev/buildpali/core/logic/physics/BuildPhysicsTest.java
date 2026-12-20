package dev.buildpali.core.logic.physics;

import dev.buildpali.api.shape.Shape;
import dev.buildpali.api.world.BlockPos3i;
import dev.buildpali.core.logic.physics.PhysicsGrid.CellFacts;
import dev.buildpali.core.logic.shape.DomeShape;
import dev.buildpali.core.logic.shape.SphereShape;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Checks the build physics checks on fixed shapes: walking over a dome, closed and leaking shells, bowls, and sand.
 *
 * <p>Parts:
 * <ul>
 *   <li>walk: a full-block dome by slope angle, slab and stair runs, one-block and two-block walls;</li>
 *   <li>water: a hollow sphere closed, with one block missing, an edge-only corner, an open-top bowl;</li>
 *   <li>gravity: sand over air, a sand column over air, sand on stone and on the ground below the box.</li>
 * </ul>
 */
class BuildPhysicsTest {

    /** A grid that holds exactly the shape's blocks, with {@code pad} blocks of air around them. */
    private static PhysicsGrid grid(Shape shape, int pad, CellFacts facts) {
        int[] e = {Integer.MAX_VALUE, Integer.MAX_VALUE, Integer.MAX_VALUE, Integer.MIN_VALUE, Integer.MIN_VALUE, Integer.MIN_VALUE};
        List<BlockPos3i> cells = shape.generatePositions().collect(java.util.stream.Collectors.toList());
        for (BlockPos3i p : cells) {
            e[0] = Math.min(e[0], p.getX()); e[1] = Math.min(e[1], p.getY()); e[2] = Math.min(e[2], p.getZ());
            e[3] = Math.max(e[3], p.getX()); e[4] = Math.max(e[4], p.getY()); e[5] = Math.max(e[5], p.getZ());
        }
        PhysicsGrid g = new PhysicsGrid(e[0] - pad, e[1] - pad, e[2] - pad, e[3] + pad, e[4] + pad, e[5] + pad);
        for (BlockPos3i p : cells) g.set(p.getX(), p.getY(), p.getZ(), facts);
        return g;
    }

    // ---- walk ------------------------------------------------------------------------------------------------

    @Test
    void domeIsWalkableOnTopNeedsJumpsMidwayAndIsBlockedAtTheEquator() {
        // a full-block dome of radius 10: along a radius the top heights are 10,10,10,10,9,9,8,7,6,5,3
        PhysicsGrid g = grid(new DomeShape(10, false), 0, CellFacts.FULL);
        List<WalkCheck.Step> steps = new ArrayList<>();
        WalkCheck.Result r = WalkCheck.run(g, steps::add);
        assertEquals(r.total(), steps.size());
        assertEquals(1.0, r.fraction(WalkCheck.Kind.WALK) + r.fraction(WalkCheck.Kind.JUMP)
            + r.fraction(WalkCheck.Kind.BLOCKED), 1e-9);

        // the profile along +X, outward from the top: walk on top, jumps on the slope, blocked at the last step
        StringBuilder profile = new StringBuilder();
        for (int x = 0; x < 10; x++) {
            final int fx = x;
            WalkCheck.Step s = steps.stream()
                .filter(t -> t.z() == 0 && t.side() == 0 && t.x() == fx).findFirst().get();
            profile.append(s.kind().name().charAt(0));
        }
        assertEquals("WWWJWJJJJB", profile.toString());

        // over the whole dome: never blocked where the slope is under 45 degrees (one block per column at most),
        // and the blocked steps all sit below the height where the dome turns 45 degrees (10.5 sin 45 = 7.4)
        double reach = 10.5;
        for (WalkCheck.Step s : steps) {
            double slope = Math.toDegrees(Math.asin(Math.min(1, (Math.hypot(s.x(), s.z()) + 0.5) / reach)));
            if (slope < 45) assertNotEquals(WalkCheck.Kind.BLOCKED, s.kind(), "at " + s.x() + "," + s.z());
        }
        assertTrue(r.blocked() > 0 && r.blockedRange()[1] < 7, "blocked only low on the dome: " + r + " y " + r.blockedRange()[0] + ".." + r.blockedRange()[1] + " jumps y " + r.jumpRange()[0] + ".." + r.jumpRange()[1]);
        assertTrue(r.walk() > r.blocked() && r.jump() > r.blocked(), r.toString());
    }


    @Test
    void halfBlockStepsAreWalked() {
        // a run rising half a block per column: slab, block, slab on block, ...
        PhysicsGrid g = new PhysicsGrid(0, 0, 0, 7, 4, 0);
        for (int x = 0; x < 8; x++) {
            int full = x / 2;
            for (int y = 0; y < full; y++) g.set(x, y, 0, CellFacts.FULL);
            if (x % 2 == 1) g.set(x, full, 0, CellFacts.flat(0.5));
            else if (full == 0) g.set(x, 0, 0, CellFacts.flat(0.5));
        }
        WalkCheck.Result r = WalkCheck.run(g);
        assertEquals(7, r.total());
        assertEquals(7, r.walk(), "every half-block rise is walked: " + r);
    }

    @Test
    void stairsAreWalkedFromTheLowSideButAFullBlockIsAJump() {
        // facing +X: the low half is toward -X (west), side index 1
        CellFacts stair = new CellFacts(1, new double[]{1, 0.5, 1, 1}, false, false, false);
        PhysicsGrid g = new PhysicsGrid(0, 0, 0, 1, 1, 1);
        g.set(0, 0, 0, CellFacts.FULL);           // floor at height 1
        g.set(1, 1, 0, stair);                    // stair on top of the next column: low half at 1.5, top at 2
        g.set(1, 0, 0, CellFacts.FULL);
        g.set(0, 0, 1, CellFacts.FULL);
        g.set(1, 1, 1, CellFacts.FULL);           // a full block in the same place: a one-block rise
        g.set(1, 0, 1, CellFacts.FULL);
        List<WalkCheck.Step> steps = new ArrayList<>();
        WalkCheck.run(g, steps::add);
        assertEquals(WalkCheck.Kind.WALK, at(steps, 1, 0).kind());
        assertEquals(WalkCheck.Kind.JUMP, at(steps, 1, 1).kind());
    }

    private static WalkCheck.Step at(List<WalkCheck.Step> steps, int x, int z) {
        return steps.stream().filter(s -> s.x() == x && s.z() == z && s.y() == 1).findFirst().get();
    }

    @Test
    void oneBlockIsAJumpAndTwoBlocksAreBlocked() {
        PhysicsGrid g = new PhysicsGrid(0, 0, 0, 2, 3, 0);
        g.set(0, 0, 0, CellFacts.FULL);
        g.set(1, 0, 0, CellFacts.FULL);
        g.set(1, 1, 0, CellFacts.FULL);
        for (int y = 0; y <= 3; y++) g.set(2, y, 0, CellFacts.FULL);
        WalkCheck.Result r = WalkCheck.run(g);
        assertEquals(2, r.total());
        assertEquals(1, r.jump());
        assertEquals(1, r.blocked());
        // a fence (1.5) cannot be jumped either
        PhysicsGrid f = new PhysicsGrid(0, 0, 0, 1, 0, 0);
        f.set(0, 0, 0, CellFacts.flat(0.0001));
        f.set(1, 0, 0, CellFacts.flat(1.5));
        assertEquals(1, WalkCheck.run(f).blocked());
    }

    // ---- water -----------------------------------------------------------------------------------------------

    @Test
    void hollowSphereHoldsWater() {
        PhysicsGrid g = grid(new SphereShape(6, true), 0, CellFacts.FULL);
        WaterCheck.Result r = WaterCheck.closed(g, new int[]{0, 0, 0});
        assertEquals(WaterCheck.Status.CHECKED, r.status());
        assertFalse(r.leaks());
        assertEquals(0, r.openings());
        assertTrue(r.filled() > 500, "the inside was filled: " + r.filled());
    }

    @Test
    void sphereWithOneBlockMissingLeaksThere() {
        PhysicsGrid g = grid(new SphereShape(6, true), 1, CellFacts.FULL);
        g.set(6, 0, 0, CellFacts.AIR);   // the shell block on the +X axis
        WaterCheck.Result r = WaterCheck.closed(g, new int[]{0, 0, 0});
        assertTrue(r.leaks());
        assertEquals(1, r.openings(), "one hole, one opening");
        assertArrayEquals(new int[]{6, 0, 0}, r.openingSamples().get(0));
    }

    @Test
    void blocksMeetingOnlyAlongAnEdgeStillHoldWater() {
        // a sealed 5x5x5 room with one corner cut diagonally: the block at (3,y,3) meets the walls (2,y,4) and
        // (4,y,2) only along edges. Water moves face to face, never diagonally, so the cut corner is still tight.
        PhysicsGrid edge = room();
        for (int y = 1; y <= 3; y++) {
            edge.set(4, y, 4, CellFacts.AIR);   // the corner column
            edge.set(3, y, 4, CellFacts.AIR);   // its -X neighbour on the south wall
            edge.set(4, y, 3, CellFacts.AIR);   // its -Z neighbour on the east wall
            edge.set(3, y, 3, CellFacts.FULL);  // the diagonal block
        }
        assertFalse(WaterCheck.closed(edge, new int[]{2, 2, 2}).leaks());
        // a diagonal gap one face wide does leak
        edge.set(3, 2, 3, CellFacts.AIR);
        assertTrue(WaterCheck.closed(edge, new int[]{2, 2, 2}).leaks());
    }

    @Test
    void aShellDrawnAsTwoHeightmapsLeaksOnItsSteepSides() {
        // only the top and bottom block of each column of a ball, as a heightmap tool draws it: near the equator a
        // column covers several heights and the blocks between top and bottom are missing
        int radius = 6;
        PhysicsGrid g = new PhysicsGrid(-radius - 1, -radius - 1, -radius - 1, radius + 1, radius + 1, radius + 1);
        java.util.Map<Long, int[]> span = new java.util.HashMap<>();
        new SphereShape(radius, false).generatePositions().forEach(p -> span.merge(
            ((long) p.getX() << 32) ^ (p.getZ() & 0xffffffffL), new int[]{p.getX(), p.getZ(), p.getY(), p.getY()},
            (a, b) -> new int[]{a[0], a[1], Math.min(a[2], b[2]), Math.max(a[3], b[3])}));
        for (int[] c : span.values()) {
            g.set(c[0], c[2], c[1], CellFacts.FULL);
            g.set(c[0], c[3], c[1], CellFacts.FULL);
        }
        WaterCheck.Result heightmap = WaterCheck.closed(g, new int[]{0, 0, 0});
        assertTrue(heightmap.leaks());
        assertTrue(heightmap.openings() > 0);
        // the shell rule of the shapes (solid blocks with an outside face neighbour) is closed at the same size
        assertFalse(WaterCheck.closed(grid(new SphereShape(radius, true), 1, CellFacts.FULL), new int[]{0, 0, 0}).leaks());
    }

    private static PhysicsGrid room() {
        PhysicsGrid g = new PhysicsGrid(0, 0, 0, 4, 4, 4);
        for (int x = 0; x <= 4; x++) for (int y = 0; y <= 4; y++) for (int z = 0; z <= 4; z++) {
            if (x == 0 || x == 4 || y == 0 || y == 4 || z == 0 || z == 4) g.set(x, y, z, CellFacts.FULL);
        }
        return g;
    }

    @Test
    void openBowlHoldsWaterUpToItsRimButIsNotClosed() {
        PhysicsGrid g = room();
        for (int x = 1; x <= 3; x++) for (int z = 1; z <= 3; z++) g.set(x, 4, z, CellFacts.AIR);  // no lid
        WaterCheck.Result closed = WaterCheck.closed(g, new int[]{2, 2, 2});
        assertTrue(closed.leaks());
        assertEquals(9, closed.openings(), "the open top is the opening");
        WaterCheck.Result bowl = WaterCheck.bowl(g, new int[]{2, 1, 2}, 4);
        assertFalse(bowl.leaks(), "water does not climb out over the rim");
        assertEquals(36, bowl.filled());

        g.set(4, 2, 2, CellFacts.AIR);   // a hole in the side below the water line
        WaterCheck.Result holed = WaterCheck.bowl(g, new int[]{2, 1, 2}, 4);
        assertTrue(holed.leaks());
        assertEquals(1, holed.openings());
        assertArrayEquals(new int[]{4, 2, 2}, holed.openingSamples().get(0));
        // the same hole above the water line does not matter
        assertFalse(WaterCheck.bowl(g, new int[]{2, 1, 2}, 1).leaks());
    }

    @Test
    void startInsideABlockIsReported() {
        PhysicsGrid g = room();
        assertEquals(WaterCheck.Status.START_BLOCKED, WaterCheck.closed(g, new int[]{0, 0, 0}).status());
        assertEquals(WaterCheck.Status.START_OUTSIDE, WaterCheck.closed(g, new int[]{9, 0, 0}).status());
    }

    // ---- gravity ---------------------------------------------------------------------------------------------

    @Test
    void sandOverAirFallsAndSandOnStoneStays() {
        CellFacts sand = CellFacts.full(true);
        PhysicsGrid g = new PhysicsGrid(0, 0, 0, 2, 4, 0);
        g.set(0, 2, 0, sand);                                  // one sand block over air
        for (int y = 1; y <= 3; y++) g.set(1, y, 0, sand);    // a sand column over air: 1 falls, 2 follow
        g.set(2, 0, 0, CellFacts.FULL);
        g.set(2, 1, 0, sand);                                  // on stone: stays
        g.set(2, 2, 0, CellFacts.FULL);
        g.set(2, 3, 0, sand);                                  // on stone above sand: stays
        GravityCheck.Result r = GravityCheck.run(g);
        assertEquals(2, r.direct());
        assertEquals(2, r.following());
    }

    @Test
    void theGroundBelowTheBoxHoldsSand() {
        PhysicsGrid g = new PhysicsGrid(0, 0, 0, 1, 0, 0);
        g.set(0, 0, 0, CellFacts.full(true));
        g.set(1, 0, 0, CellFacts.full(true));
        g.setBelow(0, 0, CellFacts.FULL);
        GravityCheck.Result r = GravityCheck.run(g);
        assertEquals(1, r.direct(), "only the sand with air under the box falls");
        assertArrayEquals(new int[]{1, 0, 0}, r.samples().get(0));
    }
}
