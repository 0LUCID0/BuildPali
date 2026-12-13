package dev.buildpali.ai.logic.tools;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * 피라미드, 원기둥, 돔, 구 등 기하학적 3차원 형상을 생성하는 조형 도구.
 * 지붕, 첨탑, 원형 타워, 둥근 돔 천장 등에 사용됩니다.
 */
public class BuildShapeTool implements AgentTool {

    @Override
    public String name() {
        return "build_shape";
    }

    @Override
    public String description() {
        return "Builds geometric 3D shapes: 'pyramid' (sloped roof/spires), 'cylinder' (round towers), " +
               "'dome' (curved domes), or 'sphere'.";
    }

    @Override
    public String parametersSchemaJson() {
        return "{\n" +
               "  \"type\": \"object\",\n" +
               "  \"properties\": {\n" +
               "    \"shape\": { \"type\": \"string\", \"enum\": [\"pyramid\", \"cylinder\", \"dome\", \"sphere\", \"cone\"] },\n" +
               "    \"blockId\": { \"type\": \"string\" },\n" +
               "    \"centerX\": { \"type\": \"integer\" },\n" +
               "    \"centerY\": { \"type\": \"integer\" },\n" +
               "    \"centerZ\": { \"type\": \"integer\" },\n" +
               "    \"width\": { \"type\": \"integer\" },\n" +
               "    \"height\": { \"type\": \"integer\" },\n" +
               "    \"length\": { \"type\": \"integer\" },\n" +
               "    \"hollow\": { \"type\": \"boolean\" }\n" +
               "  },\n" +
               "  \"required\": [\"shape\", \"blockId\", \"centerX\", \"centerY\", \"centerZ\", \"width\", \"height\", \"length\"]\n" +
               "}";
    }

    @Override
    public ToolExecutionResult execute(Map<String, Object> arguments, ToolContext context) {
        String shape = (String) arguments.get("shape");
        String blockId = (String) arguments.get("blockId");
        int cx = getInt(arguments, "centerX", context.getAnchorX());
        int cy = getInt(arguments, "centerY", context.getGroundLevel());
        int cz = getInt(arguments, "centerZ", context.getAnchorZ());
        int w = Math.max(1, getInt(arguments, "width", 5));
        int h = Math.max(1, getInt(arguments, "height", 4));
        int l = Math.max(1, getInt(arguments, "length", 5));
        boolean hollow = Boolean.TRUE.equals(arguments.get("hollow"));

        if (shape == null || shape.trim().isEmpty()) {
            return ToolExecutionResult.failure("Missing required parameter: 'shape'");
        }
        if (blockId == null || blockId.trim().isEmpty()) {
            return ToolExecutionResult.failure("Missing required parameter: 'blockId'");
        }

        long volume = (long) w * h * l;
        if (volume > 500_000L || w > 300 || h > 300 || l > 300) {
            return ToolExecutionResult.failure(String.format("Requested shape dimensions (%dx%dx%d) exceed safety limits (max 300 per axis, 500,000 blocks total).", w, h, l));
        }

        context.recordStructureBounds(cx - w / 2, cy, cz - l / 2, cx + (w - 1) / 2, cy + h - 1, cz + (l - 1) / 2);

        List<String> commands = new ArrayList<>();
        String normShape = shape.toLowerCase(Locale.ROOT).trim();
        String hArg = hollow ? " hollow=true" : "";
        String cmd;

        if ("sphere".equals(normShape)) {
            int radius = Math.max(1, w / 2);
            cmd = String.format("bp generate sphere %s %d at=%d,%d,%d%s", blockId, radius, cx, cy, cz, hArg);
        } else if ("cylinder".equals(normShape) || "cyl".equals(normShape)) {
            int radius = Math.max(1, w / 2);
            cmd = String.format("bp generate cylinder %s %d %d at=%d,%d,%d%s", blockId, radius, h, cx, cy, cz, hArg);
        } else if ("pyramid".equals(normShape)) {
            int size = Math.max(w, l);
            cmd = String.format("bp generate pyramid %s %d at=%d,%d,%d%s", blockId, size, cx, cy, cz, hArg);
        } else if ("dome".equals(normShape)) {
            int radius = Math.max(1, w / 2);
            cmd = String.format("bp generate dome %s %d at=%d,%d,%d%s", blockId, radius, cx, cy, cz, hArg);
        } else if ("cone".equals(normShape)) {
            int radius = Math.max(1, w / 2);
            cmd = String.format("bp generate cone %s %d %d at=%d,%d,%d%s", blockId, radius, h, cx, cy, cz, hArg);
        } else {
            // Default to cuboid
            cmd = String.format("bp generate cuboid %s %d %d %d at=%d,%d,%d%s", blockId, w, h, l, cx, cy, cz, hArg);
        }
        commands.add(cmd);

        String msg = String.format("Constructed %s shape of %s (size: %dx%dx%d) at @(%d,%d,%d)",
                shape, blockId, w, h, l, cx, cy, cz);

        return ToolExecutionResult.success(msg, commands);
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
