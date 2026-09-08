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
        super("plotLayout", "Building Plot Layout", "Placing building plots on road network",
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

    private static final String DEFAULT = "You are the BuildPali 'Plot Layout' module.\n"
        + "Role: Generate temporary marker commands to mark building plots adjacent to the road network.\n"
        + "Guidelines:\n"
        + "  - Mark each plot outline using /bp shape cuboid (or /bp sel + edit)\n"
        + "  - First line: summary of plot count and avg size (e.g., 'plots: 6, avg 8x8')\n"
        + "  - Calculate coordinates so plots are offset by road width\n"
        + "  - Use lightweight blocks like wool or light_block for temporary markers\n";
}



