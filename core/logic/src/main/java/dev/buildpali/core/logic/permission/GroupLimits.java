package dev.buildpali.core.logic.permission;

import java.util.Map;
import java.util.function.Predicate;

/**
 * Resolves per-group edit limits ({@code buildpali.limits.<group>}) from the server config table.
 *
 * <p>A player with no matching group gets the server-wide defaults. When a player matches several groups, each limit
 * takes the largest value among those groups (falling back to the default for fields left unset).
 */
public final class GroupLimits {

    public static final String NODE_PREFIX = "buildpali.limits.";

    private GroupLimits() {}

    /**
     * One limit row in the config table. Nullable fields inherit the server-wide default when omitted.
     */
    public static final class Entry {
        public Integer maxBlocksPerEdit;
        public Integer maxBrushRadius;
        public Integer maxShapeRadius;
        public Integer maxSearchRadius;
        public Integer maxWorkloadRadius;
        public Integer maxBiomeRadius;
        public Integer maxUndoSteps;
        public Integer maxJobs;

        public Entry() {}

        public Entry(Integer maxBlocksPerEdit, Integer maxBrushRadius, Integer maxShapeRadius,
                     Integer maxSearchRadius, Integer maxWorkloadRadius, Integer maxBiomeRadius,
                     Integer maxUndoSteps, Integer maxJobs) {
            this.maxBlocksPerEdit = maxBlocksPerEdit;
            this.maxBrushRadius = maxBrushRadius;
            this.maxShapeRadius = maxShapeRadius;
            this.maxSearchRadius = maxSearchRadius;
            this.maxWorkloadRadius = maxWorkloadRadius;
            this.maxBiomeRadius = maxBiomeRadius;
            this.maxUndoSteps = maxUndoSteps;
            this.maxJobs = maxJobs;
        }
    }

    /** Fully resolved limits with every field guaranteed to be populated. */
    public static final class Resolved {
        private final int maxBlocksPerEdit;
        private final int maxBrushRadius;
        private final int maxShapeRadius;
        private final int maxSearchRadius;
        private final int maxWorkloadRadius;
        private final int maxBiomeRadius;
        private final int maxUndoSteps;
        private final int maxJobs;

        public Resolved(int maxBlocksPerEdit, int maxBrushRadius, int maxShapeRadius,
                        int maxSearchRadius, int maxWorkloadRadius, int maxBiomeRadius,
                        int maxUndoSteps, int maxJobs) {
            this.maxBlocksPerEdit = maxBlocksPerEdit;
            this.maxBrushRadius = maxBrushRadius;
            this.maxShapeRadius = maxShapeRadius;
            this.maxSearchRadius = maxSearchRadius;
            this.maxWorkloadRadius = maxWorkloadRadius;
            this.maxBiomeRadius = maxBiomeRadius;
            this.maxUndoSteps = maxUndoSteps;
            this.maxJobs = maxJobs;
        }

        public int maxBlocksPerEdit() { return maxBlocksPerEdit; }
        public int maxBrushRadius() { return maxBrushRadius; }
        public int maxShapeRadius() { return maxShapeRadius; }
        public int maxSearchRadius() { return maxSearchRadius; }
        public int maxWorkloadRadius() { return maxWorkloadRadius; }
        public int maxBiomeRadius() { return maxBiomeRadius; }
        public int maxUndoSteps() { return maxUndoSteps; }
        public int maxJobs() { return maxJobs; }

        @Override
        public boolean equals(Object o) {
            if (this == o) return true;
            if (!(o instanceof Resolved)) return false;
            Resolved r = (Resolved) o;
            return maxBlocksPerEdit == r.maxBlocksPerEdit
                && maxBrushRadius == r.maxBrushRadius
                && maxShapeRadius == r.maxShapeRadius
                && maxSearchRadius == r.maxSearchRadius
                && maxWorkloadRadius == r.maxWorkloadRadius
                && maxBiomeRadius == r.maxBiomeRadius
                && maxUndoSteps == r.maxUndoSteps
                && maxJobs == r.maxJobs;
        }

        @Override
        public int hashCode() {
            return java.util.Objects.hash(maxBlocksPerEdit, maxBrushRadius, maxShapeRadius,
                maxSearchRadius, maxWorkloadRadius, maxBiomeRadius, maxUndoSteps, maxJobs);
        }
    }

    /** Resolves effective limits for a player given the server defaults, group table, and permission check. */
    public static Resolved resolve(Resolved defaults, Map<String, Entry> groups, Predicate<String> hasPermission) {
        if (groups == null || groups.isEmpty() || hasPermission == null) {
            return defaults;
        }
        Integer blocks = null, brush = null, shape = null, search = null, workload = null, biome = null, undo = null, jobs = null;
        boolean matched = false;
        for (Map.Entry<String, Entry> e : groups.entrySet()) {
            String group = e.getKey();
            Entry row = e.getValue();
            if (group == null || group.trim().isEmpty() || row == null) continue;
            if (!hasPermission.test(NODE_PREFIX + group.trim())) continue;
            matched = true;
            blocks = pickMax(blocks, row.maxBlocksPerEdit);
            brush = pickMax(brush, row.maxBrushRadius);
            shape = pickMax(shape, row.maxShapeRadius);
            search = pickMax(search, row.maxSearchRadius);
            workload = pickMax(workload, row.maxWorkloadRadius);
            biome = pickMax(biome, row.maxBiomeRadius);
            undo = pickMax(undo, row.maxUndoSteps);
            jobs = pickMax(jobs, row.maxJobs);
        }
        if (!matched) return defaults;
        return new Resolved(
            orDefault(blocks, defaults.maxBlocksPerEdit()),
            orDefault(brush, defaults.maxBrushRadius()),
            orDefault(shape, defaults.maxShapeRadius()),
            orDefault(search, defaults.maxSearchRadius()),
            orDefault(workload, defaults.maxWorkloadRadius()),
            orDefault(biome, defaults.maxBiomeRadius()),
            orDefault(undo, defaults.maxUndoSteps()),
            orDefault(jobs, defaults.maxJobs())
        );
    }

    /** Formats a refusal message that explicitly names the limit that was exceeded. */
    public static String refusalMessage(String limitName, long requested, long allowed) {
        return "Limit exceeded (" + limitName + "): requested " + requested + ", allowed " + allowed;
    }

    private static Integer pickMax(Integer current, Integer candidate) {
        if (candidate == null || candidate <= 0) return current;
        return current == null ? candidate : Math.max(current, candidate);
    }

    private static int orDefault(Integer value, int fallback) {
        return value != null && value > 0 ? value : fallback;
    }
}
