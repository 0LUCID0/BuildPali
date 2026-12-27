package dev.buildpali.core.logic.command.worldedit.selection;

import org.junit.jupiter.api.Test;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static org.junit.jupiter.api.Assertions.*;

/** //flora was routed to an engine command that didn't exist; this is WorldEdit's. */
class FloraSelectionCommandTest {

    @Test
    void grassGrowsMostlyShortGrassWithAFewFlowers() {
        assertEquals("minecraft:short_grass", FloraSelectionCommand.plantFor("minecraft:grass_block", 0.0));
        assertEquals("minecraft:short_grass", FloraSelectionCommand.plantFor("grass_block", 299.0 / 310));
        assertEquals("minecraft:poppy", FloraSelectionCommand.plantFor("minecraft:grass_block", 302.0 / 310));
        assertEquals("minecraft:dandelion", FloraSelectionCommand.plantFor("minecraft:grass_block", 0.999));
    }

    @Test
    void sandIsMostlyBareWithDeadBushesAndCacti() {
        assertEquals("minecraft:dead_bush", FloraSelectionCommand.plantFor("minecraft:sand", 0.0));
        assertEquals("minecraft:cactus", FloraSelectionCommand.plantFor("minecraft:sand", 40.0 / 350));
        assertNull(FloraSelectionCommand.plantFor("minecraft:sand", 0.5));
    }

    @Test
    void nothingGrowsOnOtherGround() {
        assertNull(FloraSelectionCommand.plantFor("minecraft:stone", 0.0));
        assertNull(FloraSelectionCommand.plantFor("minecraft:short_grass", 0.0));   // a plant already there
        assertNull(FloraSelectionCommand.plantFor(null, 0.0));
    }

    @Test
    void oneNumberIsTheDensityTwoAreRadiusAndDensity() {
        Pattern p = Pattern.compile(new FloraSelectionCommand().getPatternString());
        Matcher one = p.matcher("flora 0.1");
        assertTrue(one.matches());
        assertEquals("0.1", one.group(1));
        assertNull(one.group(2));
        Matcher two = p.matcher("flora 8 0.2");
        assertTrue(two.matches());
        assertEquals("8", two.group(1));
        assertEquals("0.2", two.group(2));
        assertTrue(p.matcher("flora").matches());
        assertFalse(p.matcher("flora stone").matches());
        Matcher at = p.matcher("flora 8 0.2 -5 64 12");
        assertTrue(at.matches());
        assertEquals("-5", at.group(3));
        assertEquals("64", at.group(4));
        assertEquals("12", at.group(5));
    }
}
