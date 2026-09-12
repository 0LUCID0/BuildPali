package dev.buildpali.core.logic.edit;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/** Pictures made of blocks: each pixel's nearest concrete, wool or terracotta. */
class ImagePaletteTest {

    @Test
    void aPalettesOwnColourIsItsBlock() {
        assertEquals("minecraft:lime_concrete", ImagePalette.nearest(94, 169, 24));
        assertEquals("minecraft:black_terracotta", ImagePalette.nearest(37, 23, 17));
    }

    @Test
    void pureColoursLandOnTheirHue() {
        assertTrue(ImagePalette.nearest(255, 0, 0).contains("red"), ImagePalette.nearest(255, 0, 0));
        assertTrue(ImagePalette.nearest(0, 0, 255).contains("blue"), ImagePalette.nearest(0, 0, 255));
        assertTrue(ImagePalette.nearest(255, 255, 255).contains("white"), ImagePalette.nearest(255, 255, 255));
        assertTrue(ImagePalette.nearest(0, 0, 0).contains("black"), ImagePalette.nearest(0, 0, 0));
        assertTrue(ImagePalette.nearest(255, 220, 0).contains("yellow"), ImagePalette.nearest(255, 220, 0));
    }

    @Test
    void seeThroughPixelsStayEmpty() {
        assertNull(ImagePalette.forPixel(0x00FF0000));
        assertNull(ImagePalette.forPixel(0x7FFFFFFF));
        assertNotNull(ImagePalette.forPixel(0xFFFF0000));
    }
}
