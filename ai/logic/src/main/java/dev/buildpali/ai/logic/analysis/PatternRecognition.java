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

        // 수평 반복 패턴 검사 (2x2 ~ 10x10)
        for (int size = 2; size <= Math.min(10, Math.min(sizeX, sizeZ) / 2); size++) {
            double repeatScore = checkRepeatingPattern(
                accessor, minX, minY, minZ, maxX, maxY, maxZ, size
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
        double gridScore = checkGridPattern(accessor, minX, minY, minZ, maxX, maxY, maxZ);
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

        int matchCount = 0;
        int totalComparisons = 0;

        // 각 층을 비교
        for (int y1 = minY; y1 < maxY - 1; y1++) {
            for (int y2 = y1 + 1; y2 <= maxY; y2++) {
                // 두 층이 얼마나 비슷한지 비교
                int layerMatch = 0;
                int layerTotal = 0;

                for (int x = minX; x <= maxX; x += 2) {
                    for (int z = minZ; z <= maxZ; z += 2) {
                        BlockInfo block1 = accessor.getBlock(x, y1, z);
                        BlockInfo block2 = accessor.getBlock(x, y2, z);

                        if (block1.getBlockType().equals(block2.getBlockType())) {
                            layerMatch++;
                        }
                        layerTotal++;
                    }
                }

                if (layerTotal > 0 && (double)layerMatch / layerTotal > 0.7) {
                    matchCount++;
                }
                totalComparisons++;
            }
        }

        return totalComparisons > 0 ? (double)matchCount / totalComparisons : 0.0;
    }

    /**
     * 반복 패턴 검사 (수평 방향)
     */
    private static double checkRepeatingPattern(
        BlockAccessor accessor,
        int minX, int minY, int minZ,
        int maxX, int maxY, int maxZ,
        int patternSize
    ) {
        int sizeX = maxX - minX + 1;
        int sizeZ = maxZ - minZ + 1;

        // 패턴이 최소 2번은 반복되어야 함
        if (sizeX < patternSize * 2 || sizeZ < patternSize * 2) {
            return 0.0;
        }

        int matchCount = 0;
        int totalComparisons = 0;

        // Y축 중간 층만 검사 (성능)
        int midY = (minY + maxY) / 2;

        // 패턴 비교
        for (int x = minX; x <= maxX - patternSize; x += patternSize) {
            for (int z = minZ; z <= maxZ - patternSize; z += patternSize) {
                // 기준 패턴
                List<String> basePattern = new ArrayList<>();
                for (int dx = 0; dx < patternSize; dx++) {
                    for (int dz = 0; dz < patternSize; dz++) {
                        BlockInfo block = accessor.getBlock(x + dx, midY, z + dz);
                        basePattern.add(block.getBlockType());
                    }
                }

                // 다음 패턴과 비교
                int nextX = x + patternSize;
                int nextZ = z + patternSize;

                if (nextX <= maxX - patternSize) {
                    if (comparePatterns(accessor, x, midY, z, nextX, midY, z, patternSize)) {
                        matchCount++;
                    }
                    totalComparisons++;
                }

                if (nextZ <= maxZ - patternSize) {
                    if (comparePatterns(accessor, x, midY, z, x, midY, nextZ, patternSize)) {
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
        BlockAccessor accessor,
        int x1, int y1, int z1,
        int x2, int y2, int z2,
        int size
    ) {
        int matchCount = 0;
        int total = size * size;

        for (int dx = 0; dx < size; dx++) {
            for (int dz = 0; dz < size; dz++) {
                BlockInfo block1 = accessor.getBlock(x1 + dx, y1, z1 + dz);
                BlockInfo block2 = accessor.getBlock(x2 + dx, y2, z2 + dz);

                if (block1.getBlockType().equals(block2.getBlockType())) {
                    matchCount++;
                }
            }
        }

        return (double)matchCount / total > 0.85;
    }

    /**
     * 격자 패턴 검사 (벽, 기둥)
     */
    private static double checkGridPattern(
        BlockAccessor accessor,
        int minX, int minY, int minZ,
        int maxX, int maxY, int maxZ
    ) {
        // 외곽에 블록이 많고 내부가 비어있으면 격자
        int edgeBlocks = 0;
        int innerBlocks = 0;
        int edgeTotal = 0;
        int innerTotal = 0;

        int midY = (minY + maxY) / 2;

        for (int x = minX; x <= maxX; x++) {
            for (int z = minZ; z <= maxZ; z++) {
                boolean isEdge = (x == minX || x == maxX || z == minZ || z == maxZ);
                BlockInfo block = accessor.getBlock(x, midY, z);

                if (isEdge) {
                    if (!block.isAir()) edgeBlocks++;
                    edgeTotal++;
                } else {
                    if (!block.isAir()) innerBlocks++;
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
