package dev.buildpali.ai.logic.analysis;

import java.util.*;

/**
 * Analyzes architectural block palettes for color temperature, luminance contrast,
 * visual noise / texture entropy, and detects discordant or clashing blocks.
 */
public class PaletteHarmonyAnalyzer {

    public interface BlockSampler {
        String getBlockType(int x, int y, int z);
    }

    public enum ColorTemperature {
        WARM,
        COOL,
        NEUTRAL
    }

    public static class HarmonyReport {
        private final int totalSampledBlocks;
        private final Map<String, Integer> blockFrequencies;
        private final ColorTemperature dominantTemperature;
        private final double temperatureScore; // -1.0 (cool) to +1.0 (warm)
        private final double averageLuminance; // 0.0 to 1.0
        private final double luminanceContrast; // std dev
        private final double visualNoiseScore; // 0.0 to 1.0
        private final List<String> clashingBlocks;
        private final List<String> suggestions;

        public HarmonyReport(int totalSampledBlocks,
                             Map<String, Integer> blockFrequencies,
                             ColorTemperature dominantTemperature,
                             double temperatureScore,
                             double averageLuminance,
                             double luminanceContrast,
                             double visualNoiseScore,
                             List<String> clashingBlocks,
                             List<String> suggestions) {
            this.totalSampledBlocks = totalSampledBlocks;
            this.blockFrequencies = Collections.unmodifiableMap(new HashMap<String, Integer>(blockFrequencies));
            this.dominantTemperature = dominantTemperature;
            this.temperatureScore = temperatureScore;
            this.averageLuminance = averageLuminance;
            this.luminanceContrast = luminanceContrast;
            this.visualNoiseScore = visualNoiseScore;
            this.clashingBlocks = Collections.unmodifiableList(new ArrayList<String>(clashingBlocks));
            this.suggestions = Collections.unmodifiableList(new ArrayList<String>(suggestions));
        }

        public int getTotalSampledBlocks() { return totalSampledBlocks; }
        public Map<String, Integer> getBlockFrequencies() { return blockFrequencies; }
        public ColorTemperature getDominantTemperature() { return dominantTemperature; }
        public double getTemperatureScore() { return temperatureScore; }
        public double getAverageLuminance() { return averageLuminance; }
        public double getLuminanceContrast() { return luminanceContrast; }
        public double getVisualNoiseScore() { return visualNoiseScore; }
        public List<String> getClashingBlocks() { return clashingBlocks; }
        public List<String> getSuggestions() { return suggestions; }

        public String formatSummary() {
            StringBuilder sb = new StringBuilder();
            sb.append("Block Palette Harmony & Colorimetric Report:\n");
            sb.append("  • Total Blocks Sampled: ").append(totalSampledBlocks).append('\n');
            sb.append(String.format(Locale.ROOT, "  • Dominant Tone: %s (Score: %+.2f)\n", dominantTemperature.name(), temperatureScore));
            sb.append(String.format(Locale.ROOT, "  • Luminance Balance: Mean %.2f, Contrast Dev %.2f\n", averageLuminance, luminanceContrast));
            sb.append(String.format(Locale.ROOT, "  • Visual Texture Noise: %.2f (%s)\n",
                    visualNoiseScore, visualNoiseScore > 0.6 ? "Noisy/Dithered" : (visualNoiseScore < 0.2 ? "Flat/Uniform" : "Harmonious")));
            sb.append("  • Clashing/Discordant Outliers: ").append(clashingBlocks.isEmpty() ? "None (Harmonious)" : clashingBlocks.toString()).append('\n');
            sb.append("  • Curatorial Advice: ").append(suggestions.isEmpty() ? "Palette composition is optimal." : suggestions.get(0));
            return sb.toString().trim();
        }
    }

    private static class BlockMetrics {
        final double temp; // -1.0 to 1.0
        final double lum;  // 0.0 to 1.0

        BlockMetrics(double temp, double lum) {
            this.temp = temp;
            this.lum = lum;
        }
    }

