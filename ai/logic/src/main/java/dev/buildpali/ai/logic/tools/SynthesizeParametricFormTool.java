package dev.buildpali.ai.logic.tools;

import dev.buildpali.ai.logic.design.ParametricFormSynthesizer;
import dev.buildpali.ai.logic.tools.support.BuildContextInspector;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Universal Atomic Primitive Tool to synthesize continuous mathematical 3D parametric forms, curves, and surfaces.
 * Replaces specialized ad-hoc tools by offering composable mathematical geometry kernels.
 */
public class SynthesizeParametricFormTool implements AgentTool {

    private final ParametricFormSynthesizer synthesizer = new ParametricFormSynthesizer();

    @Override
    public String name() {
        return "synthesize_parametric_form";
    }

    @Override
    public String description() {
        return "Atomic generative primitive tool to synthesize continuous mathematical 3D forms: " +
                "catenary suspension arches, flared sinusoidal eaves, helical spires/stairs, " +
                "hyperboloid towers, geodesic dome shells, toroidal rings, and extruded regular polygons. " +
                "Supports vertical/radial material gradient palettes and wireframe skeletal modes.";
    }

    @Override
    public String parametersSchemaJson() {
        return "{\n" +
                "  \"type\": \"object\",\n" +
                "  \"properties\": {\n" +
                "    \"formType\": {\"type\": \"string\", \"enum\": [\"CATENARY_SPAN\", \"SINUSOIDAL_EAVES\", \"HELICAL_SPIRAL\", \"HYPERBOLOID_REVOLUTION\", \"GEODESIC_SHELL\", \"TORUS_RING\", \"EXTRUDED_POLYGON\"], \"description\": \"Mathematical geometry kernel\"},\n" +
                "    \"originX\": {\"type\": \"integer\"},\n" +
                "    \"originY\": {\"type\": \"integer\"},\n" +
                "    \"originZ\": {\"type\": \"integer\"},\n" +
                "    \"spanX\": {\"type\": \"integer\", \"default\": 12},\n" +
                "    \"heightY\": {\"type\": \"integer\", \"default\": 8},\n" +
                "    \"spanZ\": {\"type\": \"integer\", \"default\": 12},\n" +
                "    \"structureMode\": {\"type\": \"string\", \"enum\": [\"SOLID_FILL\", \"HOLLOW_SHELL\", \"STRUCTURAL_WIREFRAME\"], \"default\": \"HOLLOW_SHELL\"},\n" +
                "    \"paletteMode\": {\"type\": \"string\", \"enum\": [\"UNIFORM\", \"VERTICAL_GRADIENT\", \"RADIAL_GRADIENT\", \"STRIPED_LATTICE\"], \"default\": \"UNIFORM\"},\n" +
                "    \"palette\": {\"type\": \"string\", \"description\": \"Comma-separated block state list (e.g. 'minecraft:deepslate_bricks,minecraft:stone_bricks,minecraft:quartz_block')\"},\n" +
                "    \"parameterA\": {\"type\": \"number\", \"default\": 0.0, \"description\": \"Special parameter: sag for catenary, flare for eaves, revolutions for helix, waist for hyperboloid, sides for polygon\"},\n" +
                "    \"parameterB\": {\"type\": \"number\", \"default\": 0.0, \"description\": \"Secondary parameter: tread width for helix, flaring ratio for hyperboloid\"}\n" +
                "  },\n" +
                "  \"required\": [\"formType\", \"originX\", \"originY\", \"originZ\"]\n" +
                "}";
    }

    @Override
    public ToolExecutionResult execute(Map<String, Object> arguments, ToolContext context) {
        String typeStr = (String) arguments.get("formType");
        if (typeStr == null || typeStr.trim().isEmpty()) {
            return ToolExecutionResult.failure("Missing required parameter: 'formType'");
        }

        ParametricFormSynthesizer.FormType formType = ParametricFormSynthesizer.FormType.CATENARY_SPAN;
        try {
            formType = ParametricFormSynthesizer.FormType.valueOf(typeStr.toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException e) {
            return ToolExecutionResult.failure("Unknown formType: " + typeStr);
        }

        int ox = ((Number) arguments.get("originX")).intValue();
        int oy = ((Number) arguments.get("originY")).intValue();
        int oz = ((Number) arguments.get("originZ")).intValue();

        int spanX = arguments.containsKey("spanX") ? ((Number) arguments.get("spanX")).intValue() : 12;
        int heightY = arguments.containsKey("heightY") ? ((Number) arguments.get("heightY")).intValue() : 8;
        int spanZ = arguments.containsKey("spanZ") ? ((Number) arguments.get("spanZ")).intValue() : 12;

        if (spanX > 300 || heightY > 300 || spanZ > 300 || (long) spanX * heightY * spanZ > 1_000_000L) {
            return ToolExecutionResult.failure("Parametric dimensions exceed safety limit (max 300 per axis, 1,000,000 bounding volume)");
        }

        String structStr = arguments.containsKey("structureMode") ? arguments.get("structureMode").toString() : "HOLLOW_SHELL";
        ParametricFormSynthesizer.StructureMode structMode = ParametricFormSynthesizer.StructureMode.HOLLOW_SHELL;
        try {
            structMode = ParametricFormSynthesizer.StructureMode.valueOf(structStr.toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException ignored) {}

        String palModeStr = arguments.containsKey("paletteMode") ? arguments.get("paletteMode").toString() : "UNIFORM";
        ParametricFormSynthesizer.PaletteMode palMode = ParametricFormSynthesizer.PaletteMode.UNIFORM;
        try {
            palMode = ParametricFormSynthesizer.PaletteMode.valueOf(palModeStr.toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException ignored) {}

        List<String> palette = new ArrayList<String>();
        if (arguments.containsKey("palette")) {
            String pStr = arguments.get("palette").toString();
            String[] split = pStr.split(",");
            for (String s : split) {
                String trimmed = s.trim();
                if (!trimmed.isEmpty()) palette.add(trimmed);
            }
        }
        if (palette.isEmpty()) {
            String inherited = BuildContextInspector.dominantStructuralMaterial(context);
            if (inherited == null) {
                return ToolExecutionResult.failure(
                        "Missing 'palette' parameter and no existing structural blocks in context to inherit from."
                );
            }
            palette.add(inherited);
        }

        double paramA = arguments.containsKey("parameterA") ? ((Number) arguments.get("parameterA")).doubleValue() : 0.0;
        double paramB = arguments.containsKey("parameterB") ? ((Number) arguments.get("parameterB")).doubleValue() : 0.0;

        ParametricFormSynthesizer.SynthesisResult result = synthesizer.synthesize(
                ox, oy, oz, spanX, heightY, spanZ,
                formType, structMode, palMode, palette,
                paramA, paramB
        );

        return ToolExecutionResult.success(result.formatSummary(), result.getCommands());
    }
}
