package dev.buildpali.core.logic.edit.pattern;
import dev.buildpali.api.identity.Player;
import dev.buildpali.api.io.WorldAccess;
import dev.buildpali.api.region.Region;
import java.util.Map;


import dev.buildpali.api.edit.pattern.Pattern;
import dev.buildpali.api.edit.pattern.PatternContext;
import dev.buildpali.api.world.Block;
import dev.buildpali.api.world.BlockPos3i;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.Collections;
import java.util.Random;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Unit tests for SingleBlockPattern.
 */
class SingleBlockPatternTest {

    private Pattern pattern;
    private Block testBlock;
    private PatternContext mockContext;

    @BeforeEach
    void setUp() {
        // Create a mock block
        testBlock = new Block() {
            @Override
            public String getId() { return "test:block"; }
            @Override
            public Map<String, String> getProperties() { return Collections.emptyMap(); }
            @Override
            public Block withProperty(String name, String value) { return this; }
            @Override
            public String toString() { return "TestBlock"; }
        };

        // Create pattern with test block
        pattern = new SingleBlockPattern(testBlock);

        // Create mock context
        mockContext = new PatternContext() {
            @Override
            public WorldAccess getWorld() { return null; }

            @Override
            public Region getRegion() { return null; }

            @Override
            public Player getPlayer() { return null; }

            @Override
            public Random getRandom() { return new Random(0); }

            @Override
            public Map<String, Object> getParameters() { return Collections.emptyMap(); }
        };
    }

    @Test
    void testPatternReturnsCorrectBlock() {
        BlockPos3i pos = new BlockPos3i(0, 0, 0);
        Block result = pattern.apply(mockContext, pos, testBlock);
        assertNotNull(result, "Pattern should return a block");
        assertEquals(testBlock, result, "Pattern should return the same block");
    }

    @Test
    void testPatternConsistency() {
        BlockPos3i pos = new BlockPos3i(0, 0, 0);
        // Apply pattern multiple times
        Block result1 = pattern.apply(mockContext, pos, testBlock);
        Block result2 = pattern.apply(mockContext, pos, testBlock);

        assertEquals(result1, result2, "Pattern should return consistent results");
    }
}