    private static final Map<String, BlockMetrics> BLOCK_METRICS = new HashMap<String, BlockMetrics>();

    static {
        // Warm tones
        BLOCK_METRICS.put("oak_planks", new BlockMetrics(0.6, 0.65));
        BLOCK_METRICS.put("oak_log", new BlockMetrics(0.5, 0.45));
        BLOCK_METRICS.put("oak_wood", new BlockMetrics(0.5, 0.45));
        BLOCK_METRICS.put("acacia_planks", new BlockMetrics(0.9, 0.60));
        BLOCK_METRICS.put("mangrove_planks", new BlockMetrics(0.8, 0.45));
        BLOCK_METRICS.put("cherry_planks", new BlockMetrics(0.7, 0.75));
        BLOCK_METRICS.put("bricks", new BlockMetrics(0.7, 0.50));
        BLOCK_METRICS.put("terracotta", new BlockMetrics(0.6, 0.55));
        BLOCK_METRICS.put("orange_terracotta", new BlockMetrics(0.9, 0.50));
        BLOCK_METRICS.put("yellow_terracotta", new BlockMetrics(0.8, 0.60));
        BLOCK_METRICS.put("sandstone", new BlockMetrics(0.7, 0.80));
        BLOCK_METRICS.put("smooth_sandstone", new BlockMetrics(0.7, 0.82));
        BLOCK_METRICS.put("red_sandstone", new BlockMetrics(0.9, 0.55));
        BLOCK_METRICS.put("gold_block", new BlockMetrics(0.85, 0.85));
        BLOCK_METRICS.put("glowstone", new BlockMetrics(0.8, 0.90));
        BLOCK_METRICS.put("torch", new BlockMetrics(0.7, 0.90));
        BLOCK_METRICS.put("lantern", new BlockMetrics(0.75, 0.85));
        BLOCK_METRICS.put("copper_block", new BlockMetrics(0.8, 0.55));

        // Cool tones
        BLOCK_METRICS.put("prismarine", new BlockMetrics(-0.8, 0.60));
        BLOCK_METRICS.put("dark_prismarine", new BlockMetrics(-0.9, 0.35));
        BLOCK_METRICS.put("sea_lantern", new BlockMetrics(-0.7, 0.95));
        BLOCK_METRICS.put("warped_planks", new BlockMetrics(-0.85, 0.50));
        BLOCK_METRICS.put("packed_ice", new BlockMetrics(-0.9, 0.80));
        BLOCK_METRICS.put("blue_ice", new BlockMetrics(-0.95, 0.85));
        BLOCK_METRICS.put("ice", new BlockMetrics(-0.8, 0.75));
        BLOCK_METRICS.put("cyan_terracotta", new BlockMetrics(-0.6, 0.40));
        BLOCK_METRICS.put("blue_wool", new BlockMetrics(-0.9, 0.35));
        BLOCK_METRICS.put("lapis_block", new BlockMetrics(-0.85, 0.30));
        BLOCK_METRICS.put("oxidized_copper", new BlockMetrics(-0.75, 0.60));
        BLOCK_METRICS.put("weathered_copper", new BlockMetrics(-0.50, 0.55));

        // Neutrals
        BLOCK_METRICS.put("stone", new BlockMetrics(0.0, 0.50));
        BLOCK_METRICS.put("cobblestone", new BlockMetrics(0.0, 0.45));
        BLOCK_METRICS.put("stone_bricks", new BlockMetrics(0.0, 0.50));
        BLOCK_METRICS.put("andesite", new BlockMetrics(0.0, 0.52));
        BLOCK_METRICS.put("polished_andesite", new BlockMetrics(0.0, 0.55));
        BLOCK_METRICS.put("diorite", new BlockMetrics(0.0, 0.75));
        BLOCK_METRICS.put("calcite", new BlockMetrics(0.1, 0.88));
        BLOCK_METRICS.put("white_concrete", new BlockMetrics(0.0, 0.95));
        BLOCK_METRICS.put("quartz_block", new BlockMetrics(0.1, 0.92));
        BLOCK_METRICS.put("deepslate", new BlockMetrics(-0.1, 0.25));
        BLOCK_METRICS.put("cobbled_deepslate", new BlockMetrics(-0.1, 0.22));
        BLOCK_METRICS.put("deepslate_bricks", new BlockMetrics(-0.1, 0.24));
        BLOCK_METRICS.put("blackstone", new BlockMetrics(-0.05, 0.18));
        BLOCK_METRICS.put("polished_blackstone", new BlockMetrics(-0.05, 0.20));
        BLOCK_METRICS.put("obsidian", new BlockMetrics(-0.2, 0.10));
        BLOCK_METRICS.put("gray_concrete", new BlockMetrics(0.0, 0.35));
        BLOCK_METRICS.put("light_gray_concrete", new BlockMetrics(0.0, 0.60));
    }

