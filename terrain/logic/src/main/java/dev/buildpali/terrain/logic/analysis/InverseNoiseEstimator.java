package dev.buildpali.terrain.logic.analysis;

import dev.buildpali.api.object.ProceduralRecipe;
import dev.buildpali.api.world.BlockPos3i;

import java.util.*;

/**
 * Guesses the noise settings behind an existing terrain surface so the same kind of terrain can be generated again.
 *
 * Analyzes a voxel heightfield or 3D terrain surface and estimates the underlying
 * procedural noise parameters (Frequency, Amplitude, Octaves, Roughness, and Noise Type).
 */
public final class InverseNoiseEstimator {

    public static class NoiseProfile implements ProceduralRecipe.NoiseTerrainRecipe {
        private final String noiseType;
        private final double frequency;
        private final double amplitude;
        private final int octaves;
        private final double roughness;
        private final double confidence;

        public NoiseProfile(String noiseType, double frequency, double amplitude, int octaves, double roughness, double confidence) {
            this.noiseType = noiseType;
            this.frequency = frequency;
            this.amplitude = amplitude;
            this.octaves = octaves;
            this.roughness = roughness;
            this.confidence = confidence;
        }

        @Override public String id() { return "noise_" + noiseType.toLowerCase(); }
        @Override public String ruleType() { return "ProceduralNoise-" + noiseType; }
        @Override public double confidence() { return confidence; }

        @Override
        public Map<String, String> parameters() {
            Map<String, String> map = new LinkedHashMap<>();
            map.put("noiseType", noiseType);
            map.put("frequency", String.format(Locale.ROOT, "%.4f", frequency));
            map.put("amplitude", String.format(Locale.ROOT, "%.2f", amplitude));
            map.put("octaves", String.valueOf(octaves));
            map.put("roughness", String.format(Locale.ROOT, "%.3f", roughness));
            return map;
        }

        @Override
        public String toSummaryString() {
            return String.format(Locale.ROOT, "%s(freq=%.4f, amp=%.1f, octaves=%d, rough=%.2f, conf=%.0f%%)",
                    noiseType, frequency, amplitude, octaves, roughness, confidence * 100);
        }

        public String getNoiseType() { return noiseType; }
        public double getFrequency() { return frequency; }
        public double getAmplitude() { return amplitude; }
        public int getOctaves() { return octaves; }
        public double getRoughness() { return roughness; }
    }

    private InverseNoiseEstimator() {}

    /**
     * Inverts and estimates the procedural noise parameters from a set of 3D block positions.
     */
    public static NoiseProfile estimate(Collection<BlockPos3i> positions) {
        if (positions == null || positions.isEmpty()) {
            return new NoiseProfile("Perlin", 0.02, 16.0, 3, 0.5, 0.0);
        }

        // 1. Build a 2D heightmap from top-most block coordinates
        Map<Long, Integer> topYMap = new HashMap<>();
        for (BlockPos3i p : positions) {
            long xz = (((long) p.getX()) << 32) | (p.getZ() & 0xFFFFFFFFL);
            Integer current = topYMap.get(xz);
            if (current == null || p.getY() > current) {
                topYMap.put(xz, p.getY());
            }
        }

        if (topYMap.size() < 4) {
            return new NoiseProfile("Perlin", 0.02, 10.0, 2, 0.5, 0.3);
        }

        // 2. Statistical Amplitude and Roughness
        int minY = Integer.MAX_VALUE;
        int maxY = Integer.MIN_VALUE;
        double sumY = 0;

        for (int y : topYMap.values()) {
            if (y < minY) minY = y;
            if (y > maxY) maxY = y;
            sumY += y;
        }

        double heightRange = Math.max(1.0, maxY - minY);
        double amplitude = heightRange / 2.0;
        double meanY = sumY / topYMap.size();

        // 3. Gradient and Frequency Estimation
        double gradientSum = 0;
        int gradientCount = 0;
        double varianceSum = 0;

        for (Map.Entry<Long, Integer> entry : topYMap.entrySet()) {
            long key = entry.getKey();
            int x = (int) (key >> 32);
            int z = (int) key;
            int y = entry.getValue();

            varianceSum += (y - meanY) * (y - meanY);

            // Check adjacent cell in X
            long xNeighbor = (((long) (x + 1)) << 32) | (z & 0xFFFFFFFFL);
            Integer yX = topYMap.get(xNeighbor);
            if (yX != null) {
                gradientSum += Math.abs(yX - y);
                gradientCount++;
            }

            // Check adjacent cell in Z
            long zNeighbor = (((long) x) << 32) | ((z + 1) & 0xFFFFFFFFL);
            Integer yZ = topYMap.get(zNeighbor);
            if (yZ != null) {
                gradientSum += Math.abs(yZ - y);
                gradientCount++;
            }
        }

        double stdDev = Math.sqrt(varianceSum / topYMap.size());
        double avgGradient = gradientCount > 0 ? (gradientSum / gradientCount) : 1.0;

        // Estimated frequency: related to rate of height change relative to amplitude
        double estimatedFreq = Math.min(0.2, Math.max(0.005, (avgGradient / (Math.PI * Math.max(2.0, amplitude)))));

        // Estimated octaves and roughness
        double roughness = Math.min(1.0, Math.max(0.1, avgGradient / Math.max(1.0, stdDev)));
        int estimatedOctaves = Math.max(1, Math.min(6, (int) Math.round(roughness * 5.0) + 1));

        // Noise classification: cellular/voronoi typically exhibits high step gradients
        String noiseType = (avgGradient > 4.0 && roughness > 0.7) ? "Voronoi" : "Perlin";
        double confidence = Math.min(0.95, Math.max(0.50, topYMap.size() / 500.0));

        return new NoiseProfile(noiseType, estimatedFreq, amplitude, estimatedOctaves, roughness, confidence);
    }
}
