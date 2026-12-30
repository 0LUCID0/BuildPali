package dev.buildpali.core.logic.analysis;

import org.junit.jupiter.api.Test;

import java.util.Arrays;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Pins the role, family and subtype the material classifier gives known blocks, and its per-layer block counts. */
class MaterialClassifierHierarchyTest {

    @Test
    void classifiesRoleFamilySubtypeForKnownBlocks() {
        MaterialClassifier.BlockHierarchy stairs = MaterialClassifier.classifyHierarchy("minecraft:stone_brick_stairs");
        assertEquals(MaterialClassifier.BlockRole.STRUCTURAL, stairs.role());
        assertEquals("stone", stairs.family());
        assertEquals(MaterialClassifier.BlockSubtype.STAIRS, stairs.subtype());

        MaterialClassifier.BlockHierarchy glass = MaterialClassifier.classifyHierarchy("minecraft:glass_pane");
        assertEquals(MaterialClassifier.BlockRole.TRANSPARENT, glass.role());
        assertEquals("glass", glass.family());
        assertEquals(MaterialClassifier.BlockSubtype.PANE, glass.subtype());

        MaterialClassifier.BlockHierarchy barrel = MaterialClassifier.classifyHierarchy("minecraft:barrel");
        assertEquals(MaterialClassifier.BlockRole.FUNCTIONAL, barrel.role());
        assertEquals("utility", barrel.family());
        assertEquals(MaterialClassifier.BlockSubtype.INTERACTIVE, barrel.subtype());
    }

    @Test
    void summarizesLayerCountsAcrossBlocks() {
        Map<String, Map<String, Integer>> summary = MaterialClassifier.summarizeLayers(Arrays.asList(
                "minecraft:stone_bricks",
                "minecraft:stone_brick_stairs",
                "minecraft:glass_pane",
                "minecraft:barrel"
        ));

        assertTrue(summary.containsKey("role"));
        assertTrue(summary.containsKey("family"));
        assertTrue(summary.containsKey("subtype"));
        assertTrue(summary.get("role").get("structural") >= 2);
        assertEquals(Integer.valueOf(1), summary.get("subtype").get("pane"));
    }
}

