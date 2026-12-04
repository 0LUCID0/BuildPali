package dev.buildpali.gui.platform.fabric.v1_21_1.client.ui;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Checks that the editor font gets light hinting on faces it opened, replacing another target and leaving other faces
 * alone.
 */
class EditorFontHintingTest {

    private static final int FT_LOAD_RENDER = 4, FT_LOAD_NO_BITMAP = 8, FT_LOAD_TARGET_LIGHT = 1 << 16, FT_LOAD_TARGET_MONO = 2 << 16;

    @Test
    void vanillaFlagsGainLightTargetAndKeepTheRest() {
        // the two calls vanilla makes: metrics (0x400008) and the bitmap (FT_LOAD_RENDER)
        assertEquals(0x400008 | FT_LOAD_TARGET_LIGHT, EditorFontHinting.lightFlags(0x400008));
        assertEquals(FT_LOAD_RENDER | FT_LOAD_TARGET_LIGHT, EditorFontHinting.lightFlags(FT_LOAD_RENDER));
    }

    @Test
    void anotherTargetIsReplacedNotMixed() {
        assertEquals(FT_LOAD_NO_BITMAP | FT_LOAD_TARGET_LIGHT, EditorFontHinting.lightFlags(FT_LOAD_NO_BITMAP | FT_LOAD_TARGET_MONO));
    }

    @Test
    void facesThisManagerDidNotOpenKeepTheirFlags() {
        assertEquals(0x400008, EditorFontHinting.loadFlags(0xDEADBEEFL, 0x400008));
    }
}
