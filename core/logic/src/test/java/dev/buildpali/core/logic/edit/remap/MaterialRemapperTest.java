package dev.buildpali.core.logic.edit.remap;

import dev.buildpali.core.logic.edit.remap.MaterialRemapper.BlockEntry;
import dev.buildpali.core.logic.edit.remap.MaterialRemapper.RemapResult;
import dev.buildpali.core.logic.edit.remap.MaterialRemapper.RemapStats;
import dev.buildpali.core.logic.edit.remap.MaterialRemapper.SkipReason;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.DisplayName;

import java.util.*;
import java.util.function.Predicate;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Unit tests for MaterialRemapper.
 */
class MaterialRemapperTest {

    // Simulated Minecraft registry
    private Set<String> registry;
    private Predicate<String> registryChecker;

    // Helper method for Java 8 compatibility
    private static Map<String, String> mapOf(String... pairs) {
        Map<String, String> map = new HashMap<>();
        for (int i = 0; i < pairs.length; i += 2) {
            map.put(pairs[i], pairs[i + 1]);
        }
        return map;
    }

    @BeforeEach
    void setUp() {
        // Populate a mock registry with common blocks
        registry = new HashSet<>();

        // Oak variants
        addBlockFamily("oak");
        // Spruce variants
        addBlockFamily("spruce");
        // Birch variants
        addBlockFamily("birch");
        // Stone variants
        registry.add("minecraft:stone");
        registry.add("minecraft:stone_stairs");
        registry.add("minecraft:stone_slab");
        registry.add("minecraft:stone_button");
        // Cobblestone variants
        registry.add("minecraft:cobblestone");
        registry.add("minecraft:cobblestone_stairs");
        registry.add("minecraft:cobblestone_slab");
        registry.add("minecraft:cobblestone_wall");
        // Special blocks
        registry.add("minecraft:air");
        registry.add("minecraft:glass");

        registryChecker = registry::contains;
    }

    private void addBlockFamily(String woodType) {
        registry.add("minecraft:" + woodType + "_log");
        registry.add("minecraft:" + woodType + "_wood");
        registry.add("minecraft:" + woodType + "_planks");
        registry.add("minecraft:" + woodType + "_stairs");
        registry.add("minecraft:" + woodType + "_slab");
        registry.add("minecraft:" + woodType + "_fence");
        registry.add("minecraft:" + woodType + "_fence_gate");
        registry.add("minecraft:" + woodType + "_door");
        registry.add("minecraft:" + woodType + "_trapdoor");
        registry.add("minecraft:" + woodType + "_button");
        registry.add("minecraft:" + woodType + "_pressure_plate");
        registry.add("minecraft:" + woodType + "_sign");
        registry.add("minecraft:" + woodType + "_leaves");
    }

    @Test
    @DisplayName("Basic oak to spruce remapping")
    void testBasicOakToSpruce() {
        MaterialRemapper remapper = new MaterialRemapper("oak", "spruce", registryChecker);

        RemapResult result = remapper.remap("minecraft:oak_planks", Collections.emptyMap());

        assertTrue(result.isRemapped());
        assertEquals("minecraft:oak_planks", result.getOriginalId());
        assertEquals("minecraft:spruce_planks", result.getTargetId());
    }

    @Test
    @DisplayName("Remaps all oak variants to spruce")
    void testRemapAllOakVariants() {
        MaterialRemapper remapper = new MaterialRemapper("oak", "spruce", registryChecker);

        String[] oakBlocks = {
            "minecraft:oak_log", "minecraft:oak_planks", "minecraft:oak_stairs",
            "minecraft:oak_slab", "minecraft:oak_fence", "minecraft:oak_door"
        };

        for (String oakBlock : oakBlocks) {
            RemapResult result = remapper.remap(oakBlock, Collections.emptyMap());
            assertTrue(result.isRemapped(), "Failed to remap: " + oakBlock);

            String expected = oakBlock.replace("oak", "spruce");
            assertEquals(expected, result.getTargetId());
        }

        RemapStats stats = remapper.getStats();
        assertEquals(oakBlocks.length, stats.getRemappedCount());
    }

