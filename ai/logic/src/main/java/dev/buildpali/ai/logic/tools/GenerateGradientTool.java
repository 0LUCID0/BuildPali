package dev.buildpali.ai.logic.tools;

import dev.buildpali.api.world.TexturePaletteQuery;

import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * 두 블록 사이의 Oklab 색상 및 표면 질감 연속성을 최적화한 자연스러운 블록 그라디언트 사다리를 산출하는 도구.
 *
 * <p>성벽 밑단의 풍화 효과(Weathering), 고도별 층상 그라디언트, 지붕 및 자연 경사면의
 * 부드러운 색조 전이를 완벽하게 계획할 수 있습니다.</p>
 */
public class GenerateGradientTool implements AgentTool {

    @Override
    public String name() {
        return "generate_gradient";
    }

    @Override
    public String description() {
        return "Calculates a mathematically optimal, smooth block gradient ladder between two blocks with minimal color jump and roughness contrast. " +
               "Use this to design weathered walls, vertical building gradients, and smooth landscape transitions.";
    }

    @Override
    public String parametersSchemaJson() {
        return "{\n" +
               "  \"type\": \"object\",\n" +
               "  \"properties\": {\n" +
               "    \"fromBlock\": { \"type\": \"string\", \"description\": \"Starting block ID (e.g. 'minecraft:obsidian' or 'minecraft:deepslate')\" },\n" +
               "    \"toBlock\": { \"type\": \"string\", \"description\": \"Target ending block ID (e.g. 'minecraft:calcite' or 'minecraft:white_concrete')\" },\n" +
               "    \"steps\": { \"type\": \"integer\", \"description\": \"Desired number of intermediate/total steps (e.g. 4 to 8, default 5)\" }\n" +
               "  },\n" +
               "  \"required\": [\"fromBlock\", \"toBlock\"]\n" +
               "}";
    }

    @Override
    public ToolExecutionResult execute(Map<String, Object> arguments, ToolContext context) {
        String fromBlock = (String) arguments.get("fromBlock");
        if (fromBlock == null || fromBlock.trim().isEmpty()) {
            return ToolExecutionResult.failure("Missing required parameter: 'fromBlock'");
        }

        String toBlock = (String) arguments.get("toBlock");
        if (toBlock == null || toBlock.trim().isEmpty()) {
            return ToolExecutionResult.failure("Missing required parameter: 'toBlock'");
        }

        int steps = Math.max(2, Math.min(15, getInt(arguments, "steps", 5)));

        TexturePaletteQuery query = context.getTextureQuery();
        List<String> ladder;
        if (query != null) {
            ladder = query.generateGradient(fromBlock, toBlock, steps);
        } else {
            ladder = Collections.emptyList();
        }

        if (ladder == null || ladder.isEmpty()) {
            return ToolExecutionResult.success(String.format(Locale.ROOT,
                    "Unable to calculate continuous gradient ladder between '%s' and '%s'.",
                    fromBlock, toBlock));
        }

        StringBuilder sb = new StringBuilder();
        sb.append(String.format(Locale.ROOT, "Generated %d-step gradient ladder from '%s' to '%s':\n",
                ladder.size(), fromBlock, toBlock));
        for (int i = 0; i < ladder.size(); i++) {
            sb.append(String.format(Locale.ROOT, "  Step %d: %s\n", i + 1, ladder.get(i)));
        }

        return ToolExecutionResult.success(sb.toString());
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
