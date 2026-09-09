package dev.buildpali.ai.logic.analysis;

import java.util.*;

/**
 * Selection 영역의 반복 패턴을 인식합니다.
 * AI가 건축물의 구조적 특징을 이해하기 위한 패턴 분석 도구.
 *
 * @author BuildPali Team
 * @since 0.3.0
 */
public class PatternRecognition {

    /**
     * 패턴 타입
     */
    public enum PatternType {
        REPEATING("repeating", "Repeating Pattern"),
        LAYERED("layered", "Hierarchical Pattern"),
        GRID("grid", "Grid Pattern"),
        RADIAL("radial", "Radial Pattern"),
        RANDOM("random", "Random"),
        UNKNOWN("unknown", "Unknown");

        private final String id;
        private final String displayName;

        PatternType(String id, String displayName) {
            this.id = id;
            this.displayName = displayName;
        }

        public String getId() { return id; }
        public String getDisplayName() { return displayName; }
    }

    /**
     * 패턴 인식 결과
     */
    public static class Result {
        private final PatternType type;
        private final double confidence;  // 0.0 ~ 1.0
        private final int patternSize;    // 패턴 반복 크기
        private final String description;

        public Result(PatternType type, double confidence, int patternSize, String description) {
            this.type = type;
            this.confidence = confidence;
            this.patternSize = patternSize;
            this.description = description;
        }

        public PatternType getType() { return type; }
        public double getConfidence() { return confidence; }
        public int getPatternSize() { return patternSize; }
        public String getDescription() { return description; }

        /**
         * AI가 이해할 수 있는 형식으로 포맷
         * 예: "pattern:repeating-5x5" 또는 "pattern:random"
         */
        public String getFormattedSummary() {
            if (type == PatternType.RANDOM || type == PatternType.UNKNOWN) {
                return "pattern:" + type.getId();
            }
            if (patternSize > 0) {
                return "pattern:" + type.getId() + "-" + patternSize + "x" + patternSize;
            }
            return "pattern:" + type.getId();
        }
    }

    /**
     * 블록 정보 인터페이스
     */
    public interface BlockInfo {
        String getBlockType();
        boolean isAir();
    }

    /**
     * 블록 접근 인터페이스
     */
    public interface BlockAccessor {
        BlockInfo getBlock(int x, int y, int z);
    }

    /**
     * Selection 영역의 패턴을 분석합니다.
     */
    public static Result analyzePattern(
        BlockAccessor accessor,
        int minX, int minY, int minZ,
        int maxX, int maxY, int maxZ
    ) {
        int sizeX = maxX - minX + 1;
        int sizeY = maxY - minY + 1;
        int sizeZ = maxZ - minZ + 1;

        // 수직 계층 패턴 검사 (가장 흔한 패턴)
        double layeredScore = checkLayeredPattern(accessor, minX, minY, minZ, maxX, maxY, maxZ);
        if (layeredScore > 0.75) {
            return new Result(
                PatternType.LAYERED,
                layeredScore,
                sizeY,
                "Layered structure with " + sizeY + " levels"
            );
        }

        // 수평 반복/격자 검사용 middle slice를 1회만 캐싱하여 수천 번의 중복 블록 조회를 완전 제거
        int midY = (minY + maxY) / 2;
        String[] midSlice = new String[sizeX * sizeZ];
        boolean[] midIsAir = new boolean[sizeX * sizeZ];
        for (int x = minX; x <= maxX; x++) {
            int xOffset = (x - minX) * sizeZ;
            for (int z = minZ; z <= maxZ; z++) {
                BlockInfo bi = accessor.getBlock(x, midY, z);
                int idx = xOffset + (z - minZ);
                if (bi != null) {
                    midSlice[idx] = bi.getBlockType();
                    midIsAir[idx] = bi.isAir();
                } else {
                    midSlice[idx] = "";
                    midIsAir[idx] = true;
                }
            }
        }

        // 수평 반복 패턴 검사 (2x2 ~ 10x10)
        for (int size = 2; size <= Math.min(10, Math.min(sizeX, sizeZ) / 2); size++) {
            double repeatScore = checkRepeatingPattern(
                midSlice, sizeX, sizeZ, size
            );
            if (repeatScore > 0.70) {
                return new Result(
                    PatternType.REPEATING,
                    repeatScore,
                    size,
                    "Repeating " + size + "x" + size + " pattern"
                );
            }
        }

        // 격자 패턴 검사 (벽, 기둥 등)
        double gridScore = checkGridPattern(midIsAir, sizeX, sizeZ);
        if (gridScore > 0.65) {
            return new Result(
                PatternType.GRID,
                gridScore,
                0,
                "Grid-like structure (walls/pillars)"
            );
        }

        // 패턴 없음
        return new Result(
            PatternType.RANDOM,
            0.5,
            0,
            "No clear repeating pattern detected"
        );
    }

