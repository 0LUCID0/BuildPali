package dev.buildpali.ai.logic.tools;

import dev.buildpali.api.world.BlockRegistryQuery;

import java.util.Collections;
import java.util.List;
import java.util.Map;

/**
 * 현재 마인크래프트 실행 환경(게임 버전, 바이옴, 활성화된 모드 목록)을 실시간으로 역조사하는 도구.
 *
 * <p>LLM이 자신의 학습 컷오프(Cutoff)와 무관하게, 현재 구동 중인 게임 버전(1.21.4, 1.22+)과
 * 사용 가능한 모드 환경을 인지할 수 있도록 지원합니다.</p>
 */
public class QueryEnvironmentTool implements AgentTool {

    @Override
    public String name() {
        return "query_environment";
    }

    @Override
    public String description() {
        return "Queries the live Minecraft server environment: current game version (e.g. 1.21.4, 1.22), " +
               "current biome, and list of installed/active mods.";
    }

    @Override
    public String parametersSchemaJson() {
        return "{\n" +
               "  \"type\": \"object\",\n" +
               "  \"properties\": {}\n" +
               "}";
    }

    @Override
    public ToolExecutionResult execute(Map<String, Object> arguments, ToolContext context) {
        BlockRegistryQuery query = context.getRegistryQuery();

        String version = (query != null && query.getGameVersion() != null)
                ? query.getGameVersion()
                : "Live Runtime Environment";
        String biome = (query != null && query.getCurrentBiome() != null)
                ? query.getCurrentBiome()
                : "current_biome";
        List<String> mods = (query != null && query.getActiveMods() != null)
                ? query.getActiveMods()
                : Collections.singletonList("minecraft");

        StringBuilder sb = new StringBuilder();
        sb.append("Current Minecraft Environment:\n");
        sb.append("  - Game Version: ").append(version).append("\n");
        sb.append("  - Local Biome: ").append(biome).append("\n");
        sb.append("  - Active Mod Namespaces: ").append(mods).append("\n");
        sb.append("Tip: Use 'search_blocks' tool to find specific newly-added blocks or mod items.");

        return ToolExecutionResult.success(sb.toString());
    }
}
