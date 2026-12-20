package dev.buildpali.core.logic.clipboard.transform;

/**
 * The lossless turn of a grid by any angle (quarter turns plus three integer shears), shared by objects and clipboards.
 *
 * <p>Points are doubled coordinates from the turn's centre (a block centre, or a block corner on an even-sized axis),
 * so both grids are whole numbers. A turn by {@code degrees} is {@link #quarters} quarter turns ((f, s) to (-s, f))
 * then the rest, at most 45 degrees either way, as three shears: f by -tan(rest/2)·s, s by sin(rest)·f, f again.
 * Each shift is a whole block rounded half away from zero, so the turn is a bijection, odd (it maps -p to -turn(p))
 * and {@link #inverse} undoes it exactly.
 */
public final class ShearTurn {
    private ShearTurn() {}

    /** Whole quarter turns in {@code degrees}, rounding a half away from zero, so the rest lies in [-45, 45]. */
    public static int quarters(double degrees) {
        return roundSym(degrees / 90.0);
    }

    /** Rounds to the nearest integer, a half away from zero, so {@code roundSym(-v) == -roundSym(v)}. */
    public static int roundSym(double v) {
        return v >= 0 ? (int) Math.floor(v + 0.5) : -(int) Math.floor(-v + 0.5);
    }

    /** {@code (f, s)} turned by {@code k} clockwise quarter turns: (f, s) to (-s, f) each. */
    public static int[] quarterTurn(int f, int s, int k) {
        int q = Math.floorMod(k, 4);
        for (int j = 0; j < q; j++) {
            int t = f;
            f = -s;
            s = t;
        }
        return new int[]{f, s};
    }

    /** {@code (f, s)} turned by {@code phi} degrees (at most 45 either way) as three shears. */
    public static int[] shear(int f, int s, double phi) {
        if (phi == 0) return new int[]{f, s};
        double r = Math.toRadians(phi);
        double a = -Math.tan(r / 2.0), b = Math.sin(r);
        f += 2 * roundSym(a * f0(s));
        s += 2 * roundSym(b * f0(f));
        f += 2 * roundSym(a * f0(s));
        return new int[]{f, s};
    }

    /** {@code (f, s)} turned by {@code degrees}: quarter turns, then the sheared rest. */
    public static int[] turn(int f, int s, double degrees) {
        int k = quarters(degrees);
        int[] q = quarterTurn(f, s, k);
        return shear(q[0], q[1], degrees - 90.0 * k);
    }

    /** The point {@link #turn} maps onto {@code (f, s)}: the shears for the opposite rest, then the quarter turns back. */
    public static int[] inverse(int f, int s, double degrees) {
        int k = quarters(degrees);
        int[] u = shear(f, s, -(degrees - 90.0 * k));
        return quarterTurn(u[0], u[1], -k);
    }

    /** A doubled coordinate in blocks (half of it). */
    private static double f0(int doubled) {
        return doubled / 2.0;
    }
}
