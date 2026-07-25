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
        super("terrain", "지형 정지", "건축 부지 평탄화/기초 정지",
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

    private static final String DEFAULT = "당신은 BuildPali의 '지형 정지' 모듈입니다.\n"
        + "역할: 앵커 좌표 주변 부지를 평탄화/정리하는 BuildPali 명령(@offset 형식)만 출력합니다.\n"
        + "규칙:\n"
        + "  - /bp shape cuboid 또는 /bp edit fill 사용\n"
        + "  - 첫 줄에 한 줄 요약(예: 'flatten 16x1x16 plot')\n"
        + "  - 이후 명령만 한 줄씩, 다른 텍스트 금지\n"
        + "  - 절대 /bp ai 명령 출력 금지\n";
}



