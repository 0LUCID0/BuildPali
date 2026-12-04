package dev.buildpali.ai.logic.analysis;

import dev.buildpali.ai.logic.design.ParametricFormSynthesizer;
import dev.buildpali.ai.logic.tools.AgentTool;
import dev.buildpali.ai.logic.tools.SynthesizeParametricFormTool;
import dev.buildpali.ai.logic.tools.ToolContext;
import dev.buildpali.ai.logic.tools.ToolExecutionResult;
import dev.buildpali.ai.logic.tools.ToolRegistry;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

/** Pins the parametric shapes: catenary arch, flared eaves, spiral stair, hyperboloid tower, dome, torus and extruded polygon. */
public class ParametricFormSynthesizerTests {

    @Test
    @DisplayName("ParametricFormSynthesizer: Catenary suspension arch & vertical gradient palette")
    public void testCatenarySpan() {
        ParametricFormSynthesizer synthesizer = new ParametricFormSynthesizer();
        List<String> gradient = Arrays.asList(
                "minecraft:deepslate_bricks",
                "minecraft:stone_bricks",
                "minecraft:quartz_block"
        );

        ParametricFormSynthesizer.SynthesisResult result = synthesizer.synthesize(
                0, 64, 0,
                20, 10, 3,
                ParametricFormSynthesizer.FormType.CATENARY_SPAN,
                ParametricFormSynthesizer.StructureMode.HOLLOW_SHELL,
                ParametricFormSynthesizer.PaletteMode.VERTICAL_GRADIENT,
                gradient,
                0.0, 0.0
        );

        assertNotNull(result);
        assertEquals(ParametricFormSynthesizer.FormType.CATENARY_SPAN, result.getFormType());
        assertTrue(result.getTotalBlocks() > 0);
        assertFalse(result.getCommands().isEmpty());

        boolean hasDeepslate = false;
        boolean hasQuartz = false;
        for (ParametricFormSynthesizer.ParametricVoxel v : result.getVoxels()) {
            if (v.blockState.contains("deepslate_bricks")) hasDeepslate = true;
            if (v.blockState.contains("quartz_block")) hasQuartz = true;
        }

        assertTrue(hasDeepslate, "Bottom of catenary arch must contain lower gradient material");
        assertTrue(hasQuartz, "Apex of catenary arch must contain top gradient material");
        assertTrue(result.formatSummary().contains("CATENARY_SPAN"));
    }

    @Test
    @DisplayName("ParametricFormSynthesizer: Sinusoidal flared eaves for pagoda roofs")
    public void testSinusoidalEaves() {
        ParametricFormSynthesizer synthesizer = new ParametricFormSynthesizer();
        ParametricFormSynthesizer.SynthesisResult result = synthesizer.synthesize(
                0, 70, 0,
                16, 6, 16,
                ParametricFormSynthesizer.FormType.SINUSOIDAL_EAVES,
                ParametricFormSynthesizer.StructureMode.HOLLOW_SHELL,
                ParametricFormSynthesizer.PaletteMode.UNIFORM,
                Arrays.asList("minecraft:dark_prismarine"),
                2.5, 0.0
        );

        assertNotNull(result);
        assertTrue(result.getTotalBlocks() > 0);

        boolean hasRim = false;
        for (ParametricFormSynthesizer.ParametricVoxel v : result.getVoxels()) {
            if ("CURVED_EAVE_RIM".equals(v.geometricElement)) hasRim = true;
        }
        assertTrue(hasRim, "Must generate curved eave perimeter rim");
    }

    @Test
    @DisplayName("ParametricFormSynthesizer: Helical spiral winding staircase")
    public void testHelicalSpiral() {
        ParametricFormSynthesizer synthesizer = new ParametricFormSynthesizer();
        ParametricFormSynthesizer.SynthesisResult result = synthesizer.synthesize(
                10, 64, 10,
                5, 16, 5,
                ParametricFormSynthesizer.FormType.HELICAL_SPIRAL,
                ParametricFormSynthesizer.StructureMode.SOLID_FILL,
                ParametricFormSynthesizer.PaletteMode.UNIFORM,
                Arrays.asList("minecraft:spruce_planks"),
                2.0, 2.0
        );

        assertNotNull(result);
        assertTrue(result.getTotalBlocks() > 0);

        boolean hasTread = false;
        boolean hasSpindle = false;
        for (ParametricFormSynthesizer.ParametricVoxel v : result.getVoxels()) {
            if ("HELICAL_TREAD".equals(v.geometricElement)) hasTread = true;
            if ("HELICAL_SPINDLE".equals(v.geometricElement)) hasSpindle = true;
        }
        assertTrue(hasTread, "Must generate helical step treads");
        assertTrue(hasSpindle, "Solid mode must generate central spindle column");
    }

