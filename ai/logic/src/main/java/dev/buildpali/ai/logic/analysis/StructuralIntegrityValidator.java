package dev.buildpali.ai.logic.analysis;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Queue;
import java.util.Set;

/**
 * Evaluates the physical/structural integrity of voxel architecture.
 *
 * <p>Identifies floating structures, disconnected air clusters, and unrealistic
 * cantilever overhangs that lack vertical foundation pillars or arch supports.</p>
 */
public class StructuralIntegrityValidator {

    public static class BlockPos {
        public final int x, y, z;
        public final String blockId;

        public BlockPos(int x, int y, int z, String blockId) {
            this.x = x;
            this.y = y;
            this.z = z;
            this.blockId = blockId != null ? blockId : "minecraft:stone";
        }

        @Override
        public boolean equals(Object o) {
            if (this == o) return true;
            if (!(o instanceof BlockPos)) return false;
            BlockPos b = (BlockPos) o;
            return x == b.x && y == b.y && z == b.z;
        }

        @Override
        public int hashCode() {
            int result = x;
            result = 31 * result + y;
            result = 31 * result + z;
            return result;
        }

        @Override
        public String toString() {
            return "(" + x + ", " + y + ", " + z + ")";
        }
    }

    public enum IssueType {
        FLOATING_CLUSTER,
        EXCESSIVE_CANTILEVER
    }

    public static class StructuralIssue {
        private final IssueType type;
        private final String description;
        private final BlockPos primaryPos;
        private final int severity; // 1-10
        private final List<String> recommendedFixes;

        public StructuralIssue(IssueType type, String description, BlockPos primaryPos, int severity, List<String> recommendedFixes) {
            this.type = type;
            this.description = description;
            this.primaryPos = primaryPos;
            this.severity = severity;
            this.recommendedFixes = recommendedFixes != null ? Collections.unmodifiableList(new ArrayList<String>(recommendedFixes)) : Collections.<String>emptyList();
        }

        public IssueType getType() { return type; }
        public String getDescription() { return description; }
        public BlockPos getPrimaryPos() { return primaryPos; }
        public int getSeverity() { return severity; }
        public List<String> getRecommendedFixes() { return recommendedFixes; }

        @Override
        public String toString() {
            return "[" + type + " - Severity " + severity + "] " + description;
        }
    }

    public static class ValidationReport {
        private final boolean passed;
        private final int totalBlocks;
        private final List<StructuralIssue> issues;
        private final List<String> suggestedPillarCommands;

        public ValidationReport(boolean passed, int totalBlocks, List<StructuralIssue> issues, List<String> suggestedPillarCommands) {
            this.passed = passed;
            this.totalBlocks = totalBlocks;
            this.issues = Collections.unmodifiableList(new ArrayList<StructuralIssue>(issues));
            this.suggestedPillarCommands = Collections.unmodifiableList(new ArrayList<String>(suggestedPillarCommands));
        }

        public boolean isPassed() { return passed; }
        public int getTotalBlocks() { return totalBlocks; }
        public List<StructuralIssue> getIssues() { return issues; }
        public List<String> getSuggestedPillarCommands() { return suggestedPillarCommands; }

        public String toAgentFeedbackPrompt() {
            if (passed) {
                return "Structural validation PASSED: No floating or collapsing structures detected.";
            }
            StringBuilder sb = new StringBuilder();
            sb.append("Structural validation WARNING: Found ").append(issues.size()).append(" architectural flaws:\n");
            for (StructuralIssue issue : issues) {
                sb.append("  - ").append(issue.getDescription()).append('\n');
            }
            sb.append("Suggested remedy: Place foundation pillars or support arches under unsupported overhangs.");
            return sb.toString();
        }
    }

    private final int maxCantileverDistance;

    public StructuralIntegrityValidator() {
        this(5);
    }

    public StructuralIntegrityValidator(int maxCantileverDistance) {
        this.maxCantileverDistance = Math.max(2, maxCantileverDistance);
    }

    /**
     * Parses commands (e.g. "@offset dx dy dz blockId" or "//set block") and validates physical stability.
     */
    public ValidationReport validateCommands(List<String> commands, int anchorX, int anchorY, int anchorZ, int groundLevel) {
        Map<BlockPos, BlockPos> blocks = new HashMap<BlockPos, BlockPos>();
        if (commands != null) {
            for (String cmd : commands) {
                if (cmd == null) continue;
                String line = cmd.trim();
                if (line.startsWith("@offset")) {
                    String[] tokens = line.split("\\s+");
                    if (tokens.length >= 5) {
                        try {
                            int dx = Integer.parseInt(tokens[1]);
                            int dy = Integer.parseInt(tokens[2]);
                            int dz = Integer.parseInt(tokens[3]);
                            String blockId = tokens[4];
                            if (!blockId.equalsIgnoreCase("minecraft:air") && !blockId.equalsIgnoreCase("air")) {
                                BlockPos pos = new BlockPos(anchorX + dx, anchorY + dy, anchorZ + dz, blockId);
                                blocks.put(pos, pos);
                            }
                        } catch (NumberFormatException ignored) {}
                    }
                }
            }
        }
        return validateBlocks(new ArrayList<BlockPos>(blocks.values()), groundLevel);
    }

