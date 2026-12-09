package dev.buildpali.ai.logic.tools;

import dev.buildpali.api.command.syntax.BlockBoxArgument;
import dev.buildpali.api.terrain.brush.TerrainBrush;
import dev.buildpali.api.terrain.gen.GenerativeHeightmap;
import dev.buildpali.api.terrain.gen.HeightfieldSpec;
import dev.buildpali.api.terrain.gen.ProceduralTerrainGenerator;
import dev.buildpali.api.terrain.gen.SimpleStrataRule;
import dev.buildpali.api.terrain.gen.StrataRule;
import dev.buildpali.api.terrain.gen.SurfacePainter;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * 0지형(평지/공허)에 LLM이 원하는 수학적 파라미터로 맞춤형 대지(산, 분지, 해안 절벽, 협곡)를 빚어내는 도구.
 * 지질 블록(암벽, 표토, 지하, 유체) 또한 LLM이 파라미터로 직접 지정할 수 있습니다.
 */
public class SculptTerrainTool implements AgentTool {

    @Override
    public String name() {
        return "sculpt_terrain";
    }

    @Override
    public String description() {
        return "Procedurally sculpts raw terrain around the anchor. " +
               "Controls elevation amplitude, roughness/frequency, terrace steps (flat plateaus), domain warping, and custom strata blocks.";
    }

    @Override
    public String parametersSchemaJson() {
        return "{\n" +
               "  \"type\": \"object\",\n" +
               "  \"properties\": {\n" +
               "    \"radius\": { \"type\": \"integer\", \"description\": \"Sculpting radius in blocks (e.g. 30 to 60)\" },\n" +
               "    \"baseHeight\": { \"type\": \"number\", \"description\": \"Base surface Y height (e.g. 64)\" },\n" +
               "    \"amplitude\": { \"type\": \"number\", \"description\": \"Max vertical elevation variation (e.g. 15 for gentle hills, 40 for steep mountains)\" },\n" +
               "    \"scale\": { \"type\": \"number\", \"description\": \"Noise frequency (e.g. 0.015 for broad terrain, 0.04 for jagged peaks)\" },\n" +
               "    \"terraceStep\": { \"type\": \"number\", \"description\": \"0 for continuous smooth hills, >0 (e.g. 5) for stepped plateaus\" },\n" +
               "    \"warpStrength\": { \"type\": \"number\", \"description\": \"Domain warping factor (e.g. 0 to 10) for organic river/ridge flow\" },\n" +
               "    \"waterLevel\": { \"type\": \"number\", \"description\": \"Sea/water level Y. Depressions below this Y are filled with fluid.\" },\n" +
               "    \"cliffBlock\": { \"type\": \"string\", \"description\": \"Cliff block ID for steep terrain\" },\n" +
               "    \"surfaceBlock\": { \"type\": \"string\", \"description\": \"Surface block ID for ground cover\" },\n" +
               "    \"subsurfaceBlock\": { \"type\": \"string\", \"description\": \"Optional subsurface block ID (depth 1..3)\" },\n" +
               "    \"fluidBlock\": { \"type\": \"string\", \"description\": \"Optional fluid block ID. If omitted, no fluid is placed.\" }\n" +
               "  },\n" +
               "  \"required\": [\"cliffBlock\", \"surfaceBlock\"]\n" +
               "}";
    }

    @Override
    public ToolExecutionResult execute(Map<String, Object> arguments, ToolContext context) {
        String cliffBlock = (String) arguments.get("cliffBlock");
        String surfaceBlock = (String) arguments.get("surfaceBlock");
        if (cliffBlock == null || cliffBlock.trim().isEmpty() || surfaceBlock == null || surfaceBlock.trim().isEmpty()) {
            return ToolExecutionResult.failure("Missing required parameters: 'cliffBlock' and 'surfaceBlock' must be provided by the agent.");
        }

        int radius = Math.min(100, Math.max(10, getInt(arguments, "radius", 30)));
        double baseHeight = getDouble(arguments, "baseHeight", context.getGroundLevel());
        double amplitude = getDouble(arguments, "amplitude", 15.0);
        double scale = getDouble(arguments, "scale", 0.02);
        double terraceStep = getDouble(arguments, "terraceStep", 0.0);
        double warpStrength = getDouble(arguments, "warpStrength", 0.0);
        double waterLevel = getDouble(arguments, "waterLevel", baseHeight - 2.0);

        String subsurfaceBlock = (String) arguments.get("subsurfaceBlock");
        String fluidBlock = (String) arguments.get("fluidBlock");

        long seed = (long) (context.getAnchorX() * 73856093L ^ context.getAnchorZ() * 19349663L ^ 1337L);

        HeightfieldSpec spec = HeightfieldSpec.builder()
                .baseHeight(baseHeight)
                .amplitude(amplitude)
                .scale(scale)
                .octaves(4)
                .terraceStep(terraceStep)
                .warpStrength(warpStrength)
                .seed(seed)
                .build();

        GenerativeHeightmap hm = new GenerativeHeightmap(spec);
        context.setHeightmap(hm);

        List<StrataRule> rules = new ArrayList<>();
        rules.add(SimpleStrataRule.builder(cliffBlock).slopeRange(45.0, 90.0).build());
        rules.add(SimpleStrataRule.builder(surfaceBlock).aboveWaterOnly().depthRange(0, 0).slopeRange(0.0, 44.9).build());
        String sub = (subsurfaceBlock != null) ? subsurfaceBlock : surfaceBlock;
        rules.add(SimpleStrataRule.builder(sub).aboveWaterOnly().depthRange(1, 3).build());
        SurfacePainter painter = new SurfacePainter(rules, cliffBlock);
        context.setSurfacePainter(painter);

        ProceduralTerrainGenerator generator = new ProceduralTerrainGenerator(hm, painter, waterLevel, fluidBlock);

        int minX = context.getAnchorX() - radius;
        int minZ = context.getAnchorZ() - radius;
        int maxX = context.getAnchorX() + radius;
        int maxZ = context.getAnchorZ() + radius;
        int minY = Math.max(1, (int) (baseHeight - amplitude - 5));
        int maxY = Math.min(319, (int) (baseHeight + amplitude + 10));

        List<String> commands = new ArrayList<>();
        generator.generateRegion(minX, minZ, maxX, maxZ, minY, maxY, change -> {
            if (change.getType() == TerrainBrush.TerrainChange.ChangeType.PLACE) {
                commands.add(BlockBoxArgument.singleBlockSet(
                        change.getBlockId(),
                        change.getPosition().getX(),
                        change.getPosition().getY(),
                        change.getPosition().getZ()));
            }
        });

        String resultMsg = String.format("Sculpted terrain in [%d..%d, %d..%d] with baseHeight=%.1f, amplitude=%.1f, waterLevel=%.1f. Total %d blocks generated.",
                minX, maxX, minZ, maxZ, baseHeight, amplitude, waterLevel, commands.size());

        return ToolExecutionResult.success(resultMsg, commands);
    }

    private static int getInt(Map<String, Object> map, String key, int def) {
        Object val = map.get(key);
        if (val instanceof Number) return ((Number) val).intValue();
        if (val instanceof String) {
            try { return Integer.parseInt((String) val); } catch (Exception ignored) {}
        }
        return def;
    }

    private static double getDouble(Map<String, Object> map, String key, double def) {
        Object val = map.get(key);
        if (val instanceof Number) return ((Number) val).doubleValue();
        if (val instanceof String) {
            try { return Double.parseDouble((String) val); } catch (Exception ignored) {}
        }
        return def;
    }
}
