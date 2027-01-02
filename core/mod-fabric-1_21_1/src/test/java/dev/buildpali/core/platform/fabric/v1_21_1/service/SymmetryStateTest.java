package dev.buildpali.core.platform.fabric.v1_21_1.service;

import dev.buildpali.api.world.BlockPos3i;
import dev.buildpali.core.platform.fabric.v1_21_1.world.SliceTurn;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.UUID;
import java.util.stream.Collectors;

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
            List<BlockPos3i> all = new ArrayList<>(around("r" + slices, 40, 0));
            all.sort(Comparator.comparingDouble(p -> (Math.toDegrees(Math.atan2(p.getZ() - MIDDLE.getZ(), p.getX() - MIDDLE.getX())) + 361.5) % 360));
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

    private static String turns(String axes, int dx, int dz) {
        SymmetryState.set(PLAYER, axes, MIDDLE);
        return SymmetryState.centers(PLAYER, at(dx, dz)).stream().filter(c -> c.turn().quarters() && c.turn() != SliceTurn.NONE)
            .map(c -> (c.pos().getX() - MIDDLE.getX()) + "," + (c.pos().getZ() - MIDDLE.getZ()) + " " + c.turn().sixteenths() * 45 / 2)
            .collect(Collectors.joining("; "));
    }

    @Test
    void quarterTurnsAreKnownForEverySliceCount() {
        String quarters = "0,10 90; -10,0 180; 0,-10 270";   // clockwise from above: east, south, west, north
        assertEquals(quarters, turns("r4", 10, 0));
        assertEquals(quarters, turns("r8", 10, 0));
        assertEquals(quarters, turns("r64", 10, 0));
        assertEquals("-10,0 180", turns("r2", 10, 0));
        assertEquals("-10,0 180", turns("r6", 10, 0));
        assertEquals("", turns("r3", 10, 0));
        assertEquals("", turns("xz", 10, 7));
    }

    @Test
    void eighthsAndSixteenthsOfACircle() {
        for (int slice = 1; slice < 8; slice++) {
            assertEquals(new SliceTurn(slice * 2, true), SliceTurn.of(slice, 8));
            assertEquals(slice % 2 == 1, SliceTurn.of(slice, 8).diagonal());
        }
        assertEquals(new SliceTurn(3, false), SliceTurn.of(1, 5));   // 72 degrees: the nearest step is 67.5
        assertEquals(new SliceTurn(1, false), SliceTurn.of(1, 16));
        assertEquals(SliceTurn.NONE, SliceTurn.of(1, 64));
        assertEquals(SliceTurn.NONE, SliceTurn.of(63, 64));
    }

    @Test
    void whereSlicesMeetTheTurnedOneCounts() {
        assertEquals("0,2 90; -2,0 180; 0,-2 270", turns("r64", 2, 0));
    }

    @Test
    void whatIsNoSymmetryIsRefused() {
        for (String bad : List.of("", "r", "r0", "r1", "r65", "r999", "zx", "x6", "r4x")) assertEquals(0, SymmetryState.slices(bad), bad);
        assertEquals(6, SymmetryState.slices("xzr6"));
        assertEquals(1, SymmetryState.slices("xyz"));
        assertEquals(SymmetryState.MAX_SLICES, SymmetryState.slices("r" + SymmetryState.MAX_SLICES));
    }
}
