package dev.buildpali.core.logic.object;

import dev.buildpali.api.world.impl.SimpleBlock;
import dev.buildpali.core.logic.clipboard.transform.ClipboardTransformAdapters;
import org.junit.jupiter.api.Test;

import java.util.Arrays;
import java.util.HashSet;
import java.util.Map;
import java.util.TreeSet;

import static org.junit.jupiter.api.Assertions.assertEquals;

/** A species is found by its block names, mods' included, and keeps log directions and leaf states. */
class TreeSpeciesTest {

    private static final Map<String, TreeSpecies> ALL = TreeSpecies.of(new HashSet<>(Arrays.asList(
        "minecraft:oak_log", "minecraft:oak_wood", "minecraft:stripped_oak_log", "minecraft:stripped_oak_wood", "minecraft:oak_leaves",
        "minecraft:spruce_log", "minecraft:spruce_wood", "minecraft:stripped_spruce_log", "minecraft:stripped_spruce_wood", "minecraft:spruce_leaves",
        "minecraft:azalea_leaves", "minecraft:flowering_azalea_leaves", "minecraft:crimson_stem", "minecraft:crimson_hyphae",
        "minecraft:nether_wart_block", "minecraft:warped_wart_block", "maples:red_maple_log", "maples:red_maple_leaves", "maples:odd_leaves")));

    private static String turned(String to, String block) {
        return ClipboardTransformAdapters.toBlockStateSorted(ALL.get(to).apply(SimpleBlock.parse(block)));
    }

    @Test
    void theNamesAreThoseWithALogAndLeaves() {
        assertEquals(new TreeSet<>(Arrays.asList("oak", "spruce", "azalea", "crimson", "warped", "maples:red_maple")), new TreeSet<>(ALL.keySet()));
    }

    @Test
    void logsKeepTheirDirectionAndLeavesTheirState() {
        assertEquals("minecraft:spruce_log[axis=x]", turned("spruce", "minecraft:oak_log[axis=x]"));
        assertEquals("minecraft:stripped_spruce_wood[axis=z]", turned("spruce", "minecraft:stripped_oak_wood[axis=z]"));
        assertEquals("minecraft:oak_leaves[distance=3,persistent=false,waterlogged=true]",
            turned("oak", "minecraft:spruce_leaves[distance=3,persistent=false,waterlogged=true]"));
        assertEquals("maples:red_maple_log[axis=y]", turned("maples:red_maple", "minecraft:oak_wood[axis=y]"), "a species without wood uses its log");
    }

    @Test
    void theRestOfTheTreeStays() {
        assertEquals("minecraft:vine[east=true]", turned("spruce", "minecraft:vine[east=true]"));
        assertEquals("minecraft:mushroom_stem", turned("spruce", "minecraft:mushroom_stem"));
    }

    @Test
    void aFungusCapBecomesLeavesThatDoNotWither() {
        assertEquals("minecraft:oak_leaves[distance=7,persistent=true,waterlogged=false]", turned("oak", "minecraft:nether_wart_block"));
        assertEquals("minecraft:nether_wart_block", turned("crimson", "minecraft:oak_leaves[distance=1,persistent=false]"));
    }
}