    /**
     * 계층 패턴 검사 (수직 방향)
     */
    private static double checkLayeredPattern(
        BlockAccessor accessor,
        int minX, int minY, int minZ,
        int maxX, int maxY, int maxZ
    ) {
        int sizeY = maxY - minY + 1;
        if (sizeY < 3) return 0.0;

        int numX = (maxX - minX) / 2 + 1;
        int numZ = (maxZ - minZ) / 2 + 1;
        int numSamples = numX * numZ;
        String[][] layerData = new String[sizeY][numSamples];

        // Cache each layer's block types in 1 pass instead of O(H^2) re-querying
        for (int y = minY; y <= maxY; y++) {
            int idx = 0;
            int yOffset = y - minY;
            for (int x = minX; x <= maxX; x += 2) {
                for (int z = minZ; z <= maxZ; z += 2) {
                    BlockInfo bi = accessor.getBlock(x, y, z);
                    layerData[yOffset][idx++] = (bi != null) ? bi.getBlockType() : "";
                }
            }
        }

        int matchCount = 0;
        int totalComparisons = 0;

        // Compare pre-cached layers
        for (int y1 = 0; y1 < sizeY - 1; y1++) {
            String[] row1 = layerData[y1];
            for (int y2 = y1 + 1; y2 < sizeY; y2++) {
                String[] row2 = layerData[y2];
                int layerMatch = 0;

                for (int i = 0; i < numSamples; i++) {
                    String t1 = row1[i];
                    String t2 = row2[i];
                    if (t1 == t2 || (t1 != null && t1.equals(t2))) {
                        layerMatch++;
                    }
                }

                if (numSamples > 0 && (double) layerMatch / numSamples > 0.7) {
                    matchCount++;
                }
                totalComparisons++;
            }
        }

        return totalComparisons > 0 ? (double) matchCount / totalComparisons : 0.0;
    }

    /**
     * 반복 패턴 검사 (수평 방향)
     */
    private static double checkRepeatingPattern(
        String[] midSlice,
        int sizeX, int sizeZ,
        int patternSize
    ) {
        // 패턴이 최소 2번은 반복되어야 함
        if (sizeX < patternSize * 2 || sizeZ < patternSize * 2) {
            return 0.0;
        }

        int matchCount = 0;
        int totalComparisons = 0;

        // 패턴 비교
        for (int x = 0; x <= sizeX - patternSize; x += patternSize) {
            for (int z = 0; z <= sizeZ - patternSize; z += patternSize) {
                // 다음 패턴과 비교
                int nextX = x + patternSize;
                int nextZ = z + patternSize;

                if (nextX <= sizeX - patternSize) {
                    if (comparePatterns(midSlice, sizeZ, x, z, nextX, z, patternSize)) {
                        matchCount++;
                    }
                    totalComparisons++;
                }

                if (nextZ <= sizeZ - patternSize) {
                    if (comparePatterns(midSlice, sizeZ, x, z, x, nextZ, patternSize)) {
                        matchCount++;
                    }
                    totalComparisons++;
                }
            }
        }

        return totalComparisons > 0 ? (double)matchCount / totalComparisons : 0.0;
    }

    /**
     * 두 패턴이 일치하는지 비교
     */
    private static boolean comparePatterns(
        String[] midSlice,
        int sizeZ,
        int x1, int z1,
        int x2, int z2,
        int size
    ) {
        int matchCount = 0;
        int total = size * size;
        int maxMismatches = total - (int) Math.ceil(total * 0.85);
        int mismatches = 0;

        for (int dx = 0; dx < size; dx++) {
            int off1 = (x1 + dx) * sizeZ;
            int off2 = (x2 + dx) * sizeZ;
            for (int dz = 0; dz < size; dz++) {
                String t1 = midSlice[off1 + (z1 + dz)];
                String t2 = midSlice[off2 + (z2 + dz)];

                boolean match;
                if (t1 == t2) {
                    match = true;
                } else if (t1 == null || t2 == null) {
                    match = false;
                } else {
                    match = t1.equals(t2);
                }

                if (match) {
                    matchCount++;
                } else {
                    mismatches++;
                    if (mismatches > maxMismatches) {
                        return false;
                    }
                }
            }
        }

        return (double) matchCount / total > 0.85;
    }

    /**
     * 격자 패턴 검사 (벽, 기둥)
     */
    private static double checkGridPattern(
        boolean[] midIsAir,
        int sizeX, int sizeZ
    ) {
        // 외곽에 블록이 많고 내부가 비어있으면 격자
        int edgeBlocks = 0;
        int innerBlocks = 0;
        int edgeTotal = 0;
        int innerTotal = 0;

        for (int x = 0; x < sizeX; x++) {
            boolean isXEdge = (x == 0 || x == sizeX - 1);
            int xOffset = x * sizeZ;
            for (int z = 0; z < sizeZ; z++) {
                boolean isEdge = isXEdge || (z == 0 || z == sizeZ - 1);
                boolean isAir = midIsAir[xOffset + z];

                if (isEdge) {
                    if (!isAir) edgeBlocks++;
                    edgeTotal++;
                } else {
                    if (!isAir) innerBlocks++;
                    innerTotal++;
                }
            }
        }

        double edgeRatio = edgeTotal > 0 ? (double)edgeBlocks / edgeTotal : 0.0;
        double innerRatio = innerTotal > 0 ? (double)innerBlocks / innerTotal : 0.0;

        // 외곽은 채워지고 내부는 비어있으면 격자
        return (edgeRatio > 0.7 && innerRatio < 0.3) ? 0.8 : 0.3;
    }
}
