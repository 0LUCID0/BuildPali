package dev.buildpali.gui.integration;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;

/** Pins that patterns the editor writes from a list of blocks are in the form /bp takes, not WorldEdit's percent form. */
class EditCommandHelperTest {

    @Test
    void blocksWithSharesBecomeWeights() {
        assertEquals("weight(30,poppy),dandelion,weight(5,mod:fern)", EditCommandHelper.weightedPattern(
            List.of("minecraft:poppy", " ", "dandelion", "mod:fern"), List.of(30, 9, 1, 5)));
        assertEquals("stone", EditCommandHelper.weightedPattern(List.of("stone"), List.of(0)));
        assertEquals("", EditCommandHelper.weightedPattern(List.of(), null));
    }
}