    private static BlockMetrics getMetrics(String blockType) {
        String clean = blockType.toLowerCase(Locale.ROOT).replace("minecraft:", "");
        BlockMetrics m = BLOCK_METRICS.get(clean);
        if (m != null) {
            return m;
        }
        if (clean.contains("dark_oak") || clean.contains("spruce")) {
            return new BlockMetrics(0.4, 0.35);
        } else if (clean.contains("birch")) {
            return new BlockMetrics(0.3, 0.78);
        } else if (clean.contains("nether") || clean.contains("crimson")) {
            return new BlockMetrics(0.8, 0.30);
        } else if (clean.contains("deepslate") || clean.contains("blackstone") || clean.contains("basalt")) {
            return new BlockMetrics(-0.1, 0.22);
        } else if (clean.contains("copper")) {
            return new BlockMetrics(0.6, 0.55);
        } else if (clean.contains("sand") || clean.contains("wood") || clean.contains("log") || clean.contains("planks")) {
            return new BlockMetrics(0.5, 0.60);
        } else if (clean.contains("prismarine") || clean.contains("ice") || clean.contains("water") || clean.contains("warped")) {
            return new BlockMetrics(-0.7, 0.50);
        } else if (clean.contains("glass") || clean.contains("quartz") || clean.contains("calcite") || clean.contains("white")) {
            return new BlockMetrics(0.0, 0.85);
        }
        return new BlockMetrics(0.0, 0.50);
    }

    public static long pack(int x, int y, int z) {
        return (((long) x & 0x3FFFFFF) << 38) | (((long) y & 0xFFF) << 26) | ((long) z & 0x3FFFFFF);
    }

    public HarmonyReport analyze(final Map<Long, String> voxels,
                                 int minX, int minY, int minZ,
                                 int maxX, int maxY, int maxZ) {
        return analyze(new BlockSampler() {
            @Override
            public String getBlockType(int x, int y, int z) {
                return voxels.get(pack(x, y, z));
            }
        }, minX, minY, minZ, maxX, maxY, maxZ);
    }

