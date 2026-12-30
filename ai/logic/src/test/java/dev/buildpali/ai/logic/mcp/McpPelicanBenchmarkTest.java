package dev.buildpali.ai.logic.mcp;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import dev.buildpali.api.world.BlockPos3i;
import org.junit.jupiter.api.Test;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * ROADMAP Phase 2: 3D-SVG pre-application structural integrity & "3D Pelican" composite golden benchmark.
 */
class McpPelicanBenchmarkTest {

    @Test
    void validComposite3dPelicanPassesGroundedConnectivityBenchmark() {
        Map<BlockPos3i, String> pelican = buildValidPelicanVoxelAssembly(64);
        McpStructureIntegrityValidator.IntegrityReport report =
                McpStructureIntegrityValidator.validate(pelican, 64);

        assertTrue(report.isValid(), report.toCritiquePrompt());
        assertEquals(0, report.getFloatingBlockCount());
        assertEquals(1, report.getConnectedComponents());
        assertTrue(report.getGroundedBlockCount() >= 4, "Webbed feet must anchor to ground Y=64");
        assertEquals(1.0, report.getConnectivityRatio(), 1e-9);
        assertTrue(report.toCritiquePrompt().contains("3D-SVG Integrity PASS"));
    }

    @Test
    void brokenPelicanWithFloatingBeakAndDetachedWingFailsWithCritiqueFeedback() {
        Map<BlockPos3i, String> broken = buildValidPelicanVoxelAssembly(64);
        // Detach beak pouch 2 blocks forward without neck joint & float a disconnected wing tip
        broken.put(BlockPos3i.of(0, 70, 5), "minecraft:yellow_terracotta");
        broken.put(BlockPos3i.of(4, 68, 0), "minecraft:white_wool");

        McpStructureIntegrityValidator.IntegrityReport report =
                McpStructureIntegrityValidator.validate(broken, 64);

        assertFalse(report.isValid());
        assertEquals(2, report.getFloatingBlockCount());
        assertEquals(3, report.getConnectedComponents());
        assertTrue(report.getConnectivityRatio() < 1.0);
        assertTrue(report.toCritiquePrompt().contains("3D-SVG Integrity FAIL"));
        assertTrue(report.toCritiquePrompt().contains("2 of "));
    }

    @Test
    void compositeArchwayPavilionDetectsPassableOpeningAndEditProposalEmbedsIntegrityJson() {
        Map<BlockPos3i, String> pavilion = new LinkedHashMap<BlockPos3i, String>();
        int groundY = 64;
        // 3x1 floor along X=(-1..1), Z=0
        for (int x = -1; x <= 1; x++) {
            pavilion.put(BlockPos3i.of(x, groundY, 0), "minecraft:stone_bricks");
        }
        // Left & right pillars at X=-1 and X=1, Y=(65..67), leaving X=0 open at Y=65,66 (1x2 doorway)
        for (int y = groundY + 1; y <= groundY + 3; y++) {
            pavilion.put(BlockPos3i.of(-1, y, 0), "minecraft:polished_andesite");
            pavilion.put(BlockPos3i.of(1, y, 0), "minecraft:polished_andesite");
        }
        // Arch lintel / keystone at Y=67, X=0
        pavilion.put(BlockPos3i.of(0, groundY + 3, 0), "minecraft:chiseled_stone_bricks");

        McpStructureIntegrityValidator.IntegrityReport report =
                McpStructureIntegrityValidator.validate(pavilion, groundY);
        assertTrue(report.isValid());
        assertEquals(0, report.getFloatingBlockCount());
        assertTrue(report.hasPassableOpening(), "1x2 doorway framed by pillars must be detected");

        EditProposal proposal = new EditProposal(
                "prop-pelican-arch",
                TestCallers.at("sess-1", AccessLevel.PROPOSE),
                "overworld",
                null,
                "archway benchmark",
                pavilion,
                Collections.<BlockPos3i, String>emptyMap(),
                BlockPos3i.of(-1, groundY, 0),
                BlockPos3i.of(1, groundY + 3, 0),
                EditProposal.Status.PENDING,
                1000L);
        JsonObject json = McpStructureIntegrityValidator.validate(proposal).toJson();
        assertTrue(json.get("valid").getAsBoolean());
        assertEquals(0, json.get("floatingBlockCount").getAsInt());
        assertTrue(json.get("hasPassableOpening").getAsBoolean());
    }

    /**
     * Builds a grounded, face-connected 3D Pelican voxel assembly:
     * webbed feet (y=64) -> legs (y=65..66) -> torso & folded wings (y=67..68) -> neck (y=69) -> head & pouched beak (y=70).
     */
    private static Map<BlockPos3i, String> buildValidPelicanVoxelAssembly(int groundY) {
        Map<BlockPos3i, String> blocks = new LinkedHashMap<BlockPos3i, String>();
        // Webbed feet + center bridge at groundY
        blocks.put(BlockPos3i.of(-1, groundY, 0), "minecraft:orange_terracotta");
        blocks.put(BlockPos3i.of(-1, groundY, 1), "minecraft:orange_terracotta");
        blocks.put(BlockPos3i.of(1, groundY, 0), "minecraft:orange_terracotta");
        blocks.put(BlockPos3i.of(1, groundY, 1), "minecraft:orange_terracotta");

        // Legs (y = groundY + 1..2)
        for (int dy = 1; dy <= 2; dy++) {
            blocks.put(BlockPos3i.of(-1, groundY + dy, 0), "minecraft:orange_terracotta");
            blocks.put(BlockPos3i.of(1, groundY + dy, 0), "minecraft:orange_terracotta");
        }

        // Torso & wings (y = groundY + 3..4, x = -2..2, z = -1..1)
        for (int dy = 3; dy <= 4; dy++) {
            for (int x = -1; x <= 1; x++) {
                for (int z = -1; z <= 1; z++) {
                    blocks.put(BlockPos3i.of(x, groundY + dy, z), "minecraft:white_concrete");
                }
            }
            // Folded wings connected at x = -2 and x = 2
            blocks.put(BlockPos3i.of(-2, groundY + dy, 0), "minecraft:light_gray_wool");
            blocks.put(BlockPos3i.of(2, groundY + dy, 0), "minecraft:light_gray_wool");
        }

        // Neck (y = groundY + 5)
        blocks.put(BlockPos3i.of(0, groundY + 5, 1), "minecraft:white_concrete");

        // Head & iconic pelican beak + gular pouch (y = groundY + 5..6, z = 1..3)
        blocks.put(BlockPos3i.of(0, groundY + 6, 1), "minecraft:white_concrete");
        blocks.put(BlockPos3i.of(0, groundY + 6, 2), "minecraft:yellow_terracotta");
        blocks.put(BlockPos3i.of(0, groundY + 6, 3), "minecraft:yellow_terracotta");
        blocks.put(BlockPos3i.of(0, groundY + 5, 2), "minecraft:orange_terracotta");
        blocks.put(BlockPos3i.of(0, groundY + 5, 3), "minecraft:orange_terracotta");
        return blocks;
    }
}
