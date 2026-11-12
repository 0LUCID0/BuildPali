package dev.buildpali.ai.logic.tools;

import dev.buildpali.ai.logic.analysis.BlockVariantDeriver;
import dev.buildpali.ai.logic.design.FloorplanGraphPartitioner;
import dev.buildpali.ai.logic.tools.support.BuildContextInspector;

import java.util.Map;

/**
 * Agent tool to partition hollow building envelopes into interconnected multi-room floorplans.
 */
public class PartitionFloorplanGraphTool implements AgentTool {

    private final FloorplanGraphPartitioner partitioner = new FloorplanGraphPartitioner();

    @Override
    public String name() {
        return "partition_floorplan_graph";
    }

    @Override
    public String description() {
        return "Partitions hollow building interiors into interconnected rooms (Foyer, Salon, Kitchen, Master Chamber, Study) with central hallway circulation and doors.";
    }

    @Override
    public String parametersSchemaJson() {
        return "{\n" +
                "  \"type\": \"object\",\n" +
                "  \"properties\": {\n" +
                "    \"minX\": {\"type\": \"integer\"},\n" +
                "    \"floorY\": {\"type\": \"integer\"},\n" +
                "    \"minZ\": {\"type\": \"integer\"},\n" +
                "    \"maxX\": {\"type\": \"integer\"},\n" +
                "    \"ceilY\": {\"type\": \"integer\"},\n" +
                "    \"maxZ\": {\"type\": \"integer\"},\n" +
                "    \"wallBlock\": {\"type\": \"string\", \"description\": \"Interior partition wall block chosen for this build\"},\n" +
                "    \"doorBlock\": {\"type\": \"string\", \"description\": \"Optional doorway block ID (or 'minecraft:air' for open arches)\"}\n" +
                "  },\n" +
                "  \"required\": [\"minX\", \"floorY\", \"minZ\", \"maxX\", \"ceilY\", \"maxZ\"]\n" +
                "}";
    }

    @Override
    public ToolExecutionResult execute(Map<String, Object> arguments, ToolContext context) {
        int anchorX = context != null ? context.getAnchorX() : 0;
        int anchorY = context != null ? context.getAnchorY() : 64;
        int anchorZ = context != null ? context.getAnchorZ() : 0;

        int minX = getInt(arguments, "minX", getInt(arguments, "x1", anchorX - 8));
        int floorY = getInt(arguments, "floorY", getInt(arguments, "y1", anchorY));
        int minZ = getInt(arguments, "minZ", getInt(arguments, "z1", anchorZ - 8));
        int maxX = getInt(arguments, "maxX", getInt(arguments, "x2", anchorX + 8));
        int ceilY = getInt(arguments, "ceilY", getInt(arguments, "y2", floorY + 4));
        int maxZ = getInt(arguments, "maxZ", getInt(arguments, "z2", anchorZ + 8));

        String wallBlock = BuildContextInspector.resolveMaterial(arguments, "wallBlock", BlockVariantDeriver.Shape.FULL, context);
        if (wallBlock == null) {
            return ToolExecutionResult.failure(
                    "Missing 'wallBlock' and no existing structural blocks found in context to inherit wall material from."
            );
        }
        String doorBlock = arguments != null && arguments.containsKey("doorBlock") && arguments.get("doorBlock") != null
                ? arguments.get("doorBlock").toString()
                : null;

        FloorplanGraphPartitioner.FloorplanResult result = partitioner.partitionFloor(minX, floorY, minZ, maxX, ceilY, maxZ, wallBlock, doorBlock);
        return ToolExecutionResult.success(result.formatSummary(), result.getCommands());
    }

    private static int getInt(Map<String, Object> map, String key, int def) {
        if (map == null) return def;
        Object val = map.get(key);
        if (val instanceof Number) return ((Number) val).intValue();
        if (val instanceof String) {
            try { return Integer.parseInt((String) val); } catch (Exception ignored) {}
        }
        return def;
    }
}
