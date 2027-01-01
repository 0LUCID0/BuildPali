package dev.buildpali.core.logic.edit.terrain;

import dev.buildpali.api.world.BlockPos3i;

/**
 * The shape of a slope between two points: which columns lie on it, how high its surface is there, and how far a column
 * beside it is. The edit and the editor's preview both measure here.
 */
public final class SlopePlane {

    private final double fromX, fromZ, fromTop;
    private final double alongX, alongZ;
    private final double length, rise;
    private final double half, shift;

    /**
     * @param from  the ground block the slope starts on; its surface is that block's top
     * @param to    the ground block it ends on, in another column
     * @param width columns across, 1 or more
     */
    public SlopePlane(BlockPos3i from, BlockPos3i to, int width) {
        double dx = (double) to.getX() - from.getX(), dz = (double) to.getZ() - from.getZ();
        length = Math.sqrt(dx * dx + dz * dz);
        if (length == 0) throw new IllegalArgumentException("a slope needs two columns");
        if (width < 1) throw new IllegalArgumentException("width " + width);
        fromX = from.getX();
        fromZ = from.getZ();
        fromTop = from.getY() + 1.0;
        alongX = dx / length;
        alongZ = dz / length;
        rise = (to.getY() - from.getY()) / length;
        half = width / 2.0;
        // an even width has no middle column: the extra one goes to the right
        shift = width % 2 == 0 ? 0.5 : 0;
    }

    /** Blocks up per block east. */
    public double riseX() {
        return rise * alongX;
    }

    /** Blocks up per block south. */
    public double riseZ() {
        return rise * alongZ;
    }

    /** The y of the surface over the middle of a column; past either end it stays level. */
    public double top(int x, int z) {
        return fromTop + rise * Math.max(0, Math.min(length, along(x, z)));
    }

    /** How many columns away from the slope a column is; 0 on it. */
    public double beyond(int x, int z) {
        double a = along(x, z), c = Math.abs(across(x, z));
        double ends = a < -0.5 ? -a : a > length + 0.5 ? a - length : 0;
        double sides = c < half - 1e-9 ? 0 : c - half + 0.5;
        return Math.sqrt(ends * ends + sides * sides);
    }

    /** The place {@code along} (0 at the start, 1 at the end) and {@code side} (-1 left edge, 1 right edge): x, y, z. */
    public double[] edge(double along, int side) {
        double a = along <= 0 ? -0.5 : along >= 1 ? length + 0.5 : along * length;
        double c = side * half + shift;
        return new double[] {
            fromX + 0.5 + alongX * a - alongZ * c,
            fromTop + rise * Math.max(0, Math.min(length, a)),
            fromZ + 0.5 + alongZ * a + alongX * c};
    }

    /** The smallest and largest x and z of the columns on the slope: minX, minZ, maxX, maxZ. */
    int[] columns() {
        double[] box = {Double.MAX_VALUE, Double.MAX_VALUE, -Double.MAX_VALUE, -Double.MAX_VALUE};
        for (int end = 0; end <= 1; end++) {
            for (int side = -1; side <= 1; side += 2) {
                double[] p = edge(end, side);
                box[0] = Math.min(box[0], p[0]);
                box[1] = Math.min(box[1], p[2]);
                box[2] = Math.max(box[2], p[0]);
                box[3] = Math.max(box[3], p[2]);
            }
        }
        return new int[] {(int) Math.floor(box[0]) - 1, (int) Math.floor(box[1]) - 1,
            (int) Math.ceil(box[2]) + 1, (int) Math.ceil(box[3]) + 1};
    }

    private double along(int x, int z) {
        return (x - fromX) * alongX + (z - fromZ) * alongZ;
    }

    private double across(int x, int z) {
        return (z - fromZ) * alongX - (x - fromX) * alongZ - shift;
    }
}
