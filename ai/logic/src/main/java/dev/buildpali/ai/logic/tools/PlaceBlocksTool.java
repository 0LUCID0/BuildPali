package dev.buildpali.ai.logic.tools;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * 개별 위치에 특정 디테일 블록들을 배치하는 정밀 배치 도구.
 * 문, 창문, 랜턴, 횃불, 침대, 작업대, 화로, 모루, 꽃 등을 원하는 위치에 정확히 놓을 수 있습니다.
 */
public class PlaceBlocksTool implements AgentTool {

    @Override
    public String name() {
        return "place_blocks";
    }

    @Override
    public String description() {
        return "Places individual detailed blocks at specific coordinates. " +
               "Use this for doors, lanterns, windows, furniture, decorations, chimneys, and functional items.";
    }

    @Override
    public String parametersSchemaJson() {
        return "{\n" +
               "  \"type\": \"object\",\n" +
               "  \"properties\": {\n" +
               "    \"blocks\": {\n" +
               "      \"type\": \"array\",\n" +
               "      \"items\": {\n" +
               "        \"type\": \"object\",\n" +
               "        \"properties\": {\n" +
               "          \"x\": { \"type\": \"integer\" },\n" +
               "          \"y\": { \"type\": \"integer\" },\n" +
               "          \"z\": { \"type\": \"integer\" },\n" +
               "          \"blockId\": { \"type\": \"string\" },\n" +
               "          \"state\": { \"type\": \"string\", \"description\": \"Optional blockstate properties e.g. facing=north,half=lower\" }\n" +
               "        },\n" +
               "        \"required\": [\"x\", \"y\", \"z\", \"blockId\"]\n" +
               "      }\n" +
               "    }\n" +
               "  },\n" +
               "  \"required\": [\"blocks\"]\n" +
               "}";
    }

    @Override
    @SuppressWarnings("unchecked")
    public ToolExecutionResult execute(Map<String, Object> arguments, ToolContext context) {
        Object blocksObj = arguments.get("blocks");
        if (!(blocksObj instanceof List)) {
            return ToolExecutionResult.failure("Missing or invalid 'blocks' list");
        }

        List<?> list = (List<?>) blocksObj;
        if (list.size() > 50_000) {
            return ToolExecutionResult.failure("Too many blocks in a single placement call (limit: 50,000 blocks)");
        }
        List<String> commands = new ArrayList<>();

        for (Object item : list) {
            if (item instanceof Map) {
                Map<String, Object> b = (Map<String, Object>) item;
                int x = getInt(b, "x", context.getAnchorX());
                int y = getInt(b, "y", context.getGroundLevel());
                int z = getInt(b, "z", context.getAnchorZ());
                String blockId = (String) b.get("blockId");
                String state = (String) b.get("state");

                if (blockId != null && !blockId.trim().isEmpty()) {
                    blockId = blockId.trim();
                    if (state != null && !state.trim().isEmpty() && !blockId.contains("[")) {
                        commands.add(String.format("setblock %d %d %d %s[%s]", x, y, z, blockId, state.trim()));
                    } else if (blockId.endsWith("_door") && !blockId.contains("[")) {
                        // Door blocks in Minecraft require both lower and upper halves
                        commands.add(String.format("setblock %d %d %d %s[half=lower]", x, y, z, blockId));
                        commands.add(String.format("setblock %d %d %d %s[half=upper]", x, y + 1, z, blockId));
                    } else {
                        commands.add(String.format("setblock %d %d %d %s", x, y, z, blockId));
                    }
                }
            }
        }

        String msg = String.format("Successfully placed %d detail blocks.", commands.size());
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