    /**
     * Validates an explicit set of placed block coordinates relative to groundLevel.
     */
    public ValidationReport validateBlocks(List<BlockPos> blocks, int groundLevel) {
        if (blocks == null || blocks.isEmpty()) {
            return new ValidationReport(true, 0, Collections.<StructuralIssue>emptyList(), Collections.<String>emptyList());
        }

        Map<Long, BlockPos> blockMap = new HashMap<Long, BlockPos>();
        for (BlockPos b : blocks) {
            blockMap.put(hashPos(b.x, b.y, b.z), b);
        }

        List<StructuralIssue> issues = new ArrayList<StructuralIssue>();
        List<String> suggestedPillars = new ArrayList<String>();

        // 1. Identify Connected Components
        Set<Long> visited = new HashSet<Long>();
        List<List<BlockPos>> clusters = new ArrayList<List<BlockPos>>();

        for (BlockPos b : blocks) {
            long key = hashPos(b.x, b.y, b.z);
            if (!visited.contains(key)) {
                List<BlockPos> cluster = new ArrayList<BlockPos>();
                Queue<BlockPos> queue = new ArrayDeque<BlockPos>();
                queue.add(b);
                visited.add(key);

                while (!queue.isEmpty()) {
                    BlockPos curr = queue.poll();
                    cluster.add(curr);

                    for (int[] offset : NEIGHBORS_6) {
                        int nx = curr.x + offset[0];
                        int ny = curr.y + offset[1];
                        int nz = curr.z + offset[2];
                        long nKey = hashPos(nx, ny, nz);
                        if (!visited.contains(nKey) && blockMap.containsKey(nKey)) {
                            visited.add(nKey);
                            queue.add(blockMap.get(nKey));
                        }
                    }
                }
                clusters.add(cluster);
            }
        }

        // 2. Check each cluster for grounding and cantilevers
        for (List<BlockPos> cluster : clusters) {
            boolean touchesGround = false;
            Set<Long> verticallySupported = new HashSet<Long>();

            for (BlockPos b : cluster) {
                if (b.y <= groundLevel) {
                    touchesGround = true;
                    verticallySupported.add(hashPos(b.x, b.y, b.z));
                }
            }

            if (!touchesGround) {
                // Entire cluster is floating in midair!
                BlockPos first = cluster.get(0);
                String desc = "Floating structure detected: Cluster of " + cluster.size()
                        + " blocks around " + first + " has no foundation connecting to ground level (y<=" + groundLevel + ").";
                List<String> fixes = Collections.singletonList("Extend support pillars from y=" + groundLevel + " up to y=" + (first.y - 1));
                issues.add(new StructuralIssue(IssueType.FLOATING_CLUSTER, desc, first, 9, fixes));

                // Auto-generate suggested pillar under lowest block
                BlockPos lowest = cluster.get(0);
                for (BlockPos b : cluster) {
                    if (b.y < lowest.y) lowest = b;
                }
                for (int y = groundLevel; y < lowest.y; y++) {
                    suggestedPillars.add("@offset " + lowest.x + " " + y + " " + lowest.z + " " + lowest.blockId);
                }
                continue;
            }

            // Propagate vertical support upwards
            // A block is vertically supported if there's solid foundation directly underneath it
            boolean progress = true;
            while (progress) {
                progress = false;
                for (BlockPos b : cluster) {
                    long key = hashPos(b.x, b.y, b.z);
                    if (!verticallySupported.contains(key)) {
                        long underKey = hashPos(b.x, b.y - 1, b.z);
                        if (verticallySupported.contains(underKey)) {
                            verticallySupported.add(key);
                            progress = true;
                        }
                    }
                }
            }

            // 3. Cantilever / Overhang distance check
            // For blocks not directly vertically supported, calculate horizontal distance to nearest vertical pillar
            for (BlockPos b : cluster) {
                long key = hashPos(b.x, b.y, b.z);
                if (!verticallySupported.contains(key)) {
                    int minHorizDist = Integer.MAX_VALUE;
                    BlockPos nearestPillar = null;
                    for (BlockPos sup : cluster) {
                        if (verticallySupported.contains(hashPos(sup.x, sup.y, sup.z)) && Math.abs(sup.y - b.y) <= 3) {
                            int dist = Math.abs(sup.x - b.x) + Math.abs(sup.z - b.z);
                            if (dist < minHorizDist) {
                                minHorizDist = dist;
                                nearestPillar = sup;
                            }
                        }
                    }

                    if (minHorizDist > maxCantileverDistance && minHorizDist != Integer.MAX_VALUE) {
                        String desc = "Excessive cantilever overhang at " + b + ": extends " + minHorizDist
                                + " blocks horizontally without vertical support (max allowed is " + maxCantileverDistance + ").";
                        List<String> fixes = Collections.singletonList("Build foundation column at x=" + b.x + ", z=" + b.z + " down to y=" + groundLevel);
                        issues.add(new StructuralIssue(IssueType.EXCESSIVE_CANTILEVER, desc, b, 7, fixes));

                        for (int y = groundLevel; y < b.y; y++) {
                            suggestedPillars.add("@offset " + b.x + " " + y + " " + b.z + " " + b.blockId);
                        }
                    }
                }
            }
        }

        boolean passed = issues.isEmpty();
        return new ValidationReport(passed, blocks.size(), issues, suggestedPillars);
    }

    private static final int[][] NEIGHBORS_6 = new int[][]{
            {1, 0, 0}, {-1, 0, 0},
            {0, 1, 0}, {0, -1, 0},
            {0, 0, 1}, {0, 0, -1}
    };

    private static long hashPos(int x, int y, int z) {
        return (((long) x & 0x3FFFFFF) << 38) | (((long) y & 0xFFF) << 26) | ((long) z & 0x3FFFFFF);
    }
}
