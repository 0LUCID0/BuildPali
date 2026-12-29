package dev.buildpali.gui.platform.fabric.v1_21_1.client.ui;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Checks editor theme presets: export/import round trip, rejecting bad imports, colour maths, WCAG contrast,
 * per-preset colours.
 */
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
    void presetsAndLightThemeDetectionWorkAcrossAllPresets() {
        EditorStyle.setPreset(EditorStyle.DARK);
        assertEquals(0, EditorStyle.preset());
        assertFalse(EditorStyle.isLightTheme());

        EditorStyle.setPreset(EditorStyle.LIGHT);
        assertTrue(EditorStyle.isLightTheme());

        EditorStyle.setPreset(EditorStyle.CONTRAST);
        assertFalse(EditorStyle.isLightTheme());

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
        assertTrue(exported.contains("preset=light"));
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
        for (int gray = 0; gray <= 255; gray++) {
            int background = 0xFF000000 | gray * 0x010101;
            assertTrue(contrastRatio(EditorStyle.contrastTextOn(background), background) >= 4.5);
        }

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
        for (int p = 0; p < EditorStyle.PRESET_KEYS.length; p++) {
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

    @Test
    void aColourChangedUnderOnePresetStaysWithIt() {
        EditorStyle.restoreAll("");
        EditorStyle.setPreset(0);
        EditorStyle.setOverride(EditorStyle.Token.TEXT, 0xFFFF0000);
        EditorStyle.setPreset(EditorStyle.LIGHT);
        assertEquals(EditorStyle.presetColor(EditorStyle.Token.TEXT), EditorStyle.get(EditorStyle.Token.TEXT), "light keeps its own text colour");
        EditorStyle.setOverride(EditorStyle.Token.ACCENT, 0xFF00FF00);

        String saved = EditorStyle.exportAll();
        EditorStyle.restoreAll("");
        EditorStyle.load(0, saved, 0, 100, "");
        assertEquals(EditorStyle.LIGHT, EditorStyle.preset(), "the line's preset wins over the index");
        assertEquals(0xFF00FF00, EditorStyle.get(EditorStyle.Token.ACCENT));
        EditorStyle.setPreset(0);
        assertEquals(0xFFFF0000, EditorStyle.get(EditorStyle.Token.TEXT), "dark's change came back from the saved line");
        assertFalse(EditorStyle.isOverridden(EditorStyle.Token.ACCENT));
        EditorStyle.restoreAll("");
        EditorStyle.setPreset(0);
    }

    @Test
    void anOldCyberLineReadsAsDarkWithoutItsAccent() {
        // four presets before: cyber (index 1) saved its cyan accent apart; dark now, the cyan not carried over
        EditorStyle.load(1, "BPStyle1;preset=cyber;text=FF112233", 0xFF22D3EE, 100, "");
        assertEquals(EditorStyle.DARK, EditorStyle.preset());
        assertEquals(0xFF112233, EditorStyle.get(EditorStyle.Token.TEXT));
        assertFalse(EditorStyle.isOverridden(EditorStyle.Token.ACCENT));
        EditorStyle.setPreset(EditorStyle.LIGHT);
        assertFalse(EditorStyle.isOverridden(EditorStyle.Token.TEXT));
        EditorStyle.restoreAll("");
    }

    @Test
    void anOldLightIndexWithoutALineIsLight() {
        EditorStyle.load(3, "", 0, 100, "");
        assertEquals(EditorStyle.LIGHT, EditorStyle.preset());
        EditorStyle.setPreset(EditorStyle.DARK);
    }

    @Test
    void exportEmitsOverridesInCanonicalTokenOrder() {
        EditorStyle.setPreset(EditorStyle.DARK);
        EditorStyle.setOverride(EditorStyle.Token.CHIP_ARMED, 0xFF111111);
        EditorStyle.setOverride(EditorStyle.Token.TEXT, 0xFF222222);
        EditorStyle.setOverride(EditorStyle.Token.WINDOW_BG, 0xFF333333);

        String exported = EditorStyle.export();
        int winIdx = exported.indexOf("window_bg=FF333333");
        int txtIdx = exported.indexOf("text=FF222222");
        int chipIdx = exported.indexOf("chip_armed=FF111111");
        assertTrue(winIdx > 0 && txtIdx > winIdx && chipIdx > txtIdx,
            "export() must emit overridden tokens in Token enum declaration order: " + exported);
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

    @Test
    void whatIsChosenReadsOnItsGround() {
        for (int preset = 0; preset < EditorStyle.PRESET_KEYS.length; preset++) {
            EditorStyle.setPreset(preset);
            int chosen = EditorStyle.get(EditorStyle.Token.SELECTED);
            assertTrue(contrastRatio(EditorStyle.get(EditorStyle.Token.TEXT), chosen) >= 4.5, EditorStyle.PRESET_KEYS[preset]);
            assertTrue(contrastRatio(EditorStyle.get(EditorStyle.Token.ACCENT), chosen) >= 3.0, EditorStyle.PRESET_KEYS[preset]);
            assertTrue(contrastRatio(EditorStyle.get(EditorStyle.Token.TEXT_MUTED), EditorStyle.get(EditorStyle.Token.WINDOW_BG)) >= 4.5,
                EditorStyle.PRESET_KEYS[preset]);
        }
    }

    private static double linearize(double c) {
        return c <= 0.03928 ? c / 12.92 : Math.pow((c + 0.055) / 1.055, 2.4);
    }
}
