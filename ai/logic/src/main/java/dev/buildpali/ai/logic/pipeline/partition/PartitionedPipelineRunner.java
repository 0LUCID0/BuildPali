package dev.buildpali.ai.logic.pipeline.partition;

import com.google.gson.Gson;
import com.google.gson.reflect.TypeToken;
import dev.buildpali.ai.logic.pipeline.*;
import dev.buildpali.ai.logic.pipeline.artifacts.TerrainProfile;
import dev.buildpali.ai.logic.pipeline.modules.TerrainModule;
import dev.buildpali.api.world.BlockPos3i;

import java.lang.reflect.Type;
import java.util.*;

/**
 * 대형 공간에 대한 계층적 공간 분할 및 구역별 독립 에이전트 파이프라인 러너.
 *
 * <p>1) 거시 마스터플랜: 전역 지형(Macro Terrain) 및 대지 공간 분할(SpatialPartitioner), 주간선 도로망 형성<br/>
 * 2) 구역별 독립 시공: 각 섹터(District)마다 격리된 BuildContext를 할당하여 LLM의 토큰 폭주와 환각을 원천 차단<br/>
 * 3) 경계 접합 & 취합: 간선 도로 및 각 섹터 시공 커맨드를 취합하여 반환</p>
 */
public final class PartitionedPipelineRunner {

    private static final Gson GSON = new Gson();

    /**
     * 대형 분할 파이프라인의 최종 실행 결과.
     */
    public static final class PartitionedRunResult {
        private final SpatialPartitionPlan plan;
        private final List<String> aggregatedCommands;
        private final Map<String, List<ModuleResult>> sectorResults;
        private final boolean success;
        private final String message;

        public PartitionedRunResult(SpatialPartitionPlan plan,
                                    List<String> aggregatedCommands,
                                    Map<String, List<ModuleResult>> sectorResults,
                                    boolean success,
                                    String message) {
            this.plan = plan;
            this.aggregatedCommands = Collections.unmodifiableList(new ArrayList<>(aggregatedCommands));
            this.sectorResults = Collections.unmodifiableMap(new LinkedHashMap<>(sectorResults));
            this.success = success;
            this.message = (message != null) ? message : "";
        }

        public SpatialPartitionPlan plan() { return plan; }
        public List<String> aggregatedCommands() { return aggregatedCommands; }
        public Map<String, List<ModuleResult>> sectorResults() { return sectorResults; }
        public boolean isSuccess() { return success; }
        public String message() { return message; }
        public int totalCommandCount() { return aggregatedCommands.size(); }
    }

    private final ChatFn chat;
    private final List<BuildModule> sectorModules;

    public PartitionedPipelineRunner(ChatFn chat, List<BuildModule> sectorModules) {
        this.chat = Objects.requireNonNull(chat, "chat");
        this.sectorModules = (sectorModules != null && !sectorModules.isEmpty())
                ? new ArrayList<>(sectorModules)
                : PipelinePresets.resolve("district");
    }

    /**
     * 대형 캔버스 공간에 대해 분리 파이프라인을 실행합니다.
     *
     * @param macroContext 전역 빌드 컨텍스트 (중심 좌표 및 전체 목표)
     * @param canvasRadius 전체 작업 반경 (예: 100 → 폭 200블록)
     * @param targetSectorSize 각 섹터의 목표 크기 (예: 50~60블록)
     * @return 대형 분할 파이프라인 실행 결과
     */
    public PartitionedRunResult execute(BuildContext macroContext, int canvasRadius, int targetSectorSize) {
        List<String> allCommands = new ArrayList<>();
        Map<String, List<ModuleResult>> sectorResults = new LinkedHashMap<>();

        // =========================================================================
        // [Phase 1: 거시 마스터플랜 (Macro Planning Stage)]
        // =========================================================================
        // 1-1. 전역 지형 모듈 실행
        TerrainModule terrainModule = new TerrainModule();
        String tSys = terrainModule.buildSystemPrompt(macroContext);
        String tUsr = terrainModule.buildUserPrompt(macroContext);
        ModuleResult terrainRes;
        try {
            ChatFn.ChatResult tChat = chat.call(tSys, tUsr, macroContext.environmentSummary());
            terrainRes = terrainModule.parseResponse(tChat.rawResponse, tChat.extractedCommands, macroContext);
        } catch (Exception e) {
            terrainRes = terrainModule.parseResponse("", Collections.<String>emptyList(), macroContext);
        }
        allCommands.addAll(terrainRes.commands());

        TerrainProfile terrainProfile = (TerrainProfile) terrainRes.artifacts().get(TerrainProfile.KEY);

        // 1-2. 수학적 공간 분할 계획(SpatialPartitionPlan) 생성
        SpatialPartitionPlan initialPlan = SpatialPartitioner.partition(
                macroContext.anchorX(), macroContext.anchorZ(),
                canvasRadius, targetSectorSize,
                macroContext.groundLevel(), terrainProfile
        );

        // 1-3. LLM에게 각 섹터별 조닝(역할/테마) 지정 요청
        SpatialPartitionPlan plan = assignZoningRoles(initialPlan, macroContext);

        // =========================================================================
        // [Phase 2: 구역별 국지 시공 (Partitioned Local Execution)]
        // =========================================================================
        for (SpatialSector sector : plan.sectors()) {
            BuildContext localContext = createSectorContext(macroContext, sector, plan, terrainProfile);

            // 해당 섹터 내에서만 실행되는 로컬 서브 파이프라인
            BuildPipeline localPipeline = new BuildPipeline(sectorModules, chat);
            BuildPipeline.Run localRun = localPipeline.execute(localContext);

            sectorResults.put(sector.id(), localRun.results);
            allCommands.addAll(localRun.commands);
        }

        // =========================================================================
        // [Phase 3: 취합 및 결과 반환]
        // =========================================================================
        String summaryMsg = String.format(Locale.ROOT,
                "Partitioned pipeline completed for %d sectors. Total %d commands generated across canvas radius %d.",
                plan.sectors().size(), allCommands.size(), canvasRadius);

        return new PartitionedRunResult(plan, allCommands, sectorResults, true, summaryMsg);
    }

