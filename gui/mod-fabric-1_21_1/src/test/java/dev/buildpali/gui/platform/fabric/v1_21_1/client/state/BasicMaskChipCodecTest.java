package dev.buildpali.gui.platform.fabric.v1_21_1.client.state;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Checks that simple include/exclude block masks become chips and back, while complex mask syntax is left to advanced
 * mode.
 */
class BasicMaskChipCodecTest {

    @Test
    void parsesEmptyIncludeAndExcludeBlockLists() {
        var empty = BasicMaskChipCodec.parse("");
        assertTrue(empty.simple());
        assertFalse(empty.exclude());
        assertTrue(empty.blocks().isEmpty());

        var inc = BasicMaskChipCodec.parse("minecraft:stone, dirt , stone");
        assertFalse(inc.simple());

        var incTight = BasicMaskChipCodec.parse("minecraft:stone,dirt,stone");
        assertTrue(incTight.simple());
        assertFalse(incTight.exclude());
        assertEquals(List.of("stone", "dirt"), incTight.blocks());

        var exc = BasicMaskChipCodec.parse("!stone,dirt");
        assertTrue(exc.simple());
        assertTrue(exc.exclude());
        assertEquals(List.of("stone", "dirt"), exc.blocks());

        var excEach = BasicMaskChipCodec.parse("!stone,!dirt");
        assertTrue(excEach.simple());
        assertTrue(excEach.exclude());
        assertEquals(List.of("stone", "dirt"), excEach.blocks());
    }

    @Test
    void rejectsComplexMaskSyntaxForAdvancedMode() {
        for (String expr : List.of("#solid", "!air&#existing", ">grass_block", "$plains", "stone[facing=north]", "50%stone")) {
            var p = BasicMaskChipCodec.parse(expr);
            assertFalse(p.simple(), () -> "Expected complex mask for: " + expr);
            assertEquals(expr, p.raw());
        }
    }

    @Test
    void roundTripsMutationsAndMaterialExtraction() {
        var base = BasicMaskChipCodec.parse("stone");
        String added = BasicMaskChipCodec.addBlock(base, "minecraft:oak_planks");
        assertEquals("stone,oak_planks", added);

        var toggled = BasicMaskChipCodec.toggleExclude(BasicMaskChipCodec.parse(added));
        assertEquals("!stone,oak_planks", toggled);

        String removed = BasicMaskChipCodec.removeBlock(BasicMaskChipCodec.parse(toggled), "stone");
        assertEquals("!oak_planks", removed);
        assertEquals("", BasicMaskChipCodec.removeBlock(BasicMaskChipCodec.parse(removed), "oak_planks"));

        assertEquals("stone", BasicMaskChipCodec.primaryBlockFromMaterial("weight(50,minecraft:stone),weight(50,dirt)"));
        assertEquals("stone", BasicMaskChipCodec.primaryBlockFromMaterial("weight(3,minecraft:stone),dirt"));
        assertEquals("oak_planks", BasicMaskChipCodec.primaryBlockFromMaterial("oak_planks[facing=north]"));
        assertNull(BasicMaskChipCodec.primaryBlockFromMaterial("gradient(y,stone,dirt)"));
        assertNull(BasicMaskChipCodec.primaryBlockFromMaterial("#gradient(stone,dirt)"));
    }

    @Test
    void anEntryLosesItsShareAndNothingElse() {
        assertEquals("stone", BasicMaskChipCodec.unweighted("weight(3,stone)"));
        assertEquals("noise(perlin,stone,dirt)", BasicMaskChipCodec.unweighted(" weight(2,noise(perlin,stone,dirt)) "));
        assertEquals("oak_stairs[facing=east]", BasicMaskChipCodec.unweighted("oak_stairs[facing=east]"));
    }
}
