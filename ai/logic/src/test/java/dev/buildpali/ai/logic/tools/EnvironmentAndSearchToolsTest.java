package dev.buildpali.ai.logic.tools;

import dev.buildpali.api.world.BlockRegistryQuery;
import org.junit.jupiter.api.Test;

import java.util.*;

import static org.junit.jupiter.api.Assertions.*;

/** Pins that the environment and block-search tools report the live game version, mods and matching blocks. */
public class EnvironmentAndSearchToolsTest {

    @Test
    public void testLiveEnvironmentQueryAndDynamicBlockSearch() {
        ToolRegistry registry = ToolRegistry.createDefault();
        AgentTool envTool = registry.get("query_environment");
        AgentTool searchTool = registry.get("search_blocks");

        assertNotNull(envTool, "query_environment tool must be registered");
        assertNotNull(searchTool, "search_blocks tool must be registered");

        // 1.21.4 (창백한 정원 / 수지 벽돌) 및 Create 모드가 설치된 가상 런타임 환경 시뮬레이션
        BlockRegistryQuery liveRegistry = new BlockRegistryQuery() {
            @Override
            public String getGameVersion() {
                return "1.21.4 (The Garden Awakens)";
            }

            @Override
            public String getCurrentBiome() {
                return "minecraft:pale_garden";
            }

            @Override
            public List<String> getActiveMods() {
                return Arrays.asList("minecraft", "create", "chipped");
            }

            @Override
            public List<String> searchBlocks(String query, String modNamespace, String category) {
                List<String> mockBlocks = Arrays.asList(
                        "minecraft:pale_oak_log",
                        "minecraft:pale_oak_planks",
                        "minecraft:pale_oak_stairs",
                        "minecraft:resin_clump",
                        "minecraft:resin_block",
                        "minecraft:resin_bricks",
                        "minecraft:resin_brick_stairs",
                        "create:brass_casing",
                        "create:cogwheel",
                        "create:andesite_casing"
                );

                List<String> matched = new ArrayList<>();
                for (String b : mockBlocks) {
                    if (modNamespace != null && !b.startsWith(modNamespace + ":")) continue;
                    if (category != null && !b.contains(category)) continue;
                    if (query != null && !b.contains(query.toLowerCase(Locale.ROOT))) continue;
                    matched.add(b);
                }
                return matched;
            }
        };

        ToolContext context = new ToolContext(0, 64, 0, 64);
        context.setRegistryQuery(liveRegistry);

        // 1. query_environment 도구 실행 검증
        ToolExecutionResult envResult = envTool.execute(Collections.emptyMap(), context);
        assertTrue(envResult.isSuccess());
        assertTrue(envResult.getOutput().contains("1.21.4 (The Garden Awakens)"), "Must detect game version");
        assertTrue(envResult.getOutput().contains("pale_garden"), "Must detect current biome");
        assertTrue(envResult.getOutput().contains("create"), "Must detect active mods");

        // 2. search_blocks 도구로 신규 버전 블록(pale, resin) 검색 검증
        Map<String, Object> paleArgs = new HashMap<>();
        paleArgs.put("query", "pale");
        ToolExecutionResult paleSearch = searchTool.execute(paleArgs, context);
        assertTrue(paleSearch.isSuccess());
        assertTrue(paleSearch.getOutput().contains("minecraft:pale_oak_planks"), "Must find pale oak planks");
        assertTrue(paleSearch.getOutput().contains("minecraft:pale_oak_stairs"), "Must find pale oak stairs");

        Map<String, Object> resinArgs = new HashMap<>();
        resinArgs.put("query", "resin");
        ToolExecutionResult resinSearch = searchTool.execute(resinArgs, context);
        assertTrue(resinSearch.isSuccess());
        assertTrue(resinSearch.getOutput().contains("minecraft:resin_bricks"), "Must find resin bricks");

        // 3. search_blocks 도구로 서드파티 모드(Create) 블록 검색 검증
        Map<String, Object> createArgs = new HashMap<>();
        createArgs.put("query", "brass");
        createArgs.put("modNamespace", "create");
        ToolExecutionResult createSearch = searchTool.execute(createArgs, context);
        assertTrue(createSearch.isSuccess());
        assertTrue(createSearch.getOutput().contains("create:brass_casing"), "Must find Create mod brass casing");
    }
}
