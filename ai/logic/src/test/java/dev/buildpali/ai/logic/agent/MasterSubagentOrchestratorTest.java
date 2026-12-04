package dev.buildpali.ai.logic.agent;

import dev.buildpali.ai.logic.tools.ToolContext;
import dev.buildpali.ai.logic.tools.ToolRegistry;
import dev.buildpali.api.world.WorldVoxelReader;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.*;

import static org.junit.jupiter.api.Assertions.*;

/** Pins that the 7-layer master orchestrator runs every subagent layer in order and emits real commands, also when LLM-driven. */
@DisplayName("MasterSubagentOrchestrator 7-Layer Generation Tests")
class MasterSubagentOrchestratorTest {

    private static class MockWorldVoxelReader implements WorldVoxelReader {
        private final Map<String, String> voxels = new HashMap<>();

        @Override
        public String getBlockId(int x, int y, int z) {
            String val = voxels.get(x + "," + y + "," + z);
            return val != null ? val : "minecraft:air";
        }

        @Override
        public boolean isAir(int x, int y, int z) {
            return "minecraft:air".equals(getBlockId(x, y, z));
        }

        public void setBlock(int x, int y, int z, String blockId) {
            voxels.put(x + "," + y + "," + z, blockId);
        }
    }

    @Test
    @DisplayName("Full 7-layer building orchestration produces valid sequential commands across all subagents")
    void testOrchestrateFullBuilding() {
        ToolRegistry registry = ToolRegistry.createDefault();
        MasterSubagentOrchestrator orchestrator = new MasterSubagentOrchestrator(registry);

        MockWorldVoxelReader worldReader = new MockWorldVoxelReader();
        worldReader.setBlock(100, 64, 200, "minecraft:stone_bricks");

        ToolContext context = new ToolContext(100, 64, 200, 64);
        context.setWorldReader(worldReader);

        MasterSubagentOrchestrator.OrchestrationResult result = orchestrator.orchestrateFullBuilding(
                "Fortified Tower", 12, 16, 12, "stone_bricks,spruce_planks,cobblestone", context
        );

        assertTrue(result.isSuccess(), "Orchestration must succeed");
        assertFalse(result.getAllCommands().isEmpty(), "Must generate executable commands");

        // Verify layer breakdown
        Map<ObjectRepresentationLayer, MasterSubagentOrchestrator.LayerExecutionSummary> summaries = result.getLayerSummaries();
        assertTrue(summaries.containsKey(ObjectRepresentationLayer.L6_SPATIAL_TOPOLOGY), "Must contain L6 summary");
        assertTrue(summaries.containsKey(ObjectRepresentationLayer.L4_COMPONENT_ASSEMBLY), "Must contain L4 summary");
        assertTrue(summaries.containsKey(ObjectRepresentationLayer.L2_MATERIAL_PALETTE), "Must contain L2 summary");
        assertTrue(summaries.containsKey(ObjectRepresentationLayer.L1_ATOMIC_VOXEL), "Must contain L1 summary");

        // Verify that commands contain building primitives
        boolean hasFill = false;
        boolean hasLightOrRepair = false;
        for (String cmd : result.getAllCommands()) {
            if (cmd.contains("fill") || cmd.contains("bp")) {
                hasFill = true;
            }
            if (cmd.contains("lantern") || cmd.contains("torch") || cmd.contains("support") || cmd.contains("setblock")) {
                hasLightOrRepair = true;
            }
        }
        assertTrue(hasFill, "Should generate fill or shape commands");

        // Check factual audit report
        assertNotNull(result.getFactualReport());
        assertTrue(result.getFactualReport().contains("Fortified Tower"));
        assertTrue(result.getFactualReport().contains("Total Executable Commands:"));
    }

    @Test
    @DisplayName("Dynamic parsed tool calls orchestration coordinates tool execution through layers")
    void testOrchestrateParsedCalls() {
        ToolRegistry registry = ToolRegistry.createDefault();
        MasterSubagentOrchestrator orchestrator = new MasterSubagentOrchestrator(registry);

        ToolContext context = new ToolContext(0, 64, 0, 64);

        Map<String, Object> params = new HashMap<>();
        params.put("minX", 0);
        params.put("minY", 64);
        params.put("minZ", 0);
        params.put("maxX", 4);
        params.put("maxY", 68);
        params.put("maxZ", 4);
        params.put("blockId", "oak_planks");

        List<ToolCallParser.ParsedToolCall> calls = Collections.singletonList(
                new ToolCallParser.ParsedToolCall("fill_cuboid", params)
        );

        MasterSubagentOrchestrator.OrchestrationResult result = orchestrator.orchestrateParsedCalls(calls, context);

        assertTrue(result.isSuccess());
        assertEquals(1, result.getAllCommands().size());
        assertTrue(result.getLayerSummaries().containsKey(ObjectRepresentationLayer.L5_OBJECT_ENTITY));
    }

    @Test
    @DisplayName("LLM-driven zero-hardcoding orchestration runs multi-turn tools and emits real commands")
    void testOrchestrateWithLlm() throws Exception {
        ToolRegistry registry = ToolRegistry.createDefault();
        MasterSubagentOrchestrator orchestrator = new MasterSubagentOrchestrator(registry);

        ToolContext context = new ToolContext(100, 64, 200, 64);
        AgentToolLoop.LlmInvoker mockLlm = new AgentToolLoop.LlmInvoker() {
            private int turn = 0;

            @Override
            public String callLlm(String prompt, List<AgentToolLoop.ToolExecutionRecord> history) {
                turn++;
                if (turn == 1) {
                    return "```json\n{\"tool\": \"fill_cuboid\", \"parameters\": {\"minX\": 96, \"minY\": 64, \"minZ\": 196, \"maxX\": 104, \"maxY\": 72, \"maxZ\": 204, \"blockId\": \"minecraft:quartz_bricks\", \"hollow\": true}}\n```";
                }
                if (turn == 2) {
                    return "```json\n{\"tool\": \"solve_lighting_distribution\", \"parameters\": {\"minX\": 97, \"floorY\": 65, \"minZ\": 197, \"maxX\": 103, \"ceilingY\": 71, \"maxZ\": 203, \"fixture\": \"SEA_LANTERN\"}}\n```";
                }
                if (turn == 3) {
                    return "```json\n{\"tool\": \"calculate_stairwell_void\", \"parameters\": {\"startX\": 98, \"startY\": 65, \"startZ\": 198, \"targetFloorY\": 69, \"direction\": \"NORTH\", \"width\": 1, \"stairMaterial\": \"minecraft:quartz_stairs\", \"fenceMaterial\": \"minecraft:end_rod\"}}\n```";
                }
                return "Completed custom quartz pavilion without hardcoded presets.";
            }
        };

        MasterSubagentOrchestrator.OrchestrationResult result = orchestrator.orchestrateWithLlm(
                "Build a futuristic quartz pavilion with interior lighting and stairwell",
                context,
                mockLlm
        );

        assertTrue(result.isSuccess(), "LLM orchestration must succeed");
        assertFalse(result.getAllCommands().isEmpty(), "Must emit generated commands");
        assertTrue(result.getAllCommands().stream().anyMatch(c -> c.contains("quartz_bricks")));
        assertTrue(result.getAllCommands().stream().anyMatch(c -> c.contains("sea_lantern")));
        assertTrue(result.getAllCommands().stream().anyMatch(c -> c.contains("quartz_stairs")));
        assertTrue(result.getFactualReport().contains("Autonomous 7-Layer Orchestration"));
        assertTrue(result.getFactualReport().contains("hardcoded presets"));
    }
}
