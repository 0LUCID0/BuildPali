package dev.buildpali.core.logic.brush;

import dev.buildpali.api.world.Block;
import dev.buildpali.api.world.BlockPos3i;
import dev.buildpali.api.world.impl.SimpleBlock;
import dev.buildpali.core.logic.edit.paint.BlockPicture;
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
        new ImageBrush(1, "test", argb, BlockPicture.Mixing.NONE, null).apply(ctx);
        assertTrue(world.get(BlockPos3i.of(-1, 0, 0)).getId().contains("red"), world.get(BlockPos3i.of(-1, 0, 0)).getId());
        assertTrue(world.get(BlockPos3i.of(0, 0, 0)).getId().contains("blue"), world.get(BlockPos3i.of(0, 0, 0)).getId());
        assertEquals("minecraft:grass_block", world.get(BlockPos3i.of(1, 0, 0)).getId());   // see-through
        assertEquals("minecraft:grass_block", world.get(BlockPos3i.of(2, 0, 0)).getId());   // outside the brush
        assertNull(world.get(BlockPos3i.of(-1, 1, 0)));   // on the ground, not above it
    }

    @Test
    void thePreviewShowsTheBlocksItPaintsNorthUpAndCutToTheRing() {
        int[][] redThenBlue = {{0xFFFF0000, 0xFF0000FF}};   // red in the north, blue in the south
        ImageBrush brush = new ImageBrush(2, "p", redThenBlue, BlockPicture.Mixing.NONE, null);
        java.util.List<String> rows = brush.preview(null, 64);
        assertEquals(5, rows.size());
        assertEquals("------", rows.get(0).substring(0, 6), "outside the ring");
        java.util.Map<String, Integer> colours = dev.buildpali.core.logic.edit.ImagePalette.colors();
        String red = String.format("%06x", colours.get(dev.buildpali.core.logic.edit.ImagePalette.nearest(255, 0, 0)));
        String blue = String.format("%06x", colours.get(dev.buildpali.core.logic.edit.ImagePalette.nearest(0, 0, 255)));
        assertEquals(red, rows.get(0).substring(12, 18));
        assertEquals(blue, rows.get(4).substring(12, 18));
        assertEquals(3, brush.preview(null, 3).size());
        assertEquals(0, new ImageBrush(2, "p", redThenBlue, BlockPicture.Mixing.NONE, id -> false).preview(null, 64).size());
    }
}
