package dev.buildpali.ai.logic.mcp;

import com.google.gson.JsonObject;
import dev.buildpali.api.world.BlockPos3i;

import java.util.ArrayDeque;
import java.util.Collections;
import java.util.HashSet;
import java.util.Locale;
import java.util.Map;
import java.util.Queue;
import java.util.Set;

/**
 * Pre-application 3D-SVG structural integrity validator for {@link EditProposal} voxel assemblies.
 *
 * <p>Computes 3D connectivity (6-face adjacency), ground-contact anchoring, floating/isolated block counts,
 * bounding-box aspect proportions, and perimeter doorway clearance (`1x2` vertical opening) so the
 * LLM Critique-Refine loop receives actionable geometric feedback before blocks are committed.</p>
 */
public final class McpStructureIntegrityValidator {

    private static final int[][] FACE_OFFSETS = {
            {1, 0, 0}, {-1, 0, 0},
            {0, 1, 0}, {0, -1, 0},
            {0, 0, 1}, {0, 0, -1}
    };

    private McpStructureIntegrityValidator() {}

    /**
     * Validates an {@link EditProposal} using its minimum Y coordinate as the default ground plane.
     */
    public static IntegrityReport validate(EditProposal proposal) {
        if (proposal == null || proposal.getProposedBlocks() == null || proposal.getProposedBlocks().isEmpty()) {
            return new IntegrityReport(0, 0, 0, 0, 0, 0, 0, false, true);
        }
        int groundY = proposal.getMin() != null ? proposal.getMin().getY() : inferMinY(proposal.getProposedBlocks());
        return validate(proposal.getProposedBlocks(), groundY);
    }

    /**
     * Validates a proposed block map against an explicit {@code groundY} plane.
     */
    public static IntegrityReport validate(Map<BlockPos3i, String> proposedBlocks, int groundY) {
        if (proposedBlocks == null || proposedBlocks.isEmpty()) {
            return new IntegrityReport(0, 0, 0, 0, 0, 0, 0, false, true);
        }

        Set<BlockPos3i> solidPositions = new HashSet<BlockPos3i>();
        int minX = Integer.MAX_VALUE, minY = Integer.MAX_VALUE, minZ = Integer.MAX_VALUE;
        int maxX = Integer.MIN_VALUE, maxY = Integer.MIN_VALUE, maxZ = Integer.MIN_VALUE;

        for (Map.Entry<BlockPos3i, String> entry : proposedBlocks.entrySet()) {
            BlockPos3i pos = entry.getKey();
            String blockId = entry.getValue();
            if (pos == null || isAir(blockId)) {
                continue;
            }
            solidPositions.add(pos);
            if (pos.getX() < minX) minX = pos.getX();
            if (pos.getY() < minY) minY = pos.getY();
            if (pos.getZ() < minZ) minZ = pos.getZ();
            if (pos.getX() > maxX) maxX = pos.getX();
            if (pos.getY() > maxY) maxY = pos.getY();
            if (pos.getZ() > maxZ) maxZ = pos.getZ();
        }

        if (solidPositions.isEmpty()) {
            return new IntegrityReport(0, 0, 0, 0, 0, 0, 0, false, true);
        }

        int totalSolid = solidPositions.size();
        int spanX = maxX - minX + 1;
        int spanY = maxY - minY + 1;
        int spanZ = maxZ - minZ + 1;

        // 1. Flood-fill from all ground-contact blocks (y <= groundY)
        Set<BlockPos3i> groundedReachable = new HashSet<BlockPos3i>();
        Queue<BlockPos3i> queue = new ArrayDeque<BlockPos3i>();
        int baseAnchorCount = 0;

        for (BlockPos3i pos : solidPositions) {
            if (pos.getY() <= groundY) {
                baseAnchorCount++;
                groundedReachable.add(pos);
                queue.add(pos);
            }
        }

        while (!queue.isEmpty()) {
            BlockPos3i cur = queue.poll();
            for (int[] off : FACE_OFFSETS) {
                BlockPos3i next = BlockPos3i.of(cur.getX() + off[0], cur.getY() + off[1], cur.getZ() + off[2]);
                if (solidPositions.contains(next) && groundedReachable.add(next)) {
                    queue.add(next);
                }
            }
        }

        // 2. Count total 6-connected components across all solid blocks
        Set<BlockPos3i> visited = new HashSet<BlockPos3i>();
        int components = 0;
        for (BlockPos3i pos : solidPositions) {
            if (visited.add(pos)) {
                components++;
                Queue<BlockPos3i> compQueue = new ArrayDeque<BlockPos3i>();
                compQueue.add(pos);
                while (!compQueue.isEmpty()) {
                    BlockPos3i cur = compQueue.poll();
                    for (int[] off : FACE_OFFSETS) {
                        BlockPos3i next = BlockPos3i.of(cur.getX() + off[0], cur.getY() + off[1], cur.getZ() + off[2]);
                        if (solidPositions.contains(next) && visited.add(next)) {
                            compQueue.add(next);
                        }
                    }
                }
            }
        }

        int floatingBlocks = totalSolid - groundedReachable.size();
        boolean passableOpening = detectPerimeterOpening(solidPositions, minX, maxX, groundY, minZ, maxZ);

        return new IntegrityReport(
                totalSolid,
                baseAnchorCount,
                floatingBlocks,
                components,
                spanX,
                spanY,
                spanZ,
                passableOpening,
                false);
    }

