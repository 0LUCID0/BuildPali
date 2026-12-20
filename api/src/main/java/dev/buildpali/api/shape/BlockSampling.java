package dev.buildpali.api.shape;

/**
 * The one rule that turns a round shape into blocks: a block is solid when its centre lies inside the shape's field.
 *
 * <p>A radius {@code r} means a shape {@code 2r + 1} blocks across, so its field reaches {@code r + 0.5} blocks
 * from the centre ({@link #halfExtent}). When that width is an even whole number (a radius of 4.5 is 10 blocks
 * across) the centre sits on the block corner, half a block toward +X/+Y/+Z from the given block
 * ({@link #centreOffset}). A shell is the solid blocks with at least one of their six neighbours outside the
 * surface field, so it is closed face to face and never two blocks thick.
 *
 * <p>Parts:
 * <ul>
 *   <li>size rule: {@link #halfExtent}, {@link #reachSquared}, {@link #radiusForDiameter}, {@link #centreOffset};</li>
 *   <li>sampling: {@link #solid}, {@link #shell}, {@link #sample}.</li>
 * </ul>
 */
public final class BlockSampling {

    /** Tolerance for points that fall exactly on a surface: they count as inside. */
    private static final double EPS = 1e-9;

    private BlockSampling() {
    }

    /** How far the field of a shape with radius {@code radius} reaches from its centre. */
    public static double halfExtent(double radius) {
        return radius + 0.5;
    }

    /**
     * The same rule for a whole-number radius on whole-number offsets: a block is inside when
     * {@code dx² + dy² + dz² <= radius² + radius}, which is {@code (radius + 0.5)²} without the fraction.
     */
    public static long reachSquared(int radius) {
        return (long) radius * radius + radius;
    }

    /** {@link #reachSquared(int)} for any radius: the squared distance a block centre may be from the centre. */
    public static double reachSquared(double radius) {
        double a = halfExtent(radius);
        return a * a;
    }

    /** The radius whose shape is {@code diameter} blocks across. */
    public static double radiusForDiameter(double diameter) {
        return (diameter - 1.0) / 2.0;
    }

    /** Offset of the shape's centre from its centre block along one axis: 0.5 when the width is even, else 0. */
    public static double centreOffset(double radius) {
        double width = 2.0 * radius + 1.0;
        double whole = Math.rint(width);
        return Math.abs(width - whole) < EPS && ((long) whole) % 2 == 0 ? 0.5 : 0.0;
    }

    /** Lowest block offset, from the centre block, that a field reaching {@code extent} can fill. */
    public static int minCell(double extent, double offset) {
        return (int) Math.ceil(offset - extent - EPS);
    }

    /** Highest block offset, from the centre block, that a field reaching {@code extent} can fill. */
    public static int maxCell(double extent, double offset) {
        return (int) Math.floor(offset + extent + EPS);
    }

    /** Whether the block at offset (dx, dy, dz) from the centre block is solid for field {@code f}. */
    public static boolean solid(Sdf f, int dx, int dy, int dz, double ox, double oy, double oz) {
        return inside(f.at(dx - ox, dy - oy, dz - oz));
    }

    /** Whether a field value means inside: below zero, or on the surface within the tolerance. */
    public static boolean inside(double fieldValue) {
        return fieldValue <= EPS;
    }

    /**
     * Whether a solid block of {@code fill} is on the shell: one of its six neighbours is outside {@code surface}.
     * {@code surface} is usually {@code fill}; a shape passes another field to leave a face open (a dome's base)
     * or to look only within a plane (a circle).
     */
    public static boolean shell(Sdf fill, Sdf surface, int dx, int dy, int dz, double ox, double oy, double oz) {
        return solid(fill, dx, dy, dz, ox, oy, oz)
            && (!solid(surface, dx + 1, dy, dz, ox, oy, oz) || !solid(surface, dx - 1, dy, dz, ox, oy, oz)
            || !solid(surface, dx, dy + 1, dz, ox, oy, oz) || !solid(surface, dx, dy - 1, dz, ox, oy, oz)
            || !solid(surface, dx, dy, dz + 1, ox, oy, oz) || !solid(surface, dx, dy, dz - 1, ox, oy, oz));
    }

    /** Receives one block offset from the centre block. */
    public interface CellSink {
        void accept(int dx, int dy, int dz);
    }

    /**
     * Visits every solid block (or, with {@code surface} set, every shell block) in the offset box
     * {@code [minX..maxX] x [minY..maxY] x [minZ..maxZ]}, X outermost and Y innermost, and returns how many.
     */
    public static long sample(Sdf fill, Sdf surface, int minX, int minY, int minZ, int maxX, int maxY, int maxZ,
                              double ox, double oy, double oz, CellSink sink) {
        long count = 0;
        for (int x = minX; x <= maxX; x++) {
            for (int z = minZ; z <= maxZ; z++) {
                for (int y = minY; y <= maxY; y++) {
                    boolean keep = surface == null
                        ? solid(fill, x, y, z, ox, oy, oz)
                        : shell(fill, surface, x, y, z, ox, oy, oz);
                    if (keep) {
                        sink.accept(x, y, z);
                        count++;
                    }
                }
            }
        }
        return count;
    }
}
