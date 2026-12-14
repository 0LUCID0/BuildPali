package dev.buildpali.core.platform.fabric.v1_21_1.io;

import it.unimi.dsi.fastutil.shorts.ShortIterator;
import org.junit.jupiter.api.Test;

import java.util.NoSuchElementException;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Verifies {@link FullSectionShortSet} 4096-cell iteration/dedup behavior and {@link SectionLightPlan} boundary-shell
 * pruning and internal-light safety fallback across whole-section transitions.
 */
class SectionLightAndNotifyTest {

    @Test
    void fullSectionShortSetCoversAll4096LocalCoordsAndIgnoresDuplicateAdds() {
        FullSectionShortSet set = FullSectionShortSet.INSTANCE;
        assertEquals(4096, set.size());
        assertFalse(set.isEmpty());
        assertTrue(set.contains((short) 0));
        assertTrue(set.contains((short) 4095));
        assertFalse(set.contains((short) -1));
        assertFalse(set.contains((short) 4096));

        for (int k = 0; k < 4096; k++) {
            assertFalse(set.add((short) k), "subsequent markForBlockUpdate in same tick must be a no-op");
        }
        assertThrows(IllegalArgumentException.class, () -> set.add((short) 4096));

        boolean[] seen = new boolean[4096];
        int count = 0;
        ShortIterator it = set.iterator();
        while (it.hasNext()) {
            int val = it.nextShort();
            assertEquals(count, val);
            assertFalse(seen[val]);
            seen[val] = true;
            count++;
        }
        assertEquals(4096, count);
        assertThrows(NoSuchElementException.class, it::nextShort);
    }

    @Test
    void sectionLightPlanSkipsAllChecksWhenLightingIsUnchanged() {
        SectionLightPlan.LightKind stone = SectionLightPlan.classify(15, 0, false);
        assertEquals(SectionLightPlan.LightKind.OPAQUE_DARK, stone);

        SectionLightPlan.Mode uniformMode = SectionLightPlan.planUniformTarget(stone, true, stone, false, false);
        assertEquals(SectionLightPlan.Mode.NONE, uniformMode);
        assertEquals(0, countChecked(uniformMode, (lx, ly, lz) -> false));

        SectionLightPlan.Mode mixedMode = SectionLightPlan.planUniformTarget(
            stone, false, SectionLightPlan.LightKind.OTHER, false, true);
        assertEquals(SectionLightPlan.Mode.NONE, mixedMode);
        assertEquals(0, countChecked(mixedMode, (lx, ly, lz) -> false));
    }

    @Test
    void sectionLightPlanPrunesInteriorTo1352ShellCellsOnlyWithoutInternalLight() {
        SectionLightPlan.LightKind air = SectionLightPlan.classify(0, 0, false);
        SectionLightPlan.LightKind stone = SectionLightPlan.classify(15, 0, false);
        assertEquals(SectionLightPlan.LightKind.CLEAR_DARK, air);

        // No internal block/sky light: uniform air -> stone checks only the 1352 outer shell cells.
        SectionLightPlan.Mode fillOpaque = SectionLightPlan.planUniformTarget(stone, true, air, true, false);
        assertEquals(SectionLightPlan.Mode.SHELL_ONLY, fillOpaque);
        assertEquals(1352, countChecked(fillOpaque, (lx, ly, lz) -> true));

        // No internal light: uniform stone -> uniform air checks only the 1352 shell cells.
        SectionLightPlan.Mode clearOpaque = SectionLightPlan.planUniformTarget(air, true, stone, true, false);
        assertEquals(SectionLightPlan.Mode.SHELL_ONLY, clearOpaque);
        assertEquals(1352, countChecked(clearOpaque, (lx, ly, lz) -> true));

        // Internal block light (e.g. glowstone inside section) or indirect sky light forces ALL_DIRTY.
        assertEquals(SectionLightPlan.Mode.ALL_DIRTY,
            SectionLightPlan.planUniformTarget(stone, true, air, true, true));
        assertEquals(SectionLightPlan.Mode.ALL_DIRTY,
            SectionLightPlan.planUniformTarget(stone, false, SectionLightPlan.LightKind.OTHER, true, true));
        assertEquals(4096, countChecked(SectionLightPlan.Mode.ALL_DIRTY, (lx, ly, lz) -> true));
    }

    @Test
    void sectionLightPlanFallsBackToAllDirtyWhenMixedClearsToAirOrTargetIsEmissiveOrTranslucent() {
        SectionLightPlan.LightKind air = SectionLightPlan.classify(0, 0, false);
        SectionLightPlan.LightKind stone = SectionLightPlan.classify(15, 0, false);
        SectionLightPlan.LightKind glowstone = SectionLightPlan.classify(15, 15, false);
        SectionLightPlan.LightKind water = SectionLightPlan.classify(1, 0, false);
        SectionLightPlan.LightKind slab = SectionLightPlan.classify(0, 0, true);

        assertEquals(SectionLightPlan.LightKind.OTHER, glowstone);
        assertEquals(SectionLightPlan.LightKind.OTHER, water);
        assertEquals(SectionLightPlan.LightKind.OTHER, slab);

        assertEquals(SectionLightPlan.Mode.ALL_DIRTY,
            SectionLightPlan.planUniformTarget(air, false, SectionLightPlan.LightKind.OTHER, true, false));
        assertEquals(SectionLightPlan.Mode.ALL_DIRTY,
            SectionLightPlan.planUniformTarget(glowstone, true, air, true, false));
        assertEquals(SectionLightPlan.Mode.ALL_DIRTY,
            SectionLightPlan.planUniformTarget(water, true, air, true, false));
        assertEquals(SectionLightPlan.Mode.ALL_DIRTY,
            SectionLightPlan.planUniformTarget(slab, true, stone, true, false));

        assertEquals(4096, countChecked(SectionLightPlan.Mode.ALL_DIRTY, (lx, ly, lz) -> true));
    }

    @FunctionalInterface
    private interface CellPredicate {
        boolean test(int lx, int ly, int lz);
    }

    private static int countChecked(SectionLightPlan.Mode mode, CellPredicate dirty) {
        int count = 0;
        for (int ly = 0; ly < 16; ly++) {
            for (int lz = 0; lz < 16; lz++) {
                for (int lx = 0; lx < 16; lx++) {
                    if (SectionLightPlan.shouldCheckCell(mode, lx, ly, lz, dirty.test(lx, ly, lz))) {
                        count++;
                    }
                }
            }
        }
        return count;
    }
}
