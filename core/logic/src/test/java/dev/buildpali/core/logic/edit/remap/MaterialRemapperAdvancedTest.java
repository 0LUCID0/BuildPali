package dev.buildpali.core.logic.edit.remap;

import dev.buildpali.core.logic.edit.remap.MaterialRemapper.BlockEntry;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.*;
import java.util.function.Predicate;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Advanced integration tests for MaterialRemapper (tokens, colors, mods, namespaces).
 */
class MaterialRemapperAdvancedTest {

    private Set<String> registry;
    private Predicate<String> registryChecker;

    private static Map<String, String> mapOf(String... pairs) {
        Map<String, String> map = new HashMap<>();
        for (int i = 0; i < pairs.length; i += 2) {
            map.put(pairs[i], pairs[i + 1]);
        }
        return map;
    }

    @BeforeEach
    void setUp() {
        registry = new HashSet<>(Arrays.asList(
            "minecraft:oak_planks", "minecraft:spruce_planks", "minecraft:birch_planks",
            "minecraft:oak_stairs", "minecraft:spruce_stairs", "minecraft:birch_stairs"
        ));
        registryChecker = id -> registry.contains(id);
    }

    @Test
    @DisplayName("Normalize token plurals and variants")
    void testNormalizeToken() {
        assertEquals("oak", MaterialRemapper.normalizeToken("oaks"));
        assertEquals("birch", MaterialRemapper.normalizeToken("birches"));
        assertEquals("birch", MaterialRemapper.normalizeToken("birchs"));
        assertEquals("cherry", MaterialRemapper.normalizeToken("cherries"));
        assertEquals("spruce", MaterialRemapper.normalizeToken("spruces"));
        assertEquals("red", MaterialRemapper.normalizeToken("reds"));
        assertEquals("blue", MaterialRemapper.normalizeToken("blues"));
        assertEquals("stone", MaterialRemapper.normalizeToken("stones"));
        assertEquals("gray", MaterialRemapper.normalizeToken("greys"));
        assertEquals("gray", MaterialRemapper.normalizeToken("grays"));
        assertEquals("light_gray", MaterialRemapper.normalizeToken("light_greys"));
        assertEquals("glass", MaterialRemapper.normalizeToken("glasses"));
        assertEquals("grass", MaterialRemapper.normalizeToken("grass"));
        assertEquals("oak", MaterialRemapper.normalizeToken(">oaks>"));
        assertEquals("", MaterialRemapper.normalizeToken(""));
        assertEquals("", MaterialRemapper.normalizeToken(null));
    }

    @Test
    @DisplayName("Plural material remapping (oaks -> birches/birchs)")
    void testPluralRemapping() {
        MaterialRemapper remapper1 = new MaterialRemapper("oaks", "birches", registryChecker);
        RemapResult result1 = remapper1.remap("minecraft:oak_planks", Collections.emptyMap());
        assertTrue(result1.isRemapped());
        assertEquals("minecraft:birch_planks", result1.getTargetId());

        MaterialRemapper remapper2 = new MaterialRemapper("oaks", "birchs", registryChecker);
        RemapResult result2 = remapper2.remap("minecraft:oak_stairs", mapOf("facing", "south"));
        assertTrue(result2.isRemapped());
        assertEquals("minecraft:birch_stairs", result2.getTargetId());
        assertEquals("south", result2.getPreservedProperties().get("facing"));
    }

    @Test
    @DisplayName("Color remapping (reds -> blues)")
    void testColorRemapping() {
        registry.add("minecraft:red_wool");
        registry.add("minecraft:blue_wool");
        registry.add("minecraft:red_concrete");
        registry.add("minecraft:blue_concrete");
        registry.add("minecraft:red_bed");
        registry.add("minecraft:blue_bed");
        registry.add("minecraft:red_glazed_terracotta");
        registry.add("minecraft:blue_glazed_terracotta");
        registry.add("minecraft:red_shulker_box");
        registry.add("minecraft:blue_shulker_box");

        MaterialRemapper remapper = new MaterialRemapper("reds", "blues", registryChecker);

        RemapResult wool = remapper.remap("minecraft:red_wool", Collections.emptyMap());
        assertTrue(wool.isRemapped());
        assertEquals("minecraft:blue_wool", wool.getTargetId());

        RemapResult concrete = remapper.remap("minecraft:red_concrete", Collections.emptyMap());
        assertTrue(concrete.isRemapped());
        assertEquals("minecraft:blue_concrete", concrete.getTargetId());

        RemapResult bed = remapper.remap("minecraft:red_bed", mapOf("facing", "north", "part", "head"));
        assertTrue(bed.isRemapped());
        assertEquals("minecraft:blue_bed", bed.getTargetId());
        assertEquals("north", bed.getPreservedProperties().get("facing"));
        assertEquals("head", bed.getPreservedProperties().get("part"));

        RemapResult glazed = remapper.remap("minecraft:red_glazed_terracotta", mapOf("facing", "west"));
        assertTrue(glazed.isRemapped());
        assertEquals("minecraft:blue_glazed_terracotta", glazed.getTargetId());
        assertEquals("west", glazed.getPreservedProperties().get("facing"));
    }

