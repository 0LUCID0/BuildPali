package dev.buildpali.api.object;

/**
 * The total placement of an object relative to its source blocks (mirror, scale, turn, offset), kept apart so edits never rewrite the source.
 *
 * <p>A source point {@code p}, measured from the pivot, lands at
 * {@code pivot + offset + Ry(angleY) · Rx(angleX) · Rz(angleZ) · S · M · p}: mirror first, then scale, then the turn
 * about Z, X and finally Y (so a turn about Y is always about the world's vertical axis), then the offset. Angles are
 * in degrees and kept in (-180, 180] on a millionth-of-a-degree grid, so turning ten times by 9 degrees gives exactly 90.
 * Which blocks that makes is decided by the object baker, not here.
 *
 * @since 0.5.0
 */
public final class Transform3d {

    /** An axis of the transform. */
    public enum Axis { X, Y, Z }

    private static final Transform3d IDENTITY = new Transform3d(0, 0, 0, 0, 0, 0, 1, 1, 1, false, false, false);

    private final double offsetX, offsetY, offsetZ;
    private final double angleX, angleY, angleZ;
    private final double scaleX, scaleY, scaleZ;
    private final boolean mirrorX, mirrorY, mirrorZ;

    public Transform3d(double offsetX, double offsetY, double offsetZ,
                       double angleX, double angleY, double angleZ,
                       double scaleX, double scaleY, double scaleZ,
                       boolean mirrorX, boolean mirrorY, boolean mirrorZ) {
        this.offsetX = offsetX;
        this.offsetY = offsetY;
        this.offsetZ = offsetZ;
        this.angleX = normalise(angleX);
        this.angleY = normalise(angleY);
        this.angleZ = normalise(angleZ);
        this.scaleX = positive(scaleX);
        this.scaleY = positive(scaleY);
        this.scaleZ = positive(scaleZ);
        this.mirrorX = mirrorX;
        this.mirrorY = mirrorY;
        this.mirrorZ = mirrorZ;
    }

    public static Transform3d identity() {
        return IDENTITY;
    }

    /** {@code degrees} in (-180, 180], rounded to a millionth of a degree so repeated sums stay exact. */
    public static double normalise(double degrees) {
        if (Double.isNaN(degrees) || Double.isInfinite(degrees)) return 0;
        double d = degrees % 360.0;
        if (d <= -180.0) d += 360.0;
        if (d > 180.0) d -= 360.0;
        d = Math.rint(d * 1e6) / 1e6;
        return d == 0 ? 0 : (d == -180.0 ? 180.0 : d);
    }

    private static double positive(double s) {
        return s > 0 && !Double.isInfinite(s) ? s : 1;
    }

    public double offsetX() { return offsetX; }
    public double offsetY() { return offsetY; }
    public double offsetZ() { return offsetZ; }
    public double angleX() { return angleX; }
    public double angleY() { return angleY; }
    public double angleZ() { return angleZ; }
    public double scaleX() { return scaleX; }
    public double scaleY() { return scaleY; }
    public double scaleZ() { return scaleZ; }
    public boolean mirrorX() { return mirrorX; }
    public boolean mirrorY() { return mirrorY; }
    public boolean mirrorZ() { return mirrorZ; }

    public double angle(Axis axis) {
        return axis == Axis.X ? angleX : axis == Axis.Y ? angleY : angleZ;
    }

    /** Whether the scale is 1 on every axis. */
    public boolean unscaled() {
        return scaleX == 1 && scaleY == 1 && scaleZ == 1;
    }

    /** Whether every angle is a whole number of quarter turns. */
    public boolean quarterTurnsOnly() {
        return angleX % 90 == 0 && angleY % 90 == 0 && angleZ % 90 == 0;
    }

    public boolean isIdentity() {
        return equals(IDENTITY);
    }

    /** Moved by {@code (dx, dy, dz)} blocks. */
    public Transform3d translated(double dx, double dy, double dz) {
        return new Transform3d(offsetX + dx, offsetY + dy, offsetZ + dz, angleX, angleY, angleZ,
            scaleX, scaleY, scaleZ, mirrorX, mirrorY, mirrorZ);
    }

    /** Turned a further {@code degrees} about {@code axis} (its own angle only, in the fixed Z, X, Y order). */
    public Transform3d rotated(Axis axis, double degrees) {
        return new Transform3d(offsetX, offsetY, offsetZ,
            axis == Axis.X ? angleX + degrees : angleX,
            axis == Axis.Y ? angleY + degrees : angleY,
            axis == Axis.Z ? angleZ + degrees : angleZ,
            scaleX, scaleY, scaleZ, mirrorX, mirrorY, mirrorZ);
    }

    /**
     * Mirrored across the world plane through the pivot that is normal to {@code axis}. A mirror commutes with a turn
     * about its own axis and reverses turns about the other two, so this flips the source along {@code axis} and
     * negates the other two angles: the result is exactly the mirror image of the current placement.
     */
    public Transform3d mirrored(Axis axis) {
        return new Transform3d(offsetX, offsetY, offsetZ,
            axis == Axis.X ? angleX : -angleX,
            axis == Axis.Y ? angleY : -angleY,
            axis == Axis.Z ? angleZ : -angleZ,
            scaleX, scaleY, scaleZ,
            mirrorX ^ axis == Axis.X, mirrorY ^ axis == Axis.Y, mirrorZ ^ axis == Axis.Z);
    }

    public Transform3d withScale(double sx, double sy, double sz) {
        return new Transform3d(offsetX, offsetY, offsetZ, angleX, angleY, angleZ, sx, sy, sz, mirrorX, mirrorY, mirrorZ);
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof Transform3d)) return false;
        Transform3d t = (Transform3d) o;
        return offsetX == t.offsetX && offsetY == t.offsetY && offsetZ == t.offsetZ
            && angleX == t.angleX && angleY == t.angleY && angleZ == t.angleZ
            && scaleX == t.scaleX && scaleY == t.scaleY && scaleZ == t.scaleZ
            && mirrorX == t.mirrorX && mirrorY == t.mirrorY && mirrorZ == t.mirrorZ;
    }

    @Override
    public int hashCode() {
        double[] v = {offsetX, offsetY, offsetZ, angleX, angleY, angleZ, scaleX, scaleY, scaleZ};
        int h = 0;
        for (double d : v) h = 31 * h + Double.hashCode(d + 0.0);
        return ((h * 31 + (mirrorX ? 1 : 0)) * 31 + (mirrorY ? 1 : 0)) * 31 + (mirrorZ ? 1 : 0);
    }

    @Override
    public String toString() {
        return "Transform3d{offset=" + offsetX + "," + offsetY + "," + offsetZ
            + ", angle=" + angleX + "," + angleY + "," + angleZ
            + ", scale=" + scaleX + "," + scaleY + "," + scaleZ
            + ", mirror=" + mirrorX + "," + mirrorY + "," + mirrorZ + '}';
    }
}