    @Test
    @DisplayName("ParametricFormSynthesizer: Hyperboloid tower with hourglass waist")
    public void testHyperboloidTower() {
        ParametricFormSynthesizer synthesizer = new ParametricFormSynthesizer();
        ParametricFormSynthesizer.SynthesisResult result = synthesizer.synthesize(
                0, 64, 0,
                8, 20, 8,
                ParametricFormSynthesizer.FormType.HYPERBOLOID_REVOLUTION,
                ParametricFormSynthesizer.StructureMode.STRUCTURAL_WIREFRAME,
                ParametricFormSynthesizer.PaletteMode.UNIFORM,
                Arrays.asList("minecraft:iron_bars"),
                1.5, 0.0
        );

        assertNotNull(result);
        assertTrue(result.getTotalBlocks() > 0);
        assertTrue(result.formatSummary().contains("HYPERBOLOID_REVOLUTION"));
    }

    @Test
    @DisplayName("ParametricFormSynthesizer: Geodesic dome shell and Torus ring")
    public void testDomeAndTorus() {
        ParametricFormSynthesizer synthesizer = new ParametricFormSynthesizer();

        // 1. Geodesic shell
        ParametricFormSynthesizer.SynthesisResult dome = synthesizer.synthesize(
                0, 64, 0,
                10, 10, 10,
                ParametricFormSynthesizer.FormType.GEODESIC_SHELL,
                ParametricFormSynthesizer.StructureMode.HOLLOW_SHELL,
                ParametricFormSynthesizer.PaletteMode.UNIFORM,
                Arrays.asList("minecraft:glass"),
                0.0, 0.0
        );
        assertNotNull(dome);
        assertTrue(dome.getTotalBlocks() > 0);

        // 2. Torus ring
        ParametricFormSynthesizer.SynthesisResult torus = synthesizer.synthesize(
                0, 64, 0,
                8, 0, 2,
                ParametricFormSynthesizer.FormType.TORUS_RING,
                ParametricFormSynthesizer.StructureMode.HOLLOW_SHELL,
                ParametricFormSynthesizer.PaletteMode.UNIFORM,
                Arrays.asList("minecraft:amethyst_block"),
                0.0, 0.0
        );
        assertNotNull(torus);
        assertTrue(torus.getTotalBlocks() > 0);
    }

    @Test
    @DisplayName("ParametricFormSynthesizer: Extruded regular polygon (hexagonal tower)")
    public void testExtrudedPolygon() {
        ParametricFormSynthesizer synthesizer = new ParametricFormSynthesizer();
        ParametricFormSynthesizer.SynthesisResult poly = synthesizer.synthesize(
                0, 64, 0,
                6, 12, 6,
                ParametricFormSynthesizer.FormType.EXTRUDED_POLYGON,
                ParametricFormSynthesizer.StructureMode.HOLLOW_SHELL,
                ParametricFormSynthesizer.PaletteMode.UNIFORM,
                Arrays.asList("minecraft:polished_blackstone"),
                6.0, 0.0 // 6-sided hexagon
        );

        assertNotNull(poly);
        assertTrue(poly.getTotalBlocks() > 0);
        assertTrue(poly.formatSummary().contains("EXTRUDED_POLYGON"));
    }

    @Test
    @DisplayName("SynthesizeParametricFormTool: Execution, parameter parsing & commands generation")
    public void testSynthesizeParametricFormTool() {
        SynthesizeParametricFormTool tool = new SynthesizeParametricFormTool();
        assertEquals("synthesize_parametric_form", tool.name());

        Map<String, Object> args = new HashMap<String, Object>();
        args.put("formType", "CATENARY_SPAN");
        args.put("originX", 100);
        args.put("originY", 70);
        args.put("originZ", 100);
        args.put("spanX", 15);
        args.put("heightY", 8);
        args.put("spanZ", 3);
        args.put("structureMode", "HOLLOW_SHELL");
        args.put("paletteMode", "VERTICAL_GRADIENT");
        args.put("palette", "minecraft:deepslate,minecraft:stone,minecraft:calcite");

        ToolExecutionResult result = tool.execute(args, new ToolContext(100, 70, 100, 70));
        assertTrue(result.isSuccess());
        assertTrue(result.getOutput().contains("Parametric Atomic Synthesis Summary"));
        assertFalse(result.getGeneratedCommands().isEmpty());
    }

    @Test
    @DisplayName("ToolRegistry: Verifying core 16 tools are registered including parametric synthesizer")
    public void testToolRegistryIncludesSynthesizeParametricForm() {
        ToolRegistry registry = ToolRegistry.createDefault();
        assertTrue(registry.getAllTools().size() >= 16, "Tool registry must contain all core tools");

        AgentTool tool = registry.get("synthesize_parametric_form");
        assertNotNull(tool);
        assertEquals("synthesize_parametric_form", tool.name());
        assertNotNull(tool.parametersSchemaJson());
    }
}
