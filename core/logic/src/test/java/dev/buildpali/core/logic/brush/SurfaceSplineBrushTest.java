package dev.buildpali.core.logic.brush;

import dev.buildpali.api.world.Block;
import dev.buildpali.api.world.BlockPos3i;
import dev.buildpali.api.world.impl.SimpleBlock;
import org.junit.jupiter.api.Test;

import java.util.Arrays;
import java.util.HashMap;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;
import dev.buildpali.core.logic.edit.pattern.PatternParser;

/** FastAsyncWorldEdit's surfacespline brush: a path that lies on the ground. */
class SurfaceSplineBrushTest {

    /** Ground at y=5, rising to y=8 for x >= 6. */
    private static final SurfaceSplineBrush.Ground HILL = (x, y, z) ->
        new SimpleBlock(y <= (x >= 6 ? 8 : 5) ? "minecraft:grass_block" : "minecraft:air");

    @Test
    void theSurfaceIsTheNearestSolidBlockWithAirOnIt() {
        assertEquals(Integer.valueOf(5), SurfaceSplineBrush.surfaceNear(HILL, 0, 5, 0));
        assertEquals(Integer.valueOf(5), SurfaceSplineBrush.surfaceNear(HILL, 0, 12, 0));   // down to it
        assertEquals(Integer.valueOf(8), SurfaceSplineBrush.surfaceNear(HILL, 7, 2, 0));    // up to it
        assertNull(SurfaceSplineBrush.surfaceNear((x, y, z) -> new SimpleBlock("minecraft:air"), 0, 5, 0));
    }

    @Test
    void thePathLiesOnTheGroundOverTheStep() {
        Set<BlockPos3i> path = SurfaceSplineBrush.path(
            Arrays.asList(BlockPos3i.of(0, 5, 0), BlockPos3i.of(12, 8, 0)), 0.5, 0, HILL);
        for (int x = 0; x <= 12; x++) {
            int want = x >= 6 ? 8 : 5;
            assertTrue(path.contains(BlockPos3i.of(x, want, 0)), "no path block at x=" + x);
        }
        for (BlockPos3i p : path) assertEquals(p.getX() >= 6 ? 8 : 5, p.getY(), "off the ground at " + p);
    }

    @Test
    void aRadiusWidensThePath() {
        Set<BlockPos3i> path = SurfaceSplineBrush.path(
            Arrays.asList(BlockPos3i.of(0, 5, 0), BlockPos3i.of(4, 5, 0)), 0.5, 1, HILL);
        assertTrue(path.contains(BlockPos3i.of(2, 5, 1)));
        assertTrue(path.contains(BlockPos3i.of(2, 5, -1)));
        assertFalse(path.contains(BlockPos3i.of(2, 5, 2)));
    }

    @Test
    void clicksAddPointsAndClickingTheLastAgainDraws() {
        final Map<BlockPos3i, Block> painted = new HashMap<BlockPos3i, Block>();
        final BlockPos3i[] target = {null};
        BrushTool.BrushContext ctx = new BrushTool.BrushContext() {
            @Override public String getPlayerId() { return "test"; }
            @Override public BlockPos3i getTargetPos() { return target[0]; }
            @Override public RayTraceResult.Direction getHitFace() { return RayTraceResult.Direction.UP; }
            @Override public boolean isPrimaryAction() { return true; }
            @Override public void setBlock(BlockPos3i pos, Block block) { painted.put(pos, block); }
            @Override public void setBlock(BlockPos3i pos) { }
            @Override public Block getBlock(BlockPos3i pos) { return HILL.at(pos.getX(), pos.getY(), pos.getZ()); }
            @Override public boolean isWithinBounds(BlockPos3i pos) { return true; }
            @Override public void sendMessage(String message) { }
        };
        SurfaceSplineBrush brush = new SurfaceSplineBrush(
            PatternParser.parse("dirt_path", n -> new SimpleBlock("minecraft:" + n)), 0, 0.5);
        target[0] = BlockPos3i.of(0, 5, 0);
        brush.apply(ctx);
        target[0] = BlockPos3i.of(10, 8, 0);
        brush.apply(ctx);
        assertTrue(painted.isEmpty(), "nothing is drawn before the last point is clicked again");
        brush.apply(ctx);
        assertEquals("minecraft:dirt_path", painted.get(BlockPos3i.of(3, 5, 0)).getId());
        assertEquals("minecraft:dirt_path", painted.get(BlockPos3i.of(9, 8, 0)).getId());
    }
}
