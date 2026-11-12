package dev.buildpali.ai.logic.pipeline.modules;

import dev.buildpali.ai.logic.pipeline.AbstractBuildModule;
import dev.buildpali.ai.logic.pipeline.BuildContext;
import dev.buildpali.ai.logic.pipeline.ModuleResult;
import dev.buildpali.ai.logic.pipeline.artifacts.BuildingFootprint;
import dev.buildpali.ai.logic.pipeline.artifacts.TerrainProfile;

import java.util.*;

/**
 * 건물 본체 구축 모듈.
 *
 * <p>하드코딩 0 원칙: 건물 외벽, 층수, 자재, 지붕 형태를 모드 코드가 강제하지 않으며,
 * LLM이 직접 지시한 빌드 명령어 또는 도구 호출({@code fill_cuboid}, {@code build_shape}, {@code place_blocks})에 의해서만 시공됩니다.</p>
 */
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

        BuildingFootprint fp = inferFootprintFromCommands(base.commands(), ctx);

        return ModuleResult.builder(id())
                .commands(base.commands())
                .rawResponse(rawResponse)
                .artifact(BuildingFootprint.KEY, fp)
                .note("commands=" + base.commands().size()
                        + ", bounds=" + fp.sizeX() + "x" + fp.sizeY() + "x" + fp.sizeZ())
                .build();
    }

    private static BuildingFootprint inferFootprintFromCommands(List<String> commands, BuildContext ctx) {
        int minX = Integer.MAX_VALUE, minY = Integer.MAX_VALUE, minZ = Integer.MAX_VALUE;
        int maxX = Integer.MIN_VALUE, maxY = Integer.MIN_VALUE, maxZ = Integer.MIN_VALUE;
        String firstWall = "";

        if (commands != null) {
            for (String raw : commands) {
                if (raw == null) continue;
                String[] tokens = raw.trim().split("\\s+");
                if (tokens.length >= 8 && ("fill".equalsIgnoreCase(tokens[0]) || "/fill".equalsIgnoreCase(tokens[0]))) {
                    try {
                        int x1 = Integer.parseInt(tokens[1]), y1 = Integer.parseInt(tokens[2]), z1 = Integer.parseInt(tokens[3]);
                        int x2 = Integer.parseInt(tokens[4]), y2 = Integer.parseInt(tokens[5]), z2 = Integer.parseInt(tokens[6]);
                        minX = Math.min(minX, Math.min(x1, x2));
                        maxX = Math.max(maxX, Math.max(x1, x2));
                        minY = Math.min(minY, Math.min(y1, y2));
                        maxY = Math.max(maxY, Math.max(y1, y2));
                        minZ = Math.min(minZ, Math.min(z1, z2));
                        maxZ = Math.max(maxZ, Math.max(z1, z2));
                        if (firstWall.isEmpty()) firstWall = tokens[7];
                    } catch (NumberFormatException ignored) {}
                } else if (tokens.length >= 5 && ("setblock".equalsIgnoreCase(tokens[0]) || "/setblock".equalsIgnoreCase(tokens[0]))) {
                    try {
                        int x = Integer.parseInt(tokens[1]), y = Integer.parseInt(tokens[2]), z = Integer.parseInt(tokens[3]);
                        minX = Math.min(minX, x); maxX = Math.max(maxX, x);
                        minY = Math.min(minY, y); maxY = Math.max(maxY, y);
                        minZ = Math.min(minZ, z); maxZ = Math.max(maxZ, z);
                        if (firstWall.isEmpty()) firstWall = tokens[4];
                    } catch (NumberFormatException ignored) {}
                }
            }
        }

        if (minX <= maxX) {
            int sizeX = maxX - minX + 1;
            int sizeY = maxY - minY + 1;
            int sizeZ = maxZ - minZ + 1;
            int stories = Math.max(1, sizeY / 4);
            return new BuildingFootprint(minX, minY, minZ, sizeX, sizeY, sizeZ, stories, firstWall, "", "");
        }

        return new BuildingFootprint(
                ctx.anchorX(), ctx.groundLevel(), ctx.anchorZ(),
                0, 0, 0, 1, "", "", "");
    }

    private static final String DEFAULT = "You are the BuildPali 'Building Body' module.\n"
        + "Role: Construct the structure using BuildPali commands or tool calls (fill_cuboid, build_shape, synthesize_parametric_form, place_blocks).\n"
        + "Rules:\n"
        + "  - You have total creative freedom over block palette, architectural style, BlockStates, depth layering, and floor plan\n"
        + "  - No hardcoded templates exist. Every wall, room, door opening, and roof is your design\n"
        + "  - Output commands or tool calls only\n";
}
