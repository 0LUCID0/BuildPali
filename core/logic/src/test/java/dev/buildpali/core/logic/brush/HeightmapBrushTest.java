package dev.buildpali.core.logic.brush;

import dev.buildpali.api.world.Block;
import dev.buildpali.api.world.BlockPos3i;
import dev.buildpali.api.world.impl.SimpleBlock;
import org.junit.jupiter.api.Test;

import java.util.HashMap;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

/** The heightmap brush on a grass-over-dirt floor in a small fake world. */
class HeightmapBrushTest {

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

    /** Floor: dirt at y 0..2, grass on top at y 3, x/z -6..6. */
    private void floor() {
        for (int x = -6; x <= 6; x++) for (int z = -6; z <= 6; z++) {
            for (int y = 0; y <= 2; y++) world.put(BlockPos3i.of(x, y, z), new SimpleBlock("minecraft:dirt"));
            world.put(BlockPos3i.of(x, 3, z), new SimpleBlock("minecraft:grass_block"));
        }
    }

    private int top(int x, int z) {
        for (int y = 20; y >= -5; y--) if (world.containsKey(BlockPos3i.of(x, y, z))) return y;
        return Integer.MIN_VALUE;
    }

    private String id(int x, int y, int z) {
        Block b = world.get(BlockPos3i.of(x, y, z));
        return b == null ? "air" : b.getId();
    }

    private static double[][] flat(double v) {
        return new double[][]{{v, v}, {v, v}};
    }

    @Test
    void whiteRaisesByTheIntensityAndTheGrassStaysOnTop() {
        floor();
        new HeightmapBrush(3, "white", flat(1), 4, HeightmapBrush.Mode.RAISE, false).apply(at(BlockPos3i.of(0, 3, 0)));
        assertEquals(7, top(0, 0));
        assertEquals("minecraft:grass_block", id(0, 7, 0));
        assertEquals("minecraft:dirt", id(0, 5, 0), "the rise is the block that was under the grass");
        assertEquals(3, top(5, 0), "outside the disc");
    }

    @Test
    void greyScalesTheRise() {
        floor();
        // left half black, right half white: west of the centre stays, east rises
        double[][] img = {{0, 0}, {1, 1}};
        new HeightmapBrush(3, "half", img, 2, HeightmapBrush.Mode.RAISE, false).apply(at(BlockPos3i.of(0, 3, 0)));
        assertEquals(3, top(-3, 0));
        assertEquals(5, top(3, 0));
    }

    @Test
    void eraseLowersAndKeepsTheGrass() {
        floor();
        new HeightmapBrush(3, "white", flat(1), 2, HeightmapBrush.Mode.ERASE, false).apply(at(BlockPos3i.of(0, 3, 0)));
        assertEquals(1, top(0, 0));
        assertEquals("minecraft:grass_block", id(0, 1, 0));
    }

    @Test
    void flattenNeverGoesAboveTheClickedHeightPlusTheRise() {
        floor();
        world.put(BlockPos3i.of(1, 4, 0), new SimpleBlock("minecraft:stone"));   // a bump already one up
        new HeightmapBrush(3, "white", flat(1), 1, HeightmapBrush.Mode.FLATTEN, false).apply(at(BlockPos3i.of(0, 3, 0)));
        assertEquals(4, top(0, 0), "raised to 3 + 1");
        assertEquals(4, top(1, 0), "the bump was already there: not raised again");
    }

    @Test
    void aQuarterTurnMovesTheImage() {
        HeightmapBrush b = new HeightmapBrush(3, "half", new double[][]{{0, 0}, {1, 1}}, 2, HeightmapBrush.Mode.RAISE, false);
        assertEquals(1.0, b.sample(3, 0, 3, 0));
        assertEquals(0.0, b.sample(-3, 0, 3, 0));
        // turned a quarter: the white half now runs along z, so the south-east corner goes black
        assertEquals(1.0, b.sample(3, 3, 3, 0));
        assertEquals(0.0, b.sample(3, 3, 3, 1));
        assertEquals(1.0, b.sample(3, 3, 3, 4), "four quarter turns: back where it was");
    }
}