    @Test
    @DisplayName("Modded block remapping (mod_a:fir -> mod_b:redwood)")
    void testModdedBlockRemapping() {
        registry.add("biomesoplenty:fir_planks");
        registry.add("biomesoplenty:redwood_planks");
        registry.add("biomesoplenty:fir_log");
        registry.add("biomesoplenty:redwood_log");
        registry.add("create:cut_granite");
        registry.add("create:cut_diorite");

        MaterialRemapper remapper1 = new MaterialRemapper("fir", "redwood", registryChecker);
        RemapResult bopResult = remapper1.remap("biomesoplenty:fir_planks", Collections.emptyMap());
        assertTrue(bopResult.isRemapped());
        assertEquals("biomesoplenty:redwood_planks", bopResult.getTargetId());

        MaterialRemapper remapper2 = new MaterialRemapper("granite", "diorite", registryChecker);
        RemapResult createResult = remapper2.remap("create:cut_granite", Collections.emptyMap());
        assertTrue(createResult.isRemapped());
        assertEquals("create:cut_diorite", createResult.getTargetId());
    }

    @Test
    @DisplayName("Dynamic arbitrary token, prefix, and compound block remapping")
    void testDynamicPrefixAndArbitraryTokenRemapping() {
        registry.add("minecraft:stripped_oak_log");
        registry.add("minecraft:stripped_spruce_log");
        registry.add("minecraft:potted_oak_sapling");
        registry.add("minecraft:potted_spruce_sapling");
        registry.add("minecraft:cut_sandstone");
        registry.add("minecraft:smooth_sandstone");
        registry.add("create:andesite_casing");
        registry.add("create:brass_casing");

        MaterialRemapper remapper1 = new MaterialRemapper("oaks", "spruces", registryChecker);
        RemapResult stripped = remapper1.remap("minecraft:stripped_oak_log", Collections.emptyMap());
        assertTrue(stripped.isRemapped());
        assertEquals("minecraft:stripped_spruce_log", stripped.getTargetId());

        RemapResult potted = remapper1.remap("minecraft:potted_oak_sapling", Collections.emptyMap());
        assertTrue(potted.isRemapped());
        assertEquals("minecraft:potted_spruce_sapling", potted.getTargetId());

        MaterialRemapper remapper2 = new MaterialRemapper("cut", "smooth", registryChecker);
        RemapResult cutToSmooth = remapper2.remap("minecraft:cut_sandstone", Collections.emptyMap());
        assertTrue(cutToSmooth.isRemapped());
        assertEquals("minecraft:smooth_sandstone", cutToSmooth.getTargetId());

        MaterialRemapper remapper3 = new MaterialRemapper("andesite", "brass", registryChecker);
        RemapResult casing = remapper3.remap("create:andesite_casing", Collections.emptyMap());
        assertTrue(casing.isRemapped());
        assertEquals("create:brass_casing", casing.getTargetId());
    }

    @Test
    @DisplayName("Cross-namespace dynamic remapping (vanilla <-> mod)")
    void testCrossNamespaceRemapping() {
        registry.add("minecraft:oak_planks");
        registry.add("biomesoplenty:fir_planks");
        registry.add("minecraft:oak_stairs");
        registry.add("biomesoplenty:fir_stairs");

        MaterialRemapper vToM = new MaterialRemapper("oak", "biomesoplenty:fir", registryChecker);
        RemapResult r1 = vToM.remap("minecraft:oak_planks", Collections.emptyMap());
        assertTrue(r1.isRemapped());
        assertEquals("biomesoplenty:fir_planks", r1.getTargetId());

        MaterialRemapper mToV = new MaterialRemapper("biomesoplenty:fir", "oak", registryChecker);
        RemapResult r2 = mToV.remap("biomesoplenty:fir_stairs", mapOf("facing", "east"));
        assertTrue(r2.isRemapped());
        assertEquals("minecraft:oak_stairs", r2.getTargetId());
        assertEquals("east", r2.getPreservedProperties().get("facing"));
    }
}
