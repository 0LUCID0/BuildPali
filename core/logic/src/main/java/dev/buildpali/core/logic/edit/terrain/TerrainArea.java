package dev.buildpali.core.logic.edit.terrain;

/**
 * The columns a terrain operation works on and how strongly in each: a brush's circle (full strength) or a
 * selection's box (full strength, fading over {@code edge} columns at its border), with the heights to search.
 */
public final class TerrainArea {

    /** Visits one column with its strength, 0 to 1. */
    public interface Column {
        void visit(int x, int z, double weight);
    }

    private final boolean circle;
    private final int minX, maxX, minZ, maxZ, cx, cz, radius, topY, bottomY, edge;

    private TerrainArea(boolean circle, int minX, int maxX, int minZ, int maxZ, int cx, int cz, int radius,
                        int topY, int bottomY, int edge) {
        this.circle = circle;
        this.minX = minX; this.maxX = maxX; this.minZ = minZ; this.maxZ = maxZ;
        this.cx = cx; this.cz = cz; this.radius = radius;
        this.topY = topY; this.bottomY = bottomY; this.edge = edge;
    }

    /** A brush's circle of {@code radius} around a column, searching from {@code topY} down to {@code bottomY}. */
    public static TerrainArea circle(int cx, int cz, int radius, int topY, int bottomY) {
        return new TerrainArea(true, cx - radius, cx + radius, cz - radius, cz + radius, cx, cz, radius, topY, bottomY, 0);
    }

    /** A box of columns at full height range; {@code edge} &gt; 0 fades the strength over that many border columns. */
    public static TerrainArea box(int minX, int maxX, int minZ, int maxZ, int topY, int bottomY, int edge) {
        return new TerrainArea(false, minX, maxX, minZ, maxZ, 0, 0, 0, topY, bottomY, Math.max(0, edge));
    }

    /** Visits the columns x by x, z within x. */
    public void forEachColumn(Column c) {
        double radiusSq = (double) radius * radius;
        for (int x = minX; x <= maxX; x++) {
            for (int z = minZ; z <= maxZ; z++) {
                if (circle) {
                    int dx = x - cx, dz = z - cz;
                    if (dx * dx + dz * dz > radiusSq) continue;
                    c.visit(x, z, 1.0);
                } else {
                    int fromBorder = Math.min(Math.min(x - minX, maxX - x), Math.min(z - minZ, maxZ - z));
                    c.visit(x, z, edgeWeight(fromBorder, edge));
                }
            }
        }
    }

    /** Full strength, or {@code (fromBorder + 1) / (edge + 1)} within {@code edge} columns of the border. */
    public static double edgeWeight(int fromBorder, int edge) {
        if (edge <= 0) return 1.0;
        return Math.min(1.0, (fromBorder + 1.0) / (edge + 1.0));
    }

    /** The highest y searched for a column's top. */
    public int topY() { return topY; }

    /** The lowest y searched for a column's top. */
    public int bottomY() { return bottomY; }
}
