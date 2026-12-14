package dev.buildpali.core.platform.fabric.v1_21_1.io;

import it.unimi.dsi.fastutil.shorts.ShortIterator;
import org.junit.jupiter.api.Test;

import java.util.NoSuchElementException;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Verifies {@link FullSectionShortSet} 4096-cell iteration/dedup behavior and {@link SectionLightPlan} boundary-shell
 * and emitter pruning rules across whole-section transitions.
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

        // Uniform opaque-dark -> uniform opaque-dark (e.g. stone -> granite)
        SectionLightPlan.Mode uniformMode = SectionLightPlan.planUniformTarget(stone, true, stone, false);
        assertEquals(SectionLightPlan.Mode.NONE, uniformMode);
        assertEquals(0, countChecked(uniformMode, (lx, ly, lz) -> false, (lx, ly, lz) -> 0));

        // Mixed opaque-dark palette -> uniform opaque-dark
        SectionLightPlan.Mode mixedMode = SectionLightPlan.planUniformTarget(
            stone, false, SectionLightPlan.LightKind.OTHER, false);
        assertEquals(SectionLightPlan.Mode.NONE, mixedMode);
        assertEquals(0, countChecked(mixedMode, (lx, ly, lz) -> false, (lx, ly, lz) -> 0));
    }

    @Test
    void sectionLightPlanPrunesInteriorTo1352ShellCellsForOpaqueAndClearUniformTransitions() {
        SectionLightPlan.LightKind air = SectionLightPlan.classify(0, 0, false);
        SectionLightPlan.LightKind stone = SectionLightPlan.classify(15, 0, false);
        assertEquals(SectionLightPlan.LightKind.CLEAR_DARK, air);

        // Uniform air -> uniform stone: only the 1352 outer shell cells can border external light.
        SectionLightPlan.Mode fillOpaque = SectionLightPlan.planUniformTarget(stone, true, air, true);
        assertEquals(SectionLightPlan.Mode.SHELL_PLUS_EMITTERS, fillOpaque);
        assertEquals(1352, countChecked(fillOpaque, (lx, ly, lz) -> true, (lx, ly, lz) -> 0));

        // Mixed old containing air + 1 interior glowstone at (8,8,8) -> uniform stone: 1352 shell + 1 emitter = 1353.
        SectionLightPlan.Mode mixedWithEmitter = SectionLightPlan.planUniformTarget(
            stone, false, SectionLightPlan.LightKind.OTHER, true);
        assertEquals(SectionLightPlan.Mode.SHELL_PLUS_EMITTERS, mixedWithEmitter);
        int checkedWithEmitter = countChecked(
            mixedWithEmitter,
            (lx, ly, lz) -> true,
            (lx, ly, lz) -> (lx == 8 && ly == 8 && lz == 8) ? 15 : 0);
        assertEquals(1353, checkedWithEmitter);
        assertTrue(SectionLightPlan.shouldCheckCell(mixedWithEmitter, 8, 8, 8, true, 15));
        assertFalse(SectionLightPlan.shouldCheckCell(mixedWithEmitter, 7, 8, 8, true, 0));

        // Uniform stone -> uniform air: dark interior receives sky/block propagation only through the 1352 shell cells.
        SectionLightPlan.Mode clearOpaque = SectionLightPlan.planUniformTarget(air, true, stone, true);
        assertEquals(SectionLightPlan.Mode.SHELL_ONLY, clearOpaque);
        assertEquals(1352, countChecked(clearOpaque, (lx, ly, lz) -> true, (lx, ly, lz) -> 0));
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
            SectionLightPlan.planUniformTarget(air, false, SectionLightPlan.LightKind.OTHER, true));
        assertEquals(SectionLightPlan.Mode.ALL_DIRTY,
            SectionLightPlan.planUniformTarget(glowstone, true, air, true));
        assertEquals(SectionLightPlan.Mode.ALL_DIRTY,
            SectionLightPlan.planUniformTarget(water, true, air, true));
        assertEquals(SectionLightPlan.Mode.ALL_DIRTY,
            SectionLightPlan.planUniformTarget(slab, true, stone, true));

        assertEquals(4096, countChecked(SectionLightPlan.Mode.ALL_DIRTY, (lx, ly, lz) -> true, (lx, ly, lz) -> 0));
    }

    @FunctionalInterface
    private interface CellPredicate {
        boolean test(int lx, int ly, int lz);
    }

    @FunctionalInterface
    private interface CellLuminance {
        int luminance(int lx, int ly, int lz);
    }

    private static int countChecked(SectionLightPlan.Mode mode, CellPredicate dirty, CellLuminance lum) {
        int count = 0;
        for (int ly = 0; ly < 16; ly++) {
            for (int lz = 0; lz < 16; lz++) {
                for (int lx = 0; lx < 16; lx++) {
                    if (SectionLightPlan.shouldCheckCell(mode, lx, ly, lz, dirty.test(lx, ly, lz), lum.luminance(lx, ly, lz))) {
                        count++;
                    }
                }
            }
        }
        return count;
    }
}