    public HarmonyReport analyze(BlockSampler sampler,
                                 int minX, int minY, int minZ,
                                 int maxX, int maxY, int maxZ) {
        if (minX > maxX) { int t = minX; minX = maxX; maxX = t; }
        if (minY > maxY) { int t = minY; minY = maxY; maxY = t; }
        if (minZ > maxZ) { int t = minZ; minZ = maxZ; maxZ = t; }

        Map<String, Integer> freqMap = new HashMap<String, Integer>();
        int totalNonAir = 0;
        double sumTemp = 0.0;
        double sumLum = 0.0;
        List<Double> lumValues = new ArrayList<Double>();

        int transitionCount = 0;
        int checkedPairs = 0;

        for (int y = minY; y <= maxY; y++) {
            for (int z = minZ; z <= maxZ; z++) {
                for (int x = minX; x <= maxX; x++) {
                    String block = sampler.getBlockType(x, y, z);
                    if (block == null || block.equalsIgnoreCase("air") || block.equalsIgnoreCase("cave_air") || block.equalsIgnoreCase("minecraft:air")) {
                        continue;
                    }
                    String clean = block.toLowerCase(Locale.ROOT).replace("minecraft:", "");
                    Integer count = freqMap.get(clean);
                    freqMap.put(clean, count == null ? 1 : count + 1);
                    totalNonAir++;

                    BlockMetrics bm = getMetrics(clean);
                    sumTemp += bm.temp;
                    sumLum += bm.lum;
                    lumValues.add(bm.lum);

                    if (x < maxX) {
                        String neighbor = sampler.getBlockType(x + 1, y, z);
                        if (neighbor != null && !neighbor.equalsIgnoreCase("air") && !neighbor.equalsIgnoreCase("cave_air") && !neighbor.equalsIgnoreCase("minecraft:air")) {
                            checkedPairs++;
                            String nClean = neighbor.toLowerCase(Locale.ROOT).replace("minecraft:", "");
                            if (!nClean.equals(clean)) {
                                transitionCount++;
                            }
                        }
                    }
                }
            }
        }

        if (totalNonAir == 0) {
            return new HarmonyReport(0, freqMap, ColorTemperature.NEUTRAL, 0.0, 0.0, 0.0, 0.0,
                    Collections.<String>emptyList(), Collections.singletonList("Sampled region contains only air blocks."));
        }

        double avgTemp = sumTemp / totalNonAir;
        double avgLum = sumLum / totalNonAir;

        double varianceSum = 0.0;
        for (Double l : lumValues) {
            double diff = l.doubleValue() - avgLum;
            varianceSum += diff * diff;
        }
        double lumContrast = Math.sqrt(varianceSum / totalNonAir);
        double visualNoiseScore = checkedPairs > 0 ? (double) transitionCount / checkedPairs : 0.0;

        ColorTemperature dominantTemp;
        if (avgTemp > 0.20) {
            dominantTemp = ColorTemperature.WARM;
        } else if (avgTemp < -0.20) {
            dominantTemp = ColorTemperature.COOL;
        } else {
            dominantTemp = ColorTemperature.NEUTRAL;
        }

        List<String> clashing = new ArrayList<String>();
        List<String> suggestions = new ArrayList<String>();

        for (Map.Entry<String, Integer> entry : freqMap.entrySet()) {
            String bName = entry.getKey();
            int count = entry.getValue();
            double ratio = (double) count / totalNonAir;
            BlockMetrics bm = getMetrics(bName);

            if (ratio < 0.03 && Math.abs(bm.temp - avgTemp) > 0.85) {
                clashing.add(bName + String.format(Locale.ROOT, " (ratio: %.1f%%, temp delta: %.2f)", ratio * 100, Math.abs(bm.temp - avgTemp)));
            }

            if (bName.contains("sponge") || bName.contains("slime_block") || bName.contains("bedrock")) {
                if (!clashing.contains(bName)) {
                    clashing.add(bName + " (utility material)");
                }
            }
        }

        if (visualNoiseScore > 0.65) {
            suggestions.add(String.format(Locale.ROOT, "High texture noise (%.2f): block transitions are overly chaotic. Consolidate into cohesive surface bands.", visualNoiseScore));
        } else if (visualNoiseScore < 0.15 && freqMap.size() > 1) {
            suggestions.add(String.format(Locale.ROOT, "Low visual texture (%.2f): surfaces appear flat. Introduce secondary accent blocks for depth.", visualNoiseScore));
        }

        if (lumContrast > 0.35) {
            suggestions.add(String.format(Locale.ROOT, "Extreme luminance contrast (%.2f): high contrast light/dark edges can cause visual strain.", lumContrast));
        }

        if (!clashing.isEmpty()) {
            suggestions.add(String.format(Locale.ROOT, "Identified %d discordant block types. Consider harmonizing with neutral transitions.", clashing.size()));
        }

        if (suggestions.isEmpty()) {
            suggestions.add("Palette is coherent, well-tempered, and aesthetically balanced.");
        }

        return new HarmonyReport(
                totalNonAir,
                freqMap,
                dominantTemp,
                avgTemp,
                avgLum,
                lumContrast,
                visualNoiseScore,
                clashing,
                suggestions
        );
    }
}
