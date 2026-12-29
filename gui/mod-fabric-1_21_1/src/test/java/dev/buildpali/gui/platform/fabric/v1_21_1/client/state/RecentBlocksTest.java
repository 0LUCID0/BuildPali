package dev.buildpali.gui.platform.fabric.v1_21_1.client.state;

import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;

/** The blocks used last: newest first, each once, blocks only, and no shuffling while a mix is being adjusted. */
class RecentBlocksTest {

    @Test
    void newestFirstAndEachOnce() {
        assertEquals(List.of("dirt", "stone", "glass"), RecentBlocks.with(List.of("stone", "glass", "dirt"), List.of("minecraft:dirt")));
        assertEquals(List.of("oak_stairs", "stone"), RecentBlocks.with(List.of("stone"), List.of("oak_stairs[facing=east]", "hand()", "$wall")));
    }

    @Test
    void aMixAlreadyInFrontIsLeftAlone() {
        List<String> before = List.of("stone", "dirt", "glass");
        assertSame(before, RecentBlocks.with(before, List.of("dirt", "stone")));
    }

    @Test
    void theOldestDropOut() {
        List<String> many = new ArrayList<>();
        for (int i = 0; i < 24; i++) many.add("b" + i);
        List<String> next = RecentBlocks.with(many, List.of("stone"));
        assertEquals(24, next.size());
        assertEquals("stone", next.get(0));
        assertEquals("b22", next.get(23));
    }
}
