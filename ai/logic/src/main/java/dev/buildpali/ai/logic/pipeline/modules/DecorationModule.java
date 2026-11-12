package dev.buildpali.ai.logic.pipeline.modules;

import dev.buildpali.ai.logic.pipeline.AbstractBuildModule;
import dev.buildpali.ai.logic.pipeline.BuildContext;
import dev.buildpali.ai.logic.pipeline.ModuleResult;
import dev.buildpali.ai.logic.pipeline.artifacts.PlotLayout;
import dev.buildpali.ai.logic.pipeline.artifacts.RoadNetwork;
import dev.buildpali.ai.logic.pipeline.artifacts.TerrainProfile;

import java.util.Arrays;
import java.util.LinkedHashSet;
import java.util.List;

/**
 * 장식 및 환경 디테일링 모듈.
 *
 * <p>하드코딩 0 원칙: 특정 분수대 모양, 가판대 색상, 가로등 디자인을 코드가 강제하지 않으며,
 * LLM이 건축 테마에 맞춰 자유롭게 선택한 명령어 또는 도구 호출({@code place_blocks}, {@code fill_cuboid})에 의해서만 배치됩니다.</p>
 */
public final class DecorationModule extends AbstractBuildModule {
    public DecorationModule() {
        super("decoration", "Decoration", "Lighting/furniture/signs/fences/props",
              new LinkedHashSet<>(Arrays.asList(TerrainProfile.KEY, RoadNetwork.KEY, PlotLayout.KEY)),
              new LinkedHashSet<>(Arrays.asList("decoration.plan")),
              DEFAULT);
    }

    @Override
    public ModuleResult parseResponse(String rawResponse, List<String> extractedCommands, BuildContext ctx) {
        ModuleResult base = super.parseResponse(rawResponse, extractedCommands, ctx);

        return ModuleResult.builder(id())
                .commands(base.commands())
                .rawResponse(rawResponse)
                .note("decoration commands=" + base.commands().size())
                .build();
    }

    private static final String DEFAULT = "You are the BuildPali 'Decoration' module.\n"
        + "Role: Place decorative elements (lighting, flowerpots, fences, signs, market stalls, fountains) using commands or tool calls.\n"
        + "Rules:\n"
        + "  - You have total creative freedom to choose decorative props and lighting to fit the theme\n"
        + "  - No hardcoded prop templates exist. Everything is your design\n";
}
