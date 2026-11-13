package dev.buildpali.ai.logic.tools;

import dev.buildpali.ai.logic.analysis.PaletteHarmonyAnalyzer;

import java.util.HashMap;
import java.util.Map;
import dev.buildpali.api.world.Block;
import dev.buildpali.api.world.WorldVoxelReader;

/**
 * Agent tool to analyze block palette harmony, color temperature, luminance contrast, and texture noise.
 */
public class AnalyzePaletteHarmonyTool implements AgentTool {

    private final PaletteHarmonyAnalyzer analyzer = new PaletteHarmonyAnalyzer();

    @Override
    public String name() {
        return "analyze_palette_harmony";
    }

    @Override
    public String description() {
        return "Analyzes architectural block palettes for color temperature, luminance contrast, visual noise, and detects discordant or clashing blocks.";
    }

    @Override
    public String parametersSchemaJson() {
        return "{\n" +
                "  \"type\": \"object\",\n" +
                "  \"properties\": {\n" +
                "    \"minX\": {\"type\": \"integer\"},\n" +
                "    \"minY\": {\"type\": \"integer\"},\n" +
                "    \"minZ\": {\"type\": \"integer\"},\n" +
                "    \"maxX\": {\"type\": \"integer\"},\n" +
                "    \"maxY\": {\"type\": \"integer\"},\n" +
                "    \"maxZ\": {\"type\": \"integer\"}\n" +
                "  },\n" +
                "  \"required\": [\"minX\", \"minY\", \"minZ\", \"maxX\", \"maxY\", \"maxZ\"]\n" +
                "}";
    }

    @Override
    public ToolExecutionResult execute(Map<String, Object> arguments, ToolContext context) {
        int anchorX = context != null ? context.getAnchorX() : 0;
        int anchorY = context != null ? context.getAnchorY() : 64;
        int anchorZ = context != null ? context.getAnchorZ() : 0;

        int minX = getInt(arguments, "minX", getInt(arguments, "x1", anchorX - 8));
        int minY = getInt(arguments, "minY", getInt(arguments, "y1", anchorY));
        int minZ = getInt(arguments, "minZ", getInt(arguments, "z1", anchorZ - 8));
        int maxX = getInt(arguments, "maxX", getInt(arguments, "x2", anchorX + 8));
        int maxY = getInt(arguments, "maxY", getInt(arguments, "y2", anchorY + 16));
        int maxZ = getInt(arguments, "maxZ", getInt(arguments, "z2", anchorZ + 8));

        Map<Long, String> voxels = null;
        if (context != null) {
            voxels = context.getProperty("voxels");
        }
        if (voxels == null) {
            voxels = new HashMap<Long, String>();
        }

        if (voxels.isEmpty() && context != null && context.getWorldReader() != null) {
            WorldVoxelReader reader = context.getWorldReader();
            int sx = Math.min(minX, maxX);
            int ex = Math.max(minX, maxX);
            int sy = Math.min(minY, maxY);
            int ey = Math.max(minY, maxY);
            int sz = Math.min(minZ, maxZ);
            int ez = Math.max(minZ, maxZ);
            for (int x = sx; x <= ex; x++) {
                for (int y = sy; y <= ey; y++) {
                    for (int z = sz; z <= ez; z++) {
                        String id = reader.getBlockId(x, y, z);
                        if (!Block.isAirId(id)) {
                            voxels.put(PaletteHarmonyAnalyzer.pack(x, y, z), id);
                        }
                    }
                }
            }
        }

        PaletteHarmonyAnalyzer.HarmonyReport report = analyzer.analyze(voxels, minX, minY, minZ, maxX, maxY, maxZ);
        return ToolExecutionResult.success(report.formatSummary());
    }

    private static int getInt(Map<String, Object> map, String key, int def) {
        if (map == null) return def;
        Object val = map.get(key);
        if (val instanceof Number) return ((Number) val).intValue();
        if (val instanceof String) {
            try { return Integer.parseInt((String) val); } catch (Exception ignored) {}
        }
        return def;
    }
}
