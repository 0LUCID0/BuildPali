package dev.buildpali.ai.logic.analysis.redstone;

import dev.buildpali.ai.logic.analysis.redstone.RedstoneCircuitProfile.ComponentType;
import org.junit.jupiter.api.Test;

import java.util.Arrays;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class RedstoneCircuitAnalyzerTest {

    @Test
    void analyzesCompactRedstoneCircuitAndSuggestsImprovements() {
        RedstoneCircuitProfile profile = RedstoneCircuitAnalyzer.analyze(Arrays.asList(
                "minecraft:lever",
                "minecraft:redstone_wire",
                "minecraft:redstone_wire",
                "minecraft:repeater",
                "minecraft:comparator",
                "minecraft:observer",
                "minecraft:sticky_piston",
                "minecraft:stone_bricks"
        ), 8, 4, 8);

        assertEquals(8, profile.totalBlocks());
        assertTrue(profile.redstoneRelatedBlocks() >= 6);
        assertTrue(profile.componentCounts().get(ComponentType.SIGNAL) >= 3);
        assertTrue(profile.compactnessScore() >= 0);
        assertTrue(profile.summary().contains("compactness="));
        assertTrue(profile.optimizationHints().size() >= 1);
    }
}