    @Test
    @DisplayName("Preserves BlockState properties during remap")
    void testPropertyPreservation() {
        MaterialRemapper remapper = new MaterialRemapper("oak", "spruce", registryChecker);

        Map<String, String> stairProperties = new HashMap<>();
        stairProperties.put("facing", "north");
        stairProperties.put("half", "bottom");
        stairProperties.put("shape", "straight");
        stairProperties.put("waterlogged", "false");

        RemapResult result = remapper.remap("minecraft:oak_stairs", stairProperties);

        assertTrue(result.isRemapped());
        assertEquals("minecraft:spruce_stairs", result.getTargetId());

        Map<String, String> preserved = result.getPreservedProperties();
        assertEquals("north", preserved.get("facing"));
        assertEquals("bottom", preserved.get("half"));
        assertEquals("straight", preserved.get("shape"));
        assertEquals("false", preserved.get("waterlogged"));
    }

    @Test
    @DisplayName("Skips blocks without matching token")
    void testSkipsNonMatchingBlocks() {
        MaterialRemapper remapper = new MaterialRemapper("oak", "spruce", registryChecker);

        RemapResult result = remapper.remap("minecraft:stone", Collections.emptyMap());

        assertFalse(result.isRemapped());
        assertEquals(SkipReason.NO_MATCH, result.getSkipReason());
    }

    @Test
    @DisplayName("Skips when target doesn't exist in registry")
    void testSkipsInvalidTarget() {
        MaterialRemapper remapper = new MaterialRemapper("oak", "diamond", registryChecker);

        // "minecraft:diamond_planks" doesn't exist in our mock registry
        RemapResult result = remapper.remap("minecraft:oak_planks", Collections.emptyMap());

        assertFalse(result.isRemapped());
        assertEquals(SkipReason.TARGET_NOT_FOUND, result.getSkipReason());
    }

    @Test
    @DisplayName("Handles excluded blocks")
    void testExcludedBlocks() {
        Set<String> excluded = new HashSet<>();
        excluded.add("minecraft:oak_leaves");

        MaterialRemapper remapper = new MaterialRemapper(
            "oak", "spruce", registryChecker, null, excluded, false
        );

        // oak_leaves is excluded
        RemapResult leavesResult = remapper.remap("minecraft:oak_leaves", Collections.emptyMap());
        assertFalse(leavesResult.isRemapped());
        assertEquals(SkipReason.EXCLUDED, leavesResult.getSkipReason());

        // oak_planks is not excluded
        RemapResult planksResult = remapper.remap("minecraft:oak_planks", Collections.emptyMap());
        assertTrue(planksResult.isRemapped());
    }

    @Test
    @DisplayName("Case-insensitive matching")
    void testCaseInsensitiveMatching() {
        MaterialRemapper remapper = new MaterialRemapper(
            "OAK", "spruce", registryChecker, null, Collections.emptySet(), false
        );

        RemapResult result = remapper.remap("minecraft:oak_planks", Collections.emptyMap());
        assertTrue(result.isRemapped());
        assertEquals("minecraft:spruce_planks", result.getTargetId());
    }

    @Test
    @DisplayName("Case-sensitive matching when enabled")
    void testCaseSensitiveMatching() {
        MaterialRemapper remapper = new MaterialRemapper(
            "OAK", "spruce", registryChecker, null, Collections.emptySet(), true
        );

        // "OAK" doesn't match "oak" in case-sensitive mode
        RemapResult result = remapper.remap("minecraft:oak_planks", Collections.emptyMap());
        assertFalse(result.isRemapped());
        assertEquals(SkipReason.NO_MATCH, result.getSkipReason());
    }

    @Test
    @DisplayName("Statistics tracking")
    void testStatisticsTracking() {
        MaterialRemapper remapper = new MaterialRemapper("oak", "spruce", registryChecker);

        // Remap some blocks
        remapper.remap("minecraft:oak_planks", Collections.emptyMap());
        remapper.remap("minecraft:oak_stairs", Collections.emptyMap());
        remapper.remap("minecraft:stone", Collections.emptyMap()); // No match
        remapper.remap("minecraft:oak_log", Collections.emptyMap());

        RemapStats stats = remapper.getStats();
        assertEquals(4, stats.getTotalProcessed());
        assertEquals(3, stats.getRemappedCount());
        assertEquals(1, stats.getSkippedNoMatch());
        assertEquals(3, stats.getUniqueRemappings().size());
    }

