package dev.buildpali.ai.logic.pipeline.modules;
import java.util.Arrays;


import dev.buildpali.ai.logic.pipeline.AbstractBuildModule;
import dev.buildpali.ai.logic.pipeline.BuildContext;
import dev.buildpali.ai.logic.pipeline.ModuleResult;
import dev.buildpali.ai.logic.pipeline.artifacts.TerrainProfile;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.List;

public final class TerrainModule extends AbstractBuildModule {
    public TerrainModule() {
        super("terrain", "Terrain Leveling", "Build site flattening/foundation leveling",
              Collections.<String>emptySet(),
              new LinkedHashSet<>(Arrays.asList(TerrainProfile.KEY)),
              DEFAULT);
    }

    @Override
    public ModuleResult parseResponse(String rawResponse, List<String> extractedCommands, BuildContext ctx) {
        ModuleResult base = super.parseResponse(rawResponse, extractedCommands, ctx);
        // 기본 사이즈는 16x16 부지 가정 (LLM 출력에서 정확 추출은 향후 개선 예정)
        TerrainProfile profile = new TerrainProfile(
                ctx.anchorX(), ctx.groundLevel(), ctx.anchorZ(),
                16, 16, "");
        return ModuleResult.builder(id())
                .commands(new ArrayList<>(base.commands()))
                .rawResponse(rawResponse)
                .artifact(TerrainProfile.KEY, profile)
                .note("terrain profile " + profile.sizeX() + "x" + profile.sizeZ()
                        + " @ y=" + profile.originY())
                .build();
    }

    private static final String DEFAULT = "You are the BuildPali 'Terrain Leveling' module.\n"
        + "Role: Output only BuildPali commands (@offset format) to flatten/clear the site around the anchor.\n"
        + "Rules:\n"
        + "  - Use /bp shape cuboid or /bp edit fill\n"
        + "  - First line: one-line summary (e.g., 'flatten 16x1x16 plot')\n"
        + "  - Then one command per line, no other text\n"
        + "  - Never output /bp ai commands\n";
}



