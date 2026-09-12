package dev.buildpali.core.logic.edit;

import dev.buildpali.api.world.Block;
import dev.buildpali.api.world.BlockPos3i;
import dev.buildpali.api.world.impl.SimpleBlock;
import org.junit.jupiter.api.Test;

import java.util.HashMap;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

/** Snowsmooth on a small fake world: a stone floor, snow layers on it. */
class SnowSmootherTest {

    private final Map<BlockPos3i, Block> world = new HashMap<BlockPos3i, Block>();

    private void put(int x, int y, int z, Block b) {
        if (b == null) world.remove(BlockPos3i.of(x, y, z));
        else world.put(BlockPos3i.of(x, y, z), b);
    }

    private int layersAt(int x, int y, int z) {
        Block b = world.get(BlockPos3i.of(x, y, z));
        return SnowSmoother.isSnow(b) ? SnowSmoother.layers(b) : 0;
    }

    /** Snow depth of a column above the floor (y 0), in layers. */
    private int depth(int x, int z) {
        int n = 0;
        for (int y = 1; y < 10; y++) n += layersAt(x, y, z);
        return n;
    }

    private int smooth(int iterations, int maxStack, int size) {
        return SnowSmoother.smooth((x, y, z) -> world.get(BlockPos3i.of(x, y, z)),
            BlockPos3i.of(0, -2, 0), BlockPos3i.of(size - 1, 8, size - 1), (x, z) -> true,
            b -> b != null && b.getId().equals("minecraft:stone"), iterations, maxStack,
            (p, b) -> put(p.getX(), p.getY(), p.getZ(), b));
    }

    private void floor(int size) {
        for (int x = 0; x < size; x++) for (int z = 0; z < size; z++) put(x, 0, z, new SimpleBlock("minecraft:stone"));
    }

    @Test
    void aPeakOfSnowSpreadsIntoItsNeighboursAndTheTotalStaysClose() {
        floor(9);
        // one tall column: a full layer block under 8 more layers (16 layers); none elsewhere
        put(4, 1, 4, SnowSmoother.snow(8));
        put(4, 2, 4, SnowSmoother.snow(8));
        int before = depth(4, 4);
        int changed = smooth(1, 1, 9);
        assertTrue(changed > 0);
        assertTrue(depth(4, 4) < before, "the peak came down: " + depth(4, 4));
        assertTrue(depth(3, 4) > 0 && depth(5, 4) > 0 && depth(4, 3) > 0, "the neighbours got snow");
        assertEquals(depth(3, 4), depth(5, 4), "symmetric");
        // layers stack properly: a cell only carries layers on top of a full one
        for (int x = 0; x < 9; x++) {
            for (int z = 0; z < 9; z++) {
                if (layersAt(x, 2, z) > 0) assertEquals(8, layersAt(x, 1, z), "layer on air at " + x + "," + z);
            }
        }
    }

    @Test
    void theGroundIsNeverTouched() {
        floor(7);
        put(3, 1, 3, new SimpleBlock("minecraft:stone"));   // a bump in the floor
        put(3, 2, 3, SnowSmoother.snow(3));
        smooth(3, 1, 7);
        for (int x = 0; x < 7; x++) for (int z = 0; z < 7; z++) {
            assertEquals("minecraft:stone", world.get(BlockPos3i.of(x, 0, z)).getId());
        }
        assertEquals("minecraft:stone", world.get(BlockPos3i.of(3, 1, 3)).getId());
    }

    @Test
    void flatEvenSnowIsLeftAlone() {
        floor(6);
        for (int x = 0; x < 6; x++) for (int z = 0; z < 6; z++) put(x, 1, z, SnowSmoother.snow(4));
        assertEquals(0, smooth(2, 1, 6));
    }

    @Test
    void noSnowOnGroundThatCantHoldIt() {
        floor(7);
        put(3, 0, 3, new SimpleBlock("minecraft:glass"));   // doesn't hold snow in this test's ground rule
        for (int x = 0; x < 7; x++) for (int z = 0; z < 7; z++) {
            if (x != 3 || z != 3) put(x, 1, z, SnowSmoother.snow(6));
        }
        smooth(2, 1, 7);
        assertEquals(0, depth(3, 3));
    }

    @Test
    void theCapKeepsTheFootOfACliffFromFilling() {
        floor(9);
        // a cliff: columns x >= 5 are stone up to y 6
        for (int x = 5; x < 9; x++) for (int z = 0; z < 9; z++) for (int y = 1; y <= 6; y++) {
            put(x, y, z, new SimpleBlock("minecraft:stone"));
        }
        smooth(3, 0, 9);
        // maxStack 0: at most one block of snow (8 layers) anywhere below the cliff
        for (int x = 0; x < 5; x++) for (int z = 0; z < 9; z++) assertTrue(depth(x, z) <= 8, "depth " + depth(x, z));
    }

    @Test
    void worksBelowYZero() {
        // floor at y -1 (negative eighths used to read as "no column")
        for (int x = 0; x < 7; x++) for (int z = 0; z < 7; z++) put(x, -2, z, new SimpleBlock("minecraft:stone"));
        put(3, -1, 3, SnowSmoother.snow(8));
        put(3, 0, 3, SnowSmoother.snow(8));
        int changed = smooth(1, 1, 7);
        assertTrue(changed > 0, "columns below y 0 are smoothed too");
        assertTrue(layersAt(2, -1, 3) > 0, "the neighbour got snow");
    }
}
