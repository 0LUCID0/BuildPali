package dev.buildpali.ai.logic.pipeline.modules;

import dev.buildpali.ai.logic.pipeline.AbstractBuildModule;
import dev.buildpali.ai.logic.pipeline.BuildContext;
import dev.buildpali.ai.logic.pipeline.ModuleResult;
import dev.buildpali.ai.logic.pipeline.artifacts.RoadNetwork;
import dev.buildpali.ai.logic.pipeline.artifacts.TerrainProfile;
import dev.buildpali.ai.logic.pipeline.layout.VoronoiLayoutGenerator;

import java.util.*;

/**
 * 도로망 구축 모듈.
 *
 * <p>하드코딩 0 원칙: 특정 도로 자재(자갈, 흙길 등)나 교량 형태를 코드가 강제하지 않으며,
 * 위상 그래프를 참고하여 LLM이 직접 지시한 명령어 또는 도구 호출에 의해서만 시공됩니다.</p>
 */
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

        TerrainProfile profile = (TerrainProfile) ctx.getArtifact(TerrainProfile.KEY);
        int radius = profile != null ? Math.max(15, Math.min(profile.sizeX(), profile.sizeZ()) / 2) : 30;
        long seed = deriveSeed(ctx);
        RoadNetwork rn = VoronoiLayoutGenerator.generateRoadNetwork(
                ctx.anchorX(), ctx.groundLevel(), ctx.anchorZ(), radius, seed, profile);

        return ModuleResult.builder(id())
                .commands(base.commands())
                .rawResponse(rawResponse)
                .artifact(RoadNetwork.KEY, rn)
                .note("road nodes=" + rn.nodes().size() + ", commands=" + base.commands().size())
                .build();
    }

    private static long deriveSeed(BuildContext ctx) {
        long h = ctx.goal() != null ? ctx.goal().hashCode() : 0L;
        return (ctx.anchorX() * 73856093L) ^ (ctx.anchorZ() * 19349663L) ^ (h * 83492791L);
    }

    private static final String DEFAULT = "You are the BuildPali 'Road Layout' module.\n"
        + "Role: Output BuildPali commands or tool calls to pave roads/paths/plazas.\n"
        + "Rules:\n"
        + "  - You choose all materials and paving patterns freely\n"
        + "  - Connect key areas and adapt to terrain elevation\n";
}
