package dev.buildpali.core.platform.fabric.v1_21_1.io;

import dev.buildpali.core.logic.pos.PackedPos;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Verifies mixed-section run detection in {@link FabricMixedSectionBuilder} and per-section version stamp matching in
 * {@link SectionVersioned}.
 */
class MixedSectionPlanTest {

    @Test
    void isFullMixedSectionRunAcceptsUnique4096MixedRunAndRejectsUniformPartialOrDuplicate() {
        long[] positions = new long[4096];
        int[] ids = new int[4096];
        int idx = 0;
        for (int lx = 0; lx < 16; lx++) {
            for (int ly = 0; ly < 16; ly++) {
                for (int lz = 0; lz < 16; lz++) {
                    positions[idx] = PackedPos.pack(16 + lx, 64 + ly, -32 + lz);
                    ids[idx] = ((lx + ly + lz) & 1) == 0 ? 1 : 2;
                    idx++;
                }
            }
        }
        long[] scratch = new long[64];

        assertTrue(FabricMixedSectionBuilder.isFullMixedSectionRun(positions, ids, 0, 4096, scratch));
        assertFalse(FabricMixedSectionBuilder.isFullMixedSectionRun(positions, ids, 0, 4095, scratch),
            "fewer than 4096 remaining blocks cannot form a whole section");

        int[] uniform = new int[4096];
        assertFalse(FabricMixedSectionBuilder.isFullMixedSectionRun(positions, uniform, 0, 4096, scratch),
            "single-block runs belong to the uniform section path");

        long[] dup = positions.clone();
        dup[4095] = dup[0];
        assertFalse(FabricMixedSectionBuilder.isFullMixedSectionRun(dup, ids, 0, 4096, scratch),
            "duplicate positions cannot replace a whole section");

        long[] crossed = positions.clone();
        crossed[4095] = PackedPos.pack(32, 64, -32);
        assertFalse(FabricMixedSectionBuilder.isFullMixedSectionRun(crossed, ids, 0, 4096, scratch),
            "positions crossing into a neighbor section must be rejected");
    }

    @Test
    void sectionVersionedMatchesUnstampedOrIdenticalSectionAndRejectsConcurrentMutations() {
        Object sectionA = new Object();
        Object sectionB = new Object();

        assertTrue(SectionVersioned.versionMatches(null, -1L, sectionA, 42L),
            "runs without an off-thread read copy have no staleness constraint");
        assertTrue(SectionVersioned.versionMatches(sectionA, 42L, sectionA, 42L));
        assertFalse(SectionVersioned.versionMatches(sectionA, 42L, sectionA, 43L),
            "version increment between off-thread read and server-thread swap must fall back");
        assertFalse(SectionVersioned.versionMatches(sectionA, 42L, sectionB, 42L),
            "section object replaced in between must fall back");
    }
}
