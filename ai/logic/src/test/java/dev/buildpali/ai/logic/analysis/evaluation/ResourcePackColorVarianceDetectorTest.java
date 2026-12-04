package dev.buildpali.ai.logic.analysis.evaluation;

import org.junit.jupiter.api.Test;

import java.util.HashMap;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertTrue;

/** Pins that blocks whose colour differs widely between resource packs are flagged as high variance. */
class ResourcePackColorVarianceDetectorTest {

    @Test
    void detectsHighVarianceBlocksAcrossResourcePacks() {
        ResourcePackColorVarianceDetector detector = new ResourcePackColorVarianceDetector();

        Map<String, Map<String, Integer>> packColors = new HashMap<>();
        Map<String, Integer> vanilla = new HashMap<>();
        vanilla.put("minecraft:stone", 0x7A7A7A);
        vanilla.put("minecraft:oak_planks", 0xAF8F55);
        packColors.put("vanilla", vanilla);

        Map<String, Integer> cartoon = new HashMap<>();
        cartoon.put("minecraft:stone", 0xA8A8A8);
        cartoon.put("minecraft:oak_planks", 0xFFCC66);
        packColors.put("cartoon", cartoon);

        Map<String, Integer> dark = new HashMap<>();
        dark.put("minecraft:stone", 0x4A4A4A);
        dark.put("minecraft:oak_planks", 0x6C4C24);
        packColors.put("dark", dark);

        Map<String, ResourcePackColorVarianceDetector.ColorVariance> result = detector.detectVariance(packColors);

        assertTrue(result.get("minecraft:oak_planks").isHighVariance());
        assertTrue(result.get("minecraft:stone").getAverageDistance() > 0.0);
    }
}

