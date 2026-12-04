package dev.buildpali.ai.logic.pipeline.schema;
import java.util.Set;


import org.junit.jupiter.api.Test;

import java.util.Collections;
import java.util.HashMap;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Pins the building-generation model, request and response carrying hierarchy-aware data, and inline schema adapters. */
class BuildingGenerationSchemaTest {

    @Test
    void buildsModelRequestAndResponseWithHierarchyAwareData() {
        BuildingGenerationModel model = BuildingGenerationModel.builder()
                .id("building-generation")
                .displayName("Building Generation")
                .version("1.0.0")
                .provider("buildpali")
                .addCapability("occupancy-first")
                .addCapability("hierarchical-labels")
                .addSupportedRole("structural")
                .addSupportedFamily("stone")
                .addSupportedSubtype("stairs")
                .maxSizeX(128)
                .maxSizeY(96)
                .maxSizeZ(128)
                .constraint("modLoader", "fabric")
                .build();

        Map<String, Object> terrain = new HashMap<String, Object>();
        terrain.put("surfaceHeight", 72);
        terrain.put("slope", 0.12d);

        BuildingGenerationRequest request = BuildingGenerationRequest.builder()
                .requestId("req-001")
                .modelId(model.id())
                .modLoader("fabric")
                .minecraftVersion("1.21.1")
                .addActiveMod("buildpali")
                .addAllowedBlock("minecraft:stone_bricks")
                .addForbiddenBlock("minecraft:barrier")
                .style("medieval")
                .structureType("castle")
                .scale("large")
                .theme("stone_heavy")
                .addPriority("stability")
                .addPriority("symmetry")
                .origin(0, 72, 0)
                .size(64, 32, 64)
                .rotation("north")
                .grounded(true)
                .hierarchyDepth(5)
                .terrainSummary(terrain)
                .contextNote("biome", "plains")
                .build();

        Map<String, String> state = new HashMap<String, String>();
        state.put("facing", "north");
        state.put("half", "bottom");

        BuildingGenerationResponse response = BuildingGenerationResponse.builder()
                .requestId(request.requestId())
                .modelId(model.id())
                .success(true)
                .message("ok")
                .addWarning("fallback material used")
                .addPrediction(new BuildingGenerationResponse.HierarchicalVoxelPrediction(
                        0, 0, 0, true, "structural", "stone", "stairs", "minecraft:stone_brick_stairs", state))
                .addPlacement(new BuildingGenerationResponse.BlockPlacement(
                        0, 0, 0, "minecraft:stone_brick_stairs", state))
                .metric("elapsedMs", 12L)
                .build();

        assertEquals("building-generation", model.id());
        assertTrue(model.occupancyFirst());
        assertTrue(model.hierarchicalLabels());
        assertTrue(model.supportsCapability("occupancy-first"));
        assertEquals(1, model.supportedRoles().size());
        assertEquals(1, model.supportedFamilies().size());
        assertEquals(1, model.supportedSubtypes().size());
        assertEquals(128, model.maxSizeX());
        assertEquals(96, model.maxSizeY());
        assertEquals(128, model.maxSizeZ());

        assertEquals("req-001", request.requestId());
        assertEquals("fabric", request.modLoader());
        assertEquals(1, request.activeMods().size());
        assertEquals(1, request.allowedBlocks().size());
        assertEquals(1, request.forbiddenBlocks().size());
        assertEquals(64, request.sizeX());
        assertEquals(72, request.originY());
        assertFalse(request.mirror());
        assertTrue(request.grounded());
        assertEquals(5, request.hierarchyDepth());
        assertEquals(72, request.terrainSummary().get("surfaceHeight"));

        assertEquals("building.generation.response", response.type());
        assertEquals("req-001", response.requestId());
        assertEquals("building.generation.response{requestId=req-001, modelId=building-generation, success=true, warningCount=1, predictionCount=1, placementCount=1}", response.summary());
        assertEquals(1, response.predictionCount());
        assertEquals(1, response.placementCount());
        assertEquals("minecraft:stone_brick_stairs", response.predictions().get(0).blockId());
        assertEquals("north", response.placements().get(0).blockState().get("facing"));
        assertEquals(12L, response.metrics().get("elapsedMs"));
    }

    @Test
    void schemaCanBeImplementedInlineForAdapters() {
        BuildingGenerationSchema schema = new BuildingGenerationSchema() {
            @Override
            public String id() {
                return "building-generation";
            }

            @Override
            public String displayName() {
                return "Building Generation";
            }

            @Override
            public String version() {
                return "1.0.0";
            }

            @Override
            public BuildingGenerationModel model() {
                return BuildingGenerationModel.builder().id(id()).displayName(displayName()).version(version()).build();
            }

            @Override
            public Set<String> supportedRoles() {
                return Collections.singleton("structural");
            }

            @Override
            public Set<String> supportedFamilies() {
                return Collections.singleton("stone");
            }

            @Override
            public Set<String> supportedSubtypes() {
                return Collections.singleton("wall");
            }

            @Override
            public BuildingGenerationResponse generate(BuildingGenerationRequest request) {
                return BuildingGenerationResponse.builder()
                        .requestId(request.requestId())
                        .modelId(id())
                        .success(true)
                        .message("generated")
                        .build();
            }
        };

        BuildingGenerationRequest request = BuildingGenerationRequest.builder()
                .requestId("req-002")
                .modelId("building-generation")
                .build();

        assertEquals("building-generation", schema.id());
        assertEquals("Building Generation", schema.displayName());
        assertEquals("1.0.0", schema.version());
        assertEquals("building-generation", schema.model().id());
        assertTrue(schema.supportedRoles().contains("structural"));
        assertEquals("generated", schema.generate(request).message());
    }
}

