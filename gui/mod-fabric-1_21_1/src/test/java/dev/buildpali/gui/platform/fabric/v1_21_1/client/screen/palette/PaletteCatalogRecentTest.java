package dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.palette;

import org.junit.jupiter.api.Test;

import java.util.Arrays;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Checks the command palette's recent list: stable IDs across languages, legacy fallbacks, dropped unresolved entries
 * and the cap.
 */
class PaletteCatalogRecentTest {

    @Test
    void dropsUnresolvedCrossLocaleLegacyEntriesWithoutCountingThem() {
        PaletteEntry recipeViewer = new PaletteEntry(
                PaletteEntry.Kind.PANEL, "panel:RECIPE_VIEWER", "Recipe Viewer",
                "recipe viewer", "Generate", null, null, null
        );
        PaletteEntry replaceSection = new PaletteEntry(
                PaletteEntry.Kind.OPERATION, "section:gui.panel.edit.replace", "Replace",
                "", "Opens window", null, null, null
        );

        List<PaletteCatalog.RecentItem> resolved = PaletteCatalog.resolveRecent(
                List.of("entry:section:교체", "entry:section:바꾸기", "entry:panel:RECIPE_VIEWER"),
                List.of(recipeViewer, replaceSection),
                5
        );

        assertEquals(1, resolved.size());
        assertEquals(recipeViewer, resolved.get(0).entry());
        assertNull(resolved.get(0).command());
    }

    @Test
    void returnsEmptyWhenAllRecentEntriesFailToResolve() {
        PaletteEntry replaceSection = new PaletteEntry(
                PaletteEntry.Kind.OPERATION, "section:gui.panel.edit.replace", "Replace",
                "", "Opens window", null, null, null
        );

        List<PaletteCatalog.RecentItem> resolved = PaletteCatalog.resolveRecent(
                List.of("entry:section:교체", "entry:section:없는섹션"),
                List.of(replaceSection),
                5
        );

        assertTrue(resolved.isEmpty());
    }

    @Test
    void resolvesStableSectionIdsAcrossLanguagesAndSupportsSameLocaleLegacyFallback() {
        PaletteEntry englishReplace = new PaletteEntry(
                PaletteEntry.Kind.OPERATION, "section:gui.panel.edit.replace", "Replace",
                "", "Opens window", null, null, null
        );
        PaletteEntry koreanReplace = new PaletteEntry(
                PaletteEntry.Kind.OPERATION, "section:gui.panel.edit.replace", "교체",
                "", "창 열기", null, null, null
        );

        assertEquals(englishReplace, PaletteCatalog.byId(List.of(englishReplace), "section:gui.panel.edit.replace"));
        assertEquals(koreanReplace, PaletteCatalog.byId(List.of(koreanReplace), "section:gui.panel.edit.replace"));
        assertEquals(englishReplace, PaletteCatalog.byId(List.of(englishReplace), "section:Replace"));
        assertEquals(koreanReplace, PaletteCatalog.byId(List.of(koreanReplace), "section:교체"));
    }

    @Test
    void normalizesCommandsDropsBlanksAndRespectsMaxItems() {
        PaletteEntry brush = new PaletteEntry(
                PaletteEntry.Kind.TOOL, "tool:brush", "Brush",
                "brush", "Paint blocks", null, null, null
        );

        List<PaletteCatalog.RecentItem> resolved = PaletteCatalog.resolveRecent(
                Arrays.asList(null, "  ", "bp shape sphere stone 5", "/bp edit walls oak", "entry:tool:brush", "bp undo"),
                List.of(brush),
                3
        );

        assertEquals(3, resolved.size());
        assertEquals("/bp shape sphere stone 5", resolved.get(0).command());
        assertEquals("/bp edit walls oak", resolved.get(1).command());
        assertEquals(brush, resolved.get(2).entry());
    }
}
