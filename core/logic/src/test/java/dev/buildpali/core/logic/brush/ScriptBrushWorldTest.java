package dev.buildpali.core.logic.brush;

import dev.buildpali.api.world.Block;
import dev.buildpali.api.world.BlockPos3i;
import dev.buildpali.api.world.impl.SimpleBlock;
import dev.buildpali.core.logic.edit.pattern.SingleBlockPattern;
import org.junit.jupiter.api.Test;

import java.util.HashMap;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Proves the script brush's is() reads the world around the clicked block, and reads it as it was before the stroke
 * (a block the stroke places does not change what the rest of the stroke sees).
 */
class ScriptBrushWorldTest {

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
        return b == null ? "minecraft:air" : b.getId();
    }

    @Test
    void placesOnlyOnTopOfGrass() {
        // a 5x5 grass floor at y 10, stone floor beside it at x 3..4
        for (int x = -2; x <= 4; x++) {
            for (int z = -2; z <= 2; z++) {
                world.put(BlockPos3i.of(x, 10, z), new SimpleBlock(x >= 3 ? "minecraft:stone" : "minecraft:grass_block"));
            }
        }
        ScriptBrush brush = new ScriptBrush(2, new SingleBlockPattern(new SimpleBlock("minecraft:oak_planks")),
            "is('air') && is('grass_block', 0, -1, 0)");
        brush.apply(at(BlockPos3i.of(0, 10, 0)));
        assertEquals("minecraft:oak_planks", id(0, 11, 0));
        assertEquals("minecraft:oak_planks", id(2, 11, 2));
        assertEquals("minecraft:air", id(0, 12, 0), "the plank placed at y 11 must not count as ground for y 12");
        assertEquals("minecraft:grass_block", id(0, 10, 0), "not air, left alone");
        assertEquals("minecraft:air", id(3, 11, 0), "above stone: brush radius reaches x 2 only anyway");
    }

    @Test
    void readsTheWorldAsItWasBeforeTheStroke() {
        world.put(BlockPos3i.of(0, 0, 0), new SimpleBlock("minecraft:stone"));
        // "place where the block below is stone or planks": evaluated in one loop, y 1 would make y 2 qualify
        ScriptBrush brush = new ScriptBrush(3, new SingleBlockPattern(new SimpleBlock("minecraft:oak_planks")),
            "x == 0 && z == 0 && is('air') && is('stone|oak_planks', 0, -1, 0)");
        brush.apply(at(BlockPos3i.of(0, 0, 0)));
        assertEquals("minecraft:oak_planks", id(0, 1, 0));
        assertEquals("minecraft:air", id(0, 2, 0), "a column would mean the brush read its own writes");
    }

    @Test
    void checkRefusesABadMaskInsideIs() {
        assertNotNull(ScriptBrush.check("is('##')"));
        assertNull(ScriptBrush.check("is('stone', 0, -1, 0)"));
    }
}
