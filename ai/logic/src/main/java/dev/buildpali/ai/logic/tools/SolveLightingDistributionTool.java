package dev.buildpali.ai.logic.tools;

import dev.buildpali.ai.logic.design.AntiSpawnLightingSolver;

import java.util.Map;
import java.util.Locale;

/**
 * Agent tool to solve optimal, aesthetic interior lighting distribution
 * guaranteeing >= 1 light level across walkable floors to prevent mob spawning.
 */
public class SolveLightingDistributionTool implements AgentTool {

    private final AntiSpawnLightingSolver solver = new AntiSpawnLightingSolver();

    @Override
    public String name() {
        return "solve_lighting_distribution";
    }

    @Override
    public String description() {
        return "Solves optimal interior chandelier and wall sconce lighting to guarantee block light level >= 1 across all walkable floors to prevent mob spawns.";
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
                "    \"ceilingY\": {\"type\": \"integer\"},\n" +
                "    \"maxZ\": {\"type\": \"integer\"},\n" +
                "    \"fixture\": {\"type\": \"string\", \"enum\": [\"LANTERN\", \"SOUL_LANTERN\", \"TORCH\", \"SEA_LANTERN\", \"SHROOMLIGHT\"], \"default\": \"LANTERN\"}\n" +
                "  },\n" +
                "  \"required\": [\"minX\", \"floorY\", \"minZ\", \"maxX\", \"ceilingY\", \"maxZ\"]\n" +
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
        int ceilingY = getInt(arguments, "ceilingY", getInt(arguments, "y2", floorY + 4));
        int maxZ = getInt(arguments, "maxZ", getInt(arguments, "z2", anchorZ + 8));

        String fixStr = arguments != null && arguments.containsKey("fixture") ? arguments.get("fixture").toString() : "LANTERN";
        AntiSpawnLightingSolver.LightFixture fixture = AntiSpawnLightingSolver.LightFixture.LANTERN;
        try {
            fixture = AntiSpawnLightingSolver.LightFixture.valueOf(fixStr.toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException ignored) {}

        AntiSpawnLightingSolver.LightingSolution solution = solver.solveRoomLighting(
                minX, floorY, minZ, maxX, ceilingY, maxZ, fixture
        );

        return ToolExecutionResult.success(solution.formatSummary(), solution.getCommands());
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
