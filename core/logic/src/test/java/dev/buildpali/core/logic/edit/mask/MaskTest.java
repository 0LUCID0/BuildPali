package dev.buildpali.core.logic.edit.mask;

import dev.buildpali.api.world.BlockPos3i;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.DisplayName;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Unit tests for the Mask system.
 */
class MaskTest {

    // ========================================================================
    // Mask Interface Tests
    // ========================================================================

    @Test
    @DisplayName("ALLOW_ALL passes everything")
    void testAllowAll() {
        assertTrue(Mask.ALLOW_ALL.test(BlockPos3i.of(0, 0, 0), "minecraft:stone"));
        assertTrue(Mask.ALLOW_ALL.test(BlockPos3i.of(100, 64, -200), "minecraft:air"));
    }

    @Test
    @DisplayName("DENY_ALL rejects everything")
    void testDenyAll() {
        assertFalse(Mask.DENY_ALL.test(BlockPos3i.of(0, 0, 0), "minecraft:stone"));
        assertFalse(Mask.DENY_ALL.test(BlockPos3i.of(100, 64, -200), "minecraft:air"));
    }

    @Test
    @DisplayName("AIR_ONLY matches air variants")
    void testAirOnly() {
        assertTrue(Mask.AIR_ONLY.test(BlockPos3i.of(0, 64, 0), "minecraft:air"));
        assertTrue(Mask.AIR_ONLY.test(BlockPos3i.of(0, 64, 0), "air"));
        assertTrue(Mask.AIR_ONLY.test(BlockPos3i.of(0, 64, 0), "minecraft:cave_air"));
        assertTrue(Mask.AIR_ONLY.test(BlockPos3i.of(0, 64, 0), "minecraft:void_air"));

        assertFalse(Mask.AIR_ONLY.test(BlockPos3i.of(0, 64, 0), "minecraft:stone"));
    }

    @Test
    @DisplayName("NON_AIR matches non-air blocks")
    void testNonAir() {
        assertTrue(Mask.NON_AIR.test(BlockPos3i.of(0, 64, 0), "minecraft:stone"));
        assertTrue(Mask.NON_AIR.test(BlockPos3i.of(0, 64, 0), "minecraft:dirt"));

        assertFalse(Mask.NON_AIR.test(BlockPos3i.of(0, 64, 0), "minecraft:air"));
        assertFalse(Mask.NON_AIR.test(BlockPos3i.of(0, 64, 0), "minecraft:cave_air"));
    }

    @Test
    @DisplayName("Mask AND operation")
    void testMaskAnd() {
        Mask heightMask = Masks.aboveY(64);
        Mask blockMask = new BlockMask("stone");
        Mask combined = heightMask.and(blockMask);

        // Above 64 AND stone
        assertTrue(combined.test(BlockPos3i.of(0, 100, 0), "minecraft:stone"));

        // Above 64 but not stone
        assertFalse(combined.test(BlockPos3i.of(0, 100, 0), "minecraft:dirt"));

        // Stone but not above 64
        assertFalse(combined.test(BlockPos3i.of(0, 50, 0), "minecraft:stone"));
    }

    @Test
    @DisplayName("Mask OR operation")
    void testMaskOr() {
        Mask stoneMask = new BlockMask("stone");
        Mask dirtMask = new BlockMask("dirt");
        Mask combined = stoneMask.or(dirtMask);

        assertTrue(combined.test(BlockPos3i.of(0, 64, 0), "minecraft:stone"));
        assertTrue(combined.test(BlockPos3i.of(0, 64, 0), "minecraft:dirt"));
        assertFalse(combined.test(BlockPos3i.of(0, 64, 0), "minecraft:grass_block"));
    }

    @Test
    @DisplayName("Mask NOT operation")
    void testMaskNegate() {
        Mask airMask = Mask.AIR_ONLY;
        Mask notAir = airMask.negate();

        assertTrue(notAir.test(BlockPos3i.of(0, 64, 0), "minecraft:stone"));
        assertFalse(notAir.test(BlockPos3i.of(0, 64, 0), "minecraft:air"));
    }

    // ========================================================================
    // BlockMask Tests
    // ========================================================================

    @Test
    @DisplayName("BlockMask matches specified blocks")
    void testBlockMask() {
        BlockMask mask = new BlockMask("stone", "dirt", "grass_block");

        assertTrue(mask.test(BlockPos3i.of(0, 64, 0), "minecraft:stone"));
        assertTrue(mask.test(BlockPos3i.of(0, 64, 0), "minecraft:dirt"));
        assertTrue(mask.test(BlockPos3i.of(0, 64, 0), "minecraft:grass_block"));

        assertFalse(mask.test(BlockPos3i.of(0, 64, 0), "minecraft:sand"));
        assertFalse(mask.test(BlockPos3i.of(0, 64, 0), "minecraft:air"));
    }

