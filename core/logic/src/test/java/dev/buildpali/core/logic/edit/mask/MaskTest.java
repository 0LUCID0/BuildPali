package dev.buildpali.core.logic.edit.mask;

import dev.buildpali.api.world.BlockPos3i;
import dev.buildpali.api.msg.InputException;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.DisplayName;

import static org.junit.jupiter.api.Assertions.*;
import dev.buildpali.core.logic.edit.PlatformBlockInfo;
import java.util.Collections;
import java.util.List;
import java.util.Map;

/**
 * Unit tests for the Mask system.
 *
 * <p>Parts: interface combinators · block/height/region masks · logic &amp; function parsing ·
 * WorldEdit migration &amp; expr() mask tests
 */
class MaskTest {

    @Test
    void regexMatchesWholeNamespacedIdsAndKeepsItsOwnGrammar() {
        Mask mask = MaskParser.parse("regex('minecraft:(oak|birch)_stairs')");
        assertTrue(mask.test(null, "oak_stairs"));
        assertFalse(mask.test(null, "mod:oak_stairs"));
        assertFalse(mask.test(null, "minecraft:dark_oak_stairs"));
        assertFalse(MaskParser.parse("regex('stone')").test(null, "stone"));
        String nested = "regex('mod:[)a]{1,2}_[a-z]+')&!air";
        assertTrue(MaskParser.parse(nested).test(null, "mod:aa_stone"));
        assertEquals("regex('mod:a''b')", MaskParser.parse("regex('mod:a''b')").toString());
        assertThrows(IllegalArgumentException.class, () -> MaskParser.parse("regex('[')"));
        assertThrows(IllegalArgumentException.class, () -> MaskParser.parse("regex(stone)"));
    }

    @Test
    void convertsFaweIdRegexBeforeMaskOperators() {
        String fawe = "(oak|birch)_stairs";
        String canonical = WorldEditMasks.convert(fawe);
        assertEquals("regex('(minecraft:)?(oak|birch)_stairs')", canonical);
        Mask mask = MaskParser.parse(canonical);
        assertTrue(mask.test(null, "minecraft:birch_stairs"));
        assertFalse(mask.test(null, "mod:oak_stairs"));
        assertTrue(MaskParser.parse(WorldEditMasks.convert(".*_stairs")).test(null, "mod:oak_stairs"));
        assertTrue(MaskParser.parse(WorldEditMasks.convert("mod:a{1,2}_stairs,stone")).test(null, "mod:aa_stairs"));
        assertEquals(canonical, WorldEditMasks.convert(canonical));
    }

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
        Mask heightMask = MaskParser.parse("y(65..)");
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
    @DisplayName("y(65..) passes from 65 up")
    void testAboveY() {
        Mask mask = MaskParser.parse("y(65..)");

        assertTrue(mask.test(BlockPos3i.of(0, 65, 0), "minecraft:stone"));
        assertTrue(mask.test(BlockPos3i.of(0, 100, 0), "minecraft:stone"));

        assertFalse(mask.test(BlockPos3i.of(0, 64, 0), "minecraft:stone"));
        assertFalse(mask.test(BlockPos3i.of(0, 50, 0), "minecraft:stone"));
    }

    @Test
    @DisplayName("y(..63) passes up to 63")
    void testBelowY() {
        Mask mask = MaskParser.parse("y(..63)");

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
        Mask mask = MaskParser.parse("stone|dirt|sand");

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
        Mask solidMask = MaskParser.parse("solid()");
        assertTrue(solidMask.test(BlockPos3i.of(0, 64, 0), "minecraft:stone"));
        assertFalse(solidMask.test(BlockPos3i.of(0, 64, 0), "minecraft:air"));

        Mask oreMask = MaskParser.parse("ores()");
        assertTrue(oreMask.test(BlockPos3i.of(0, 64, 0), "minecraft:iron_ore"));
        assertTrue(oreMask.test(BlockPos3i.of(0, 64, 0), "minecraft:diamond_ore"));
        assertFalse(oreMask.test(BlockPos3i.of(0, 64, 0), "minecraft:stone"));

        Mask woodMask = MaskParser.parse("logs()");
        assertTrue(woodMask.test(BlockPos3i.of(0, 64, 0), "minecraft:oak_log"));
        assertFalse(woodMask.test(BlockPos3i.of(0, 64, 0), "minecraft:stone"));

        Mask leavesMask = MaskParser.parse("leaves()");
        assertTrue(leavesMask.test(BlockPos3i.of(0, 64, 0), "minecraft:oak_leaves"));
        assertFalse(leavesMask.test(BlockPos3i.of(0, 64, 0), "minecraft:stone"));
    }

