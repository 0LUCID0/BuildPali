package dev.buildpali.ai.logic.analysis.evaluation;

import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * 리소스팩별 블록 색 변동 폭을 계산합니다.
 * 입력 색상은 0xRRGGBB 형식의 정수값을 사용합니다.
 */
public final class ResourcePackColorVarianceDetector {

    public static final class ColorVariance {
        private final String blockId;
        private final double averageDistance;
        private final int sampleCount;

        public ColorVariance(String blockId, double averageDistance, int sampleCount) {
            this.blockId = blockId;
            this.averageDistance = averageDistance;
            this.sampleCount = sampleCount;
        }

        public String getBlockId() {
            return blockId;
        }

        public double getAverageDistance() {
            return averageDistance;
        }

        public int getSampleCount() {
            return sampleCount;
        }

        public boolean isHighVariance() {
            return averageDistance >= 30.0;
        }
    }

    /**
     * @param packColors packName -> (blockId -> 0xRRGGBB)
     */
    public Map<String, ColorVariance> detectVariance(Map<String, Map<String, Integer>> packColors) {
        if (packColors == null || packColors.isEmpty()) {
            return Collections.emptyMap();
        }

        Map<String, Map<String, Integer>> byBlock = transpose(packColors);
        Map<String, ColorVariance> result = new LinkedHashMap<>();

        for (Map.Entry<String, Map<String, Integer>> entry : byBlock.entrySet()) {
            String blockId = entry.getKey();
            Map<String, Integer> colorsByPack = entry.getValue();
            double avgDistance = averagePairwiseDistance(colorsByPack);
            result.put(blockId, new ColorVariance(blockId, avgDistance, colorsByPack.size()));
        }

        return result;
    }

    private Map<String, Map<String, Integer>> transpose(Map<String, Map<String, Integer>> packColors) {
        Map<String, Map<String, Integer>> byBlock = new HashMap<>();

        for (Map.Entry<String, Map<String, Integer>> packEntry : packColors.entrySet()) {
            String packName = packEntry.getKey();
            Map<String, Integer> blockColors = packEntry.getValue();

            if (blockColors == null) {
                continue;
            }

            for (Map.Entry<String, Integer> blockEntry : blockColors.entrySet()) {
                byBlock
                    .computeIfAbsent(blockEntry.getKey(), ignored -> new LinkedHashMap<>())
                    .put(packName, blockEntry.getValue());
            }
        }

        return byBlock;
    }

    private double averagePairwiseDistance(Map<String, Integer> colorsByPack) {
        int size = colorsByPack.size();
        if (size < 2) {
            return 0.0;
        }

        double totalDistance = 0.0;
        int pairCount = 0;

        int[] colors = new int[size];
        int idx = 0;
        for (Integer color : colorsByPack.values()) {
            colors[idx++] = color != null ? color : 0;
        }

        for (int i = 0; i < size; i++) {
            int ci = colors[i];
            for (int j = i + 1; j < size; j++) {
                totalDistance += rgbDistance(ci, colors[j]);
                pairCount++;
            }
        }

        return pairCount == 0 ? 0.0 : totalDistance / pairCount;
    }

    private double rgbDistance(int colorA, int colorB) {
        int r1 = (colorA >> 16) & 0xFF;
        int g1 = (colorA >> 8) & 0xFF;
        int b1 = colorA & 0xFF;

        int r2 = (colorB >> 16) & 0xFF;
        int g2 = (colorB >> 8) & 0xFF;
        int b2 = colorB & 0xFF;

        int dr = r1 - r2;
        int dg = g1 - g2;
        int db = b1 - b2;

        return Math.sqrt(dr * dr + dg * dg + db * db);
    }
}

