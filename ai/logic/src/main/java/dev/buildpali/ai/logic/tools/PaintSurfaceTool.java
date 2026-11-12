package dev.buildpali.ai.logic.tools;

import dev.buildpali.api.terrain.gen.SimpleStrataRule;
import dev.buildpali.api.terrain.gen.StrataRule;
import dev.buildpali.api.terrain.gen.SurfacePainter;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * 지형의 지질 표면 도색 규칙(Strata Rules)을 LLM이 직접 정의하는 도구.
 * 절벽, 완경사 표면, 지하층, 수중 바닥에 사용할 블록을 원하는 대로 구성합니다.
 */
public class PaintSurfaceTool implements AgentTool {

    @Override
    public String name() {
        return "paint_surface";
    }

    @Override
    public String description() {
        return "Configures geological strata painting rules for the terrain. " +
               "Set which blocks appear on steep cliffs, surface plains, underground subsurfaces, and underwater.";
    }

    @Override
    public String parametersSchemaJson() {
        return "{\n" +
               "  \"type\": \"object\",\n" +
               "  \"properties\": {\n" +
               "    \"cliffBlock\": { \"type\": \"string\", \"description\": \"Block on steep cliffs (>45 deg), e.g. 'minecraft:stone' or 'minecraft:blackstone'\" },\n" +
               "    \"surfaceBlock\": { \"type\": \"string\", \"description\": \"Top surface block on flat land, e.g. 'minecraft:grass_block' or 'minecraft:sand'\" },\n" +
               "    \"subsurfaceBlock\": { \"type\": \"string\", \"description\": \"Block beneath surface (depth 1..3), e.g. 'minecraft:dirt' or 'minecraft:sandstone'\" },\n" +
               "    \"underwaterBlock\": { \"type\": \"string\", \"description\": \"Block under water/sea, e.g. 'minecraft:sand' or 'minecraft:gravel'\" },\n" +
               "    \"deepBedrockBlock\": { \"type\": \"string\", \"description\": \"Deep underground block, e.g. 'minecraft:stone' or 'minecraft:deepslate'\" }\n" +
               "  },\n" +
               "  \"required\": [\"surfaceBlock\", \"cliffBlock\"]\n" +
               "}";
    }

    @Override
    public ToolExecutionResult execute(Map<String, Object> arguments, ToolContext context) {
        String cliff = (String) arguments.get("cliffBlock");
        String surface = (String) arguments.get("surfaceBlock");
        String subsurface = (String) arguments.get("subsurfaceBlock");
        String underwater = (String) arguments.get("underwaterBlock");
        String deep = (String) arguments.get("deepBedrockBlock");

        if (cliff == null || surface == null) {
            return ToolExecutionResult.failure("cliffBlock and surfaceBlock are required");
        }
        if (subsurface == null) subsurface = surface;
        if (underwater == null) underwater = surface;
        if (deep == null) deep = cliff;

        List<StrataRule> rules = new ArrayList<>();
        // 1. 절벽 규칙
        rules.add(SimpleStrataRule.builder(cliff).slopeRange(45.0, 90.0).build());
        // 2. 수중 규칙
        rules.add(SimpleStrataRule.builder(underwater).underwaterOnly().depthRange(0, 2).build());
        // 3. 육지 최상단 표면
        rules.add(SimpleStrataRule.builder(surface).aboveWaterOnly().depthRange(0, 0).slopeRange(0.0, 44.9).build());
        // 4. 표토 하단
        rules.add(SimpleStrataRule.builder(subsurface).aboveWaterOnly().depthRange(1, 3).build());

        SurfacePainter painter = new SurfacePainter(rules, deep);
        context.setSurfacePainter(painter);

        String msg = String.format("Surface painter configured: cliff=%s, surface=%s, subsurface=%s, deep=%s",
                cliff, surface, subsurface, deep);
        return ToolExecutionResult.success(msg);
    }
}
