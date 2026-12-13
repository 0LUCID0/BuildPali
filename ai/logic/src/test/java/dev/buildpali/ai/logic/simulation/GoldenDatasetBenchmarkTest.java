package dev.buildpali.ai.logic.simulation;

import dev.buildpali.ai.logic.agent.AgentToolLoop;
import dev.buildpali.ai.logic.agent.MasterSubagentOrchestrator;
import dev.buildpali.ai.logic.tools.ToolContext;
import dev.buildpali.ai.logic.tools.ToolRegistry;
import dev.buildpali.api.world.BlockPlacement;
import dev.buildpali.api.world.BlockPlacementBatch;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.*;

import static org.junit.jupiter.api.Assertions.*;

/** Pins golden cases: a watchtower meets structure and grounding criteria, placement batches round-trip, a tool loop is stable. */
@DisplayName("Golden Dataset Benchmark & Voxel Result Verification Tests")
class GoldenDatasetBenchmarkTest {

    @Test
    void replaysGeneratedBoxEditsAndReportsUnsupportedGeometry() {
        VirtualVoxelWorld world = new VirtualVoxelWorld();
        world.executeSingleCommand(dev.buildpali.api.command.syntax.BlockBoxArgument.singleBlockSet("stone", -1, 64, 2));
        assertEquals("stone", world.getBlockId(-1, 64, 2));
        world.executeSingleCommand("bp edit set dirt box=0,65,2..-1,64,2");
        assertEquals(4, world.countNonAir());
        world.executeSingleCommand("/bp edit set air box=-1,64,2..-1,64,2");
        assertEquals(3, world.countNonAir());
        assertEquals(0, world.skippedCommandCount());
        world.executeSingleCommand("bp edit set #wool box=0,0,0..0,0,0");
        world.executeSingleCommand("bp edit unknown");
        assertEquals(2, world.skippedCommandCount());
        assertEquals(3, world.countNonAir());
        world.clear();
        assertEquals(0, world.skippedCommandCount());
    }

    @Test
    void keywordCenterAndHollowMatchLegacyShapeVolumes() {
        for (String shape : Arrays.asList("cylinder stone 2 3", "cone stone 2 3", "sphere stone 2",
                "dome stone 2", "pyramid stone 5", "cuboid stone 5 3 5")) {
            for (boolean hollow : Arrays.asList(false, true)) {
                VirtualVoxelWorld legacy = new VirtualVoxelWorld();
                VirtualVoxelWorld current = new VirtualVoxelWorld();
                legacy.executeSingleCommand("bp generate " + shape + " -10 64 20" + (hollow ? " hollow" : ""));
                current.executeSingleCommand("bp generate " + shape + (hollow ? " hollow=true" : "") + " at=-10,64,20");
                assertTrue(legacy.countNonAir() > 0);
                assertEquals(legacy.getRawVoxels(), current.getRawVoxels(), shape);
            }
        }
    }

    @Test
    @DisplayName("Golden Benchmark 1: Medieval Watchtower satisfies structural, spatial, and grounding criteria")
    void testMedievalWatchtowerGoldenBenchmark() {
        ToolRegistry registry = ToolRegistry.createDefault();
        MasterSubagentOrchestrator orchestrator = new MasterSubagentOrchestrator(registry);

        VirtualVoxelWorld world = new VirtualVoxelWorld();
        ToolContext context = new ToolContext(100, 64, 200, 64);
        context.setWorldReader(world);

        // Run 7-layer orchestrator
        MasterSubagentOrchestrator.OrchestrationResult result = orchestrator.orchestrateFullBuilding(
                "Medieval Watchtower", 12, 16, 12, "stone_bricks,spruce_planks,cobblestone", context
        );

        assertTrue(result.isSuccess(), "Orchestration must succeed");
        assertFalse(result.getAllCommands().isEmpty(), "Commands must be generated");

        // Simulate all commands into virtual voxel world
        world.executeCommands(result.getAllCommands());

        // 1. Grounding criterion: Must have solid blocks on ground level (Y=64)
        int groundBlocks = world.countBlocksAtY(64);
        assertTrue(groundBlocks > 0, "Structure must have grounded foundation blocks at Y=64, found: " + groundBlocks);

        // 2. Vertical elevation criterion: Must reach roof/top elevation
        int topBlocks = world.countBlocksAtY(64 + 16);
        assertTrue(topBlocks > 0, "Structure must reach requested height elevation Y=80, found: " + topBlocks);

        // 3. Intermediate floor division criterion: Must have floor at intermediate level Y=72
        int midFloorBlocks = world.countBlocksAtY(64 + 8);
        assertTrue(midFloorBlocks > 0, "Intermediate floor must exist at Y=72, found: " + midFloorBlocks);

        // 4. Hollow cavity criterion: Interior center should not be solid block fill
        String interiorCenter = world.getBlockId(100, 68, 200);
        assertEquals("minecraft:air", interiorCenter, "Tower interior center must be hollow air");

        // 5. Volume safety criterion: Placed blocks must be within reasonable bounds
        int totalVoxels = world.countNonAir();
        assertTrue(totalVoxels > 50, "Total blocks should be substantial for a 12x16 tower: " + totalVoxels);
        assertTrue(totalVoxels < 50000, "Total blocks must not exceed safety envelope: " + totalVoxels);
    }