    @Test
    @DisplayName("DynamicTagMask queries platform tags when available")
    void testDynamicTagMaskWithPlatform() {
        PlatformBlockInfo mockInfo = new PlatformBlockInfo() {
            @Override public boolean blockExists(String b) { return true; }
            @Override public boolean tagExists(String t) { return "c:ores".equals(t); }
            @Override public boolean inTag(String b, String t) { return "c:ores".equals(t) && "create:zinc_ore".equals(b); }
            @Override public List<String> tagBlocks(String t) { return Collections.singletonList("create:zinc_ore"); }
            @Override public boolean isSolid(String b) { return true; }
            @Override public List<Map<String, String>> allStates(String b) { return Collections.emptyList(); }
            @Override public boolean biomeExists(String b) { return true; }
        };
        PlatformBlockInfo.install(mockInfo);
        try {
            Mask oreMask = MaskParser.parse("ores()");
            assertTrue(oreMask.test(BlockPos3i.of(0, 64, 0), "create:zinc_ore"));
            assertFalse(oreMask.test(BlockPos3i.of(0, 64, 0), "minecraft:stone"));
        } finally {
            PlatformBlockInfo.install(null);
        }
    }

    @Test
    @DisplayName("Parser handles height expressions")
    void testParseHeight() {
        Mask above = MaskParser.parse("y(65..)");
        assertTrue(above.test(BlockPos3i.of(0, 65, 0), "minecraft:stone"));
        assertFalse(above.test(BlockPos3i.of(0, 64, 0), "minecraft:stone"));

        Mask below = MaskParser.parse("y(..63)");
        assertTrue(below.test(BlockPos3i.of(0, 63, 0), "minecraft:stone"));
        assertFalse(below.test(BlockPos3i.of(0, 64, 0), "minecraft:stone"));

        Mask range = MaskParser.parse("y(64..128)");
        assertTrue(range.test(BlockPos3i.of(0, 64, 0), "minecraft:stone"));
        assertTrue(range.test(BlockPos3i.of(0, 100, 0), "minecraft:stone"));
        assertTrue(range.test(BlockPos3i.of(0, 128, 0), "minecraft:stone"));
        assertFalse(range.test(BlockPos3i.of(0, 63, 0), "minecraft:stone"));
    }

    @Test
    @DisplayName("Parser handles AND operator")
    void testParseAnd() {
        Mask mask = MaskParser.parse("stone & y(65..)");

        assertTrue(mask.test(BlockPos3i.of(0, 100, 0), "minecraft:stone"));
        assertFalse(mask.test(BlockPos3i.of(0, 50, 0), "minecraft:stone"));
        assertFalse(mask.test(BlockPos3i.of(0, 100, 0), "minecraft:dirt"));
    }

    @Test
    @DisplayName("Parser handles OR operator")
    void testParseOr() {
        Mask mask = MaskParser.parse("stone|dirt");

        assertTrue(mask.test(BlockPos3i.of(0, 64, 0), "minecraft:stone"));
        assertTrue(mask.test(BlockPos3i.of(0, 64, 0), "minecraft:dirt"));
        assertFalse(mask.test(BlockPos3i.of(0, 64, 0), "minecraft:sand"));
    }

    @Test
    @DisplayName("Parser handles complex expressions")
    void testParseComplex() {
        // (!air) AND y(65..)
        Mask mask = MaskParser.parse("!air & y(65..)");

        assertTrue(mask.test(BlockPos3i.of(0, 100, 0), "minecraft:stone"));
        assertFalse(mask.test(BlockPos3i.of(0, 100, 0), "minecraft:air"));
        assertFalse(mask.test(BlockPos3i.of(0, 50, 0), "minecraft:stone"));
    }

