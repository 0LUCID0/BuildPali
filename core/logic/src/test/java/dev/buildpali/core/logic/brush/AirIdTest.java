package dev.buildpali.core.logic.brush;

import dev.buildpali.api.world.Block;
import dev.buildpali.api.world.BlockPos3i;
import dev.buildpali.api.world.impl.SimpleBlock;
import org.junit.jupiter.api.Test;

import java.util.HashMap;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

/** Brushes tested {@code id.contains("air")}, which took every *_stairs block for air. */
class AirIdTest {

    @Test
    void onlyTheThreeAirsAreAir() {
        assertTrue(Block.isAirId("minecraft:air"));
        assertTrue(Block.isAirId("minecraft:cave_air"));
        assertTrue(Block.isAirId("minecraft:void_air"));
        assertTrue(Block.isAirId("air"));
        assertTrue(Block.isAirId(null));
        assertFalse(Block.isAirId("minecraft:oak_stairs"));
        assertFalse(Block.isAirId("minecraft:stone_brick_stairs[facing=north]"));
        assertFalse(Block.isAirId("minecraft:stone"));
    }

    @Test
    void theFillBrushLeavesStairsAlone() {
        final Map<BlockPos3i, Block> world = new HashMap<BlockPos3i, Block>();
        world.put(BlockPos3i.of(0, 0, 0), new SimpleBlock("minecraft:oak_stairs"));
        BrushTool.BrushContext ctx = new BrushTool.BrushContext() {
            @Override public String getPlayerId() { return "test"; }
            @Override public BlockPos3i getTargetPos() { return BlockPos3i.of(0, 0, 0); }
            @Override public RayTraceResult.Direction getHitFace() { return RayTraceResult.Direction.UP; }
            @Override public boolean isPrimaryAction() { return true; }
            @Override public void setBlock(BlockPos3i pos, Block block) { world.put(pos, block); }
            @Override public void setBlock(BlockPos3i pos) { }
            @Override public Block getBlock(BlockPos3i pos) { Block b = world.get(pos); return b != null ? b : new SimpleBlock("minecraft:air"); }
            @Override public boolean isWithinBounds(BlockPos3i pos) { return true; }
            @Override public void sendMessage(String message) { }
        };
        new FillBrush(0, new SimpleBlock("minecraft:dirt"), 1).apply(ctx);
        assertEquals("minecraft:oak_stairs", world.get(BlockPos3i.of(0, 0, 0)).getId());
        assertEquals("minecraft:dirt", world.get(BlockPos3i.of(0, -1, 0)).getId());
    }
}
