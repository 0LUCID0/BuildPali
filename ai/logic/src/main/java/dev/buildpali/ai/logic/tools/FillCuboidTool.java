package dev.buildpali.ai.logic.tools;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * 지정된 3차원 바운딩 박스를 특정 블록으로 채우거나 속을 비우는 프리미티브 건축 도구.
 * 벽체, 바닥 슬래브, 기둥 기초, 방 공간 형성 등에 사용됩니다.
 */
public class FillCuboidTool implements AgentTool {

    @Override
    public String name() {
        return "fill_cuboid";
    }

    @Override
    public String description() {
        return "Fills a 3D rectangular box with a specified block. " +
               "Set hollow=true to create empty rooms or shells (e.g. walls with hollow air inside).";
    }

    @Override
    public String parametersSchemaJson() {
        return "{\n" +
               "  \"type\": \"object\",\n" +
               "  \"properties\": {\n" +
               "    \"minX\": { \"type\": \"integer\" },\n" +
               "    \"minY\": { \"type\": \"integer\" },\n" +
               "    \"minZ\": { \"type\": \"integer\" },\n" +
               "    \"maxX\": { \"type\": \"integer\" },\n" +
               "    \"maxY\": { \"type\": \"integer\" },\n" +
               "    \"maxZ\": { \"type\": \"integer\" },\n" +
               "    \"blockId\": { \"type\": \"string\", \"description\": \"Minecraft block ID, e.g. 'minecraft:stone_bricks'\" },\n" +
               "    \"hollow\": { \"type\": \"boolean\", \"description\": \"If true, clears the interior to air\" }\n" +
               "  },\n" +
               "  \"required\": [\"minX\", \"minY\", \"minZ\", \"maxX\", \"maxY\", \"maxZ\", \"blockId\"]\n" +
               "}";
    }

    @Override
    public ToolExecutionResult execute(Map<String, Object> arguments, ToolContext context) {
        int x1 = getInt(arguments, "minX", getInt(arguments, "x1", 0));
        int y1 = getInt(arguments, "minY", getInt(arguments, "y1", 0));
        int z1 = getInt(arguments, "minZ", getInt(arguments, "z1", 0));
        int x2 = getInt(arguments, "maxX", getInt(arguments, "x2", 0));
        int y2 = getInt(arguments, "maxY", getInt(arguments, "y2", 0));
        int z2 = getInt(arguments, "maxZ", getInt(arguments, "z2", 0));
        String blockId = (String) arguments.get("blockId");
        if (blockId == null || blockId.trim().isEmpty()) {
            blockId = (String) arguments.get("block");
        }
        boolean hollow = Boolean.TRUE.equals(arguments.get("hollow"));

        if (blockId == null || blockId.trim().isEmpty()) {
            return ToolExecutionResult.failure("Missing required parameter: 'blockId'");
        }

        int minX = Math.min(x1, x2);
        int maxX = Math.max(x1, x2);
        int minY = Math.min(y1, y2);
        int maxY = Math.max(y1, y2);
        int minZ = Math.min(z1, z2);
        int maxZ = Math.max(z1, z2);

        long volume = (long) (maxX - minX + 1) * (maxY - minY + 1) * (maxZ - minZ + 1);
        if (volume > 500_000L) {
            return ToolExecutionResult.failure(String.format("Requested volume (%d blocks) exceeds safety limit of 500,000 blocks.", volume));
        }

        context.recordStructureBounds(minX, minY, minZ, maxX, maxY, maxZ);

        List<String> commands = new ArrayList<>();
        if (hollow && (maxX - minX >= 2) && (maxY - minY >= 2) && (maxZ - minZ >= 2)) {
            commands.add(String.format("fill %d %d %d %d %d %d %s hollow",
                    minX, minY, minZ, maxX, maxY, maxZ, blockId));
        } else {
            commands.add(String.format("fill %d %d %d %d %d %d %s",
                    minX, minY, minZ, maxX, maxY, maxZ, blockId));
        }

        String msg = String.format("Filled cuboid [%d..%d, %d..%d, %d..%d] with %s (hollow=%b)",
                minX, maxX, minY, maxY, minZ, maxZ, blockId, hollow);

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