    @Test
    @DisplayName("Parser: | & ^ ! and ( ) read as programming logic, ! before & before ^ before |")
    void testParseLogic() {
        Mask orMasks = MaskParser.parse("y(101..)|stone");
        assertTrue(orMasks.test(BlockPos3i.of(0, 120, 0), "minecraft:dirt"));
        assertTrue(orMasks.test(BlockPos3i.of(0, 50, 0), "minecraft:stone"));
        assertFalse(orMasks.test(BlockPos3i.of(0, 50, 0), "minecraft:dirt"));

        Mask grouped = MaskParser.parse("(stone|dirt)&y(65..)");
        assertTrue(grouped.test(BlockPos3i.of(0, 100, 0), "minecraft:dirt"));
        assertFalse(grouped.test(BlockPos3i.of(0, 50, 0), "minecraft:dirt"));
        assertFalse(grouped.test(BlockPos3i.of(0, 100, 0), "minecraft:sand"));

        Mask andFirst = MaskParser.parse("stone|dirt&y(65..)");   // stone | (dirt & y(65..))
        assertTrue(andFirst.test(BlockPos3i.of(0, 50, 0), "minecraft:stone"));
        assertFalse(andFirst.test(BlockPos3i.of(0, 50, 0), "minecraft:dirt"));

        Mask neither = MaskParser.parse("!(stone|dirt)");
        assertFalse(neither.test(BlockPos3i.of(0, 64, 0), "minecraft:stone"));
        assertFalse(neither.test(BlockPos3i.of(0, 64, 0), "minecraft:dirt"));
        assertTrue(neither.test(BlockPos3i.of(0, 64, 0), "minecraft:sand"));

        Mask xor = MaskParser.parse("stone^y(65..)");   // one or the other, not both
        assertTrue(xor.test(BlockPos3i.of(0, 50, 0), "minecraft:stone"));
        assertTrue(xor.test(BlockPos3i.of(0, 100, 0), "minecraft:dirt"));
        assertFalse(xor.test(BlockPos3i.of(0, 100, 0), "minecraft:stone"));
        assertFalse(xor.test(BlockPos3i.of(0, 50, 0), "minecraft:dirt"));
    }
    @Test
    @DisplayName("Parser: ^ is only xor; WorldEdit spellings (^[..], ~[..], #solid, >stone, %50) are refused with the rewrite")
    void testCaretIsOnlyXor() {
        assertNotNull(MaskParser.parse("[facing=north]"));
        assertNotNull(MaskParser.parse("!([facing=north]|[waterlogged])"));
        assertEquals(2, MaskParser.splitXor("stone^[facing=north]").size(), "stone xor any north-facing block");
        assertRefused("^[facing=north]", "[facing=north]");
        assertRefused("^=[facing=north]", "[facing=north]");
        assertRefused("stone&!^[facing=north]", "[facing=north]");
        assertRefused("~[stone][1][3]", "touching(stone,1..3)");
        assertRefused("#solid", "solid()");
        assertRefused(">stone", "above(stone)");
        assertRefused("%50", "chance(percent(50))");
        assertNotNull(MaskParser.parse("touching(stone,1..3)"));
    }

    @Test
    @DisplayName("Functions: () is required, ranges are a..b, wrong arguments show the usage")
    void testFunctions() {
        for (String m : new String[]{"notair()", "solid()", "air()", "surface()", "wall()", "underground()", "region()",
                "natural()", "ores()", "logs()", "leaves()", "liquid()", "hotbar()", "axis(y)", "above(stone)",
                "below(stone|dirt)", "offset(0,-1,0,stone)", "touching(stone)", "touching(air,3..)", "beside(stone,..2)",
                "chance(0.5)", "chance(percent(50))", "angle(0..30)", "angle(0..30,exposed)", "bend(0..1)", "surfaceangle(0..45,2)",
                "noise(simplex,0.4..0.6,size=20)", "noise(perlin,0.7..,size=10)", "brightness(0..4,sky)", "radius(3..5)",
                "!solid()&above(touching(air,1..6))", "true", "false"}) {
            assertNotNull(MaskParser.parse(m), m);
        }
        assertRefused("solid(stone)", "solid()");
        assertRefused("touching()", "touching(mask[,min..max])");
        assertRefused("axis(w)", "axis(x|y|z)");
        IllegalArgumentException e = assertThrows(IllegalArgumentException.class, () -> MaskParser.parse("sparkle()"));
        assertTrue(e.getMessage().contains("sparkle"), e.getMessage());
    }

