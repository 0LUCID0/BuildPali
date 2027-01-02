package dev.buildpali.core.logic.edit.terrain;

import dev.buildpali.api.shape.BlockSampling;

/**
 * Which columns or cells a terrain operation works on and how strongly in each: a brush's circle, square or sphere
 * (weakening toward its rim by a falloff or over its last {@code edge} blocks), or a selection's box (even, fading over {@code edge} border columns).
 */
public final class TerrainArea {

    /** Visits one column with its strength, 0 to 1. */
    public interface Column {
        void visit(int x, int z, double weight);
    }

    /** Visits one cell with its strength, 0 to 1. */
    public interface Cell {
        void visit(int x, int y, int z, double weight);
    }

    private enum Shape { CIRCLE, SQUARE, SPHERE, BOX }

    private final Shape shape;
    private final int cx, cy, cz, radius, edge;
    private final double falloff;
    private final int minX, minY, minZ, maxX, maxY, maxZ;

    private TerrainArea(Shape shape, int cx, int cy, int cz, int radius, double falloff,
                        int minX, int minY, int minZ, int maxX, int maxY, int maxZ, int edge) {
        this.shape = shape;
        this.cx = cx; this.cy = cy; this.cz = cz; this.radius = radius; this.falloff = falloff;
        this.minX = minX; this.minY = minY; this.minZ = minZ;
        this.maxX = maxX; this.maxY = maxY; this.maxZ = maxZ;
        this.edge = Math.max(0, edge);
    }

    /** A brush's circle of columns at full strength, searched from {@code topY} down to {@code bottomY}. */
    public static TerrainArea circle(int cx, int cz, int radius, int topY, int bottomY) {
        return circle(cx, cz, radius, 0, topY, bottomY);
    }

    /** A brush's circle of columns whose strength is {@code 1 - falloff * distance / radius}. */
    public static TerrainArea circle(int cx, int cz, int radius, double falloff, int topY, int bottomY) {
        return new TerrainArea(Shape.CIRCLE, cx, 0, cz, radius, falloff,
            cx - radius, bottomY, cz - radius, cx + radius, topY, cz + radius, 0);
    }

    /** A brush's square of columns at full strength. */
    public static TerrainArea square(int cx, int cz, int radius, int topY, int bottomY) {
        return new TerrainArea(Shape.SQUARE, cx, 0, cz, radius, 0,
            cx - radius, bottomY, cz - radius, cx + radius, topY, cz + radius, 0);
    }

    /** A brush's sphere of cells whose strength is {@code 1 - falloff * distance / radius}. */
    public static TerrainArea sphere(int cx, int cy, int cz, int radius, double falloff) {
        return new TerrainArea(Shape.SPHERE, cx, cy, cz, radius, falloff,
            cx - radius, cy - radius, cz - radius, cx + radius, cy + radius, cz + radius, 0);
    }

    /** A selection's box: full strength, or fading over {@code edge} columns at its border. */
    public static TerrainArea box(int minX, int minY, int minZ, int maxX, int maxY, int maxZ, int edge) {
        return new TerrainArea(Shape.BOX, 0, 0, 0, 0, 0, minX, minY, minZ, maxX, maxY, maxZ, edge);
    }

    /** This area fading over {@code edge} blocks at its border; round areas take at most their radius, which fades from the middle. */
    public TerrainArea fading(int edge) {
        return new TerrainArea(shape, cx, cy, cz, radius, falloff, minX, minY, minZ, maxX, maxY, maxZ,
            shape == Shape.BOX ? edge : Math.min(edge, radius));
    }

    /** Visits the columns x by x, z within x. */
    public void forEachColumn(Column c) {
        if (shape == Shape.SPHERE) throw new IllegalStateException("a sphere has cells, not columns");
        double radiusSq = BlockSampling.reachSquared(radius);
        for (int x = minX; x <= maxX; x++) {
            for (int z = minZ; z <= maxZ; z++) {
                if (shape == Shape.CIRCLE) {
                    double distSq = (double) (x - cx) * (x - cx) + (double) (z - cz) * (z - cz);
                    if (distSq > radiusSq) continue;
                    c.visit(x, z, rim(distSq));
                } else if (shape == Shape.SQUARE) {
                    c.visit(x, z, 1.0);
                } else {
                    c.visit(x, z, edgeWeight(fromBorder(x, z), edge));
                }
            }
        }
    }

    /** Visits the cells x by x, z within x, y within z. */
    public void forEachCell(Cell c) {
        if (shape == Shape.SPHERE) {
            double radiusSq = BlockSampling.reachSquared(radius);
            for (int dx = -radius; dx <= radius; dx++) {
                for (int dz = -radius; dz <= radius; dz++) {
                    double xzSq = (double) dx * dx + (double) dz * dz;
                    if (xzSq > radiusSq) continue;
                    int maxDy = (int) Math.sqrt(radiusSq - xzSq);
                    for (int dy = -maxDy; dy <= maxDy; dy++) {
                        c.visit(cx + dx, cy + dy, cz + dz, rim(xzSq + (double) dy * dy));
                    }
                }
            }
        } else if (shape == Shape.BOX) {
            for (int x = minX; x <= maxX; x++) {
                for (int z = minZ; z <= maxZ; z++) {
                    double w = edgeWeight(fromBorder(x, z), edge);
                    for (int y = minY; y <= maxY; y++) c.visit(x, y, z, w);
                }
            }
        } else {
            throw new IllegalStateException("a " + shape + " has columns, not cells");
        }
    }

    private double rim(double distSq) {
        if (edge > 0) return Math.min(1.0, (radius - Math.sqrt(distSq)) / edge);
        return falloff == 0 ? 1.0 : 1.0 - Math.sqrt(distSq) * (falloff / radius);
    }

    private int fromBorder(int x, int z) {
        return Math.min(Math.min(x - minX, maxX - x), Math.min(z - minZ, maxZ - z));
    }

    /** Full strength, or {@code (fromBorder + 1) / (edge + 1)} within {@code edge} columns of the border. */
    public static double edgeWeight(int fromBorder, int edge) {
        if (edge <= 0) return 1.0;
        return Math.min(1.0, (fromBorder + 1.0) / (edge + 1.0));
    }

    /** The highest y searched for a column's top. */
    public int topY() { return maxY; }

    /** The lowest y searched for a column's top. */
    public int bottomY() { return minY; }

    /** Bounding box coordinates (inclusive). */
    public int minX() { return minX; }
    public int maxX() { return maxX; }
    public int minZ() { return minZ; }
    public int maxZ() { return maxZ; }

    /** Whether this area is a box selection. */
    public boolean isBox() { return shape == Shape.BOX; }

    /** Whether this area is a box with uniform full strength (no edge falloff). */
    public boolean isUniformBox() { return shape == Shape.BOX && edge == 0; }

    /** Border fade width in blocks. */
    public int edge() { return edge; }
}
