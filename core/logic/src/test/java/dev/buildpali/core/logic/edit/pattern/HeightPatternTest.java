package dev.buildpali.core.logic.edit.pattern;

import dev.buildpali.api.edit.pattern.Pattern;
import dev.buildpali.api.world.Block;
import dev.buildpali.api.world.BlockPos3i;
import dev.buildpali.api.world.impl.SimpleBlock;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/** height(): each band's pattern at the Y it covers, ends included, first band wins, other heights left alone. */
class HeightPatternTest {

    private static final PatternParser.BlockResolver RESOLVER =
        name -> new SimpleBlock(name.contains(":") ? name : "minecraft:" + name);

    private static String at(Pattern p, int y) {
        Block b = p.apply(null, BlockPos3i.of(3, y, -7), new SimpleBlock("minecraft:air"));
        return b == null ? null : b.getId();
    }

    @Test
    void bandsPickByHeightWithEndsIncludedAndNegativeY() {
        Pattern p = PatternParser.parse("height(-64..-1,deepslate,0..10,stone,11..20,minecraft:dirt)", RESOLVER);
        assertEquals("minecraft:deepslate", at(p, -64));
        assertEquals("minecraft:deepslate", at(p, -1));
        assertEquals("minecraft:stone", at(p, 0));
        assertEquals("minecraft:stone", at(p, 10));
        assertEquals("minecraft:dirt", at(p, 11));
        assertEquals("minecraft:dirt", at(p, 20));
    }

    @Test
    void heightsOutsideEveryBandAreLeftAlone() {
        Pattern p = PatternParser.parse("height(0..2*5,stone)", RESOLVER);
        assertNull(at(p, -1));
        assertNull(at(p, 11));
    }

    @Test
    void theFirstListedBandWinsWhereBandsOverlap() {
        Pattern p = PatternParser.parse("height(0..10,stone,5..20,dirt)", RESOLVER);
        assertEquals("minecraft:stone", at(p, 7));
        assertEquals("minecraft:dirt", at(p, 15));
    }

    @Test
    void aBandTakesAnyPatternIncludingFunctions() {
        Pattern p = PatternParser.parse("height(0..3,if(air,glass),4..9,height(4..9,gold_block))", RESOLVER);
        assertEquals("minecraft:glass", at(p, 2));
        assertEquals("minecraft:gold_block", at(p, 6));
    }

    @Test
    void aBandsPatternCanBeARandomListInParentheses() {
        Pattern p = PatternParser.parse("height(0..10,(stone,stone))", RESOLVER);
        assertEquals("minecraft:stone", at(p, 4));
        assertTrue(p.toString().startsWith("height(0..10,"), p.toString());
    }

    @Test
    void malformedBandsAreRefused() {
        for (String bad : new String[]{"height()", "height(10..0,stone)", "height(0..10)", "height(stone,0..10)", "height(0-10,stone)", "height(0..10,stone,11..20)"}) {
            assertThrows(RuntimeException.class, () -> PatternParser.parse(bad, RESOLVER), bad);
        }
    }
}
