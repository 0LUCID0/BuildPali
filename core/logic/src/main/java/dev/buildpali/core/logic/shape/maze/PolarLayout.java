package dev.buildpali.core.logic.shape.maze;

/**
 * Where the rings sit in the box: the centre point (block-corner coordinates), the angle the sweep starts at
 * (0 = +x, π/2 = +z) and the radius the maze may use.
 */
public final class PolarLayout {
    private final PolarMaze.Shape shape;
    private final double ox, oz, start, radius;

    PolarLayout(PolarMaze.Shape shape, double ox, double oz, double start, double radius) {
        this.shape = shape;
        this.ox = ox;
        this.oz = oz;
        this.start = start;
        this.radius = radius;
    }

    public PolarMaze.Shape shape() { return shape; }
    public double ox() { return ox; }
    public double oz() { return oz; }
    public double start() { return start; }
    public double radius() { return radius; }

    /**
     * The layout for {@code shape} in the box {@code minX..maxX × minZ..maxZ}: a round one centred, a half one with
     * its flat side on the box side nearest {@code (towardX, towardZ)}, a quarter one with its corner on the box
     * corner nearest it (NaN: the north side, the north-west corner).
     */
    public static PolarLayout fit(PolarMaze.Shape shape, int minX, int minZ, int maxX, int maxZ, double towardX, double towardZ) {
        double x0 = minX, z0 = minZ, x1 = maxX + 1, z1 = maxZ + 1;
        double w = x1 - x0, d = z1 - z0;
        boolean aimed = !Double.isNaN(towardX) && !Double.isNaN(towardZ);
        if (shape == PolarMaze.Shape.CIRCLE) return new PolarLayout(shape, x0 + w / 2, z0 + d / 2, 0, Math.min(w, d) / 2);
        if (shape == PolarMaze.Shape.QUARTER) {
            boolean east = aimed && Math.abs(towardX - x1) < Math.abs(towardX - x0);
            boolean south = aimed && Math.abs(towardZ - z1) < Math.abs(towardZ - z0);
            double start = !east && !south ? 0 : east && !south ? Math.PI / 2 : east ? Math.PI : 3 * Math.PI / 2;
            return new PolarLayout(shape, east ? x1 : x0, south ? z1 : z0, start, Math.min(w, d));
        }
        // side 0 north (flat side z0, sweep into +z), 1 east, 2 south, 3 west
        int side = 0;
        if (aimed) {
            double[] gap = {Math.abs(towardZ - z0), Math.abs(towardX - x1), Math.abs(towardZ - z1), Math.abs(towardX - x0)};
            for (int s = 1; s < 4; s++) if (gap[s] < gap[side]) side = s;
        }
        switch (side) {
            case 1: return new PolarLayout(shape, x1, z0 + d / 2, Math.PI / 2, Math.min(d / 2, w));
            case 2: return new PolarLayout(shape, x0 + w / 2, z1, Math.PI, Math.min(w / 2, d));
            case 3: return new PolarLayout(shape, x0, z0 + d / 2, 3 * Math.PI / 2, Math.min(d / 2, w));
            default: return new PolarLayout(shape, x0 + w / 2, z0, 0, Math.min(w / 2, d));
        }
    }

    /** How many rings (centre included) fit with cells {@code cell} blocks deep and an outer wall {@code wall} thick. */
    public int rings(int cell, int wall) {
        double core = PolarMaze.core(shape, cell, wall);
        if (radius - wall < core) return 0;
        return 1 + (int) Math.floor((radius - wall - core) / cell);
    }
}
