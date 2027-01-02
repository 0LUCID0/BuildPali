package dev.buildpali.core.logic.brush;

import dev.buildpali.api.world.Block;
import dev.buildpali.api.world.BlockPos3i;
import dev.buildpali.api.world.impl.SimpleBlock;
import org.junit.jupiter.api.Test;

import java.util.HashMap;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

/** Morph, erode and fillgaps on a cube of stone in a small fake world. */
class MorphBrushTest {

    private final Map<BlockPos3i, Block> world = new HashMap<BlockPos3i, Block>();

    private BrushTool.BrushContext at(final BlockPos3i target) {
        return new BrushTool.BrushContext() {
            @Override public String getPlayerId() { return "test"; }
            @Override public BlockPos3i getTargetPos() { return target; }
            @Override public RayTraceResult.Direction getHitFace() { return RayTraceResult.Direction.UP; }
            @Override public boolean isPrimaryAction() { return true; }
            @Override public void setBlock(BlockPos3i pos, Block block) {
                if (block == null) world.remove(pos); else world.put(pos, block);
            }
            @Override public void setBlock(BlockPos3i pos) { }
            @Override public Block getBlock(BlockPos3i pos) {
                Block b = world.get(pos);
                return b != null ? b : new SimpleBlock("minecraft:air");
            }
            @Override public boolean isWithinBounds(BlockPos3i pos) { return true; }
            @Override public void sendMessage(String message) { }
        };
    }

    private void cube(int from, int to) {
        for (int x = from; x <= to; x++) for (int y = from; y <= to; y++) for (int z = from; z <= to; z++) {
            world.put(BlockPos3i.of(x, y, z), new SimpleBlock("minecraft:stone"));
        }
    }

    private boolean stone(int x, int y, int z) {
        Block b = world.get(BlockPos3i.of(x, y, z));
        return b != null && "minecraft:stone".equals(b.getId());
    }

    @Test
    void fillGapsFillsTheInsideCornerAndLeavesFlatFacesFlat() {
        // a floor (y 0) and a wall standing on it (x 0): the air along their inside edges
        // touches two solid faces
        for (int x = -3; x <= 3; x++) for (int z = -3; z <= 3; z++) world.put(BlockPos3i.of(x, 0, z), new SimpleBlock("minecraft:stone"));
        for (int y = 1; y <= 3; y++) for (int z = -3; z <= 3; z++) world.put(BlockPos3i.of(0, y, z), new SimpleBlock("minecraft:stone"));
        MorphBrush.fillGaps(6).apply(at(BlockPos3i.of(0, 1, 0)));
        assertTrue(stone(1, 1, 0) && stone(-1, 1, 0), "both inside edges filled");
        assertFalse(stone(2, 1, 0), "one pass: only the cells touching both");
        assertFalse(stone(1, 4, 0), "the wall's flat side stays flat");

        // on a convex cube no air cell touches two faces: fillgaps leaves it as it is
        world.clear();
        cube(-2, 2);
        MorphBrush.fillGaps(6).apply(at(BlockPos3i.of(0, 0, 0)));
        assertEquals(125, world.size());
    }

    @Test
    void erodeRoundsTheCornersOffLikeMelt() {
        cube(-2, 2);
        MorphBrush.erode(6).apply(at(BlockPos3i.of(0, 0, 0)));
        assertFalse(stone(2, 2, 2), "corner (3 open faces) gone");
        assertFalse(stone(2, 2, 0), "edge (2 open faces) gone");
        assertTrue(stone(2, 0, 0), "face middle (1 open face) kept");
        assertTrue(stone(0, 0, 0), "inside kept");
    }

    @Test
    void morphWithNoPassesChangesNothing() {
        cube(-1, 1);
        Map<BlockPos3i, Block> before = new HashMap<BlockPos3i, Block>(world);
        new MorphBrush(4, 2, 0, 5, 0).apply(at(BlockPos3i.of(0, 0, 0)));
        assertEquals(before, world);
    }

    @Test
    void morePassesErodeMore() {
        cube(-3, 3);
        MorphBrush one = new MorphBrush(8, 3, 1, 6, 0);
        MorphBrush three = new MorphBrush(8, 3, 3, 6, 0);
        one.apply(at(BlockPos3i.of(0, 0, 0)));
        int afterOne = world.size();
        world.clear();
        cube(-3, 3);
        three.apply(at(BlockPos3i.of(0, 0, 0)));
        assertTrue(world.size() < afterOne, "3 passes " + world.size() + " < 1 pass " + afterOne);
    }
}
