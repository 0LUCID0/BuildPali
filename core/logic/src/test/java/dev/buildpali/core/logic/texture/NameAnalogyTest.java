package dev.buildpali.core.logic.texture;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class NameAnalogyTest {

    @Test
    void aChangeWithinTheFamilyCarriesOver() {
        String[] c = NameAnalogy.change("red_concrete", "blue_concrete");
        assertArrayEquals(new String[]{"red", "blue"}, c);
        assertEquals("blue_terracotta", NameAnalogy.apply("red_terracotta", c));
        assertEquals("blue_wool", NameAnalogy.apply("red_wool", c));
        String[] wood = NameAnalogy.change("oak_planks", "spruce_planks");
        assertEquals("spruce_stairs", NameAnalogy.apply("oak_stairs", wood));
        assertEquals("stripped_spruce_log", NameAnalogy.apply("stripped_oak_log", wood));
        // more than one word changes: oak to dark oak
        String[] dark = NameAnalogy.change("oak_planks", "dark_oak_planks");
        assertArrayEquals(new String[]{"oak", "dark_oak"}, dark);
        assertEquals("dark_oak_slab", NameAnalogy.apply("oak_slab", dark));
        String[] stone = NameAnalogy.change("stone", "deepslate");
        assertNull(stone, "a one-word name has nothing left in common: no analogy");
        String[] bricks = NameAnalogy.change("stone_bricks", "deepslate_bricks");
        assertEquals("deepslate_brick_wall", NameAnalogy.apply("stone_brick_wall", new String[]{"stone", "deepslate"}));
        assertArrayEquals(new String[]{"stone", "deepslate"}, bricks);
    }

    @Test
    void aChangeOfFamilyHasNoAnalogy() {
        assertNull(NameAnalogy.change("red_concrete", "blue_wool"), "nothing in common");
        assertNull(NameAnalogy.change("oak_planks", "stone_bricks"));
        assertNull(NameAnalogy.change("stone", "stone"));
        assertNull(NameAnalogy.change("oak_planks", "oak_planks_slab"), "a word added, none swapped");
    }

    @Test
    void onlyWholeWordsAreSwapped() {
        String[] c = NameAnalogy.change("red_concrete", "blue_concrete");
        assertNull(NameAnalogy.apply("redstone_block", c), "redstone is another word");
        assertNull(NameAnalogy.apply("cobblestone", new String[]{"stone", "deepslate"}));
        // the swap is made; whether that block exists is the caller's to check (blue_sandstone doesn't)
        assertEquals("blue_sandstone", NameAnalogy.apply("red_sandstone", c));
        assertNull(NameAnalogy.apply("white_wool", c));
    }

    @Test
    void theAnalogMustKeepTheSurfaceAsTheAnchorDid() {
        // the anchor's change moved the surface 3.9; an analog 1.0 away is trusted, one 11.4 away (another design) is not
        assertTrue(NameAnalogy.trusted(1.0, 3.9));
        assertTrue(NameAnalogy.trusted(3.9 + NameAnalogy.SURFACE_MARGIN, 3.9));
        assertFalse(NameAnalogy.trusted(11.4, 3.9));
        assertFalse(NameAnalogy.trusted(3.9 + NameAnalogy.SURFACE_MARGIN + 0.01, 3.9));
        // a fence post's top shows too little of the picture to judge: the name decides; a full face is judged
        assertTrue(NameAnalogy.trusted(12.6, 7.8, 0.75));
        assertFalse(NameAnalogy.trusted(12.6, 7.8, 0.0));
    }
}
