package dev.buildpali.gui.platform.fabric.v1_21_1.client.state;

import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Checks saved camera views: reordering tabs and keeping symmetry and slice height, with defaults for old saves.
 */
class SavedViewStoreTest {

    @Test
    void reorderListMovesTabsForwardAndBackwardAndRejectsNoOps() {
        List<SavedViewStore.View> list = new ArrayList<>(List.of(
            new SavedViewStore.View("alpha", 0, 64, 0, 0f, 0f, "minecraft:overworld"),
            new SavedViewStore.View("beta", 10, 64, 0, 0f, 0f, "minecraft:overworld"),
            new SavedViewStore.View("gamma", 20, 64, 0, 0f, 0f, "minecraft:overworld")
        ));

        assertFalse(SavedViewStore.reorderList(list, "alpha", "alpha"));
        assertFalse(SavedViewStore.reorderList(list, "missing", "beta"));

        assertTrue(SavedViewStore.reorderList(list, "alpha", "gamma"));
        assertEquals(List.of("beta", "gamma", "alpha"), list.stream().map(SavedViewStore.View::name).toList());

        assertTrue(SavedViewStore.reorderList(list, "alpha", "beta"));
        assertEquals(List.of("alpha", "beta", "gamma"), list.stream().map(SavedViewStore.View::name).toList());
    }

    @Test
    void constructorsPreserveSymmetryAndSliceHeightWithLegacyNullDefaults() {
        SavedViewStore.View legacy = new SavedViewStore.View(
            "old", 1, 2, 3, 90f, 0f, "minecraft:overworld", true, false, true, true);
        assertNull(legacy.showSymmetry());
        assertNull(legacy.sliceHeight());
        assertTrue(legacy.isPinned());

        SavedViewStore.View full = new SavedViewStore.View(
            "modern", 1, 2, 3, 90f, 0f, "minecraft:overworld", true, true, false, false, false, 72);
        assertEquals(Boolean.FALSE, full.showSymmetry());
        assertEquals(Integer.valueOf(72), full.sliceHeight());
        assertFalse(full.isPinned());
    }
}
