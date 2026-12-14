package dev.buildpali.core.logic.edit.mask;

import dev.buildpali.api.edit.pattern.Pattern;

/**
 * Arithmetic on declared read distances of masks and patterns, so a composite or an offset never overflows past
 * {@link #UNBOUNDED} and an edit can tell whether it must decide its whole area before writing.
 */
public final class ReadDistance {

    /** A read with no fixed bound: the same value as {@link Pattern#UNBOUNDED_READS}. */
    public static final int UNBOUNDED = Pattern.UNBOUNDED_READS;

    private ReadDistance() {}

    /** The larger of two distances. */
    public static int max(int a, int b) {
        return Math.max(a, b);
    }

    /** {@code a + b}, staying at {@link #UNBOUNDED} once either is unbounded or the sum overflows. */
    public static int plus(int a, int b) {
        if (a == UNBOUNDED || b == UNBOUNDED) return UNBOUNDED;
        long s = (long) Math.max(0, a) + Math.max(0, b);
        return s >= UNBOUNDED ? UNBOUNDED : (int) s;
    }

    /** The largest of |dx|, |dy|, |dz|: how far an offset reaches. */
    public static int of(int dx, int dy, int dz) {
        return plus(0, (int) Math.min(UNBOUNDED - 1L, Math.max(Math.abs((long) dx), Math.max(Math.abs((long) dy), Math.abs((long) dz)))));
    }

    /** The distance of a pattern: 0 for null. */
    public static int of(Pattern p) {
        return p == null ? 0 : Math.max(0, p.readDistance());
    }

    /** The distance of a mask: 0 for null. */
    public static int of(Mask m) {
        return m == null ? 0 : Math.max(0, m.readDistance());
    }

    /** The horizontal distance of a pattern: 0 for null. */
    public static int horizontalOf(Pattern p) {
        return p == null ? 0 : Math.max(0, p.horizontalReadDistance());
    }

    /** The horizontal distance of a mask: 0 for null. */
    public static int horizontalOf(Mask m) {
        return m == null ? 0 : Math.max(0, m.horizontalReadDistance());
    }

    /** Whether a mask or pattern with this distance reads cells other than its own. */
    public static boolean readsNeighbours(int distance) {
        return distance > 0;
    }
}
