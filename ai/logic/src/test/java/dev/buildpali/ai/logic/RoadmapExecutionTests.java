package dev.buildpali.ai.logic;

import dev.buildpali.ai.logic.analysis.redstone.VirtualRedstoneSimulator;
import dev.buildpali.ai.logic.pipeline.artifacts.ArchitecturalStyleSpec;
import dev.buildpali.ai.logic.tools.SimulateRedstoneCircuitTool;
import dev.buildpali.ai.logic.tools.ToolContext;
import dev.buildpali.ai.logic.tools.ToolExecutionResult;
import org.junit.jupiter.api.Test;

import java.util.Arrays;
import java.util.HashMap;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

/** Pins the redstone simulator's wire and repeater delay, the simulate-circuit tool's success output, and style-spec immutability. */
public class RoadmapExecutionTests {

    @Test
    void testVirtualRedstoneSimulatorWiringAndRepeaterDelay() {
        VirtualRedstoneSimulator sim = new VirtualRedstoneSimulator();
        // Wire line: (0,0,0) [Source] -> (1,0,0) [Wire] -> (2,0,0) [Repeater 2-ticks] -> (3,0,0) [Actuator]
        sim.addNode(0, 0, 0, "minecraft:lever", VirtualRedstoneSimulator.ComponentKind.SOURCE, 1);
        sim.addNode(1, 0, 0, "minecraft:redstone_wire", VirtualRedstoneSimulator.ComponentKind.WIRE, 1);
        sim.addNode(2, 0, 0, "minecraft:repeater", VirtualRedstoneSimulator.ComponentKind.REPEATER, 2);
        sim.addNode(3, 0, 0, "minecraft:sticky_piston", VirtualRedstoneSimulator.ComponentKind.ACTUATOR, 1);

        VirtualRedstoneSimulator.SimulationResult res = sim.simulate(0, 0, 0, 3, 0, 0, 10);

        assertTrue(res.isTargetPowered(), "Actuator should be powered");
        assertTrue(res.getSettledAtTick() >= 2, "Should take at least 2 ticks due to repeater delay");
        assertFalse(res.getEventLog().isEmpty());
    }

    @Test
    void testSimulateRedstoneCircuitTool() {
        SimulateRedstoneCircuitTool tool = new SimulateRedstoneCircuitTool();
        ToolContext ctx = new ToolContext(0, 64, 0, 64);

        Map<String, Object> c1 = new HashMap<String, Object>();
        c1.put("x", 0); c1.put("y", 64); c1.put("z", 0); c1.put("type", "source");

        Map<String, Object> c2 = new HashMap<String, Object>();
        c2.put("x", 1); c2.put("y", 64); c2.put("z", 0); c2.put("type", "repeater"); c2.put("delay", 1);

        Map<String, Object> c3 = new HashMap<String, Object>();
        c3.put("x", 2); c3.put("y", 64); c3.put("z", 0); c3.put("type", "actuator");

        Map<String, Object> args = new HashMap<String, Object>();
        args.put("components", Arrays.asList(c1, c2, c3));
        args.put("sourcePos", Arrays.asList(0, 64, 0));
        args.put("targetPos", Arrays.asList(2, 64, 0));
        args.put("maxTicks", 15);

        ToolExecutionResult res = tool.execute(args, ctx);

        assertTrue(res.isSuccess());
        assertTrue(res.getOutput().contains("Redstone Simulation: SUCCESS"));
    }

    @Test
    void testArchitecturalStyleSpecImmutability() {
        ArchitecturalStyleSpec spec = new ArchitecturalStyleSpec(
                "Nordic Mountain Keep",
                "minecraft:deepslate_bricks",
                "minecraft:stone_bricks",
                "minecraft:spruce_planks",
                "minecraft:dark_oak_stairs",
                "minecraft:dark_oak_stairs",
                "minecraft:stripped_spruce_log",
                "minecraft:glass_pane",
                4,
                3,
                "gabled_45"
        );

        assertEquals("Nordic Mountain Keep", spec.themeName());
        assertEquals("minecraft:stone_bricks", spec.wallPrimaryBlock());
        assertEquals(4, spec.floorHeight());
        assertTrue(spec.summary().contains("Nordic Mountain Keep"));
    }
}