    @Test
    @DisplayName("Parser: a bare number is the value's own unit (0..1, degrees); percent(), deg(), rad(), slope() name another")
    void testUnits() {
        assertEquals(MaskParser.parse("chance(0.5)").toString(), MaskParser.parse("chance(percent(50))").toString());
        assertEquals(MaskParser.parse("angle(30..45)").toString(), MaskParser.parse("angle(deg(30)..deg(45))").toString());
        assertEquals(MaskParser.parse("angle(30..45)").toString(), MaskParser.parse("angle(deg(30..45))").toString());
        assertEquals(MaskParser.parse("noise(simplex,0.3..0.7,size=8)").toString(),
            MaskParser.parse("noise(simplex,percent(30..70),size=8)").toString());
        assertRefused("chance(50)", "chance(0..1)");
        assertRefused("noise(simplex,size=8,0.3..0.7)", "size=blocks");   // a named argument comes last
        assertRefused("chance(deg(30))", "percent()");
        assertRefused("angle(percent(5)..30)", "deg()");
        assertEquals("chance(percent(50))", WorldEditMasks.convert("%50"));
        assertEquals("angle(slope(0.5..1))", WorldEditMasks.convert("/[0.5][1]"));
        assertEquals("angle(30..45)", WorldEditMasks.convert("/[30d][45d]"));
        assertEquals("noise(simplex,percent(40..60),size=10)", WorldEditMasks.convert("#simplex[10][40][60]"));
    }

    @Test
    @DisplayName("Parser: ',' only separates and a space joins nothing - both refused with the fix")
    void testParseRefusesWorldEditForms() {
        assertRefused("stone !air", "stone&!air");
        assertRefused("stone,dirt", "stone|dirt");
        assertRefused("(stone|dirt", "(stone|dirt");
    }

    private static void assertRefused(String mask, String fixShown) {
        IllegalArgumentException e = assertThrows(IllegalArgumentException.class, () -> MaskParser.parse(mask), mask);
        assertTrue(e.getMessage().contains(fixShown), mask + " -> " + e.getMessage());
    }

    @Test
    @DisplayName("WorldEditMasks: lists become |, spaces become &, a list under a sign or next to others is grouped")
    void testWorldEditConversion() {
        assertEquals("stone&!air", WorldEditMasks.convert("stone !air"));
        assertEquals("(stone|dirt)&!air", WorldEditMasks.convert("stone,dirt !air"));
        assertEquals("!(stone|dirt)", WorldEditMasks.convert("!stone,dirt"));
        assertEquals("stone|dirt", WorldEditMasks.convert("stone,dirt"));
        assertEquals("oak_stairs[facing=north,half=top]", WorldEditMasks.convert("oak_stairs[facing=north,half=top]"));
        assertEquals("expr(y>5 && x<0)", WorldEditMasks.convert("=y>5 && x<0"));
        assertNotNull(MaskParser.parse(WorldEditMasks.convert("stone,dirt >grass_block")));
        assertEquals("([facing=north]|![facing])", WorldEditMasks.convert("^[facing=north]"));
        assertEquals("[facing=north]", WorldEditMasks.convert("^=[facing=north]"));
        assertEquals("(([a=b]|![a])&([c=d]|![c])&([a]|[c]))", WorldEditMasks.convert("^=[a=b,c=d]"));
        assertEquals("!([facing=north]|![facing])&stone", WorldEditMasks.convert("!^[facing=north] stone"));
        assertEquals("touching(stone,1..3)", WorldEditMasks.convert("~[stone][1][3]"));
        assertNotNull(MaskParser.parse(WorldEditMasks.convert("!^[facing=north],stone >grass_block")));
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
        assertTrue(MaskParser.isValid("solid()"));
        assertTrue(MaskParser.isValid("y(65..)"));
        assertTrue(MaskParser.isValid("stone & y(65..)"));

        assertFalse(MaskParser.isValid("#unknownkeyword"));
    }

    // ========================================================================
    // Integration Example
    // ========================================================================

