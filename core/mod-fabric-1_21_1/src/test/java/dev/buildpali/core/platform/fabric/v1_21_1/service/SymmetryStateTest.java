package dev.buildpali.core.platform.fabric.v1_21_1.service;

import dev.buildpali.api.world.BlockPos3i;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import java.util.HashSet;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;

/** {@link SymmetryState}: where a dab is repeated, for any number of slices and with mirrors. */
class SymmetryStateTest {

    private static final UUID PLAYER = new UUID(1, 2);
    private static final BlockPos3i MIDDLE = BlockPos3i.of(-100, 64, 37);

    @AfterEach
    void off() {
        SymmetryState.set(PLAYER, "", MIDDLE);
    }

    private static List<BlockPos3i> around(String axes, int dx, int dz) {
        SymmetryState.set(PLAYER, axes, MIDDLE);
        return SymmetryState.centers(PLAYER, at(dx, dz)).stream().map(SymmetryState.Center::pos).toList();
    }

    private static BlockPos3i at(int dx, int dz) {
        return BlockPos3i.of(MIDDLE.getX() + dx, 64, MIDDLE.getZ() + dz);
    }

    @Test
    void halvesAndQuartersAreExact() {
        assertEquals(List.of(at(7, 3), at(-7, -3)), around("r2", 7, 3));
        assertEquals(List.of(at(7, 3), at(-3, 7), at(-7, -3), at(3, -7)), around("r4", 7, 3));
    }

    @Test
    void everySliceGetsOneAtTheSameDistance() {
        for (int slices : new int[]{3, 5, 6, 12, SymmetryState.MAX_SLICES}) {
            List<BlockPos3i> all = around("r" + slices, 40, 0);
            assertEquals(slices, all.size());
            for (int i = 0; i < slices; i++) {
                int dx = all.get(i).getX() - MIDDLE.getX(), dz = all.get(i).getZ() - MIDDLE.getZ();
                assertEquals(40, Math.hypot(dx, dz), 0.71);
                double off = Math.toDegrees(Math.atan2(dz, dx)) - 360.0 * i / slices;
                assertEquals(0, off - 360 * Math.rint(off / 360), 1.1, slices + " slices, number " + i);
            }
        }
    }

    @Test
    void mirrorsAreRepeatedInEverySliceAndNothingTwice() {
        assertEquals(12, around("xr6", 40, 9).size());
        assertEquals(List.of(MIDDLE), around("xzr6", 0, 0));
        List<BlockPos3i> near = around("r64", 1, 0);
        assertEquals(near.size(), new HashSet<>(near).size());
    }

    @Test
    void whatIsNoSymmetryIsRefused() {
        for (String bad : List.of("", "r", "r0", "r1", "r65", "r999", "zx", "x6", "r4x")) assertEquals(0, SymmetryState.slices(bad), bad);
        assertEquals(6, SymmetryState.slices("xzr6"));
        assertEquals(1, SymmetryState.slices("xyz"));
        assertEquals(SymmetryState.MAX_SLICES, SymmetryState.slices("r" + SymmetryState.MAX_SLICES));
    }
}
