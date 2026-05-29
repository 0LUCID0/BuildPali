package dev.buildpali.ai.logic.pipeline.modules;

import dev.buildpali.ai.logic.pipeline.AbstractBuildModule;
import dev.buildpali.ai.logic.pipeline.BuildContext;
import dev.buildpali.ai.logic.pipeline.ModuleResult;
import dev.buildpali.ai.logic.pipeline.artifacts.RoadNetwork;
import dev.buildpali.ai.logic.pipeline.artifacts.TerrainProfile;

import java.util.*;

public final class RoadModule extends AbstractBuildModule {
    public RoadModule() {
        super("road", "도로/길 배치", "직선·격자·곡선 도로망",
              new LinkedHashSet<>(Collections.singletonList(TerrainProfile.KEY)),
              new LinkedHashSet<>(Arrays.asList(RoadNetwork.KEY)),
              DEFAULT);
    }

    @Override
    public ModuleResult parseResponse(String rawResponse, List<String> extractedCommands, BuildContext ctx) {
        ModuleResult base = super.parseResponse(rawResponse, extractedCommands, ctx);
        // 기본: 앵커를 노드로 갖는 빈 그래프. (LLM 응답에서 노드/세그먼트 추출은 향후 작업)
        List<RoadNetwork.Node> nodes = new ArrayList<>();
        nodes.add(new RoadNetwork.Node(ctx.anchorX(), ctx.groundLevel(), ctx.anchorZ(), "anchor"));
        RoadNetwork rn = new RoadNetwork(nodes, Collections.<RoadNetwork.Segment>emptyList());
        return ModuleResult.builder(id())
                .commands(new ArrayList<>(base.commands()))
                .rawResponse(rawResponse)
                .artifact(RoadNetwork.KEY, rn)
                .note("road network nodes=" + rn.nodes().size() + ", segments=" + rn.segments().size())
                .build();
    }

    private static final String DEFAULT = "당신은 BuildPali의 '도로 배치' 모듈입니다.\n"
        + "역할: 앵커 주변에 도로/길/광장을 배치하는 BuildPali 명령만 출력합니다.\n"
        + "지침:\n"
        + "  - 격자/직선/곡선 중 목표에 맞는 형태 선택\n"
        + "  - 폭은 3~5블록, 높이는 지면(dy=0)에 맞추기\n"
        + "  - 재료: stone_bricks, cobblestone, andesite, dirt_path 중 적절히\n"
        + "  - 첫 줄: 도로망 요약 (예: 'main road 32m + 2 cross roads')\n"
        + "  - 이후 /bp 명령만\n";
}



