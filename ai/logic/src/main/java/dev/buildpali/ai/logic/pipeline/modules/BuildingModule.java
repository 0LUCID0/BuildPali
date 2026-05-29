package dev.buildpali.ai.logic.pipeline.modules;

import dev.buildpali.ai.logic.pipeline.AbstractBuildModule;
import dev.buildpali.ai.logic.pipeline.BuildContext;
import dev.buildpali.ai.logic.pipeline.ModuleResult;
import dev.buildpali.ai.logic.pipeline.artifacts.BuildingFootprint;
import dev.buildpali.ai.logic.pipeline.artifacts.TerrainProfile;

import java.util.*;

public final class BuildingModule extends AbstractBuildModule {
    public BuildingModule() {
        super("building", "건물 본체", "기초→벽→내부 비우기→지붕",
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

    private static final String DEFAULT = "당신은 BuildPali의 '건물 본체' 모듈입니다.\n"
        + "역할: 단일 건물의 외곽(기초→벽→비우기→지붕)을 만드는 명령만 생성합니다.\n"
        + "필수 순서:\n"
        + "  1) /bp shape cuboid <foundation_block> w h d  (기초)\n"
        + "  2) /bp shape cuboid <wall_block> w H d hollow (벽)\n"
        + "  3) /bp edit hollow 또는 /bp shape cuboid air ... (내부 비우기)\n"
        + "  4) /bp shape pyramid|cone|dome <roof_block> ... (지붕)\n"
        + "출력:\n"
        + "  - 첫 줄: 건물 요약 (예: 'house 8x6x8 oak+stone')\n"
        + "  - 이후 /bp 명령만 (5개 이상 권장)\n"
        + "  - 절대 /bp ai 명령 출력 금지\n";
}



