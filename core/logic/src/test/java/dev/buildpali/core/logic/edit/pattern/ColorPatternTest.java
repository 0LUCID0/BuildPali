package dev.buildpali.core.logic.edit.pattern;

import dev.buildpali.api.world.impl.SimpleBlock;
import dev.buildpali.core.logic.edit.ImagePalette;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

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
        assertEquals("minecraft:red_concrete", PatternParser.parse("#color:red", BLOCKS).apply(null, null, null).getId());
        assertEquals("minecraft:lime_concrete", PatternParser.parse("#color[5ea918]", BLOCKS).apply(null, null, null).getId());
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
}
