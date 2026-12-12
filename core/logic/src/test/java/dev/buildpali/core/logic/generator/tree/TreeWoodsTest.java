package dev.buildpali.core.logic.generator.tree;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.Arrays;
import org.junit.jupiter.api.Test;

/** Checks that a wood is a block name with both a log and leaves, from any namespace, and nothing else. */
class TreeWoodsTest {

    @Test
    void woodsAreNamesWithBothALogAndLeaves() {
        assertEquals(Arrays.asList("dark_oak", "oak", "mymod:maple"), TreeWoods.from(Arrays.asList(
            "minecraft:oak_log", "minecraft:oak_leaves", "minecraft:dark_oak_log", "minecraft:dark_oak_leaves",
            "minecraft:azalea_leaves",                                  // leaves without a log
            "minecraft:crimson_stem", "minecraft:nether_wart_block",    // a stem, not a log
            "minecraft:stripped_oak_log",                               // not a wood of its own
            "mymod:maple_log", "mymod:maple_leaves", "othermod:oak_leaves")));
    }
}
