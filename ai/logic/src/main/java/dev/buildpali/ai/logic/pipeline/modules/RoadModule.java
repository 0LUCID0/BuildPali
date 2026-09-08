package dev.buildpali.ai.logic.pipeline.modules;

import dev.buildpali.ai.logic.pipeline.AbstractBuildModule;
import dev.buildpali.ai.logic.pipeline.BuildContext;
import dev.buildpali.ai.logic.pipeline.ModuleResult;
import dev.buildpali.ai.logic.pipeline.artifacts.RoadNetwork;
import dev.buildpali.ai.logic.pipeline.artifacts.TerrainProfile;

import java.util.*;

public final class RoadModule extends AbstractBuildModule {
    public RoadModule() {
        super("road", "Road/Path Layout", "Straight/grid/curved road network",
              new LinkedHashSet<>(Collections.singletonList(TerrainProfile.KEY)),
              new LinkedHashSet<>(Arrays.asList(RoadNetwork.KEY)),
              DEFAULT);
    }

    @Override
    public ModuleResult parseResponse(String rawResponse, List<String> extractedCommands, BuildContext ctx) {
        ModuleResult base = super.parseResponse(rawResponse, extractedCommands, ctx);
        // Voronoi를 적용한 도로망 자동 생성
        RoadNetwork rn = dev.buildpali.ai.logic.pipeline.layout.VoronoiLayoutGenerator.generateRoadNetwork(
                ctx.anchorX(), ctx.groundLevel(), ctx.anchorZ(), 30, 42L);
        return ModuleResult.builder(id())
                .commands(new ArrayList<>(base.commands()))
                .rawResponse(rawResponse)
                .artifact(RoadNetwork.KEY, rn)
                .note("road network nodes=" + rn.nodes().size() + ", segments=" + rn.segments().size())
                .build();
    }

    private static final String DEFAULT = "You are the BuildPali 'Road Layout' module.\n"
        + "Role: Output only BuildPali commands to place roads/paths/plazas around the anchor.\n"
        + "Guidelines:\n"
        + "  - Choose grid/straight/curved based on the goal\n"
        + "  - Width 3-5 blocks, height aligned to ground (dy=0)\n"
        + "  - Materials: choose from stone_bricks, cobblestone, andesite, dirt_path\n"
        + "  - First line: road network summary (e.g., 'main road 32m + 2 cross roads')\n"
        + "  - Then /bp commands only\n";
}



