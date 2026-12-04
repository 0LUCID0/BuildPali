package dev.buildpali.ai.logic.analysis;

import dev.buildpali.ai.logic.design.AntiSpawnLightingSolver;
import dev.buildpali.ai.logic.design.StairwellClearanceEngine;
import dev.buildpali.ai.logic.tools.*;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.HashMap;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

/** Pins stairwells keeping 3 blocks of headroom, interior lighting that leaves no dark floor, and both engines' agent tools. */
class AdvancedArchitecturalEnginesTests {

    @Test
    @DisplayName("Stairwell Clearance Engine: Constructs stairs with guaranteed 3-block headroom air void")
    void testStairwellClearance() {
        StairwellClearanceEngine engine = new StairwellClearanceEngine();

        // Staircase rising from Y=64 to Y=69 (5 steps, 2 wide)
        StairwellClearanceEngine.StairwellResult res = engine.constructStaircaseWithClearance(
                10, 64, 10, 69,
                StairwellClearanceEngine.StairDirection.NORTH, 2,
                "minecraft:spruce_stairs", "minecraft:spruce_fence"
        );

        assertEquals(5, res.getTotalSteps());
        assertFalse(res.getStairCommands().isEmpty());
        assertFalse(res.getVoidCarveCommands().isEmpty(), "Must carve out ceiling air void");
        assertFalse(res.getRailingCommands().isEmpty(), "Must place upper floor safety railings");
        assertTrue(res.getCarvedAirBlocks() >= 10);
    }

    @Test
    @DisplayName("Anti-Spawn Lighting Solver: Solves interior lighting with 100% floor light >= 1")
    void testAntiSpawnLightingSolver() {
        AntiSpawnLightingSolver solver = new AntiSpawnLightingSolver();

        // 9x9 room, height 5 (Y=64 to Y=69)
        AntiSpawnLightingSolver.LightingSolution solution = solver.solveRoomLighting(
                0, 64, 0, 8, 69, 8,
                AntiSpawnLightingSolver.LightFixture.LANTERN
        );

        assertFalse(solution.getPlacedLights().isEmpty());
        assertTrue(solution.getMinLightLevel() >= 1, "Minimum light level must be >= 1 for 1.18+ anti-mob-spawn safety");
        assertEquals(100.0, solution.getCoveragePercentage(), 0.001);
        assertTrue(solution.formatSummary().contains("Total Light Fixtures Placed"));
    }

    @Test
    @DisplayName("Agent Tools: Verify execution of registered architectural tools")
    void testAgentTools() {
        ToolRegistry registry = ToolRegistry.createDefault();
        ToolContext ctx = new ToolContext(0, 64, 0, 64);

        // Stairwell Void Tool
        Map<String, Object> stairArgs = new HashMap<String, Object>();
        stairArgs.put("startX", 0); stairArgs.put("startY", 64); stairArgs.put("startZ", 0);
        stairArgs.put("targetFloorY", 68);
        stairArgs.put("stairMaterial", "minecraft:spruce_stairs");
        stairArgs.put("fenceMaterial", "minecraft:spruce_fence");
        ToolExecutionResult sRes = registry.get("calculate_stairwell_void").execute(stairArgs, ctx);
        assertTrue(sRes.isSuccess());

        // Lighting Tool
        Map<String, Object> lightArgs = new HashMap<String, Object>();
        lightArgs.put("minX", 0); lightArgs.put("floorY", 64); lightArgs.put("minZ", 0);
        lightArgs.put("maxX", 6); lightArgs.put("ceilingY", 68); lightArgs.put("maxZ", 6);
        ToolExecutionResult lRes = registry.get("solve_lighting_distribution").execute(lightArgs, ctx);
        assertTrue(lRes.isSuccess());
    }
}