    @Test
    @DisplayName("Heights and expressions are functions; comparison spellings are refused with the function")
    void comparisonAndEqualsSpellingsShowTheFunction() {
        String[][] refused = {{"y>64", "y(65..)"}, {"y>=64", "y(64..)"}, {"y<64", "y(..63)"}, {"y<=64", "y(..64)"},
            {"y=64", "y(64)"}, {"y=-5..128", "y(-5..128)"}, {"stone&y>64", "y(65..)"}, {"!y>64", "y(65..)"},
            {"=y<64", "expr(y<64)"}, {"=y>64 && x<0", "expr(y>64 && x<0)"}, {"stone&=y>64", "expr(y>64)"}};
        for (String[] o : refused) {
            InputException e = assertThrows(InputException.class, () -> MaskParser.parse(o[0]), o[0]);
            assertTrue(e.getMessage().endsWith(" " + o[1]), o[0] + ": " + e.getMessage());
            assertTrue(MaskParser.isValid(o[1]), o[1]);
        }
        Mask from = MaskParser.parse("y(-5..)"), to = MaskParser.parse("y(..-5)"), one = MaskParser.parse("y(-5)");
        assertTrue(from.test(BlockPos3i.of(0, -5, 0), "minecraft:stone") && from.test(BlockPos3i.of(0, 900, 0), "minecraft:stone"));
        assertFalse(from.test(BlockPos3i.of(0, -6, 0), "minecraft:stone"));
        assertTrue(to.test(BlockPos3i.of(0, -5, 0), "minecraft:stone"));
        assertFalse(to.test(BlockPos3i.of(0, -4, 0), "minecraft:stone"));
        assertFalse(one.test(BlockPos3i.of(0, -4, 0), "minecraft:stone"));
        for (String wrong : new String[]{"y()", "y(..)", "y(5..1)", "y(1,2)", "y(low)"}) {
            assertFalse(MaskParser.isValid(wrong), wrong);
        }
    }

