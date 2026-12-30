package dev.buildpali.core.logic.edit;

import dev.buildpali.api.world.BlockPos3i;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Pure geometry helper for {@code /bp edit revolve <n>} and {@code /bp edit revolve full}.
 *
 * <p>Computes the evenly spaced yaw angles around the player's vertical axis and maps target coordinates back into the
 * source profile using inverse rotation so full sweeps leave no holes.
 */
public final class RevolveMath {

    public static final int MIN_COPIES = 2;
    public static final int MAX_COPIES = 360;

    private RevolveMath() {}

    /** Returns evenly spaced rotation angles (radians) for {@code copies} radial slices, excluding angle 0. */
    public static List<Double> copyAnglesRadians(int copies) {
        if (copies < MIN_COPIES) return Collections.emptyList();
        int n = Math.min(copies, MAX_COPIES);
        List<Double> out = new ArrayList<>(n - 1);
        double step = (2.0 * Math.PI) / n;
        for (int i = 1; i < n; i++) {
            out.add(step * i);
        }
        return out;
    }

    /**
     * Rotates a horizontal offset ({@code dx}, {@code dz}) around the origin by {@code angleRadians} and rounds to the
     * nearest cell.
     */
    public static BlockPos3i rotateOffset(int dx, int dy, int dz, double angleRadians) {
        double c = Math.cos(angleRadians);
        double s = Math.sin(angleRadians);
        int rx = (int) Math.round(dx * c - dz * s);
        int rz = (int) Math.round(dx * s + dz * c);
        return BlockPos3i.of(rx, dy, rz);
    }

    /**
     * Computes the cylindrical radius (in blocks, rounded to the nearest integer) of an offset from the revolve axis,
     * used for {@code edit revolve full} inverse sampling without holes.
     */
    public static int radialDistance(int dx, int dz) {
        return (int) Math.round(Math.hypot(dx, dz));
    }

    /** Snaps any yaw angle in degrees to the nearest quarter-turn cardinal step (0, 90, 180, 270). */
    public static int snapQuarterTurn(double degrees) {
        double norm = ((degrees % 360.0) + 360.0) % 360.0;
        int idx = (int) Math.round(norm / 90.0) % 4;
        return idx * 90;
    }
}