    @Test
    @DisplayName("Batch remapping")
    void testBatchRemapping() {
        MaterialRemapper remapper = new MaterialRemapper("oak", "spruce", registryChecker);

        List<BlockEntry> blocks = Arrays.asList(
            new BlockEntry("minecraft:oak_planks"),
            new BlockEntry("minecraft:oak_stairs", mapOf("facing", "north")),
            new BlockEntry("minecraft:stone"),
            new BlockEntry("minecraft:oak_log")
        );

        List<RemapResult> results = remapper.remapBatch(blocks);

        assertEquals(4, results.size());
        assertTrue(results.get(0).isRemapped());
        assertTrue(results.get(1).isRemapped());
        assertFalse(results.get(2).isRemapped());
        assertTrue(results.get(3).isRemapped());
    }

    @Test
    @DisplayName("Builder pattern configuration")
    void testBuilderPattern() {
        MaterialRemapper remapper = MaterialRemapper.builder("oak", "birch")
            .registryChecker(registryChecker)
            .exclude("minecraft:oak_leaves", "minecraft:oak_log")
            .caseSensitive(false)
            .build();

        // oak_planks should remap
        RemapResult planksResult = remapper.remap("minecraft:oak_planks", Collections.emptyMap());
        assertTrue(planksResult.isRemapped());
        assertEquals("minecraft:birch_planks", planksResult.getTargetId());

        // oak_log is excluded
        RemapResult logResult = remapper.remap("minecraft:oak_log", Collections.emptyMap());
        assertFalse(logResult.isRemapped());
        assertEquals(SkipReason.EXCLUDED, logResult.getSkipReason());
    }

    @Test
    @DisplayName("Door property preservation (complex state)")
    void testDoorPropertyPreservation() {
        MaterialRemapper remapper = new MaterialRemapper("oak", "spruce", registryChecker);

        Map<String, String> doorProperties = new HashMap<>();
        doorProperties.put("facing", "south");
        doorProperties.put("half", "upper");
        doorProperties.put("hinge", "left");
        doorProperties.put("open", "false");
        doorProperties.put("powered", "false");

        RemapResult result = remapper.remap("minecraft:oak_door", doorProperties);

        assertTrue(result.isRemapped());
        assertEquals("minecraft:spruce_door", result.getTargetId());

        Map<String, String> preserved = result.getPreservedProperties();
        assertEquals(5, preserved.size());
        assertEquals("south", preserved.get("facing"));
        assertEquals("upper", preserved.get("half"));
        assertEquals("left", preserved.get("hinge"));
        assertEquals("false", preserved.get("open"));
    }

    @Test
    @DisplayName("Fence gate property preservation")
    void testFenceGatePropertyPreservation() {
        MaterialRemapper remapper = new MaterialRemapper("oak", "birch", registryChecker);

        Map<String, String> gateProperties = new HashMap<>();
        gateProperties.put("facing", "east");
        gateProperties.put("in_wall", "true");
        gateProperties.put("open", "true");
        gateProperties.put("powered", "false");

        RemapResult result = remapper.remap("minecraft:oak_fence_gate", gateProperties);

        assertTrue(result.isRemapped());
        assertEquals("minecraft:birch_fence_gate", result.getTargetId());
        assertEquals("east", result.getPreservedProperties().get("facing"));
        assertEquals("true", result.getPreservedProperties().get("in_wall"));
    }

    @Test
    @DisplayName("Stone type remapping")
    void testStoneTypeRemapping() {
        MaterialRemapper remapper = new MaterialRemapper("stone", "cobblestone", registryChecker);

        RemapResult stairsResult = remapper.remap("minecraft:stone_stairs",
            mapOf("facing", "west", "half", "top"));

        assertTrue(stairsResult.isRemapped());
        assertEquals("minecraft:cobblestone_stairs", stairsResult.getTargetId());
        assertEquals("west", stairsResult.getPreservedProperties().get("facing"));
    }