    @Test
    @DisplayName("BlockMask normalizes IDs")
    void testBlockMaskNormalization() {
        BlockMask mask = new BlockMask("stone"); // No namespace

        // Should match both with and without namespace
        assertTrue(mask.test(BlockPos3i.of(0, 64, 0), "minecraft:stone"));
        assertTrue(mask.test(BlockPos3i.of(0, 64, 0), "stone"));
    }

    @Test
    @DisplayName("BlockMask fromString parses comma-separated list")
    void testBlockMaskFromString() {
        BlockMask mask = BlockMask.fromString("stone,dirt,sand");

        assertTrue(mask.test(BlockPos3i.of(0, 64, 0), "minecraft:stone"));
        assertTrue(mask.test(BlockPos3i.of(0, 64, 0), "minecraft:dirt"));
        assertTrue(mask.test(BlockPos3i.of(0, 64, 0), "minecraft:sand"));
        assertFalse(mask.test(BlockPos3i.of(0, 64, 0), "minecraft:gravel"));
    }

    // ========================================================================
    // Height Mask Tests
    // ========================================================================

    @Test
    @DisplayName("BoundedHeightMask filters by Y range")
    void testHeightRange() {
        Mask mask = Masks.heightRange(64, 128);

        assertTrue(mask.test(BlockPos3i.of(0, 64, 0), "minecraft:stone"));
        assertTrue(mask.test(BlockPos3i.of(0, 100, 0), "minecraft:stone"));
        assertTrue(mask.test(BlockPos3i.of(0, 128, 0), "minecraft:stone"));

        assertFalse(mask.test(BlockPos3i.of(0, 63, 0), "minecraft:stone"));
        assertFalse(mask.test(BlockPos3i.of(0, 129, 0), "minecraft:stone"));
    }

    @Test
    @DisplayName("aboveY mask filters correctly")
    void testAboveY() {
        Mask mask = Masks.aboveY(64);

        assertTrue(mask.test(BlockPos3i.of(0, 65, 0), "minecraft:stone"));
        assertTrue(mask.test(BlockPos3i.of(0, 100, 0), "minecraft:stone"));

        assertFalse(mask.test(BlockPos3i.of(0, 64, 0), "minecraft:stone"));
        assertFalse(mask.test(BlockPos3i.of(0, 50, 0), "minecraft:stone"));
    }

    @Test
    @DisplayName("belowY mask filters correctly")
    void testBelowY() {
        Mask mask = Masks.belowY(64);

        assertTrue(mask.test(BlockPos3i.of(0, 63, 0), "minecraft:stone"));
        assertTrue(mask.test(BlockPos3i.of(0, 0, 0), "minecraft:stone"));

        assertFalse(mask.test(BlockPos3i.of(0, 64, 0), "minecraft:stone"));
        assertFalse(mask.test(BlockPos3i.of(0, 100, 0), "minecraft:stone"));
    }

    // ========================================================================
    // Region Mask Tests
    // ========================================================================

    @Test
    @DisplayName("Bounding box mask filters by region")
    void testBoundingBox() {
        Mask mask = Masks.boundingBox(
            BlockPos3i.of(0, 60, 0),
            BlockPos3i.of(10, 70, 10)
        );

        assertTrue(mask.test(BlockPos3i.of(5, 65, 5), "minecraft:stone"));
        assertTrue(mask.test(BlockPos3i.of(0, 60, 0), "minecraft:stone"));
        assertTrue(mask.test(BlockPos3i.of(10, 70, 10), "minecraft:stone"));

        assertFalse(mask.test(BlockPos3i.of(-1, 65, 5), "minecraft:stone"));
        assertFalse(mask.test(BlockPos3i.of(5, 59, 5), "minecraft:stone"));
        assertFalse(mask.test(BlockPos3i.of(11, 65, 5), "minecraft:stone"));
    }