    /**
     * LLM에게 각 섹터의 역할을 묻고 조닝을 확정합니다.
     */
    private SpatialPartitionPlan assignZoningRoles(SpatialPartitionPlan plan, BuildContext macroContext) {
        StringBuilder prompt = new StringBuilder();
        prompt.append("Assign architectural roles to the following sectors for goal: ").append(macroContext.goal()).append("\n");
        prompt.append("Sectors:\n");
        for (SpatialSector s : plan.sectors()) {
            prompt.append(String.format(Locale.ROOT, "  - ID: %s, Bounds: [%d..%d, %d..%d], Neighbors: %s\n",
                    s.id(), s.minX(), s.maxX(), s.minZ(), s.maxZ(), s.neighborSectorIds()));
        }
        prompt.append("Respond with JSON object mapping sector ID to role (e.g. {\"sector_0_0\": \"citadel\", \"sector_0_1\": \"market\"}):\n");

        Map<String, String> zoning = Collections.emptyMap();
        try {
            ChatFn.ChatResult cr = chat.call("You are the Master Urban Zoning Planner. Assign roles to spatial sectors.", prompt.toString(), "");
            zoning = parseZoningJson(cr.rawResponse);
        } catch (Exception ignored) {}
        if (zoning.isEmpty()) {
            return plan;
        }

        List<SpatialSector> updatedSectors = new ArrayList<>();
        for (SpatialSector s : plan.sectors()) {
            String role = zoning.get(s.id());
            if (role != null && !role.trim().isEmpty()) {
                updatedSectors.add(s.withRole(role.trim()));
            } else {
                updatedSectors.add(s);
            }
        }

        return new SpatialPartitionPlan(updatedSectors, plan.arterialRoads(), plan.totalWidth(), plan.totalDepth());
    }

    private static Map<String, String> parseZoningJson(String text) {
        if (text == null || text.trim().isEmpty()) return Collections.emptyMap();
        try {
            int start = text.indexOf('{');
            int end = text.lastIndexOf('}');
            if (start != -1 && end > start) {
                String json = text.substring(start, end + 1);
                Type type = new TypeToken<Map<String, String>>() {}.getType();
                Map<String, String> map = GSON.fromJson(json, type);
                return (map != null) ? map : Collections.<String, String>emptyMap();
            }
        } catch (Exception ignored) {}
        return Collections.emptyMap();
    }

    /**
     * 섹터 전담 독립 BuildContext 생성 (로컬 바운딩 박스 및 이웃 연결점 주입).
     */
    private static BuildContext createSectorContext(BuildContext macro, SpatialSector sector,
                                                    SpatialPartitionPlan plan, TerrainProfile profile) {
        StringBuilder envSummary = new StringBuilder();
        envSummary.append(String.format(Locale.ROOT, "District Bounds: X=[%d..%d], Z=[%d..%d] (Size: %dx%d)\n",
                sector.minX(), sector.maxX(), sector.minZ(), sector.maxZ(), sector.width(), sector.depth()));
        envSummary.append("District Role: ").append(sector.role()).append("\n");
        envSummary.append("Neighbor Districts: ").append(sector.neighborSectorIds()).append("\n");
        if (!sector.boundaryPortals().isEmpty()) {
            envSummary.append("Arterial Road Gateways (Portals):\n");
            for (BlockPos3i p : sector.boundaryPortals()) {
                envSummary.append(String.format(Locale.ROOT, "  - @%d,%d,%d\n", p.getX(), p.getY(), p.getZ()));
            }
        }

        BuildContext.Builder b = BuildContext.builder()
                .anchor(sector.anchorX(), sector.anchorY(), sector.anchorZ())
                .groundLevel(sector.anchorY())
                .goal(macro.goal() + " -> [Focus: " + sector.name() + " (" + sector.role() + ")]")
                .subGoal(sector.role())
                .worldId(macro.worldId())
                .playerName(macro.playerName())
                .localeCode(macro.localeCode())
                .biome(macro.biome())
                .environmentSummary(envSummary.toString());

        if (profile != null) {
            b.artifact(TerrainProfile.KEY, profile);
        }
        b.artifact(SpatialPartitionPlan.KEY, plan);

        return b.build();
    }
}
