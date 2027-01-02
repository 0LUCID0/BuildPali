package dev.buildpali.core.logic.edit;

import dev.buildpali.api.msg.InputException;
import dev.buildpali.core.logic.edit.mask.MaskParser;
import dev.buildpali.core.logic.edit.mask.TagMask;
import org.junit.jupiter.api.Test;

import java.util.function.Predicate;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * A palette takes masks that ask for the block alone and refuses the ones that need a cell, a world, a selection or a player.
 */
class PaletteMaskTest {

    @Test
    void masksAboutTheBlockChooseBlocks() {
        assertTrue(new TagMask("minecraft:logs").needsOnlyTheBlockId(), "a tag; these tests have none loaded to parse");
        Predicate<String> named = ImagePalette.named("(stone|dirt)&!dirt");
        assertTrue(named.test("minecraft:stone"));
        assertFalse(named.test("minecraft:dirt"));
        for (String mask : new String[]{"stone", "solid()&!logs()", "air()", "!air()", "existing()", "solid()", "fullcube()", "liquid()",
            "ores()", "natural()", "logs()|leaves()", "regex('minecraft:.*_wool')", "stone^dirt"}) {
            assertTrue(MaskParser.parse(mask).needsOnlyTheBlockId(), mask);
            ImagePalette.named(mask);
        }
    }

    @Test
    void masksAboutAPlaceAStateOrThePlayerAreRefused() {
        for (String mask : new String[]{"surface()", "underground()", "region()", "brightness(0..7)", "above(stone)", "beside(stone)",
            "near(stone,2)", "y(60..70)", "chance(0.5)", "noise(perlin,0..0.5)", "expr(y)", "biome(plains)", "hotbar()",
            "radius(1..3)", "axis(x)", "angle(0..30)", "oak_log[axis=y]", "[waterlogged=true]"}) {
            for (String text : new String[]{mask, "!" + mask, "stone&" + mask, "stone|" + mask, "!(stone&!(" + mask + "))"}) {
                InputException why = assertThrows(InputException.class, () -> ImagePalette.named(text), text);
                assertEquals("msg.engine.palette_mask", why.getKey(), text);
            }
        }
    }
}