    @Test
    @DisplayName("Golden Benchmark 2: BlockPlacement IR batch deterministic placement and round-trip")
    void testBlockPlacementIrBatch() {
        VirtualVoxelWorld world = new VirtualVoxelWorld();
        BlockPlacementBatch batch = new BlockPlacementBatch();

        batch.add(new BlockPlacement(10, 64, 20, "minecraft:stone_bricks"));
        batch.add(new BlockPlacement(11, 64, 20, "minecraft:oak_planks"));
        batch.add(new BlockPlacement(12, 64, 20, "minecraft:lantern", Collections.singletonMap("hanging", "false")));

        assertEquals(3, batch.size());
        List<String> commands = batch.toSetblockCommands();
        assertEquals(3, commands.size());

        world.executeCommands(commands);

        assertEquals("minecraft:stone_bricks", world.getBlockId(10, 64, 20));
        assertEquals("minecraft:oak_planks", world.getBlockId(11, 64, 20));
        assertTrue(world.getBlockId(12, 64, 20).contains("lantern"));
    }

    @Test
    @DisplayName("Golden Benchmark 3: Multi-turn Tool Loop Golden ReAct Sequence")
    void testToolLoopGoldenScenario() throws Exception {
        ToolRegistry registry = ToolRegistry.createDefault();
        AgentToolLoop loop = new AgentToolLoop(registry, 4);

        VirtualVoxelWorld world = new VirtualVoxelWorld();
        ToolContext context = new ToolContext(0, 64, 0, 64);
        context.setWorldReader(world);

        final int[] turn = new int[]{0};
        AgentToolLoop.LlmInvoker invoker = (prompt, history) -> {
            turn[0]++;
            if (turn[0] == 1) {
                return "```json\n" +
                        "{\n" +
                        "  \"tool\": \"fill_cuboid\",\n" +
                        "  \"parameters\": {\n" +
                        "    \"minX\": 0, \"minY\": 64, \"minZ\": 0,\n" +
                        "    \"maxX\": 5, \"maxY\": 68, \"maxZ\": 5,\n" +
                        "    \"blockId\": \"minecraft:stone_bricks\",\n" +
                        "    \"hollow\": true\n" +
                        "  }\n" +
                        "}\n" +
                        "```";
            } else if (turn[0] == 2) {
                return "```json\n" +
                        "{\n" +
                        "  \"tool\": \"solve_lighting_distribution\",\n" +
                        "  \"parameters\": {\n" +
                        "    \"minX\": 0, \"floorY\": 64, \"minZ\": 0,\n" +
                        "    \"maxX\": 5, \"ceilingY\": 68, \"maxZ\": 5\n" +
                        "  }\n" +
                        "}\n" +
                        "```";
            } else {
                return "Completed building foundation and anti-spawn illumination.";
            }
        };

        AgentToolLoop.LoopResult result = loop.run("Build fortified stone outpost", context, invoker);

        assertTrue(result.isCompleted());
        assertEquals(3, turn[0]);
        assertFalse(result.commands().isEmpty());

        world.executeCommands(result.commands());
        assertTrue(world.countNonAir() > 0, "Simulated world must contain generated blocks");
        assertTrue(world.countBlocksAtY(64) > 0, "Foundation must be laid at Y=64");
    }
}