    private static boolean detectPerimeterOpening(
            Set<BlockPos3i> solid, int minX, int maxX, int groundY, int minZ, int maxZ) {
        int doorY1 = groundY + 1;
        int doorY2 = groundY + 2;
        for (int x = minX; x <= maxX; x++) {
            if (isFramedOpening(solid, x, doorY1, doorY2, minZ, true)
                    || isFramedOpening(solid, x, doorY1, doorY2, maxZ, true)) {
                return true;
            }
        }
        for (int z = minZ; z <= maxZ; z++) {
            if (isFramedOpening(solid, minX, doorY1, doorY2, z, false)
                    || isFramedOpening(solid, maxX, doorY1, doorY2, z, false)) {
                return true;
            }
        }
        return false;
    }

    private static boolean isFramedOpening(
            Set<BlockPos3i> solid, int x, int y1, int y2, int z, boolean alongX) {
        if (solid.contains(BlockPos3i.of(x, y1, z)) || solid.contains(BlockPos3i.of(x, y2, z))) {
            return false;
        }
        BlockPos3i left = alongX ? BlockPos3i.of(x - 1, y1, z) : BlockPos3i.of(x, y1, z - 1);
        BlockPos3i right = alongX ? BlockPos3i.of(x + 1, y1, z) : BlockPos3i.of(x, y1, z + 1);
        return solid.contains(left) && solid.contains(right);
    }

    private static int inferMinY(Map<BlockPos3i, String> blocks) {
        int minY = Integer.MAX_VALUE;
        for (Map.Entry<BlockPos3i, String> e : blocks.entrySet()) {
            if (e.getKey() != null && !isAir(e.getValue()) && e.getKey().getY() < minY) {
                minY = e.getKey().getY();
            }
        }
        return minY == Integer.MAX_VALUE ? 0 : minY;
    }

    private static boolean isAir(String blockId) {
        if (blockId == null) return true;
        String norm = blockId.trim().toLowerCase(Locale.ROOT);
        int bracket = norm.indexOf('[');
        if (bracket > 0) {
            norm = norm.substring(0, bracket);
        }
        return norm.isEmpty()
                || "air".equals(norm)
                || "minecraft:air".equals(norm)
                || "minecraft:cave_air".equals(norm)
                || "minecraft:void_air".equals(norm);
    }

    public static final class IntegrityReport {
        private final int totalSolidBlocks;
        private final int groundedBlockCount;
        private final int floatingBlockCount;
        private final int connectedComponents;
        private final int spanX;
        private final int spanY;
        private final int spanZ;
        private final boolean hasPassableOpening;
        private final boolean airClearOnly;

        public IntegrityReport(
                int totalSolidBlocks,
                int groundedBlockCount,
                int floatingBlockCount,
                int connectedComponents,
                int spanX,
                int spanY,
                int spanZ,
                boolean hasPassableOpening,
                boolean airClearOnly) {
            this.totalSolidBlocks = totalSolidBlocks;
            this.groundedBlockCount = groundedBlockCount;
            this.floatingBlockCount = floatingBlockCount;
            this.connectedComponents = connectedComponents;
            this.spanX = spanX;
            this.spanY = spanY;
            this.spanZ = spanZ;
            this.hasPassableOpening = hasPassableOpening;
            this.airClearOnly = airClearOnly;
        }

        public int getTotalSolidBlocks() { return totalSolidBlocks; }
        public int getGroundedBlockCount() { return groundedBlockCount; }
        public int getFloatingBlockCount() { return floatingBlockCount; }
        public int getConnectedComponents() { return connectedComponents; }
        public int getSpanX() { return spanX; }
        public int getSpanY() { return spanY; }
        public int getSpanZ() { return spanZ; }
        public boolean hasPassableOpening() { return hasPassableOpening; }
        public boolean isAirClearOnly() { return airClearOnly; }

        public double getConnectivityRatio() {
            if (totalSolidBlocks <= 0) return 1.0;
            return (double) (totalSolidBlocks - floatingBlockCount) / (double) totalSolidBlocks;
        }

        public boolean isValid() {
            if (airClearOnly) return true;
            return totalSolidBlocks > 0 && groundedBlockCount > 0 && floatingBlockCount == 0;
        }

        public String toCritiquePrompt() {
            if (isValid()) {
                return "3D-SVG Integrity PASS: grounded=" + groundedBlockCount
                        + ", components=" + connectedComponents
                        + ", floating=0, bbox=" + spanX + "x" + spanY + "x" + spanZ + ".";
            }
            StringBuilder sb = new StringBuilder();
            sb.append("3D-SVG Integrity FAIL: ");
            if (groundedBlockCount == 0) {
                sb.append("No ground-contact anchor blocks found at base plane. ");
            }
            if (floatingBlockCount > 0) {
                sb.append(floatingBlockCount).append(" of ").append(totalSolidBlocks)
                        .append(" blocks are floating across ").append(connectedComponents)
                        .append(" disconnected component(s). ");
            }
            sb.append("Connect all limbs, wings, arches, or roof segments via face-adjacent support blocks.");
            return sb.toString();
        }

        public JsonObject toJson() {
            JsonObject obj = new JsonObject();
            obj.addProperty("valid", isValid());
            obj.addProperty("totalSolidBlocks", totalSolidBlocks);
            obj.addProperty("groundedBlockCount", groundedBlockCount);
            obj.addProperty("floatingBlockCount", floatingBlockCount);
            obj.addProperty("connectedComponents", connectedComponents);
            obj.addProperty("connectivityRatio", getConnectivityRatio());
            obj.addProperty("spanX", spanX);
            obj.addProperty("spanY", spanY);
            obj.addProperty("spanZ", spanZ);
            obj.addProperty("hasPassableOpening", hasPassableOpening);
            obj.addProperty("critique", toCritiquePrompt());
            return obj;
        }
    }
}
