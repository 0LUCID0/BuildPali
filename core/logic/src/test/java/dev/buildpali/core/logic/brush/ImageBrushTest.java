package dev.buildpali.core.logic.brush;

import dev.buildpali.api.world.Block;
import dev.buildpali.api.world.BlockPos3i;
import dev.buildpali.api.world.impl.SimpleBlock;
import org.junit.jupiter.api.Test;

import java.util.HashMap;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

/** FastAsyncWorldEdit's image brush: a picture painted onto the ground. */
class ImageBrushTest {

    @Test
    void theGroundTakesThePicturesColoursAndSeeThroughLeavesIt() {
        final Map<BlockPos3i, Block> world = new HashMap<BlockPos3i, Block>();
        for (int x = -3; x <= 3; x++) for (int z = -3; z <= 3; z++) world.put(BlockPos3i.of(x, 0, z), new SimpleBlock("minecraft:grass_block"));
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
        // 3×3 picture: a red column, a blue column, a see-through column
        int[][] argb = new int[3][3];
        for (int y = 0; y < 3; y++) {
            argb[0][y] = 0xFFFF0000;
            argb[1][y] = 0xFF0000FF;
            argb[2][y] = 0x00000000;
        }
        new ImageBrush(1, "test", argb).apply(ctx);
        assertTrue(world.get(BlockPos3i.of(-1, 0, 0)).getId().contains("red"), world.get(BlockPos3i.of(-1, 0, 0)).getId());
        assertTrue(world.get(BlockPos3i.of(0, 0, 0)).getId().contains("blue"), world.get(BlockPos3i.of(0, 0, 0)).getId());
        assertEquals("minecraft:grass_block", world.get(BlockPos3i.of(1, 0, 0)).getId());   // see-through
        assertEquals("minecraft:grass_block", world.get(BlockPos3i.of(2, 0, 0)).getId());   // outside the brush
        assertNull(world.get(BlockPos3i.of(-1, 1, 0)));   // on the ground, not above it
    }
}
