package dev.buildpali.ai.logic.pipeline.partition;

import dev.buildpali.ai.logic.pipeline.*;
import dev.buildpali.ai.logic.pipeline.artifacts.TerrainProfile;
import org.junit.jupiter.api.Test;

import java.util.*;

import static org.junit.jupiter.api.Assertions.*;

/** Pins that a large canvas is split into sectors, zoned into roles by the model, and each sector built by its own pipeline. */
public class PartitionedPipelineRunnerTest {

    @Test
    public void testLargeScaleHierarchicalPartitioningPipeline() {
        // 1. Mock ChatFn 설정:
        //  - Terrain 단계: 지형 조각 도구 호출
        //  - Zoning 단계: 섹터별 역할 JSON 매핑 반환
        //  - 각 섹터별 로컬 파이프라인 단계: 각 섹터 내에 블록 배치
        ChatFn mockChat = (system, user, env) -> {
            if (system.contains("Master Urban Zoning Planner")) {
                String zoningJson = "```json\n" +
                        "{\n" +
                        "  \"sector_0_0\": \"citadel\",\n" +
                        "  \"sector_0_1\": \"harbor\",\n" +
                        "  \"sector_1_0\": \"market\",\n" +
                        "  \"sector_1_1\": \"residential\"\n" +
                        "}\n" +
                        "```";
                return new ChatFn.ChatResult(zoningJson, Collections.<String>emptyList());
            }

            if (system.contains("Terrain")) {
                String resp = "```json\n{\n  \"tool\": \"sculpt_terrain\",\n  \"parameters\": {\n    \"baseHeight\": 64,\n    \"amplitude\": 10,\n    \"radius\": 20,\n    \"cliffBlock\": \"minecraft:blackstone\",\n    \"surfaceBlock\": \"minecraft:deepslate\"\n  }\n}\n```";
                return new ChatFn.ChatResult(resp, Collections.<String>emptyList());
            }

            if (system.contains("Building")) {
                // 섹터의 환경 정보(env)에서 앵커/좌표를 읽어 명령 생성
                String resp = "/bp edit set minecraft:stone_bricks @0,65,0";
                return new ChatFn.ChatResult(resp, Collections.singletonList(resp));
            }

            return new ChatFn.ChatResult("Proceed", Collections.<String>emptyList());
        };

        // 2. 섹터별 실행할 모듈 목록 (district 프리셋)
        List<BuildModule> sectorModules = PipelinePresets.resolve("district");
        PartitionedPipelineRunner runner = new PartitionedPipelineRunner(mockChat, sectorModules);

        // 3. 100x100 대형 캔버스 컨텍스트 생성 (radius = 50, targetSectorSize = 50 -> 2x2 = 4개 섹터)
        BuildContext macroContext = BuildContext.builder()
                .anchor(0, 64, 0)
                .groundLevel(64)
                .goal("Build a massive fortress city with harbor, market, and residential zones")
                .build();

        // 4. 대형 분할 파이프라인 실행
        PartitionedPipelineRunner.PartitionedRunResult result = runner.execute(macroContext, 50, 50);

        // 5. 검증
        assertTrue(result.isSuccess(), "Partitioned pipeline should succeed");
        assertNotNull(result.plan(), "Plan must be produced");

        // 5-1. 섹터 분할 검증 (2x2 그리드 = 4개 섹터)
        List<SpatialSector> sectors = result.plan().sectors();
        assertEquals(4, sectors.size(), "Canvas with radius 50 and target 50 should produce 4 sectors");

        // 5-2. 조닝 할당 검증 (LLM이 지정한 역할이 각 섹터에 정확히 매핑되었는지)
        SpatialSector s00 = result.plan().getSectorById("sector_0_0");
        assertNotNull(s00);
        assertEquals("citadel", s00.role());

        SpatialSector s01 = result.plan().getSectorById("sector_0_1");
        assertNotNull(s01);
        assertEquals("harbor", s01.role());

        SpatialSector s10 = result.plan().getSectorById("sector_1_0");
        assertNotNull(s10);
        assertEquals("market", s10.role());

        SpatialSector s11 = result.plan().getSectorById("sector_1_1");
        assertNotNull(s11);
        assertEquals("residential", s11.role());

        // 5-3. 주간선 도로망 및 관문(Portals) 검증
        assertNotNull(result.plan().arterialRoads(), "Arterial roads must exist");
        assertFalse(result.plan().arterialRoads().nodes().isEmpty(), "Arterial road nodes must be generated");
        assertFalse(s00.boundaryPortals().isEmpty(), "Sector 0,0 must have portal connecting to neighbor");

        // 5-4. 섹터별 결과 수집 검증
        assertEquals(4, result.sectorResults().size(), "All 4 sectors must have execution results");
        assertFalse(result.aggregatedCommands().isEmpty(), "Commands must be aggregated across all sectors");

        // 5-5. 바운딩 박스 크기 검증
        for (SpatialSector s : sectors) {
            assertTrue(s.width() > 40, "Sector width should be roughly 50: " + s.width());
            assertTrue(s.depth() > 40, "Sector depth should be roughly 50: " + s.depth());
        }
    }
}
