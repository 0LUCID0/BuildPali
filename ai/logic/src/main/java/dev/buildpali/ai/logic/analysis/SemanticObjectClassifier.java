package dev.buildpali.ai.logic.analysis;

import dev.buildpali.api.clipboard.ClipboardBlockEntry;
import dev.buildpali.api.object.VoxelObject;
import dev.buildpali.api.object.VoxelObjectType;
import dev.buildpali.api.world.BlockPos3i;

import java.util.*;

/**
 * High-level AI Semantic Object Classifier.
 * Inspects a VoxelObject's block distribution, bounding aspect ratios, and spatial patterns
 * to classify it into its semantic VoxelObjectType with confidence scoring.
 */
public final class SemanticObjectClassifier {

    public static class ClassificationResult {
        private final VoxelObjectType type;
        private final double confidence;
        private final String reasoning;
        private final Map<String, Object> attributes;

        public ClassificationResult(VoxelObjectType type, double confidence, String reasoning, Map<String, Object> attributes) {
            this.type = type;
            this.confidence = confidence;
            this.reasoning = reasoning;
            this.attributes = attributes;
        }

        public VoxelObjectType getType() { return type; }
        public double getConfidence() { return confidence; }
        public String getReasoning() { return reasoning; }
        public Map<String, Object> getAttributes() { return attributes; }

        @Override
        public String toString() {
            return String.format(Locale.ROOT, "%s (%.0f%% confidence) - %s", type.getDisplayName(), confidence * 100, reasoning);
        }
    }

    private SemanticObjectClassifier() {}

    /**
     * Classifies a VoxelObject into its semantic type.
     */
    public static ClassificationResult classify(VoxelObject obj) {
        if (obj == null || obj.blocks().isEmpty()) {
            return new ClassificationResult(VoxelObjectType.UNKNOWN, 0.0, "Empty voxel object", Collections.emptyMap());
        }

        Map<BlockPos3i, ClipboardBlockEntry> blocks = obj.blocks();
        int total = blocks.size();

        int logCount = 0;
        int leafCount = 0;
        int redstoneCount = 0;
        int buildBlockCount = 0;
        int naturalGroundCount = 0;
        int pathBlockCount = 0;

        int minX = Integer.MAX_VALUE, minY = Integer.MAX_VALUE, minZ = Integer.MAX_VALUE;
        int maxX = Integer.MIN_VALUE, maxY = Integer.MIN_VALUE, maxZ = Integer.MIN_VALUE;

        for (Map.Entry<BlockPos3i, ClipboardBlockEntry> entry : blocks.entrySet()) {
            BlockPos3i pos = entry.getKey();
            int x = pos.getX(), y = pos.getY(), z = pos.getZ();
            if (x < minX) minX = x; if (y < minY) minY = y; if (z < minZ) minZ = z;
            if (x > maxX) maxX = x; if (y > maxY) maxY = y; if (z > maxZ) maxZ = z;

            String id = entry.getValue().block().getId().toLowerCase(Locale.ROOT);

            if (id.contains("log") || id.contains("wood") || id.contains("stem")) {
                logCount++;
            } else if (id.contains("leaves") || id.contains("wart_block") || id.contains("shroomlight")) {
                leafCount++;
            } else if (id.contains("redstone") || id.contains("repeater") || id.contains("comparator") ||
                       id.contains("piston") || id.contains("observer") || id.contains("hopper") || id.contains("dropper")) {
                redstoneCount++;
            } else if (id.contains("brick") || id.contains("planks") || id.contains("concrete") ||
                       id.contains("glass") || id.contains("door") || id.contains("stairs") || id.contains("slab") || id.contains("wall")) {
                buildBlockCount++;
            } else if (id.contains("grass_block") || id.contains("dirt") || id.contains("stone") || id.contains("sand") || id.contains("gravel")) {
                naturalGroundCount++;
            } else if (id.contains("path") || id.contains("cobblestone") || id.contains("gravel")) {
                pathBlockCount++;
            }
        }

        int widthX = Math.max(1, maxX - minX + 1);
        int heightY = Math.max(1, maxY - minY + 1);
        int widthZ = Math.max(1, maxZ - minZ + 1);
        double volume = widthX * (double) heightY * widthZ;
        double density = total / volume;

        Map<String, Object> attrs = new LinkedHashMap<>();
        attrs.put("totalBlocks", total);
        attrs.put("dimensions", widthX + "x" + heightY + "x" + widthZ);
        attrs.put("density", String.format(Locale.ROOT, "%.2f", density));

        // Rule 1: Redstone contraption
        if (redstoneCount > 0 && (redstoneCount / (double) total) > 0.15) {
            return new ClassificationResult(VoxelObjectType.REDSTONE_CIRCUIT, 0.95,
                    "High density of redstone components (" + redstoneCount + " blocks)", attrs);
        }

        // Rule 2: Tree / Vegetation (Leaves present or vertical trunk with leaves)
        if (leafCount > 0 && (leafCount + logCount) / (double) total > 0.50) {
            double confidence = Math.min(0.98, 0.70 + (leafCount / (double) total) * 0.3);
            return new ClassificationResult(VoxelObjectType.TREE, confidence,
                    "Dominant foliage & trunk structure (" + leafCount + " leaves, " + logCount + " logs)", attrs);
        }

        // Rule 3: Small decoration prop
        if (total <= 35 && heightY <= 5 && (widthX <= 3 && widthZ <= 3)) {
            return new ClassificationResult(VoxelObjectType.DECORATION, 0.85,
                    "Small compact prop / furniture footprint (" + total + " blocks)", attrs);
        }

        // Rule 4: Pathway / Road (Flat vertical height, elongated horizontal span)
        if (heightY <= 2 && (widthX >= 8 || widthZ >= 8) && (pathBlockCount + naturalGroundCount) / (double) total > 0.70) {
            return new ClassificationResult(VoxelObjectType.ROAD_PATH, 0.88,
                    "Elongated flat horizontal surface (" + widthX + "x" + widthZ + ", Y=" + heightY + ")", attrs);
        }

        // Rule 5: Architectural Building
        if (buildBlockCount > 0 && (buildBlockCount / (double) total > 0.35 || total > 80)) {
            double confidence = Math.min(0.96, 0.65 + (buildBlockCount / (double) total) * 0.35);
            return new ClassificationResult(VoxelObjectType.BUILDING, confidence,
                    "Engineered structure with walls/slabs/stairs (" + buildBlockCount + " architectural blocks)", attrs);
        }

        // Rule 6: Terrain feature
        if (naturalGroundCount / (double) total > 0.75) {
            return new ClassificationResult(VoxelObjectType.TERRAIN_FEATURE, 0.82,
                    "Natural terrain mass (" + naturalGroundCount + " ground blocks)", attrs);
        }

        return new ClassificationResult(VoxelObjectType.BUILDING, 0.50,
                "Generic voxel cluster defaulted to structural assembly", attrs);
    }

    /**
     * Classifies and updates a VoxelObject in-place with its semantic type.
     */
    public static VoxelObject enrich(VoxelObject obj) {
        ClassificationResult result = classify(obj);
        return obj.withObjectType(result.getType());
    }
}
