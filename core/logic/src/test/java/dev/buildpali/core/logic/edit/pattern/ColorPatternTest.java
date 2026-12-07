package dev.buildpali.core.logic.edit.pattern;

import dev.buildpali.api.world.impl.SimpleBlock;
import dev.buildpali.core.logic.edit.ImagePalette;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;
import dev.buildpali.api.edit.pattern.Pattern;
import dev.buildpali.api.edit.pattern.PatternContext;
import dev.buildpali.core.logic.edit.BlockColorTable;
import dev.buildpali.core.logic.edit.PlatformBlockInfo;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** FastAsyncWorldEdit's #color pattern, and //gtexture narrowing what it picks from. */
class ColorPatternTest {

    private static final PatternParser.BlockResolver BLOCKS = SimpleBlock::new;

    @Test
    void coloursAreReadAsHexRgbOrADyesName() {
        assertArrayEquals(new int[]{255, 0, 0}, ColorPattern.rgb("ff0000"));
        assertArrayEquals(new int[]{255, 0, 0}, ColorPattern.rgb("#ff0000"));
        assertArrayEquals(new int[]{10, 20, 30}, ColorPattern.rgb("10,20,30"));
        assertArrayEquals(new int[]{142, 33, 33}, ColorPattern.rgb("red"));
        assertThrows(IllegalArgumentException.class, () -> ColorPattern.rgb("blurple"));
        assertThrows(IllegalArgumentException.class, () -> ColorPattern.rgb("300,0,0"));
    }

    @Test
    void theParserKnowsBothSpellings() {
        assertEquals("minecraft:red_concrete", PatternParser.parse("color(red)", BLOCKS).apply(null, null, null).getId());
        assertEquals("minecraft:lime_concrete", PatternParser.parse("color(5ea918)", BLOCKS).apply(null, null, null).getId());
        assertEquals("minecraft:lime_concrete", PatternParser.parse("color(94,169,24)", BLOCKS).apply(null, null, null).getId());
        assertEquals("color(5ea918)", PatternParser.parse("color(5ea918)", BLOCKS).toString());
        assertThrows(dev.buildpali.api.msg.InputException.class, () -> PatternParser.parse("#color:red", BLOCKS));
    }

    @Test
    void aTextureLimitNarrowsThePickAndOthersAreUntouched() {
        ImagePalette.restrict("p1", id -> id.endsWith("_terracotta"));
        try {
            assertTrue(ImagePalette.nearest(255, 0, 0, "p1").endsWith("_terracotta"), ImagePalette.nearest(255, 0, 0, "p1"));
            assertFalse(ImagePalette.nearest(255, 0, 0, "p2").endsWith("_terracotta"));
            assertEquals(17, ImagePalette.count(id -> id.endsWith("terracotta")));
        } finally {
            ImagePalette.restrict("p1", null);
        }
        assertFalse(ImagePalette.nearest(255, 0, 0, "p1").endsWith("_terracotta"));
    }

    @Test
    void thePickIsWorkedOutOncePerPlayerNotPerBlock() {
        Map<String, Integer> colours = new LinkedHashMap<String, Integer>();
        colours.put("minecraft:flat_near", 0x846444);
        colours.put("minecraft:flat_far", 0x40A040);
        FewBlocks game = new FewBlocks(colours);
        PlatformBlockInfo.install(game);
        try {
            Pattern p = PatternParser.parse("color(806040)", BLOCKS);
            PatternContext a = SessionPatternContext.of(null, "33333333-2222-3333-4444-000000000001");
            PatternContext b = SessionPatternContext.of(null, "33333333-2222-3333-4444-000000000002");
            for (int i = 0; i < 1000; i++) assertEquals("minecraft:flat_near", p.apply(a, null, null).getId());
            assertEquals(1, game.lookups, "a thousand blocks, one pick");
            assertEquals("minecraft:flat_near", p.apply(b, null, null).getId());
            assertEquals(2, game.lookups, "another player picks from their own colours");
            // the control: a new pattern (the next command) picks again and sees the game as it is now
            colours.remove("minecraft:flat_near");
            assertEquals("minecraft:flat_far", PatternParser.parse("color(806040)", BLOCKS).apply(a, null, null).getId());
        } finally {
            PlatformBlockInfo.install(null);
        }
    }

    /** A game with a few building blocks of chosen colours (their contrast comes from the player's table). */
    private static final class FewBlocks implements PlatformBlockInfo {
        private final Map<String, Integer> colours;
        int lookups;

        FewBlocks(Map<String, Integer> colours) {
            this.colours = colours;
        }

        @Override public boolean blockExists(String id) { return true; }
        @Override public boolean tagExists(String id) { return false; }
        @Override public boolean inTag(String b, String t) { return false; }
        @Override public List<String> tagBlocks(String t) { return Collections.emptyList(); }
        @Override public boolean isSolid(String id) { return true; }
        @Override public List<Map<String, String>> allStates(String id) { return Collections.emptyList(); }
        @Override public boolean biomeExists(String id) { return true; }
        @Override public Map<String, Integer> buildingColors() { lookups++; return colours; }
    }

    @Test
    void picksFromAllBuildingBlocksPreferringFlatOnes() {
        Map<String, Integer> colours = new LinkedHashMap<String, Integer>();
        colours.put("minecraft:patterned", 0x806040);      // exactly the colour, but busy
        colours.put("minecraft:flat_near", 0x846444);      // a little off, one colour
        colours.put("minecraft:flat_far", 0x40A040);       // far off, one colour
        Map<String, int[]> table = new HashMap<String, int[]>();
        table.put("minecraft:patterned", new int[]{0x806040, 0x806040, 0x806040, 0, 80});
        table.put("minecraft:flat_near", new int[]{0x846444, 0x846444, 0x846444, 0, 2});
        table.put("minecraft:flat_far", new int[]{0x40A040, 0x40A040, 0x40A040, 0, 0});
        PlatformBlockInfo.install(new FewBlocks(colours));
        BlockColorTable.receive("33333333-2222-3333-4444-555555555555", true, true, BlockColorTable.of(table).format());
        try {
            PatternContext ctx = SessionPatternContext.of(null, "33333333-2222-3333-4444-555555555555");
            Pattern p = PatternParser.parse("color(806040)", BLOCKS);
            // not one of the 49 picture blocks: the wider pick
            assertEquals("minecraft:flat_near", p.apply(ctx, null, null).getId(), "a flat block a little off beats the busy exact one");
            // the control: the busy block when it is the only one near
            colours.remove("minecraft:flat_near");
            assertEquals("minecraft:patterned", PatternParser.parse("color(806040)", BLOCKS).apply(ctx, null, null).getId());
        } finally {
            PlatformBlockInfo.install(null);
            BlockColorTable.forget("33333333-2222-3333-4444-555555555555");
        }
    }
}
