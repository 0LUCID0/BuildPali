package dev.buildpali.ai.logic.tools;

import dev.buildpali.ai.logic.analysis.BlockVariantDeriver;
import dev.buildpali.ai.logic.tools.support.BuildContextInspector;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * 의미론적 외벽 개구부(문, 창문, 아치) 배치 도구.
 * <p>
 * 모델이 절대좌표를 직접 계산하지 않고도 구조물의 특정 외벽('north', 'south', 'east', 'west')에
 * 문이나 창문을 정확한 방향(facing)과 상/하부 쌍(half=lower/upper)으로 시공할 수 있도록 지원합니다.
 * </p>
 */
public class PlaceOpeningTool implements AgentTool {

    @Override
    public String name() {
        return "place_opening";
    }

    @Override
    public String description() {
        return "Places architectural openings (doors, windows, archways) on the exterior walls of the current structure " +
               "using semantic face directions ('north', 'south', 'east', 'west'). Automatically carves wall blocks " +
               "to air and sets correct facing and door half properties.";
    }

    @Override
    public String parametersSchemaJson() {
        return "{\n" +
               "  \"type\": \"object\",\n" +
               "  \"properties\": {\n" +
               "    \"face\": { \"type\": \"string\", \"enum\": [\"north\", \"south\", \"east\", \"west\"], \"description\": \"Which exterior wall to place opening on\" },\n" +
               "    \"type\": { \"type\": \"string\", \"enum\": [\"door\", \"window\", \"archway\"], \"description\": \"Type of opening (default: door)\" },\n" +
               "    \"blockId\": { \"type\": \"string\", \"description\": \"Block ID for door/window (e.g. minecraft:oak_door, minecraft:glass_pane)\" },\n" +
               "    \"yOffset\": { \"type\": \"integer\", \"description\": \"Height offset relative to ground/floor (default: 0 for doors, 1 for windows)\" },\n" +
               "    \"centerOffset\": { \"type\": \"integer\", \"description\": \"Horizontal offset along the wall relative to center (default: 0)\" },\n" +
               "    \"width\": { \"type\": \"integer\", \"description\": \"Opening width (default: 1)\" },\n" +
               "    \"height\": { \"type\": \"integer\", \"description\": \"Opening height (default: 2 for doors, 1 for windows)\" }\n" +
               "  },\n" +
               "  \"required\": [\"face\"]\n" +
               "}";
    }

    @Override
    public ToolExecutionResult execute(Map<String, Object> arguments, ToolContext context) {
        String faceRaw = (String) arguments.get("face");
        if (faceRaw == null || faceRaw.trim().isEmpty()) {
            return ToolExecutionResult.failure("Missing required parameter: 'face' (must be north, south, east, or west)");
        }
        String face = faceRaw.toLowerCase(Locale.ROOT).trim();

        String type = arguments.containsKey("type") ? ((String) arguments.get("type")).toLowerCase(Locale.ROOT).trim() : "door";
        String blockId = (String) arguments.get("blockId");

        int defaultYOffset = "door".equals(type) ? 0 : 1;
        int yOffset = getInt(arguments, "yOffset", defaultYOffset);
        int centerOffset = getInt(arguments, "centerOffset", 0);
        int width = Math.max(1, getInt(arguments, "width", 1));
        int height = Math.max(1, getInt(arguments, "height", "door".equals(type) ? 2 : 1));

        if (blockId == null || blockId.trim().isEmpty()) {
            if ("door".equals(type)) {
                blockId = BuildContextInspector.resolveMaterial(arguments, "blockId", BlockVariantDeriver.Shape.DOOR, context);
                if (blockId == null) {
                    return ToolExecutionResult.failure(
                            "Missing 'blockId' for door and dominant build material has no matching door variant. Specify 'blockId' or use type='archway'."
                    );
                }
            } else if ("window".equals(type)) {
                blockId = "minecraft:glass_pane";
            } else {
                blockId = "minecraft:air";
            }
        } else {
            blockId = blockId.trim();
            if (!blockId.contains(":")) {
                blockId = "minecraft:" + blockId;
            }
        }

        ToolContext.StructureBounds bounds = BuildContextInspector.inferBounds(context);
        if (bounds == null) {
            return ToolExecutionResult.failure(
                    "Cannot determine structure exterior walls: no structure bounds or prior build commands recorded in context."
            );
        }
        int minX = bounds.minX;
        int maxX = bounds.maxX;
        int minZ = bounds.minZ;
        int maxZ = bounds.maxZ;
        int groundY = bounds.minY;

        int targetY = groundY + yOffset;
        List<String> commands = new ArrayList<>();

        int startX = 0, startZ = 0;
        int stepX = 0, stepZ = 0;
        String doorFacing = "south";

        if ("south".equals(face)) {
            startX = ((minX + maxX) / 2) + centerOffset;
            startZ = maxZ;
            stepX = 1; stepZ = 0;
            doorFacing = "south";
        } else if ("north".equals(face)) {
            startX = ((minX + maxX) / 2) + centerOffset;
            startZ = minZ;
            stepX = 1; stepZ = 0;
            doorFacing = "north";
        } else if ("east".equals(face)) {
            startX = maxX;
            startZ = ((minZ + maxZ) / 2) + centerOffset;
            stepX = 0; stepZ = 1;
            doorFacing = "east";
        } else if ("west".equals(face)) {
            startX = minX;
            startZ = ((minZ + maxZ) / 2) + centerOffset;
            stepX = 0; stepZ = 1;
            doorFacing = "west";
        } else {
            return ToolExecutionResult.failure("Unknown face: '" + face + "'. Must be north, south, east, or west.");
        }

        // 1. Carve the opening to air first
        for (int w = 0; w < width; w++) {
            int cx = startX + (w * stepX);
            int cz = startZ + (w * stepZ);
            for (int h = 0; h < height; h++) {
                int cy = targetY + h;
                commands.add(String.format("setblock %d %d %d minecraft:air", cx, cy, cz));
            }
        }

        // 2. Place opening elements
        if ("door".equals(type) || blockId.contains("door")) {
            for (int w = 0; w < width; w++) {
                int cx = startX + (w * stepX);
                int cz = startZ + (w * stepZ);
                commands.add(String.format("setblock %d %d %d %s[facing=%s,half=lower]", cx, targetY, cz, blockId, doorFacing));
                commands.add(String.format("setblock %d %d %d %s[facing=%s,half=upper]", cx, targetY + 1, cz, blockId, doorFacing));
            }
        } else if (!"minecraft:air".equals(blockId) && !"air".equals(blockId)) {
            for (int w = 0; w < width; w++) {
                int cx = startX + (w * stepX);
                int cz = startZ + (w * stepZ);
                for (int h = 0; h < height; h++) {
                    int cy = targetY + h;
                    commands.add(String.format("setblock %d %d %d %s", cx, cy, cz, blockId));
                }
            }
        }

        String msg = String.format("Carved and installed %s on %s exterior wall (pos: %d, %d, %d; facing: %s).",
                type, face, startX, targetY, startZ, doorFacing);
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
