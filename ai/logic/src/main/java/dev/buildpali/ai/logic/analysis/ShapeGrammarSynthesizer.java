package dev.buildpali.ai.logic.analysis;

import dev.buildpali.api.clipboard.ClipboardBlockEntry;
import dev.buildpali.api.object.ProceduralRecipe;
import dev.buildpali.api.object.VoxelObject;
import dev.buildpali.api.world.BlockPos3i;

import java.util.*;

/**
 * Synthesizes procedural shape grammar rules from a VoxelObject.
 * Extracts periodic module intervals, symmetry constraints, and procedural expansion recipes.
 */
public final class ShapeGrammarSynthesizer {

    public static class GrammarRecipe implements ProceduralRecipe.ShapeGrammarRecipe {
        private final String ruleType;
        private final int periodX;
        private final int periodZ;
        private final int repeatCountX;
        private final int repeatCountZ;
        private final double confidence;
        private final String summary;

        public GrammarRecipe(String ruleType, int periodX, int periodZ, int repeatCountX, int repeatCountZ, double confidence, String summary) {
            this.ruleType = ruleType;
            this.periodX = periodX;
            this.periodZ = periodZ;
            this.repeatCountX = repeatCountX;
            this.repeatCountZ = repeatCountZ;
            this.confidence = confidence;
            this.summary = summary;
        }

        @Override public String id() { return "grammar_" + ruleType.toLowerCase(); }
        @Override public String ruleType() { return ruleType; }
        @Override public double confidence() { return confidence; }

        @Override
        public Map<String, String> parameters() {
            Map<String, String> map = new LinkedHashMap<>();
            map.put("ruleType", ruleType);
            map.put("periodX", String.valueOf(periodX));
            map.put("periodZ", String.valueOf(periodZ));
            map.put("repeatCountX", String.valueOf(repeatCountX));
            map.put("repeatCountZ", String.valueOf(repeatCountZ));
            return map;
        }

        @Override
        public String toSummaryString() {
            return summary;
        }

        @Override public int getPeriodX() { return periodX; }
        @Override public int getPeriodZ() { return periodZ; }
        @Override public int getRepeatCountX() { return repeatCountX; }
        @Override public int getRepeatCountZ() { return repeatCountZ; }

        @Override
        public ShapeGrammarRecipe withRepeatCount(int newRepeatX, int newRepeatZ) {
            String newSummary = String.format(Locale.ROOT, "%s(periodX=%d, periodZ=%d, repX=%d, repZ=%d, conf=%.0f%%)",
                    ruleType, periodX, periodZ, newRepeatX, newRepeatZ, confidence * 100);
            return new GrammarRecipe(ruleType, periodX, periodZ, newRepeatX, newRepeatZ, confidence, newSummary);
        }
    }

    private ShapeGrammarSynthesizer() {}

    /**
     * Reverse-engineers and synthesizes structural shape grammar from a VoxelObject.
     */
    public static GrammarRecipe synthesize(VoxelObject obj) {
        if (obj == null || obj.blocks().isEmpty()) {
            return new GrammarRecipe("Singular", 0, 0, 1, 1, 0.0, "Empty grammar");
        }

        Map<BlockPos3i, ClipboardBlockEntry> blocks = obj.blocks();

        // 1. Calculate bounding box
        int minX = Integer.MAX_VALUE, maxX = Integer.MIN_VALUE;
        int minZ = Integer.MAX_VALUE, maxZ = Integer.MIN_VALUE;

        for (BlockPos3i p : blocks.keySet()) {
            if (p.getX() < minX) minX = p.getX();
            if (p.getX() > maxX) maxX = p.getX();
            if (p.getZ() < minZ) minZ = p.getZ();
            if (p.getZ() > maxZ) maxZ = p.getZ();
        }

        int spanX = Math.max(1, maxX - minX + 1);
        int spanZ = Math.max(1, maxZ - minZ + 1);

        // 2. Auto-correlation for X-axis period detection
        int bestPeriodX = findPeriodAlongAxis(blocks, minX, maxX, true);
        int bestPeriodZ = findPeriodAlongAxis(blocks, minZ, maxZ, false);

        int repeatsX = bestPeriodX > 0 ? (spanX / bestPeriodX) : 1;
        int repeatsZ = bestPeriodZ > 0 ? (spanZ / bestPeriodZ) : 1;

        String ruleType;
        double confidence;
        String summary;

        if (repeatsX >= 2 && repeatsZ >= 2) {
            ruleType = "GridModule-" + bestPeriodX + "x" + bestPeriodZ;
            confidence = 0.92;
            summary = String.format(Locale.ROOT, "2D Grid Module (%dx%d, repeats %dx%d)", bestPeriodX, bestPeriodZ, repeatsX, repeatsZ);
        } else if (repeatsX >= 2) {
            ruleType = "LinearWall-X" + bestPeriodX;
            confidence = 0.88;
            summary = String.format(Locale.ROOT, "Linear X-Axis Wall Module (period=%d, repeats=%d)", bestPeriodX, repeatsX);
        } else if (repeatsZ >= 2) {
            ruleType = "LinearWall-Z" + bestPeriodZ;
            confidence = 0.88;
            summary = String.format(Locale.ROOT, "Linear Z-Axis Wall Module (period=%d, repeats=%d)", bestPeriodZ, repeatsZ);
        } else {
            ruleType = "UniqueStructure";
            confidence = 0.65;
            summary = String.format(Locale.ROOT, "Unique Non-Repeating Structure (%dx%d)", spanX, spanZ);
        }

        return new GrammarRecipe(ruleType, bestPeriodX, bestPeriodZ, repeatsX, repeatsZ, confidence, summary);
    }

    private static int findPeriodAlongAxis(Map<BlockPos3i, ClipboardBlockEntry> blocks, int minCoord, int maxCoord, boolean isX) {
        int span = maxCoord - minCoord + 1;
        if (span < 6) return 0; // Too short to detect meaningful repeating modules

        // Check common architectural module step sizes (from 2 to 16)
        int bestPeriod = 0;
        double bestMatchRate = 0.0;

        for (int p = 2; p <= Math.min(16, span / 2); p++) {
            int matchCount = 0;
            int totalChecked = 0;

            for (Map.Entry<BlockPos3i, ClipboardBlockEntry> entry : blocks.entrySet()) {
                BlockPos3i pos = entry.getKey();
                int coord = isX ? pos.getX() : pos.getZ();

                if (coord + p <= maxCoord) {
                    BlockPos3i target = isX
                            ? new BlockPos3i(pos.getX() + p, pos.getY(), pos.getZ())
                            : new BlockPos3i(pos.getX(), pos.getY(), pos.getZ() + p);

                    ClipboardBlockEntry neighbor = blocks.get(target);
                    totalChecked++;
                    if (neighbor != null && neighbor.block().getId().equals(entry.getValue().block().getId())) {
                        matchCount++;
                    }
                }
            }

            if (totalChecked > 10) {
                double matchRate = matchCount / (double) totalChecked;
                if (matchRate >= 0.70 && matchRate > bestMatchRate) {
                    bestMatchRate = matchRate;
                    bestPeriod = p;
                }
            }
        }

        return bestPeriod;
    }
}
