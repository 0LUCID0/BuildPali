package dev.buildpali.ai.logic.pipeline.modules;

import dev.buildpali.ai.logic.pipeline.AbstractBuildModule;
import dev.buildpali.ai.logic.pipeline.BuildContext;
import dev.buildpali.ai.logic.pipeline.ModuleResult;
import dev.buildpali.ai.logic.pipeline.artifacts.PlotLayout;
import dev.buildpali.ai.logic.pipeline.artifacts.RoadNetwork;
import dev.buildpali.ai.logic.pipeline.artifacts.TerrainProfile;
import dev.buildpali.ai.logic.pipeline.layout.VoronoiLayoutGenerator;

import java.util.*;

/**
 * 부지 구획 모듈.
 *
 * <p>하드코딩 0 원칙: 부지 바닥 블록이나 옹벽 자재를 코드가 강제하지 않으며,
 * 기하학적 부지 구획 정보(PlotLayout)만을 제공하고 실제 기초 시공은 LLM이 지시합니다.</p>
 */
public final class PlotLayoutModule extends AbstractBuildModule {
    public PlotLayoutModule() {
        super("plotLayout", "Building Plot Layout", "Placing building plots on road network",
              new LinkedHashSet<>(Arrays.asList(TerrainProfile.KEY, RoadNetwork.KEY)),
              new LinkedHashSet<>(Collections.singletonList(PlotLayout.KEY)),
              DEFAULT);
    }

    @Override
    public ModuleResult parseResponse(String rawResponse, List<String> extractedCommands, BuildContext ctx) {
        ModuleResult base = super.parseResponse(rawResponse, extractedCommands, ctx);

        TerrainProfile profile = (TerrainProfile) ctx.getArtifact(TerrainProfile.KEY);
        int radius = profile != null ? Math.max(15, Math.min(profile.sizeX(), profile.sizeZ()) / 2) : 30;
        long seed = deriveSeed(ctx);
        PlotLayout layout = VoronoiLayoutGenerator.generatePlotLayout(
                ctx.anchorX(), ctx.groundLevel(), ctx.anchorZ(), radius, seed, profile);

        return ModuleResult.builder(id())
                .commands(base.commands())
                .rawResponse(rawResponse)
                .artifact(PlotLayout.KEY, layout)
                .note("plots=" + layout.plots().size() + ", commands=" + base.commands().size())
                .build();
    }

    private static long deriveSeed(BuildContext ctx) {
        long h = ctx.goal() != null ? ctx.goal().hashCode() : 0L;
        return (ctx.anchorX() * 73856093L) ^ (ctx.anchorZ() * 19349663L) ^ (h * 83492791L);
    }

    private static final String DEFAULT = "You are the BuildPali 'Plot Layout' module.\n"
        + "Role: Mark or level building plots adjacent to the road network using commands or tool calls.\n"
        + "Rules:\n"
        + "  - Adapt to ground level and determine foundation leveling according to your architectural design\n";
}
