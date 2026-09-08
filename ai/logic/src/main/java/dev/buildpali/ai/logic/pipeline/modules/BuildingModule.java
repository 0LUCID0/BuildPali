package dev.buildpali.ai.logic.pipeline.modules;

import dev.buildpali.ai.logic.pipeline.AbstractBuildModule;
import dev.buildpali.ai.logic.pipeline.BuildContext;
import dev.buildpali.ai.logic.pipeline.ModuleResult;
import dev.buildpali.ai.logic.pipeline.artifacts.BuildingFootprint;
import dev.buildpali.ai.logic.pipeline.artifacts.TerrainProfile;

import java.util.*;

public final class BuildingModule extends AbstractBuildModule {
    public BuildingModule() {
        super("building", "Building Body", "Foundation→walls→hollow interior→roof",
              new LinkedHashSet<>(Collections.singletonList(TerrainProfile.KEY)),
              new LinkedHashSet<>(Arrays.asList(BuildingFootprint.KEY)),
              DEFAULT);
    }

    @Override
    public ModuleResult parseResponse(String rawResponse, List<String> extractedCommands, BuildContext ctx) {
        ModuleResult base = super.parseResponse(rawResponse, extractedCommands, ctx);
        // 기본 풋프린트(8x6x8 단층). 정확한 값은 향후 LLM 응답 파싱으로 추출.
        BuildingFootprint fp = new BuildingFootprint(
                ctx.anchorX(), ctx.groundLevel(), ctx.anchorZ(),
                8, 6, 8, 1, "", "", "");
        return ModuleResult.builder(id())
                .commands(new ArrayList<>(base.commands()))
                .rawResponse(rawResponse)
                .artifact(BuildingFootprint.KEY, fp)
                .note("building footprint " + fp.sizeX() + "x" + fp.sizeY() + "x" + fp.sizeZ())
                .build();
    }

    private static final String DEFAULT = "You are the BuildPali 'Building Body' module.\n"
        + "Role: Generate only commands to build a single structure's shell (foundation→walls→hollow→roof).\n"
        + "Required order:\n"
        + "  1) /bp shape cuboid <foundation_block> w h d  (foundation)\n"
        + "  2) /bp shape cuboid <wall_block> w H d hollow (walls)\n"
        + "  3) /bp edit hollow or /bp shape cuboid air ... (hollow interior)\n"
        + "  4) /bp shape pyramid|cone|dome <roof_block> ... (roof)\n"
        + "Output:\n"
        + "  - First line: building summary (e.g., 'house 8x6x8 oak+stone')\n"
        + "  - Then /bp commands only (5+ recommended)\n"
        + "  - Never output /bp ai commands\n";
}