    @Test
    @DisplayName("Sphere mask filters by radius")
    void testSphereMask() {
        Mask mask = Masks.sphere(BlockPos3i.of(0, 64, 0), 5);

        // Center
        assertTrue(mask.test(BlockPos3i.of(0, 64, 0), "minecraft:stone"));

        // Within radius
        assertTrue(mask.test(BlockPos3i.of(3, 64, 3), "minecraft:stone"));

        // At edge
        assertTrue(mask.test(BlockPos3i.of(5, 64, 0), "minecraft:stone"));

        // Outside
        assertFalse(mask.test(BlockPos3i.of(6, 64, 0), "minecraft:stone"));
        assertFalse(mask.test(BlockPos3i.of(4, 64, 4), "minecraft:stone")); // sqrt(32) > 5
    }

    // ========================================================================
    // MaskParser Tests
    // ========================================================================

    @Test
    @DisplayName("Parser handles simple block mask")
    void testParseSimpleBlock() {
        Mask mask = MaskParser.parse("stone");

        assertTrue(mask.test(BlockPos3i.of(0, 64, 0), "minecraft:stone"));
        assertFalse(mask.test(BlockPos3i.of(0, 64, 0), "minecraft:dirt"));
    }

    @Test
    @DisplayName("Parser handles comma-separated blocks")
    void testParseBlockList() {
        Mask mask = MaskParser.parse("stone,dirt,sand");

        assertTrue(mask.test(BlockPos3i.of(0, 64, 0), "minecraft:stone"));
        assertTrue(mask.test(BlockPos3i.of(0, 64, 0), "minecraft:dirt"));
        assertTrue(mask.test(BlockPos3i.of(0, 64, 0), "minecraft:sand"));
        assertFalse(mask.test(BlockPos3i.of(0, 64, 0), "minecraft:gravel"));
    }

    @Test
    @DisplayName("Parser handles negation")
    void testParseNegation() {
        Mask mask = MaskParser.parse("!air");

        assertTrue(mask.test(BlockPos3i.of(0, 64, 0), "minecraft:stone"));
        assertFalse(mask.test(BlockPos3i.of(0, 64, 0), "minecraft:air"));
    }

    @Test
    @DisplayName("Parser handles special masks")
    void testParseSpecialMasks() {
        Mask solidMask = MaskParser.parse("#solid");
        assertTrue(solidMask.test(BlockPos3i.of(0, 64, 0), "minecraft:stone"));
        assertFalse(solidMask.test(BlockPos3i.of(0, 64, 0), "minecraft:air"));

        Mask oreMask = MaskParser.parse("#ore");
        assertTrue(oreMask.test(BlockPos3i.of(0, 64, 0), "minecraft:iron_ore"));
        assertTrue(oreMask.test(BlockPos3i.of(0, 64, 0), "minecraft:diamond_ore"));
        assertFalse(oreMask.test(BlockPos3i.of(0, 64, 0), "minecraft:stone"));

        Mask woodMask = MaskParser.parse("#wood");
        assertTrue(woodMask.test(BlockPos3i.of(0, 64, 0), "minecraft:oak_log"));
        assertFalse(woodMask.test(BlockPos3i.of(0, 64, 0), "minecraft:stone"));

        Mask leavesMask = MaskParser.parse("#leaves");
        assertTrue(leavesMask.test(BlockPos3i.of(0, 64, 0), "minecraft:oak_leaves"));
        assertFalse(leavesMask.test(BlockPos3i.of(0, 64, 0), "minecraft:stone"));
    }

    @Test
    @DisplayName("DynamicTagMask queries platform tags when available")
    void testDynamicTagMaskWithPlatform() {
        dev.buildpali.core.logic.edit.PlatformBlockInfo mockInfo = new dev.buildpali.core.logic.edit.PlatformBlockInfo() {
            @Override public boolean blockExists(String b) { return true; }
            @Override public boolean tagExists(String t) { return "c:ores".equals(t); }
            @Override public boolean inTag(String b, String t) { return "c:ores".equals(t) && "create:zinc_ore".equals(b); }
            @Override public java.util.List<String> tagBlocks(String t) { return java.util.Collections.singletonList("create:zinc_ore"); }
            @Override public boolean isSolid(String b) { return true; }
            @Override public java.util.List<java.util.Map<String, String>> allStates(String b) { return java.util.Collections.emptyList(); }
            @Override public boolean biomeExists(String b) { return true; }
        };
        dev.buildpali.core.logic.edit.PlatformBlockInfo.install(mockInfo);
        try {
            Mask oreMask = MaskParser.parse("#ore");
            assertTrue(oreMask.test(BlockPos3i.of(0, 64, 0), "create:zinc_ore"));
            assertFalse(oreMask.test(BlockPos3i.of(0, 64, 0), "minecraft:stone"));
        } finally {
            dev.buildpali.core.logic.edit.PlatformBlockInfo.install(null);
        }
    }

