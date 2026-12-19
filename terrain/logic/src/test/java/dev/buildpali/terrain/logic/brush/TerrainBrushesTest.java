package dev.buildpali.terrain.logic.brush;

import dev.buildpali.api.terrain.brush.TerrainBrush;
import dev.buildpali.api.terrain.brush.TerrainBrush.TerrainChange;
import dev.buildpali.api.terrain.brush.TerrainBrush.TerrainChange.ChangeType;
import dev.buildpali.api.world.BlockPos3i;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

/** What each terrain brush does to a height map: direction of change, footprint, and the edge cases they skip. */
class TerrainBrushesTest {
    private static final BlockPos3i CENTER = BlockPos3i.of(0, 64, 0);

    private static TerrainBrush.HeightProvider flat(int y) { return (x, z) -> y; }

    private static List<TerrainChange> run(TerrainBrush b, int radius, double intensity, TerrainBrush.HeightProvider h) {
        List<TerrainChange> out = new ArrayList<TerrainChange>();
        for (TerrainChange c : b.apply(CENTER, radius, intensity, h)) out.add(c);
        return out;
    }

    /** Highest PLACE (or lowest REMOVE - 1) per column: the column's new top. */
    private static Map<Long, Integer> topPlaced(List<TerrainChange> cs) {
        Map<Long, Integer> m = new HashMap<Long, Integer>();
        for (TerrainChange c : cs) {
            if (c.getType() != ChangeType.PLACE) continue;
            long k = ((long) c.getPosition().getX() << 32) | (c.getPosition().getZ() & 0xFFFFFFFFL);
            Integer old = m.get(k);
            if (old == null || c.getPosition().getY() > old) m.put(k, c.getPosition().getY());
        }
        return m;
    }

    @Test
    void raiseAddsBlocksAboveTheSurfaceInsideTheRadius() {
        List<TerrainChange> cs = run(new RaiseBrush(), 3, 1.0, flat(64));
        assertFalse(cs.isEmpty());
        for (TerrainChange c : cs) {
            BlockPos3i p = c.getPosition();
            // A column belongs to the brush when its centre is within radius + 0.5 (3 * 3 + 3).
            assertTrue(p.getX() * p.getX() + p.getZ() * p.getZ() <= 12, "outside the radius: " + p);
            if (c.getType() == ChangeType.PLACE) assertTrue(p.getY() > 64, "placed at or below the surface: " + p);
            else assertEquals(ChangeType.REPLACE, c.getType());
        }
        Map<Long, Integer> tops = topPlaced(cs);
        int centerTop = tops.get(0L), edgeTop = tops.get(3L);   // (0,0) and (0,3)
        assertTrue(centerTop > edgeTop, "the center rises most: " + centerTop + " vs " + edgeTop);
        assertEquals(64 + 5, centerTop, "intensity 1 raises the center by 5");
    }

    @Test
    void raiseTopsEachColumnWithTheTopBlock() {
        List<TerrainChange> cs = run(new RaiseBrush().withTopBlock("minecraft:sand").withFillBlock("minecraft:stone"), 2, 1.0, flat(10));
        Map<Long, Integer> tops = topPlaced(cs);
        for (TerrainChange c : cs) {
            if (c.getType() != ChangeType.PLACE) continue;
            long k = ((long) c.getPosition().getX() << 32) | (c.getPosition().getZ() & 0xFFFFFFFFL);
            boolean top = c.getPosition().getY() == tops.get(k);
            assertEquals(top ? "minecraft:sand" : "minecraft:stone", c.getBlockId(), "at " + c.getPosition());
        }
    }

    @Test
    void lowerRemovesBlocksFromTheTopAndNeverBelowZero() {
        List<TerrainChange> cs = run(new LowerBrush(), 3, 1.0, flat(64));
        assertFalse(cs.isEmpty());
        for (TerrainChange c : cs)
            if (c.getType() == ChangeType.REMOVE) assertTrue(c.getPosition().getY() <= 64 && c.getPosition().getY() > 64 - 6, "removed at " + c.getPosition());

        for (TerrainChange c : run(new LowerBrush(), 3, 1.0, flat(2)))
            assertTrue(c.getPosition().getY() >= 0, "went below zero: " + c.getPosition());
        assertTrue(run(new LowerBrush(), 3, 1.0, flat(0)).isEmpty(), "nothing to lower at y=0");
    }

    @Test
    void brushesSkipColumnsWithoutGround() {
        TerrainBrush.HeightProvider none = flat(-1);
        assertTrue(run(new RaiseBrush(), 3, 1.0, none).isEmpty());
        assertTrue(run(new LowerBrush(), 3, 1.0, none).isEmpty());
        assertTrue(run(new SmoothBrush(), 3, 1.0, none).isEmpty());
        assertTrue(run(new ErodeBrush(), 3, 1.0, none).isEmpty());
    }

    @Test
    void smoothLeavesFlatGroundAloneAndFlattensASpike() {
        assertTrue(run(new SmoothBrush(), 3, 1.0, flat(64)).isEmpty(), "flat ground has nothing to smooth");

        TerrainBrush.HeightProvider spike = (x, z) -> x == 0 && z == 0 ? 74 : 64;
        List<TerrainChange> cs = run(new SmoothBrush(), 3, 1.0, spike);
        int removedAtSpike = 0;
        for (TerrainChange c : cs) {
            BlockPos3i p = c.getPosition();
            if (p.getX() == 0 && p.getZ() == 0 && c.getType() == ChangeType.REMOVE) removedAtSpike++;
        }
        // the 3x3 average around the spike is 64 + 10/9: it comes down to 65
        assertEquals(9, removedAtSpike, "spike lowered from 74 to 65");
    }

    @Test
    void smoothWithZeroIntensityChangesNothing() {
        TerrainBrush.HeightProvider bumpy = (x, z) -> 64 + ((x + z) & 3);
        assertTrue(run(new SmoothBrush(), 3, 0.0, bumpy).isEmpty());
    }

    @Test
    void erodeOnlyTakesTheTopBlockOffStepsTallerThanOne() {
        assertTrue(run(new ErodeBrush(), 4, 1.0, flat(64)).isEmpty(), "flat ground does not erode");

        TerrainBrush.HeightProvider steps = (x, z) -> 64 + 3 * x;   // every column is 3 above its -x neighbor
        for (int i = 0; i < 20; i++) {                                // erosion is random: check the invariant many times
            for (TerrainChange c : run(new ErodeBrush(), 4, 1.0, steps)) {
                BlockPos3i p = c.getPosition();
                int top = steps.getTopBlockY(p.getX(), p.getZ());
                assertTrue(p.getX() * p.getX() + p.getZ() * p.getZ() < 16, "outside the radius: " + p);
                if (c.getType() == ChangeType.REMOVE) assertEquals(top, p.getY(), "removed below the top: " + p);
                else {   // the block under a removed top becomes the new top
                    assertEquals(ChangeType.REPLACE, c.getType());
                    assertEquals(top - 1, p.getY(), "new top not right under the removed block: " + p);
                    assertEquals("minecraft:grass_block", c.getBlockId());
                }
            }
        }
    }
}
