package dev.buildpali.ai.logic.analysis.evaluation;

import org.junit.jupiter.api.Test;

import java.util.HashMap;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertTrue;

class ResourcePackColorVarianceDetectorTest {

    @Test
    void detectsHighVarianceBlocksAcrossResourcePacks() {
        ResourcePackColorVarianceDetector detector = new ResourcePackColorVarianceDetector();

        Map<String, Map<String, Integer>> packColors = new HashMap<>();
        packColors.put("vanilla", Map.of(
            "minecraft:stone", 0x7A7A7A,
            "minecraft:oak_planks", 0xAF8F55
        ));
        packColors.put("cartoon", Map.of(
            "minecraft:stone", 0xA8A8A8,
            "minecraft:oak_planks", 0xFFCC66
        ));
        packColors.put("dark", Map.of(
            "minecraft:stone", 0x4A4A4A,
            "minecraft:oak_planks", 0x6C4C24
        ));

        Map<String, ResourcePackColorVarianceDetector.ColorVariance> result = detector.detectVariance(packColors);

        assertTrue(result.get("minecraft:oak_planks").isHighVariance());
        assertTrue(result.get("minecraft:stone").getAverageDistance() > 0.0);
    }
}

