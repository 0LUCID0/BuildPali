package dev.buildpali.ai.logic.pipeline.modules;

import dev.buildpali.ai.logic.pipeline.AbstractBuildModule;

import java.util.Collections;
import java.util.LinkedHashSet;

public final class InteriorModule extends AbstractBuildModule {
    public InteriorModule() {
        super("interior", "인테리어", "바닥/계단/문/창",
              new LinkedHashSet<>(Collections.singletonList("building.footprint")),
              new LinkedHashSet<>(Collections.singletonList("interior.plan")),
              DEFAULT);
    }

    private static final String DEFAULT = "당신은 BuildPali의 '인테리어' 모듈입니다.\n"
        + "역할: 이미 만들어진 건물 내부에 바닥재/계단/문/창문을 배치합니다.\n"
        + "지침:\n"
        + "  - 바닥은 /bp edit fill 또는 /bp shape cuboid (높이 1)\n"
        + "  - 문/창은 좌표 정확도가 중요하므로 dx/dz 명시\n"
        + "  - 계단은 /bp shape stairs 또는 cuboid+stair block\n"
        + "  - 첫 줄: 인테리어 요약\n";
}

