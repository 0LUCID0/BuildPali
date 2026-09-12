package dev.buildpali.core.logic.brush;

import dev.buildpali.api.world.Block;
import dev.buildpali.api.world.BlockPos3i;
import dev.buildpali.api.world.impl.SimpleBlock;
import org.junit.jupiter.api.Test;

import java.util.HashMap;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

/** The gravity brush used to only say it ran; its blocks now fall. */
class GravityBrushTest {

    private final Map<BlockPos3i, Block> world = new HashMap<BlockPos3i, Block>();

    private BrushTool.BrushContext at(final BlockPos3i target) {
        return new BrushTool.BrushContext() {
            @Override public String getPlayerId() { return "test"; }
            @Override public BlockPos3i getTargetPos() { return target; }
            @Override public RayTraceResult.Direction getHitFace() { return RayTraceResult.Direction.UP; }
            @Override public boolean isPrimaryAction() { return true; }
            @Override public void setBlock(BlockPos3i pos, Block block) { if (block == null) world.remove(pos); else world.put(pos, block); }
            @Override public void setBlock(BlockPos3i pos) { }
            @Override public Block getBlock(BlockPos3i pos) { Block b = world.get(pos); return b != null ? b : new SimpleBlock("minecraft:air"); }
            @Override public boolean isWithinBounds(BlockPos3i pos) { return true; }
            @Override public void sendMessage(String message) { }
        };
    }

    private String id(int x, int y, int z) {
        Block b = world.get(BlockPos3i.of(x, y, z));
        return b == null ? "air" : b.getId();
    }

    @Test
    void floatingBlocksSettleInOrderOntoTheBottom() {
        world.put(BlockPos3i.of(0, 0, 0), new SimpleBlock("minecraft:stone"));    // ground
        world.put(BlockPos3i.of(0, 3, 0), new SimpleBlock("minecraft:sand"));
        world.put(BlockPos3i.of(0, 5, 0), new SimpleBlock("minecraft:gold_block"));
        new GravityBrush(3).apply(at(BlockPos3i.of(0, 3, 0)));   // column y 0..6
        assertEquals("minecraft:stone", id(0, 0, 0));
        assertEquals("minecraft:sand", id(0, 1, 0), "sand landed on the stone");
        assertEquals("minecraft:gold_block", id(0, 2, 0), "gold on the sand, order kept");
        assertEquals("air", id(0, 3, 0));
        assertEquals("air", id(0, 5, 0));
    }

    @Test
    void settledColumnsStayPut() {
        for (int y = 0; y <= 2; y++) world.put(BlockPos3i.of(1, y, 1), new SimpleBlock("minecraft:dirt"));
        Map<BlockPos3i, Block> before = new HashMap<BlockPos3i, Block>(world);
        new GravityBrush(2).apply(at(BlockPos3i.of(1, 2, 1)));
        assertEquals(before, world);
    }
}
