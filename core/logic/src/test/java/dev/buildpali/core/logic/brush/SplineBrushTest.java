package dev.buildpali.core.logic.brush;

import dev.buildpali.api.world.Block;
import dev.buildpali.api.world.BlockPos3i;
import dev.buildpali.api.world.impl.SimpleBlock;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

/** FastAsyncWorldEdit's spline brush: shapes traced from a click, joined by curves through matching points. */
class SplineBrushTest {

    private static SplineBrush.Blocks world(final Map<BlockPos3i, String> blocks) {
        return new SplineBrush.Blocks() {
            @Override
            public Block at(BlockPos3i p) {
                String id = blocks.get(p);
                return new SimpleBlock(id != null ? id : "minecraft:air");
            }
        };
    }

    private static List<BlockPos3i> line(int y, int z, int from, int to) {
        List<BlockPos3i> out = new ArrayList<BlockPos3i>();
        for (int x = from; x <= to; x++) out.add(BlockPos3i.of(x, y, z));
        return out;
    }

    @Test
    void aClickTracesTheBlocksLikeItOneWay() {
        Map<BlockPos3i, String> w = new HashMap<BlockPos3i, String>();
        for (BlockPos3i p : line(0, 0, 0, 4)) w.put(p, "minecraft:white_wool");
        w.put(BlockPos3i.of(0, 1, 0), "minecraft:stone");   // touching, but not like it
        assertEquals(line(0, 0, 0, 4), SplineBrush.trace(world(w), BlockPos3i.of(0, 0, 0), 10), "along the wool, in order");
        assertEquals(line(0, 0, 0, 2), SplineBrush.trace(world(w), BlockPos3i.of(0, 0, 0), 2), "no more than size steps");
        assertEquals(Arrays.asList(BlockPos3i.of(0, 0, 0)), SplineBrush.trace(world(w), BlockPos3i.of(0, 0, 0), 0), "size 0: the point");
        Map<BlockPos3i, String> diagonal = new HashMap<BlockPos3i, String>();
        for (int i = 0; i < 4; i++) diagonal.put(BlockPos3i.of(i, i, 0), "minecraft:white_wool");
        assertEquals(4, SplineBrush.trace(world(diagonal), BlockPos3i.of(0, 0, 0), 10).size(), "a diagonal line is followed too");
    }

    @Test
    void joiningTwoShapesRunsACurveBetweenEachPairOfPoints() {
        List<List<BlockPos3i>> shapes = Arrays.asList(line(0, 0, 0, 4), line(6, 8, 0, 4));
        Set<BlockPos3i> skin = SplineBrush.joins(shapes);
        for (int x = 0; x <= 4; x++) {
            assertTrue(skin.contains(BlockPos3i.of(x, 0, 0)) && skin.contains(BlockPos3i.of(x, 6, 8)), "both ends of curve " + x);
            boolean middle = false;
            for (BlockPos3i p : skin) if (p.getX() == x && p.getZ() == 4 && p.getY() >= 2 && p.getY() <= 4) middle = true;
            assertTrue(middle, "curve " + x + " passes halfway");
        }
        for (BlockPos3i p : skin) assertTrue(p.getX() >= 0 && p.getX() <= 4, "the skin stays between the shapes: " + p);
        Set<BlockPos3i> uneven = SplineBrush.joins(Arrays.asList(line(0, 0, 0, 4), line(6, 8, 0, 1)));
        assertTrue(uneven.contains(BlockPos3i.of(1, 6, 8)) && uneven.contains(BlockPos3i.of(4, 0, 0)),
            "a shorter shape's points spread over the longer one");
    }
}
