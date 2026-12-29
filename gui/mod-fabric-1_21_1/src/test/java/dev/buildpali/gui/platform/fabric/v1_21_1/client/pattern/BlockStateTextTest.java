package dev.buildpali.gui.platform.fabric.v1_21_1.client.pattern;

import org.junit.jupiter.api.Test;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** One block as text: its id, its states changed one at a time, and lists of blocks added to and taken from. */
class BlockStateTextTest {

    @Test
    void aBlockIsNotAFunctionTagOrPreset() {
        for (String block : new String[]{"stone", "minecraft:oak_stairs[facing=east,half=top]", "chest{Items:[]}", "mod:a/b"}) {
            assertTrue(BlockStateText.isBlock(block), block);
        }
        for (String other : new String[]{"hand()", "#logs", "$wall", "stone,dirt", "weight(3,stone)", "", null}) {
            assertFalse(BlockStateText.isBlock(other), String.valueOf(other));
        }
    }

    @Test
    void oneStateChangesAndTheRestStays() {
        String stairs = "minecraft:oak_stairs[facing=east, half=top]{a:1}";
        assertEquals("oak_stairs", BlockStateText.id(stairs));
        assertEquals(Map.of("facing", "east", "half", "top"), BlockStateText.states(stairs));
        assertEquals("minecraft:oak_stairs[facing=west,half=top]{a:1}", BlockStateText.with(stairs, "facing", "west"));
        assertEquals("minecraft:oak_stairs[half=top]{a:1}", BlockStateText.with(stairs, "facing", null));
        assertEquals("oak_stairs", BlockStateText.with("oak_stairs[facing=east]", "facing", null));
        assertEquals("oak_stairs[half=top]", BlockStateText.with("oak_stairs", "half", "top"));
        assertEquals("chest[facing=east]{Items:[]}", BlockStateText.with("chest{Items:[]}", "facing", "east"));
    }

    @Test
    void aListGainsAndLosesBlocks() {
        assertEquals("stone", BlockStateText.toggled("", "stone", '|'));
        assertEquals("stone|dirt", BlockStateText.toggled("stone", "dirt", '|'));
        assertEquals("dirt", BlockStateText.toggled("stone|dirt", "stone", '|'));
        assertEquals("stone", BlockStateText.toggled("stone", "stone", '|'));
        assertEquals("oak_stairs[facing=east,half=top],stone", BlockStateText.toggled("oak_stairs[facing=east,half=top]", "stone", ','));
    }
}