    @Test
    @DisplayName("Handles partial token matches correctly")
    void testPartialTokenMatches() {
        // "dark_oak" contains "oak" - make sure it's handled correctly
        registry.add("minecraft:dark_oak_planks");
        registry.add("minecraft:dark_spruce_planks"); // Hypothetical for test

        MaterialRemapper remapper = new MaterialRemapper("oak", "spruce", registryChecker);

        // "oak_planks" should become "spruce_planks"
        RemapResult result1 = remapper.remap("minecraft:oak_planks", Collections.emptyMap());
        assertTrue(result1.isRemapped());
        assertEquals("minecraft:spruce_planks", result1.getTargetId());

        // "dark_oak_planks" would become "dark_spruce_planks" (but may not exist)
        RemapResult result2 = remapper.remap("minecraft:dark_oak_planks", Collections.emptyMap());
        // This depends on whether "dark_spruce_planks" exists in registry
        // In our mock, it does now
        assertTrue(result2.isRemapped());
    }

    @Test
    @DisplayName("hasStateProperties utility method")
    void testHasStatePropertiesUtility() {
        assertTrue(MaterialRemapper.hasStateProperties("minecraft:oak_stairs"));
        assertTrue(MaterialRemapper.hasStateProperties("minecraft:spruce_slab"));
        assertTrue(MaterialRemapper.hasStateProperties("minecraft:oak_door"));
        assertTrue(MaterialRemapper.hasStateProperties("minecraft:birch_fence_gate"));
        assertTrue(MaterialRemapper.hasStateProperties("minecraft:oak_log"));

        assertFalse(MaterialRemapper.hasStateProperties("minecraft:stone"));
        assertFalse(MaterialRemapper.hasStateProperties("minecraft:oak_planks"));
        assertFalse(MaterialRemapper.hasStateProperties("minecraft:glass"));
    }

    @Test
    @DisplayName("Reset statistics")
    void testResetStatistics() {
        MaterialRemapper remapper = new MaterialRemapper("oak", "spruce", registryChecker);

        remapper.remap("minecraft:oak_planks", Collections.emptyMap());
        remapper.remap("minecraft:oak_stairs", Collections.emptyMap());

        assertEquals(2, remapper.getStats().getTotalProcessed());

        remapper.resetStats();

        assertEquals(0, remapper.getStats().getTotalProcessed());
        assertEquals(0, remapper.getStats().getRemappedCount());
    }

    @Test
    @DisplayName("Failed targets tracking")
    void testFailedTargetsTracking() {
        MaterialRemapper remapper = new MaterialRemapper("oak", "diamond", registryChecker);

        remapper.remap("minecraft:oak_planks", Collections.emptyMap());
        remapper.remap("minecraft:oak_stairs", Collections.emptyMap());
        remapper.remap("minecraft:oak_door", Collections.emptyMap());

        RemapStats stats = remapper.getStats();
        assertEquals(3, stats.getSkippedTargetNotFound());
        assertTrue(stats.getFailedTargets().contains("minecraft:diamond_planks"));
        assertTrue(stats.getFailedTargets().contains("minecraft:diamond_stairs"));
    }

    @Test
    @DisplayName("Large scale remapping performance")
    void testLargeScalePerformance() {
        MaterialRemapper remapper = new MaterialRemapper("oak", "spruce", registryChecker);

        // Create 10000 block entries
        List<BlockEntry> blocks = new ArrayList<>();
        String[] oakBlocks = {
            "minecraft:oak_planks", "minecraft:oak_stairs", "minecraft:oak_slab",
            "minecraft:oak_log", "minecraft:oak_fence", "minecraft:stone"
        };

        Map<String, String> props = mapOf("facing", "north", "half", "bottom");

        for (int i = 0; i < 10000; i++) {
            String blockId = oakBlocks[i % oakBlocks.length];
            blocks.add(new BlockEntry(blockId, props));
        }

        long startTime = System.nanoTime();
        List<RemapResult> results = remapper.remapBatch(blocks);
        long elapsed = (System.nanoTime() - startTime) / 1_000_000;

        assertEquals(10000, results.size());
        assertTrue(elapsed < 500, "Should complete in < 500ms, took " + elapsed + "ms");

        System.out.println("Large scale remap:");
        System.out.println("  Blocks processed: " + results.size());
        System.out.println("  Time: " + elapsed + " ms");
        System.out.println("  Stats: " + remapper.getStats());
    }
}

