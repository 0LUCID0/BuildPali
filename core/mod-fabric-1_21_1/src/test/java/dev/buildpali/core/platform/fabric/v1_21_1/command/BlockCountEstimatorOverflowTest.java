package dev.buildpali.core.platform.fabric.v1_21_1.command;

import dev.buildpali.api.world.BlockPos3i;
import dev.buildpali.core.platform.fabric.v1_21_1.world.FabricBlockImpl;
import org.junit.jupiter.api.Test;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Verifies 64-bit overflow safety in {@link BlockCountEstimator} and property-aware equality in {@link FabricBlockImpl}.
 */
class BlockCountEstimatorOverflowTest {

    @Test
    void largeSelectionDoesNotWrapToNegative() {
        // 2048 * 256 * 4096 = 2,147,483,648 (2^31) — previously wrapped to -2,147,483,648 in 32-bit int
        BlockPos3i p1 = BlockPos3i.of(0, -64, 0);
        BlockPos3i p2 = BlockPos3i.of(2047, 191, 4095);

        assertEquals(2_147_483_648L, BlockCountEstimator.estimateLong("set stone", p1, p2));
        assertEquals(Integer.MAX_VALUE, BlockCountEstimator.estimate("set stone", p1, p2));
        assertTrue(BlockCountEstimator.estimateLong("faces stone", p1, p2) > 0L);
        assertTrue(BlockCountEstimator.estimateLong("walls stone", p1, p2) > 0L);
        assertTrue(BlockCountEstimator.estimateLong("floor stone", p1, p2) > 0L);
        assertEquals(8_000_000_000L, BlockCountEstimator.estimateLong("cuboid stone 2000 2000 2000", null, null));
    }

    @Test
    void fabricBlockImplEqualsDistinguishesProperties() {
        FabricBlockImpl north = new FabricBlockImpl("minecraft:oak_stairs", Map.of("facing", "north"));
        FabricBlockImpl south = new FabricBlockImpl("minecraft:oak_stairs", Map.of("facing", "south"));
        FabricBlockImpl northCopy = new FabricBlockImpl("minecraft:oak_stairs", Map.of("facing", "north"));

        assertNotEquals(north, south);
        assertEquals(north, northCopy);
        assertEquals(north.hashCode(), northCopy.hashCode());
    }
}
