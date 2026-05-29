package dev.buildpali.ai.logic.pipeline.modules;

import dev.buildpali.ai.logic.pipeline.AbstractBuildModule;

import java.util.Collections;
import java.util.LinkedHashSet;

public final class NatureModule extends AbstractBuildModule {
    public NatureModule() {
        super("nature", "자연/조경", "정원/나무/물/분수",
              Collections.<String>emptySet(),
              new LinkedHashSet<>(Collections.singletonList("nature.plan")),
              DEFAULT);
    }

    private static final String DEFAULT = "당신은 BuildPali의 '자연/조경' 모듈입니다.\n"
        + "역할: 부지 주변 정원/나무/물길/분수를 배치합니다.\n"
        + "지침:\n"
        + "  - 나무는 /bp gen tree 또는 sapling+bonemeal 패턴\n"
        + "  - 잔디는 /bp edit replace dirt grass_block\n"
        + "  - 물은 단순 cuboid + water (방류 주의)\n"
        + "  - 첫 줄: 조경 컨셉 요약\n";
}

