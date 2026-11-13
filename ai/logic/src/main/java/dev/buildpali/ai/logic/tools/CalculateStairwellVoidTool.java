package dev.buildpali.ai.logic.tools;

import dev.buildpali.ai.logic.analysis.BlockVariantDeriver;
import dev.buildpali.ai.logic.design.StairwellClearanceEngine;
import dev.buildpali.ai.logic.tools.support.BuildContextInspector;

import java.util.Map;
import java.util.Locale;

/**
 * Agent tool to construct staircases with guaranteed headroom clearance void.
 */
public class CalculateStairwellVoidTool implements AgentTool {

    private final StairwellClearanceEngine engine = new StairwellClearanceEngine();

    @Override
    public String name() {
        return "calculate_stairwell_void";
    }

    @Override
    public String description() {
        return "Constructs a multi-story staircase while carving out a 3-block vertical air headroom clearance void in upper floor slabs to prevent head collisions.";
    }

    @Override
    public String parametersSchemaJson() {
        return "{\n" +
                "  \"type\": \"object\",\n" +
                "  \"properties\": {\n" +
                "    \"startX\": {\"type\": \"integer\"},\n" +
                "    \"startY\": {\"type\": \"integer\"},\n" +
                "    \"startZ\": {\"type\": \"integer\"},\n" +
                "    \"targetFloorY\": {\"type\": \"integer\"},\n" +
                "    \"direction\": {\"type\": \"string\", \"enum\": [\"NORTH\", \"SOUTH\", \"EAST\", \"WEST\"], \"default\": \"NORTH\"},\n" +
                "    \"width\": {\"type\": \"integer\", \"default\": 1},\n" +
                "    \"stairMaterial\": {\"type\": \"string\", \"description\": \"Stair block ID matching your build palette (or derived from built blocks if omitted)\"},\n" +
                "    \"fenceMaterial\": {\"type\": \"string\", \"description\": \"Optional railing fence/wall block ID (derived from built blocks or omitted if none)\"}\n" +
                "  },\n" +
                "  \"required\": [\"startX\", \"startY\", \"startZ\", \"targetFloorY\"]\n" +
                "}";
    }

    @Override
    public ToolExecutionResult execute(Map<String, Object> arguments, ToolContext context) {
        int anchorX = context != null ? context.getAnchorX() : 0;
        int anchorY = context != null ? context.getAnchorY() : 64;
        int anchorZ = context != null ? context.getAnchorZ() : 0;

        int startX = getInt(arguments, "startX", getInt(arguments, "x1", anchorX));
        int startY = getInt(arguments, "startY", getInt(arguments, "y1", anchorY));
        int startZ = getInt(arguments, "startZ", getInt(arguments, "z1", anchorZ));
        int targetFloorY = getInt(arguments, "targetFloorY", getInt(arguments, "y2", startY + 6));

        String dirStr = arguments != null && arguments.containsKey("direction") ? arguments.get("direction").toString() : "NORTH";
        StairwellClearanceEngine.StairDirection dir = StairwellClearanceEngine.StairDirection.NORTH;
        try {
            dir = StairwellClearanceEngine.StairDirection.valueOf(dirStr.toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException ignored) {}

        int width = getInt(arguments, "width", 1);
        String stairMat = BuildContextInspector.resolveMaterial(arguments, "stairMaterial", BlockVariantDeriver.Shape.STAIRS, context);
        if (stairMat == null) {
            return ToolExecutionResult.failure(
                    "Missing 'stairMaterial' and cannot derive a stair variant from existing blocks in context. Pass stairMaterial explicitly."
            );
        }
        String fenceMat = BuildContextInspector.resolveMaterial(arguments, "fenceMaterial", BlockVariantDeriver.Shape.FENCE, context);

        StairwellClearanceEngine.StairwellResult result = engine.constructStaircaseWithClearance(
                startX, startY, startZ, targetFloorY, dir, width, stairMat, fenceMat
        );

        return ToolExecutionResult.success(result.formatSummary(), result.getAllCommands());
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
