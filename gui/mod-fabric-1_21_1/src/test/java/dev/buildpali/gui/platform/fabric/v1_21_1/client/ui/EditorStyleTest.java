package dev.buildpali.gui.platform.fabric.v1_21_1.client.ui;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.*;

class EditorStyleTest {

    private String savedStyle;

    @BeforeEach
    void captureState() {
        savedStyle = EditorStyle.export();
        EditorStyle.setOnChange(null);
        EditorStyle.load(0, "", 0, 100, "");
    }

    @AfterEach
    void restoreState() {
        EditorStyle.setOnChange(null);
        EditorStyle.load(0, savedStyle, 0, 100, "");
    }

    @Test
    void presetsAndLightThemeDetectionWorkAcrossAllFourPresets() {
        EditorStyle.setPreset(0); // dark
        assertEquals(0, EditorStyle.preset());
        assertFalse(EditorStyle.isLightTheme());

        EditorStyle.setPreset(1); // cyber
        assertFalse(EditorStyle.isLightTheme());

        EditorStyle.setPreset(2); // minimal
        assertFalse(EditorStyle.isLightTheme());

        EditorStyle.setPreset(3); // light
        assertTrue(EditorStyle.isLightTheme());

        // Clamping out-of-range preset indices
        EditorStyle.setPreset(-5);
        assertEquals(0, EditorStyle.preset());
        EditorStyle.setPreset(99);
        assertEquals(EditorStyle.PRESET_KEYS.length - 1, EditorStyle.preset());
    }

    @Test
    void exportAndImportRoundTripsOverridesPresetAndName() {
        EditorStyle.setPreset(1);
        EditorStyle.setName("Studio;Neon=1");
        EditorStyle.setOverride(EditorStyle.Token.WINDOW_BG, 0xFFFF00FF);
        EditorStyle.setOverride(EditorStyle.Token.ACCENT, 0xFF22D3EE);

        String exported = EditorStyle.export();
        assertTrue(exported.startsWith("BPStyle1"));
        assertTrue(exported.contains("preset=cyber"));
        assertTrue(exported.contains("window_bg=FFFF00FF"));
        assertTrue(exported.contains("name=Studio,Neon-1"));

        EditorStyle.resetOverrides();
        EditorStyle.setPreset(0);
        EditorStyle.setName("");
        assertFalse(EditorStyle.isOverridden(EditorStyle.Token.WINDOW_BG));

        assertNull(EditorStyle.importStyle(exported));
        assertEquals(1, EditorStyle.preset());
        assertEquals("Studio,Neon-1", EditorStyle.name());
        assertEquals(0xFFFF00FF, EditorStyle.get(EditorStyle.Token.WINDOW_BG));
        assertTrue(EditorStyle.isOverridden(EditorStyle.Token.WINDOW_BG));
    }

    @Test
    void importRejectsInvalidHeaderPresetOrColorWithoutMutatingState() {
        EditorStyle.setPreset(2);
        EditorStyle.setOverride(EditorStyle.Token.ACCENT, 0xFF112233);

        assertNotNull(EditorStyle.importStyle("not-a-style"));
        assertNotNull(EditorStyle.importStyle("BPStyle1;preset=unknown"));
        assertNotNull(EditorStyle.importStyle("BPStyle1;preset=dark;accent=ZZZZZZ"));

        assertEquals(2, EditorStyle.preset());
        assertEquals(0xFF112233, EditorStyle.get(EditorStyle.Token.ACCENT));
    }

    @Test
    void parseColorBlendContrastAndOpacityBehaveAsDocumented() {
        assertEquals(0xFF22D3EE, EditorStyle.parseColor("#22D3EE"));
        assertEquals(0xFF22D3EE, EditorStyle.parseColor("22D3EE"));
        assertEquals(0x8022D3EE, EditorStyle.parseColor("0x8022D3EE"));
        assertNull(EditorStyle.parseColor("12345"));
        assertNull(EditorStyle.parseColor(null));

        assertEquals(0xFFFFFFFF, EditorStyle.contrastTextOn(0xFF101010));
        assertEquals(0xFF1A1A1A, EditorStyle.contrastTextOn(0xFFF2EEE9));

        assertEquals(0xFF000000, EditorStyle.blend(0xFF000000, 0xFFFFFFFF, 0f));
        assertEquals(0xFFFFFFFF, EditorStyle.blend(0xFF000000, 0xFFFFFFFF, 1f));

        AtomicInteger calls = new AtomicInteger();
        EditorStyle.setOnChange(calls::incrementAndGet);
        EditorStyle.setOpacity(50);
        int bg = EditorStyle.get(EditorStyle.Token.WINDOW_BG);
        assertEquals(127, (bg >>> 24) & 0xFF);
        assertEquals(1, calls.get());
    }

    @Test
    void modalSemanticColorsPassWcagAaAcrossAllPresets() {
        for (int p = 0; p <= 3; p++) {
            EditorStyle.setPreset(p);
            int popupBg = EditorStyle.get(EditorStyle.Token.POPUP_BG);
            int sectionBg = EditorStyle.get(EditorStyle.Token.SECTION_BG);
            int[] textColors = {
                EditorStyle.semanticDangerText(),
                EditorStyle.semanticWarningText(),
                EditorStyle.semanticSuccessText(),
                EditorStyle.axisColor('X'),
                EditorStyle.axisColor('Y'),
                EditorStyle.axisColor('Z')
            };
            for (int fg : textColors) {
                assertTrue(contrastRatio(fg, popupBg) >= 4.5,
                    "preset=" + p + " fg=" + Integer.toHexString(fg) + " on POPUP_BG");
                assertTrue(contrastRatio(fg, sectionBg) >= 4.5,
                    "preset=" + p + " fg=" + Integer.toHexString(fg) + " on SECTION_BG");
            }
            int buttonBg = EditorStyle.get(EditorStyle.Token.BUTTON);
            assertTrue(contrastRatio(EditorStyle.contrastTextOn(buttonBg), buttonBg) >= 4.5,
                "preset=" + p + " contrastTextOn(BUTTON)");
            int armedBg = EditorStyle.get(EditorStyle.Token.CHIP_ARMED);
            assertTrue(contrastRatio(EditorStyle.contrastTextOn(armedBg), armedBg) >= 4.5,
                "preset=" + p + " contrastTextOn(CHIP_ARMED)");
        }
    }

    private static double contrastRatio(int fg, int bg) {
        double l1 = relativeLuminance(fg);
        double l2 = relativeLuminance(bg);
        double lighter = Math.max(l1, l2);
        double darker = Math.min(l1, l2);
        return (lighter + 0.05) / (darker + 0.05);
    }

    private static double relativeLuminance(int argb) {
        double r = linearize(((argb >> 16) & 0xFF) / 255.0);
        double g = linearize(((argb >> 8) & 0xFF) / 255.0);
        double b = linearize((argb & 0xFF) / 255.0);
        return 0.2126 * r + 0.7152 * g + 0.0722 * b;
    }

    private static double linearize(double c) {
        return c <= 0.03928 ? c / 12.92 : Math.pow((c + 0.055) / 1.055, 2.4);
    }
}
