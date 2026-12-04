package dev.buildpali.ai.logic.vision;

import dev.buildpali.ai.logic.pipeline.artifacts.ArchitecturalStyleSpec;
import org.junit.jupiter.api.Test;

import java.util.Arrays;
import java.util.Collections;

import static org.junit.jupiter.api.Assertions.*;

/** Pins reading a vision model's critique and turning its JSON or a palette into a style spec without preset defaults. */
public class VlmVisionTests {

    @Test
    void testVlmVisualCritiqueModel() {
        VlmVisualCritique critique = new VlmVisualCritique(
                88,
                "Strong symmetrical facade with good depth",
                Arrays.asList("Realistic roof pitch", "Good window rhythm"),
                Collections.<String>emptyList(),
                Collections.<String>emptyList()
        );

        assertTrue(critique.isSatisfactory());
        assertEquals(88, critique.visualScore());
        assertTrue(critique.toAgentFeedback().contains("Score: 88/100"));
    }

    @Test
    void testImageToSpecDeconstructionFromVlmJson() {
        String vlmJson = "{\n" +
                "  \"themeName\": \"Coastal Terracotta Villa\",\n" +
                "  \"foundationBlock\": \"tuff_bricks\",\n" +
                "  \"wallPrimaryBlock\": \"smooth_sandstone\",\n" +
                "  \"wallAccentBlock\": \"cherry_planks\",\n" +
                "  \"roofPrimaryBlock\": \"mangrove_planks\",\n" +
                "  \"windowBlock\": \"white_stained_glass_pane\",\n" +
                "  \"floorHeight\": 5,\n" +
                "  \"windowCadence\": 3,\n" +
                "  \"roofPitchStyle\": \"hipped\"\n" +
                "}";

        ArchitecturalStyleSpec spec = ImageToSpecDeconstructor.fromJson(vlmJson);
        assertEquals("Coastal Terracotta Villa", spec.themeName());
        assertEquals("minecraft:tuff_bricks", spec.foundationBlock());
        assertEquals("minecraft:smooth_sandstone", spec.wallPrimaryBlock());
        assertEquals("minecraft:mangrove_stairs", spec.roofStairBlock());
        assertEquals("minecraft:cherry_log", spec.pillarBlock());
        assertEquals("minecraft:white_stained_glass_pane", spec.windowBlock());
        assertEquals(5, spec.floorHeight());
    }

    @Test
    void testImageToSpecDeconstructionFromPaletteWithoutHardcodedPresets() {
        ArchitecturalStyleSpec spec = ImageToSpecDeconstructor.fromPalette(
                "Basalt Observatory",
                Arrays.asList("blackstone", "quartz_bricks", "crimson_planks", "copper_block"),
                "domed",
                6,
                4
        );

        assertEquals("Basalt Observatory", spec.themeName());
        assertEquals("minecraft:blackstone", spec.foundationBlock());
        assertEquals("minecraft:quartz_bricks", spec.wallPrimaryBlock());
        assertEquals("minecraft:crimson_stem", spec.pillarBlock());
        assertEquals("minecraft:copper_block", spec.roofPrimaryBlock());
        assertEquals(6, spec.floorHeight());

        // Missing required fields must fail explicitly rather than falling back to hardcoded blocks
        assertThrows(IllegalArgumentException.class,
                () -> ImageToSpecDeconstructor.fromJson("{\"themeName\":\"Incomplete\"}"));
    }
}
