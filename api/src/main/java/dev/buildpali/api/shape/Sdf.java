package dev.buildpali.api.shape;

/**
 * A signed distance field in block units, negative inside, which round shapes use to say where they are solid.
 *
 * <p>Coordinates are relative to the shape's centre point. Which blocks a field fills is decided only by
 * {@link BlockSampling}; a field never decides cells itself. The primitives are exact distances or bounds
 * on them (their slope is at most 1), so sampling and offsets behave the same for every shape.
 *
 * <p>Parts:
 * <ul>
 *   <li>primitives: {@link #sphere}, {@link #ellipsoid}, {@link #disc}, {@link #box}, {@link #torus};</li>
 *   <li>combinators: {@link #union}, {@link #intersect}, {@link #subtract}, {@link #offset}, {@link #membrane}.</li>
 * </ul>
 *
 * @since 0.5.0
 */
public interface Sdf {

    /** Distance from point (x, y, z) to the surface: negative inside, zero on it, positive outside. */
    double at(double x, double y, double z);

    /** Solid where either field is solid. */
    default Sdf union(Sdf other) {
        Sdf self = this;
        return (x, y, z) -> Math.min(self.at(x, y, z), other.at(x, y, z));
    }

    /** Solid where both fields are solid. */
    default Sdf intersect(Sdf other) {
        Sdf self = this;
        return (x, y, z) -> Math.max(self.at(x, y, z), other.at(x, y, z));
    }

    /** Solid where this field is solid and the other is not. */
    default Sdf subtract(Sdf other) {
        Sdf self = this;
        return (x, y, z) -> Math.max(self.at(x, y, z), -other.at(x, y, z));
    }

    /** Grows the shape outward by {@code amount} blocks (a negative amount shrinks it). */
    default Sdf offset(double amount) {
        Sdf self = this;
        return (x, y, z) -> self.at(x, y, z) - amount;
    }

    /** A layer {@code thickness} blocks thick centred on the surface. */
    default Sdf membrane(double thickness) {
        Sdf self = this;
        double half = thickness / 2.0;
        return (x, y, z) -> Math.abs(self.at(x, y, z)) - half;
    }

    /** A ball of radius {@code r} around the origin. */
    static Sdf sphere(double r) {
        return (x, y, z) -> Math.sqrt(x * x + y * y + z * z) - r;
    }

    /**
     * An ellipsoid with half-extents {@code ax, ay, az}: the normalised radius minus one, scaled by the smallest
     * half-extent, so the sign is exact and the slope stays at most 1.
     */
    static Sdf ellipsoid(double ax, double ay, double az) {
        double scale = Math.min(ax, Math.min(ay, az));
        return (x, y, z) -> {
            double nx = x / ax, ny = y / ay, nz = z / az;
            return (Math.sqrt(nx * nx + ny * ny + nz * nz) - 1.0) * scale;
        };
    }

    /** An infinite cylinder of radius {@code r} along the Y axis (a disc in every XZ slice). */
    static Sdf disc(double r) {
        return (x, y, z) -> Math.sqrt(x * x + z * z) - r;
    }

    /** An axis-aligned box with half-extents {@code hx, hy, hz} (a Chebyshev bound: exact sign, slope 1). */
    static Sdf box(double hx, double hy, double hz) {
        return (x, y, z) -> Math.max(Math.abs(x) - hx, Math.max(Math.abs(y) - hy, Math.abs(z) - hz));
    }

    /** A torus in the XZ plane: a tube of radius {@code minor} around a ring of radius {@code major}. */
    static Sdf torus(double major, double minor) {
        return (x, y, z) -> {
            double ring = Math.sqrt(x * x + z * z) - major;
            return Math.sqrt(ring * ring + y * y) - minor;
        };
    }

    /** The half-space {@code y <= 0}. */
    static Sdf below() {
        return (x, y, z) -> y;
    }
}
