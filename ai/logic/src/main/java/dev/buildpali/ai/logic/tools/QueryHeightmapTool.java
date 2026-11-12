package dev.buildpali.ai.logic.tools;

import dev.buildpali.api.terrain.gen.GenerativeHeightmap;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 지정된 영역의 3D 지형 높이 및 경사도를 조회하는 도구.
 * LLM이 지형을 '눈으로 보고' 건축 계획을 수립할 수 있도록 수치 정보를 제공합니다.
 */
public class QueryHeightmapTool implements AgentTool {

    @Override
    public String name() {
        return "query_heightmap";
    }

    @Override
    public String description() {
        return "Queries the 3D terrain elevation (height Y) and slope degrees across a rectangular region. " +
               "Use this to inspect natural landscape features (valleys, cliffs, flat plains) before planning roads and buildings.";
    }

    @Override
    public String parametersSchemaJson() {
        return "{\n" +
               "  \"type\": \"object\",\n" +
               "  \"properties\": {\n" +
               "    \"minX\": { \"type\": \"integer\", \"description\": \"Minimum X coordinate\" },\n" +
               "    \"minZ\": { \"type\": \"integer\", \"description\": \"Minimum Z coordinate\" },\n" +
               "    \"maxX\": { \"type\": \"integer\", \"description\": \"Maximum X coordinate\" },\n" +
               "    \"maxZ\": { \"type\": \"integer\", \"description\": \"Maximum Z coordinate\" },\n" +
               "    \"sampleStep\": { \"type\": \"integer\", \"description\": \"Grid step size between sample points (e.g. 5 or 10)\" }\n" +
               "  },\n" +
               "  \"required\": [\"minX\", \"minZ\", \"maxX\", \"maxZ\"]\n" +
               "}";
    }

    @Override
    public ToolExecutionResult execute(Map<String, Object> arguments, ToolContext context) {
        GenerativeHeightmap hm = context.getHeightmap();
        if (hm == null) {
            return ToolExecutionResult.failure("No generative heightmap found in context. Call sculpt_terrain first or initialize terrain.");
        }

        int minX = getInt(arguments, "minX", context.getAnchorX() - 20);
        int minZ = getInt(arguments, "minZ", context.getAnchorZ() - 20);
        int maxX = getInt(arguments, "maxX", context.getAnchorX() + 20);
        int maxZ = getInt(arguments, "maxZ", context.getAnchorZ() + 20);
        int step = Math.max(1, getInt(arguments, "sampleStep", 5));

        double minH = Double.MAX_VALUE;
        double maxH = -Double.MAX_VALUE;
        double totalSlope = 0;
        int count = 0;

        StringBuilder sb = new StringBuilder();
        sb.append(String.format("Terrain sample [%d..%d, %d..%d] (step=%d):\n", minX, maxX, minZ, maxZ, step));

        for (int x = minX; x <= maxX; x += step) {
            for (int z = minZ; z <= maxZ; z += step) {
                double h = hm.getHeight(x, z);
                double slope = hm.getSlopeDegrees(x, z);
                if (h < minH) minH = h;
                if (h > maxH) maxH = h;
                totalSlope += slope;
                count++;

                sb.append(String.format("  at (%d, %d): y=%.1f, slope=%.1f deg\n", x, z, h, slope));
            }
        }

        double avgSlope = count > 0 ? (totalSlope / count) : 0.0;
        String summary = String.format("Summary: min_elevation=%.1f, max_elevation=%.1f, avg_slope=%.1f deg, total_samples=%d\n",
                minH, maxH, avgSlope, count);

        return ToolExecutionResult.success(summary + sb.toString());
    }

    private static int getInt(Map<String, Object> map, String key, int def) {
        Object val = map.get(key);
        if (val instanceof Number) return ((Number) val).intValue();
        if (val instanceof String) {
            try { return Integer.parseInt((String) val); } catch (Exception ignored) {}
        }
        return def;
    }
}