    @Test
    @DisplayName("Parser handles height expressions")
    void testParseHeight() {
        Mask above = MaskParser.parse("y>64");
        assertTrue(above.test(BlockPos3i.of(0, 65, 0), "minecraft:stone"));
        assertFalse(above.test(BlockPos3i.of(0, 64, 0), "minecraft:stone"));

        Mask below = MaskParser.parse("y<64");
        assertTrue(below.test(BlockPos3i.of(0, 63, 0), "minecraft:stone"));
        assertFalse(below.test(BlockPos3i.of(0, 64, 0), "minecraft:stone"));

        Mask range = MaskParser.parse("y=64..128");
        assertTrue(range.test(BlockPos3i.of(0, 64, 0), "minecraft:stone"));
        assertTrue(range.test(BlockPos3i.of(0, 100, 0), "minecraft:stone"));
        assertTrue(range.test(BlockPos3i.of(0, 128, 0), "minecraft:stone"));
        assertFalse(range.test(BlockPos3i.of(0, 63, 0), "minecraft:stone"));
    }

    @Test
    @DisplayName("Parser handles AND operator")
    void testParseAnd() {
        Mask mask = MaskParser.parse("stone & y>64");

        assertTrue(mask.test(BlockPos3i.of(0, 100, 0), "minecraft:stone"));
        assertFalse(mask.test(BlockPos3i.of(0, 50, 0), "minecraft:stone"));
        assertFalse(mask.test(BlockPos3i.of(0, 100, 0), "minecraft:dirt"));
    }

    @Test
    @DisplayName("Parser handles OR operator")
    void testParseOr() {
        Mask mask = MaskParser.parse("stone | dirt");

        assertTrue(mask.test(BlockPos3i.of(0, 64, 0), "minecraft:stone"));
        assertTrue(mask.test(BlockPos3i.of(0, 64, 0), "minecraft:dirt"));
        assertFalse(mask.test(BlockPos3i.of(0, 64, 0), "minecraft:sand"));
    }

    @Test
    @DisplayName("Parser handles complex expressions")
    void testParseComplex() {
        // (!air) AND (y>64)
        Mask mask = MaskParser.parse("!air & y>64");

        assertTrue(mask.test(BlockPos3i.of(0, 100, 0), "minecraft:stone"));
        assertFalse(mask.test(BlockPos3i.of(0, 100, 0), "minecraft:air"));
        assertFalse(mask.test(BlockPos3i.of(0, 50, 0), "minecraft:stone"));
    }

    @Test
    @DisplayName("Parser handles empty/null input")
    void testParseEmpty() {
        Mask empty = MaskParser.parse("");
        Mask nullMask = MaskParser.parse(null);

        assertTrue(empty.test(BlockPos3i.of(0, 64, 0), "minecraft:stone"));
        assertTrue(nullMask.test(BlockPos3i.of(0, 64, 0), "minecraft:stone"));
    }

    @Test
    @DisplayName("Parser isValid checks expression validity")
    void testIsValid() {
        assertTrue(MaskParser.isValid("stone"));
        assertTrue(MaskParser.isValid("!air"));
        assertTrue(MaskParser.isValid("#solid"));
        assertTrue(MaskParser.isValid("y>64"));
        assertTrue(MaskParser.isValid("stone & y>64"));

        assertFalse(MaskParser.isValid("#unknownkeyword"));
    }

    // ========================================================================
    // Integration Example
    // ========================================================================

    @Test
    @DisplayName("Integration: Mask with queue.setBlock pattern")
    void testIntegrationPattern() {
        // Simulate the usage pattern described in the requirements
        Mask mask = MaskParser.parse("!air & y>60");

        // Simulated selection iteration
        int affectedCount = 0;
        BlockPos3i[] positions = {
            BlockPos3i.of(0, 50, 0),  // Below 60 - skip
            BlockPos3i.of(0, 65, 0),  // Above 60, stone - affect
            BlockPos3i.of(0, 70, 0),  // Above 60, air - skip
            BlockPos3i.of(0, 80, 0),  // Above 60, dirt - affect
        };
        String[] blocks = {
            "minecraft:stone",
            "minecraft:stone",
            "minecraft:air",
            "minecraft:dirt"
        };

        for (int i = 0; i < positions.length; i++) {
            if (mask.test(positions[i], blocks[i])) {
                // queue.setBlock(positions[i], newBlock);
                affectedCount++;
            }
        }

        assertEquals(2, affectedCount);
    }
}

