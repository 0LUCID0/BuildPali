package dev.buildpali.ai.logic.pipeline.modules;

import dev.buildpali.ai.logic.pipeline.AbstractBuildModule;
import dev.buildpali.ai.logic.pipeline.BuildContext;
import dev.buildpali.ai.logic.pipeline.ModuleResult;
import dev.buildpali.ai.logic.pipeline.artifacts.TerrainProfile;
import dev.buildpali.api.terrain.gen.GenerativeHeightmap;
import dev.buildpali.api.terrain.gen.HeightfieldSpec;

import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.List;

/**
 * 지형 생성 및 정지 모듈.
 *
 * <p>하드코딩 0 원칙: 지형의 형태, 고저차, 블록 재질을 코드가 강제하지 않으며,
 * LLM이 직접 지시한 명령어 또는 도구 호출({@code sculpt_terrain})에 의해서만 지형이 생성/변형됩니다.</p>
 */
public final class TerrainModule extends AbstractBuildModule {
    public TerrainModule() {
        super("terrain", "Terrain Generation & Leveling", "0-terrain procedural generation or site leveling",
              Collections.<String>emptySet(),
              new LinkedHashSet<>(Arrays.asList(TerrainProfile.KEY)),
              DEFAULT);
    }

    @Override
    public ModuleResult parseResponse(String rawResponse, List<String> extractedCommands, BuildContext ctx) {
        ModuleResult base = super.parseResponse(rawResponse, extractedCommands, ctx);

        // 컨텍스트 기준 높이장 메타데이터 생성 (후속 모듈의 3D 공간 질의 지원)
        long seed = (long) (ctx.anchorX() * 73856093L ^ ctx.anchorZ() * 19349663L ^ 42L);
        HeightfieldSpec spec = HeightfieldSpec.builder()
                .baseHeight(ctx.groundLevel())
                .amplitude(10.0)
                .scale(0.025)
                .seed(seed)
                .build();
        GenerativeHeightmap hm = new GenerativeHeightmap(spec);

        TerrainProfile profile = new TerrainProfile(
                ctx.anchorX(), ctx.groundLevel(), ctx.anchorZ(),
                60, 60, "", hm);

        return ModuleResult.builder(id())
                .commands(base.commands())
                .rawResponse(rawResponse)
                .artifact(TerrainProfile.KEY, profile)
                .note("terrain profile 3D " + profile.sizeX() + "x" + profile.sizeZ()
                        + ", commands=" + base.commands().size())
                .build();
    }

    private static final String DEFAULT = "You are the BuildPali 'Terrain Leveling' module.\n"
        + "Role: Shape or flatten terrain around the anchor using BuildPali commands or tool calls (sculpt_terrain, fill_cuboid).\n"
        + "Rules:\n"
        + "  - You have total freedom over landscape elevation, mountain slopes, rivers, and site leveling\n"
        + "  - Output commands or tool calls only\n";
}
