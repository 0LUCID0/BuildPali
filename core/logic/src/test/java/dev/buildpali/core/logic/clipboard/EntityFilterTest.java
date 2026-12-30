package dev.buildpali.core.logic.clipboard;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Verifies {@link EntityFilter} parsing, decoration matching, and three-state cycling.
 */
class EntityFilterTest {

    @Test
    void parsesAllSupportedTokens() {
        assertEquals(EntityFilter.OFF, EntityFilter.parse(null));
        assertEquals(EntityFilter.OFF, EntityFilter.parse("false"));
        assertEquals(EntityFilter.OFF, EntityFilter.parse("off"));
        assertEquals(EntityFilter.DECOR, EntityFilter.parse("decor"));
        assertEquals(EntityFilter.DECOR, EntityFilter.parse("decorations"));
        assertEquals(EntityFilter.ALL, EntityFilter.parse("all"));
        assertEquals(EntityFilter.ALL, EntityFilter.parse("true"));
        assertEquals(EntityFilter.ALL, EntityFilter.parse("-e"));
    }

    @Test
    void decorMatchesOnlyFramesPaintingsArmorStandsAndDisplays() {
        assertTrue(EntityFilter.DECOR.matches("minecraft:item_frame"));
        assertTrue(EntityFilter.DECOR.matches("glow_item_frame"));
        assertTrue(EntityFilter.DECOR.matches("minecraft:painting"));
        assertTrue(EntityFilter.DECOR.matches("minecraft:armor_stand"));
        assertTrue(EntityFilter.DECOR.matches("minecraft:block_display"));
        assertTrue(EntityFilter.DECOR.matches("minecraft:item_display"));
        assertTrue(EntityFilter.DECOR.matches("minecraft:text_display"));

        assertFalse(EntityFilter.DECOR.matches("minecraft:cow"));
        assertFalse(EntityFilter.DECOR.matches("minecraft:zombie"));
        assertFalse(EntityFilter.OFF.matches("minecraft:armor_stand"));
        assertTrue(EntityFilter.ALL.matches("minecraft:cow"));
    }

    @Test
    void cyclesOffDecorAllOff() {
        assertEquals(EntityFilter.DECOR, EntityFilter.OFF.next());
        assertEquals(EntityFilter.ALL, EntityFilter.DECOR.next());
        assertEquals(EntityFilter.OFF, EntityFilter.ALL.next());
    }
}