    @Test
    @DisplayName("Integration: Mask with queue.setBlock pattern")
    void testIntegrationPattern() {
        // Simulate the usage pattern described in the requirements
        Mask mask = MaskParser.parse("!air & y(61..)");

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

    @Test
    @DisplayName("noise() is the same noise in a mask and in a pattern, and seed= gives another one")
    void noiseAgreesWithThePatternAndTakesASeed() {
        for (String kind : new String[]{"simplex", "perlin", "ridged", "voronoi"}) {
            for (String seed : new String[]{"", ",seed=5"}) {
                Mask low = MaskParser.parse("noise(" + kind + ",0..0.5,size=9" + seed + ")");
                dev.buildpali.api.edit.pattern.Pattern halves = dev.buildpali.core.logic.edit.pattern.PatternParser.parse(
                    "noise(" + kind + ",stone,dirt,size=9" + seed + ")", id -> new dev.buildpali.api.world.impl.SimpleBlock(dev.buildpali.core.logic.edit.PlatformBlockInfo.namespaced(id)));
                Mask other = MaskParser.parse("noise(" + kind + ",0..0.5,size=9,seed=6)");
                int differ = 0, in = 0;
                for (int x = -20; x < 20; x++) {
                    for (int z = -20; z < 20; z++) {
                        BlockPos3i pos = BlockPos3i.of(x, 7, z);
                        boolean here = low.test(pos, "minecraft:stone");
                        assertEquals(here, halves.apply(null, pos, null).getId().equals("minecraft:stone"), kind + seed + " " + pos);
                        if (here) in++;
                        if (here != other.test(pos, "minecraft:stone")) differ++;
                    }
                }
                assertTrue(in > 80 && in < 1520, kind + seed + ": " + in + " of 1600");
                assertTrue(differ > 160, kind + seed + ": another seed changed " + differ + " of 1600");
            }
        }
        assertEquals("noise(voronoi,0..0.5,size=12,seed=-3)", MaskParser.parse("noise(voronoi,0..0.5,size=12,seed=-3)").toString());
        assertRefused("noise(simplex,0..1,seed=1.5)", "1.5");
    }

    @Test
    @DisplayName("around() counts corners, near() measures straight, both read as far as they say")
    void neighboursAroundAndNear() {
        // one stone at the origin and one at 1,1,1
        WorldAwareMask.WorldAccessor world = p -> p.getX() == p.getY() && p.getY() == p.getZ() && (p.getX() == 0 || p.getX() == 1)
            ? "minecraft:stone" : "minecraft:air";
        Object[][] cases = {{"around(stone)", -1, -1, -1, true}, {"around(stone,2..26)", 1, 1, 0, true}, {"around(stone,2..26)", 0, 0, 0, false},
            {"around(stone,0..0)", 3, 3, 3, true}, {"around(stone,1..1)", 1, 0, 0, false}, {"touching(stone)", -1, -1, -1, false},
            {"near(stone,1)", 0, 0, 0, true}, {"near(stone,1)", -1, 0, 0, true}, {"near(stone,1)", -1, -1, 0, false},
            {"near(stone,1.5)", -1, -1, 0, true}, {"near(stone,3)", 4, 1, 1, true}, {"near(stone,3)", 4, 2, 1, false}, {"near(stone,2+1)", -2, -2, 1, true}};
        for (Object[] c : cases) {
            Mask m = MaskParser.parse((String) c[0]);
            WorldAwareMask.bindIfAware(m, world);
            BlockPos3i pos = BlockPos3i.of((int) c[1], (int) c[2], (int) c[3]);
            assertEquals(c[4], m.test(pos, world.getBlockAt(pos)), c[0] + " at " + pos);
        }
        assertEquals(1, MaskParser.parse("around(stone)").readDistance());
        assertEquals(4, MaskParser.parse("near(above(stone),3.5)").readDistance());
        for (String text : new String[]{"around(noise(simplex,0..0.5,size=8),14..26)", "near(noise(simplex,0..0.5,size=8),2.5)"}) assertEquals(text, MaskParser.parse(text).toString());
        assertRefused("near(stone)", "near(mask,distance)");
        assertRefused("near(stone,11)", "near(mask,distance)");
    }

    @Test
    @DisplayName("toString of chance and noise masks uses native syntax and round-trips through MaskParser")
    void testNativeToStringAndNoiseKinds() {
        Mask chance = MaskParser.parse("chance(0.5)");
        assertEquals("chance(0.5)", chance.toString());
        assertEquals("chance(0.25)", MaskParser.parse("chance(percent(25))").toString());

        Mask simplex = MaskParser.parse("noise(simplex,0.3..0.7,size=8)");
        assertEquals("noise(simplex,0.3..0.7,size=8)", simplex.toString());
        assertEquals(simplex.toString(), MaskParser.parse(simplex.toString()).toString());

        Mask perlin = MaskParser.parse("noise(perlin,0.2..0.8,size=16)");
        assertEquals("noise(perlin,0.2..0.8,size=16)", perlin.toString());
        assertEquals(perlin.toString(), MaskParser.parse(perlin.toString()).toString());

        Mask ridged = MaskParser.parse("noise(ridged,percent(30..70),size=10)");
        assertEquals("noise(ridged,0.3..0.7,size=10)", ridged.toString());
        assertEquals(ridged.toString(), MaskParser.parse(ridged.toString()).toString());

        Mask voronoi = MaskParser.parse("noise(voronoi,0..0.5,size=12)");
        assertEquals("noise(voronoi,0..0.5,size=12)", voronoi.toString());
        assertEquals(voronoi.toString(), MaskParser.parse(voronoi.toString()).toString());

        // Deterministic evaluation for ridged & voronoi
        BlockPos3i p = BlockPos3i.of(12, 64, -7);
        assertEquals(ridged.test(p, "minecraft:stone"), ridged.test(p, "minecraft:stone"));
        assertEquals(voronoi.test(p, "minecraft:stone"), voronoi.test(p, "minecraft:stone"));

        // Legacy FAWE conversion for rmf / voronoi / perlin
        assertEquals("noise(ridged,percent(30..70),size=10)", WorldEditMasks.convert("#rmf[10][30][70]"));
        assertEquals("noise(voronoi,percent(0..50),size=8)", WorldEditMasks.convert("#voronoi[8][0][50]"));
    }

    @Test
    @DisplayName("expr(...) wraps expression masks in unified function syntax")
    void testExprFunctionMask() {
        Mask m = MaskParser.parse("expr(y>64 && x<10)");
        assertTrue(m.test(BlockPos3i.of(5, 65, 0), "minecraft:stone"));
        assertFalse(m.test(BlockPos3i.of(10, 65, 0), "minecraft:stone"));
        assertFalse(m.test(BlockPos3i.of(5, 64, 0), "minecraft:stone"));

        Mask orExpr = MaskParser.parse("expr(y<10 || y>100)");
        assertTrue(orExpr.test(BlockPos3i.of(0, 5, 0), "minecraft:stone"));
        assertTrue(orExpr.test(BlockPos3i.of(0, 101, 0), "minecraft:stone"));
        assertFalse(orExpr.test(BlockPos3i.of(0, 50, 0), "minecraft:stone"));

        Mask combined = MaskParser.parse("stone&expr(y>64 && x<10)");
        assertTrue(combined.test(BlockPos3i.of(5, 65, 0), "minecraft:stone"));
        assertFalse(combined.test(BlockPos3i.of(5, 65, 0), "minecraft:dirt"));

        Mask withCommaFn = MaskParser.parse("expr(min(x,z)>0)");
        assertTrue(withCommaFn.test(BlockPos3i.of(2, 0, 3), "minecraft:stone"));
        assertFalse(withCommaFn.test(BlockPos3i.of(-1, 0, 3), "minecraft:stone"));

        Mask negated = MaskParser.parse("!expr(y>64)");
        assertTrue(negated.test(BlockPos3i.of(0, 64, 0), "minecraft:stone"));
        assertFalse(negated.test(BlockPos3i.of(0, 65, 0), "minecraft:stone"));

        assertThrows(IllegalArgumentException.class, () -> MaskParser.parse("expr()"));
        assertThrows(IllegalArgumentException.class, () -> MaskParser.parse("expr(y>)"));
    }

    @Test
    @DisplayName("Every mask prints the grammar's own form: reading it back gives the same mask")
    void everyMaskPrintsWhatItReads() {
        for (String text : new String[]{"true", "false", "air()", "notair()", "stone", "dirt|stone", "solid()",
            "fullcube()", "liquid()", "above(stone)", "below(stone)", "offset(1,-2,3,stone)", "above(dirt|stone)", "y(60..70)",
            "y(..70)", "y(60..)", "axis(x)", "within(position(1,2,3),4)", "touching(stone,1..3)", "beside(stone,2)", "biome(desert)", "radius(2..5)", "surface()", "wall()", "underground()", "region()", "angle(30..45)",
            "!stone", "!(dirt|stone)", "dirt|stone&y(60..)", "(y(1..2)|surface())&stone", "stone^surface()", "chance(0.5)",
            "notair()&!above(air())", "hotbar()", "brightness(0..7)", "natural()", "ores()", "logs()", "leaves()"}) {
            String printed = MaskParser.parse(text).toString();
            assertEquals(printed, MaskParser.parse(printed).toString(), text);
        }
        assertEquals("above(stone)", MaskParser.parse("above(stone)").toString());
        assertEquals("below(dirt|stone)", MaskParser.parse("below(stone|dirt)").toString());
        assertEquals("offset(1,-2,3,stone)", MaskParser.parse("offset(1,-2,3,stone)").toString());
        assertEquals("above(stone)", MaskParser.parse("offset(0,-1,0,stone)").toString());
        assertEquals("angle(30..45)", MaskParser.parse("angle(30..45)").toString());
    }

    @Test
    @DisplayName("surface() and underground() split the blocks that are not air; air is neither")
    void undergroundIsBuriedBlocksWithoutTheAir() {
        // stone up to y 10 with one air cell inside it
        WorldAwareMask.WorldAccessor ground = pos -> pos.getY() > 10 || pos.getX() == 5 && pos.getY() == 5 && pos.getZ() == 5
            ? "minecraft:air" : "minecraft:stone";
        Mask surface = WorldAwareMask.bindIfAware(MaskParser.parse("surface()"), ground);
        Mask underground = WorldAwareMask.bindIfAware(MaskParser.parse("underground()"), ground);
        Mask notSurface = WorldAwareMask.bindIfAware(MaskParser.parse("!surface()"), ground);
        assertTrue(underground.test(BlockPos3i.of(0, 3, 0), "minecraft:stone"), "a buried block");
        assertFalse(underground.test(BlockPos3i.of(5, 4, 5), "minecraft:stone"), "a cave's wall");
        assertFalse(underground.test(BlockPos3i.of(0, 10, 0), "minecraft:stone"), "the top of the ground");
        assertFalse(underground.test(BlockPos3i.of(5, 5, 5), "minecraft:air"), "the air in the cave");
        assertFalse(underground.test(BlockPos3i.of(0, 20, 0), "minecraft:air"), "the sky");
        for (int x = 3; x <= 7; x++) {
            for (int y = 3; y <= 12; y++) {
                BlockPos3i pos = BlockPos3i.of(x, y, 5);
                String id = ground.getBlockAt(pos);
                assertEquals(!Mask.isAir(id), surface.test(pos, id) != underground.test(pos, id), pos + " " + id);
                assertEquals(!surface.test(pos, id), notSurface.test(pos, id), "!surface() is the plain opposite, air included");
            }
        }
        assertEquals("underground()", underground.toString());
    }
}
