package dev.buildpali.core.platform.fabric.v1_21_1.command;

/**
 * Where a job may write: a box in one world, or {@link #UNKNOWN} (a brush, a paste, a generator - anything whose
 * writes aren't known before it runs). Two jobs whose footprints overlap run one after the other in the order they
 * were issued, so the result doesn't depend on how their writes interleave; jobs that can't overlap share the
 * server's per-tick write time. {@link #UNKNOWN} overlaps everything but {@link #NO_BLOCKS}.
 */
public record JobFootprint(String world, int minX, int minY, int minZ, int maxX, int maxY, int maxZ) {

    public static final JobFootprint UNKNOWN = new JobFootprint(null, 0, 0, 0, 0, 0, 0);
    /** Writes no block (an entity edit): it waits for its player's own earlier jobs only. */
    public static final JobFootprint NO_BLOCKS = new JobFootprint("", 0, 0, 0, -1, -1, -1);

    public static JobFootprint box(String world, int x1, int y1, int z1, int x2, int y2, int z2, int margin) {
        return new JobFootprint(world, Math.min(x1, x2) - margin, Math.min(y1, y2) - margin, Math.min(z1, z2) - margin,
            Math.max(x1, x2) + margin, Math.max(y1, y2) + margin, Math.max(z1, z2) + margin);
    }

    public boolean known() {
        return world != null;
    }

    public boolean overlaps(JobFootprint o) {
        if (this == NO_BLOCKS || o == NO_BLOCKS) return false;
        if (!known() || o == null || !o.known()) return true;
        if (!world.equals(o.world)) return false;
        return minX <= o.maxX && o.minX <= maxX && minY <= o.maxY && o.minY <= maxY && minZ <= o.maxZ && o.minZ <= maxZ;
    }

    /** Cells in the box, for a waiting job's size estimate; -1 if unknown. */
    public long volume() {
        if (!known()) return -1;
        return (long) (maxX - minX + 1) * (maxY - minY + 1) * (maxZ - minZ + 1);
    }
}
