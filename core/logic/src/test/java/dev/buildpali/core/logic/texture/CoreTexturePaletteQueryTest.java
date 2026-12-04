package dev.buildpali.core.logic.texture;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Pins that similar-block queries leave out the block asked about and that a gradient runs end to end at the asked length.
 */
public class CoreTexturePaletteQueryTest {

    @Test
    void testFindSimilarBlocksLook() {
        CoreTexturePaletteQuery query = new CoreTexturePaletteQuery();
        List<String> results = query.findSimilarBlocks("minecraft:stone", "look", 5);

        assertNotNull(results);
        assertFalse(results.isEmpty());
        assertTrue(results.size() <= 5);
        // Stone should be similar to other stone/gray materials
        assertFalse(results.contains("minecraft:stone")); // self should be omitted
    }

    @Test
    void testFindSimilarBlocksTextureMode() {
        CoreTexturePaletteQuery query = new CoreTexturePaletteQuery();
        List<String> results = query.findSimilarBlocks("minecraft:oak_planks", "texture", 5);

        assertNotNull(results);
        assertFalse(results.isEmpty());
        assertFalse(results.contains("minecraft:oak_planks"));
    }

    @Test
    void testGenerateGradient() {
        CoreTexturePaletteQuery query = new CoreTexturePaletteQuery();
        List<String> gradient = query.generateGradient("minecraft:obsidian", "minecraft:calcite", 5);

        assertNotNull(gradient);
        assertEquals(5, gradient.size());
        assertEquals("minecraft:obsidian", gradient.get(0));
        assertEquals("minecraft:calcite", gradient.get(4));
    }
}
