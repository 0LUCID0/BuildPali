package dev.buildpali.ai.logic.tools;

import dev.buildpali.api.world.BlockRegistryQuery;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * 런타임 게임 레지스트리(Registries.BLOCK)에서 블록 ID를 실시간으로 검색하는 도구.
 *
 * <p>LLM이 최신 버전 업데이트(예: 1.21.4의 창백한 참나무, 수지 벽돌)나
 * 설치된 커스텀 모드(Create, Chipped 등)의 정확한 블록 ID를 검색하여 시공에 활용할 수 있습니다.</p>
 */
public class SearchBlocksTool implements AgentTool {

    @Override
    public String name() {
        return "search_blocks";
    }

    @Override
    public String description() {
        return "Searches the live Minecraft block registry for available blocks matching a keyword, mod namespace, or category. " +
               "Use this to discover newly-updated version blocks (e.g. 'pale_oak', 'resin') or installed mod blocks (e.g. 'create').";
    }

    @Override
    public String parametersSchemaJson() {
        return "{\n" +
               "  \"type\": \"object\",\n" +
               "  \"properties\": {\n" +
               "    \"query\": { \"type\": \"string\", \"description\": \"Search keyword (e.g. 'pale', 'resin', 'copper', 'brick', 'lamp')\" },\n" +
               "    \"modNamespace\": { \"type\": \"string\", \"description\": \"Optional mod namespace filter (e.g. 'minecraft', 'create', 'chipped')\" },\n" +
               "    \"category\": { \"type\": \"string\", \"description\": \"Optional architectural category (e.g. 'stairs', 'slab', 'wall', 'door', 'log')\" }\n" +
               "  },\n" +
               "  \"required\": [\"query\"]\n" +
               "}";
    }

    @Override
    public ToolExecutionResult execute(Map<String, Object> arguments, ToolContext context) {
        String keyword = (String) arguments.get("query");
        if (keyword == null || keyword.trim().isEmpty()) {
            return ToolExecutionResult.failure("Missing required parameter: 'query'");
        }

        String mod = (String) arguments.get("modNamespace");
        String category = (String) arguments.get("category");

        BlockRegistryQuery registry = context.getRegistryQuery();
        List<String> results;
        if (registry != null) {
            results = registry.searchBlocks(keyword, mod, category);
        } else {
            results = Collections.emptyList();
        }

        if (results == null || results.isEmpty()) {
            return ToolExecutionResult.success(String.format(Locale.ROOT,
                    "No blocks found matching query='%s' (mod='%s', category='%s') in current environment.",
                    keyword, mod != null ? mod : "*", category != null ? category : "*"));
        }

        StringBuilder sb = new StringBuilder();
        sb.append(String.format(Locale.ROOT, "Found %d matching blocks in live registry for query='%s':\n", results.size(), keyword));
        int limit = Math.min(results.size(), 25);
        for (int i = 0; i < limit; i++) {
            sb.append("  - ").append(results.get(i)).append("\n");
        }
        if (results.size() > limit) {
            sb.append(String.format(Locale.ROOT, "  ... and %d more blocks.\n", results.size() - limit));
        }

        return ToolExecutionResult.success(sb.toString());
    }
}
