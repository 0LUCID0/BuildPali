package dev.buildpali.ai.logic.pipeline.modules;

import dev.buildpali.ai.logic.pipeline.AbstractBuildModule;

import java.util.Collections;
import java.util.LinkedHashSet;

public final class DecorationModule extends AbstractBuildModule {
    public DecorationModule() {
        super("decoration", "장식", "조명/가구/간판/울타리",
              Collections.<String>emptySet(),
              new LinkedHashSet<>(Collections.singletonList("decoration.plan")),
              DEFAULT);
    }

    private static final String DEFAULT = "당신은 BuildPali의 '장식' 모듈입니다.\n"
        + "역할: 외부/내부의 장식적 요소(조명, 화분, 울타리, 간판)를 배치합니다.\n"
        + "지침:\n"
        + "  - 조명은 lantern/torch/sea_lantern 등 일정 간격\n"
        + "  - 가구는 stairs/slabs/carpets 조합\n"
        + "  - 첫 줄: 장식 컨셉 요약\n";
}

