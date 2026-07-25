package dev.buildpali.ai.logic.pipeline.modules;

import dev.buildpali.ai.logic.pipeline.AbstractBuildModule;
import dev.buildpali.ai.logic.pipeline.BuildContext;
import dev.buildpali.ai.logic.pipeline.ModuleResult;
import dev.buildpali.ai.logic.pipeline.artifacts.PlotLayout;
import dev.buildpali.ai.logic.pipeline.artifacts.RoadNetwork;
import dev.buildpali.ai.logic.pipeline.artifacts.TerrainProfile;

import java.util.*;

public final class PlotLayoutModule extends AbstractBuildModule {
    public PlotLayoutModule() {
        super("plotLayout", "건물 부지 배치", "도로망 위에 건물 부지(plot)를 배치",
              new LinkedHashSet<>(Arrays.asList(TerrainProfile.KEY, RoadNetwork.KEY)),
              new LinkedHashSet<>(Collections.singletonList(PlotLayout.KEY)),
              DEFAULT);
    }

    @Override
    public ModuleResult parseResponse(String rawResponse, List<String> extractedCommands, BuildContext ctx) {
        ModuleResult base = super.parseResponse(rawResponse, extractedCommands, ctx);
        // Voronoi를 적용한 건물 부지 구획 자동 생성
        PlotLayout layout = dev.buildpali.ai.logic.pipeline.layout.VoronoiLayoutGenerator.generatePlotLayout(
                ctx.anchorX(), ctx.groundLevel(), ctx.anchorZ(), 30, 42L);
        return ModuleResult.builder(id())
                .commands(new ArrayList<>(base.commands()))
                .rawResponse(rawResponse)
                .artifact(PlotLayout.KEY, layout)
                .note("plots=" + layout.plots().size())
                .build();
    }

    private static final String DEFAULT = "당신은 BuildPali의 '부지 배치' 모듈입니다.\n"
        + "역할: 도로망에 인접한 건물 부지를 표시하기 위한 임시 마커 명령을 생성합니다.\n"
        + "지침:\n"
        + "  - 각 부지를 /bp shape cuboid (혹은 /bp sel + edit) 로 외곽 표시\n"
        + "  - 첫 줄: 부지 개수와 평균 크기 요약 (예: 'plots: 6, avg 8x8')\n"
        + "  - 부지가 도로 폭만큼 떨어지도록 좌표 계산\n"
        + "  - 임시 표시는 wool 또는 light_block 등 가벼운 블록 추천\n";
}



