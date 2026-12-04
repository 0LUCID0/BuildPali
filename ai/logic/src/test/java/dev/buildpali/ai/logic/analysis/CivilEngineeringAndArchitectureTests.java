package dev.buildpali.ai.logic.analysis;

import dev.buildpali.ai.logic.design.FloorplanGraphPartitioner;
import dev.buildpali.ai.logic.tools.PartitionFloorplanGraphTool;
import dev.buildpali.ai.logic.tools.ToolExecutionResult;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.HashMap;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

/** Pins splitting a hollow footprint into four wings and a corridor, and the floorplan-partition tool's output schema. */
public class CivilEngineeringAndArchitectureTests {

    @Test
    @DisplayName("FloorplanGraphPartitioner: Partitions hollow envelope into 4 wings + central corridor")
    public void testFloorplanGraphPartitioner() {
        FloorplanGraphPartitioner partitioner = new FloorplanGraphPartitioner();

        // 20x20 mansion footprint, floor Y=64, ceiling Y=70
        FloorplanGraphPartitioner.FloorplanResult result = partitioner.partitionFloor(
                0, 64, 0, 20, 70, 20, "minecraft:spruce_planks"
        );

        assertNotNull(result);
        assertEquals(5, result.getRooms().size(), "Should partition into 4 rooms + 1 central corridor");
        assertTrue(result.isFullyConnected(), "All rooms must have doorway connectivity to hallway");
        assertTrue(result.getPartitionWallsCount() > 0);
        assertFalse(result.getCommands().isEmpty());

        String summary = result.formatSummary();
        assertTrue(summary.contains("Grand Salon / Foyer"));
        assertTrue(summary.contains("Culinary Kitchen & Pantry"));
        assertTrue(summary.contains("Arcane Study & Library"));
        assertTrue(summary.contains("Master Bedchamber"));
        assertTrue(summary.contains("Central Circulation Corridor"));
    }

    @Test
    @DisplayName("PartitionFloorplanGraphTool: Execution and schema verification")
    public void testPartitionFloorplanGraphTool() {
        PartitionFloorplanGraphTool tool = new PartitionFloorplanGraphTool();
        assertEquals("partition_floorplan_graph", tool.name());

        Map<String, Object> args = new HashMap<String, Object>();
        args.put("minX", 0);
        args.put("floorY", 64);
        args.put("minZ", 0);
        args.put("maxX", 16);
        args.put("ceilY", 69);
        args.put("maxZ", 16);
        args.put("wallBlock", "minecraft:calcite");

        ToolExecutionResult exec = tool.execute(args, null);
        assertTrue(exec.isSuccess());
        assertTrue(exec.getOutput().contains("Floorplan Graph Partitioning"));
    }
}
