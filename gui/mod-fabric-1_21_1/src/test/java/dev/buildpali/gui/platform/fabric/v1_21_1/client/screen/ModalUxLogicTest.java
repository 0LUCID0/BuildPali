package dev.buildpali.gui.platform.fabric.v1_21_1.client.screen;

import dev.buildpali.core.logic.expression.DeformExpression;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.deform.Abstract3DMeshCanvas;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.color.BuildPaliMultiGradientModal;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.color.BuildPaliMultiGradientModal.GradientStop;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.settings.SettingsCategorySearchEngine;
import org.junit.jupiter.api.Test;

import java.util.Arrays;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class ModalUxLogicTest {

    @Test
    void clipLineClipsCrossingAndHugeSegments() {
        assertArrayEquals(
                new int[]{10, 20, 80, 90},
                Abstract3DMeshCanvas.clipLine(10, 20, 80, 90, 0, 0, 100, 100)
        );
        assertArrayEquals(
                new int[]{0, 50, 100, 50},
                Abstract3DMeshCanvas.clipLine(-50, 50, 150, 50, 0, 0, 100, 100)
        );
        assertNull(Abstract3DMeshCanvas.clipLine(-50, -10, -10, -50, 0, 0, 100, 100));
        assertNull(Abstract3DMeshCanvas.clipLine(0, 0, 10, 10, 100, 0, 50, 100));

        int[] extreme = Abstract3DMeshCanvas.clipLine(-100_000, -100_000, 100_000, 100_000, 0, 0, 100, 100);
        assertNotNull(extreme);
        assertTrue(extreme[0] >= 0 && extreme[0] <= 100);
        assertTrue(extreme[1] >= 0 && extreme[1] <= 100);
        assertTrue(extreme[2] >= 0 && extreme[2] <= 100);
        assertTrue(extreme[3] >= 0 && extreme[3] <= 100);
    }

    @Test
    void deformAssignmentSyntaxParsesAndApplies() {
        DeformExpression expr = DeformExpression.parse("x=x; y=y+sin(x/3.0)*2.0; z=z");
        double[] xyz = {3.0, 1.0, -4.0};
        expr.apply(xyz);
        assertEquals(3.0, xyz[0], 1e-9);
        assertEquals(1.0 + Math.sin(1.0) * 2.0, xyz[1], 1e-9);
        assertEquals(-4.0, xyz[2], 1e-9);

        assertThrows(IllegalArgumentException.class, () -> DeformExpression.parse("x;y;z"));
    }

    @Test
    void cheatSheetParsesSlashAndPlusCombos() {
        assertEquals(
                List.of(List.of("Tab"), List.of("Shift", "Tab")),
                BuildPaliKeybindCheatSheetModal.parseKeyComboGroups("Tab / Shift + Tab")
        );
        assertEquals(
                List.of(List.of("Ctrl", "Shift", "P")),
                BuildPaliKeybindCheatSheetModal.parseKeyComboGroups("Ctrl + Shift + P")
        );
        assertTrue(BuildPaliKeybindCheatSheetModal.parseKeyComboGroups("   ").isEmpty());
    }

    @Test
    void settingsSearchRejectsShortKeywordFalsePositives() {
        assertTrue(SettingsCategorySearchEngine.categoryMatches(4, "a", null));
        assertFalse(SettingsCategorySearchEngine.categoryMatches(4, "rail", null));
        assertFalse(SettingsCategorySearchEngine.categoryMatches(1, "build", null));
        assertTrue(SettingsCategorySearchEngine.categoryMatches(2, "camera", null));
        assertFalse(SettingsCategorySearchEngine.categoryMatches(0, "zzzzzz", null));
    }

    @Test
    void multiGradientSortsStopsAndSkipsBlank() {
        List<GradientStop> stops = Arrays.asList(
                new GradientStop("smooth_stone", 100),
                null,
                new GradientStop("   ", 10),
                new GradientStop("deepslate", 0),
                new GradientStop("stone", 50)
        );
        assertEquals(
                List.of("deepslate", "stone", "smooth_stone"),
                BuildPaliMultiGradientModal.buildOrderedStopIds(stops)
        );
    }
}
