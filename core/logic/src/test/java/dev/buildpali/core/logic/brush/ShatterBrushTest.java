package dev.buildpali.core.logic.brush;

import dev.buildpali.api.world.Block;
import dev.buildpali.api.world.BlockPos3i;
import dev.buildpali.api.world.impl.SimpleBlock;
import dev.buildpali.core.logic.edit.pattern.PatternParser;
import org.junit.jupiter.api.Test;

import java.util.HashMap;
import java.util.Map;
import java.util.Random;

import static org.junit.jupiter.api.Assertions.*;

/** FastAsyncWorldEdit's shatter brush: cracks between fragments. */
class ShatterBrushTest {

    @Test
    void theCrackIsThePlaneBetweenTwoCentres() {
        double[][] two = {{0, 0, 0}, {10, 0, 0}};
        assertTrue(ShatterBrush.onCrack(two, 5.2, 3, -2));    // near x = 5
        assertFalse(ShatterBrush.onCrack(two, 2, 0, 0));
        assertFalse(ShatterBrush.onCrack(two, 8, 5, 1));
    }

    @Test
    void aSolidBallCracksButStaysMostlyWholeAndAirStaysAir() {
        final Map<BlockPos3i, Block> world = new HashMap<BlockPos3i, Block>();
        for (int x = -4; x <= 4; x++) for (int y = -4; y <= 0; y++) for (int z = -4; z <= 4; z++)
            world.put(BlockPos3i.of(x, y, z), new SimpleBlock("minecraft:stone"));
        final int[] set = {0};
        BrushTool.BrushContext ctx = new BrushTool.BrushContext() {
            @Override public String getPlayerId() { return "test"; }
            @Override public BlockPos3i getTargetPos() { return BlockPos3i.of(0, 0, 0); }
            @Override public RayTraceResult.Direction getHitFace() { return RayTraceResult.Direction.UP; }
            @Override public boolean isPrimaryAction() { return true; }
            @Override public void setBlock(BlockPos3i pos, Block block) { world.put(pos, block); set[0]++; }
            @Override public void setBlock(BlockPos3i pos) { }
            @Override public Block getBlock(BlockPos3i pos) { Block b = world.get(pos); return b != null ? b : new SimpleBlock("minecraft:air"); }
            @Override public boolean isWithinBounds(BlockPos3i pos) { return true; }
            @Override public void sendMessage(String message) { }
        };
        new ShatterBrush(4, PatternParser.parse("air", n -> new SimpleBlock("minecraft:" + n)), 6, new Random(7)).apply(ctx);
        int stone = 0;
        for (Block b : world.values()) if (b.getId().equals("minecraft:stone")) stone++;
        assertTrue(set[0] > 0, "no cracks");
        assertTrue(stone > 405 / 2, "too much cracked: " + stone + " stone left of 405");
        assertNull(world.get(BlockPos3i.of(0, 3, 0)), "air above the ground was written");
    }
}
