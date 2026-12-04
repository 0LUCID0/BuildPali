package dev.buildpali.ai.logic.analysis;

import dev.buildpali.ai.logic.tools.AnalyzePaletteHarmonyTool;
import dev.buildpali.ai.logic.tools.ToolContext;
import dev.buildpali.ai.logic.tools.ToolExecutionResult;
import dev.buildpali.ai.logic.tools.ToolRegistry;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.HashMap;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

/** Pins palette harmony analysis (temperature, contrast, noise, clashes) and the analyze-palette-harmony tool. */
public class GrandMasterpieceFrontierTests {

    @Test
    @DisplayName("PaletteHarmonyAnalyzer: Color temperature, contrast, visual noise & clashing detection")
    public void testPaletteHarmonyAnalyzer() {
        PaletteHarmonyAnalyzer analyzer = new PaletteHarmonyAnalyzer();

        // Build a predominantly warm palette (oak planks, terracotta, sandstone)
        Map<Long, String> voxels = new HashMap<Long, String>();
        for (int x = 0; x < 5; x++) {
            for (int z = 0; z < 5; z++) {
                voxels.put(PaletteHarmonyAnalyzer.pack(x, 64, z), "minecraft:oak_planks");
            }
        }
        // Add single discordant sponge block
        voxels.put(PaletteHarmonyAnalyzer.pack(0, 64, 0), "minecraft:sponge");

        PaletteHarmonyAnalyzer.HarmonyReport report = analyzer.analyze(voxels, 0, 64, 0, 5, 64, 5);
        assertNotNull(report);
        assertEquals(PaletteHarmonyAnalyzer.ColorTemperature.WARM, report.getDominantTemperature());
        assertTrue(report.getTemperatureScore() > 0.2);
        assertTrue(report.getTotalSampledBlocks() >= 25);
        assertFalse(report.getClashingBlocks().isEmpty(), "Sponge should be flagged as discordant utility block");
        assertTrue(report.formatSummary().contains("Block Palette Harmony & Colorimetric Report"));

        // Air-only sample test
        Map<Long, String> empty = new HashMap<Long, String>();
        PaletteHarmonyAnalyzer.HarmonyReport emptyReport = analyzer.analyze(empty, 0, 0, 0, 2, 2, 2);
        assertEquals(0, emptyReport.getTotalSampledBlocks());
    }

    @Test
    @DisplayName("AnalyzePaletteHarmonyTool: Execution with tool context")
    public void testAnalyzePaletteHarmonyTool() {
        AnalyzePaletteHarmonyTool tool = new AnalyzePaletteHarmonyTool();
        assertEquals("analyze_palette_harmony", tool.name());

        Map<Long, String> voxels = new HashMap<Long, String>();
        voxels.put(PaletteHarmonyAnalyzer.pack(0, 64, 0), "minecraft:stone_bricks");
        voxels.put(PaletteHarmonyAnalyzer.pack(1, 64, 0), "minecraft:deepslate_bricks");

        ToolContext context = new ToolContext(0, 64, 0, 64);
        context.setProperty("voxels", voxels);

        Map<String, Object> args = new HashMap<String, Object>();
        args.put("minX", 0);
        args.put("minY", 64);
        args.put("minZ", 0);
        args.put("maxX", 2);
        args.put("maxY", 64);
        args.put("maxZ", 2);

        ToolExecutionResult result = tool.execute(args, context);
        assertTrue(result.isSuccess());
        assertTrue(result.getOutput().contains("Block Palette Harmony & Colorimetric Report"));

        // Verify registry contains analyze_palette_harmony
        ToolRegistry registry = ToolRegistry.createDefault();
        assertNotNull(registry.get("analyze_palette_harmony"));
    }
}
