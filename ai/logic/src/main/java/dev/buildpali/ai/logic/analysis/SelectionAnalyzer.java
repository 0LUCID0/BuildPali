package dev.buildpali.ai.logic.analysis;

import java.util.*;
import java.util.stream.Collectors;

/**
 * Selection 영역 내부의 블록 구성을 분석합니다.
 *
 * AI가 선택된 영역을 이해하기 위한 정보:
 * - 주요 재료 구성
 * - 빈 공간 비율
 * - 건축 특성 감지
 *
 * @author BuildPali Team
 * @since 0.3.0
 */
public class SelectionAnalyzer {

    /**
     * Selection 내부 블록 정보
     */
    public interface SelectionBlockInfo {
        String getBlockType();
        Map<String, String> getProperties();
        boolean isAir();
        boolean isLog();
        boolean isLeaves();
        boolean isStone();
        boolean isBrick();
    }

    /**
     * Selection 분석 결과
     */
    public static class AnalysisResult {
        private final long totalBlocks;
        private final long filledBlocks;
        private final Map<String, Integer> blockCounts;
        private final List<String> topMaterials;
        private final double fillRatio;
        private final String primaryMaterial;

        public AnalysisResult(
            long totalBlocks,
            long filledBlocks,
            Map<String, Integer> blockCounts
        ) {
            this.totalBlocks = totalBlocks;
            this.filledBlocks = filledBlocks;
            this.blockCounts = new HashMap<>(blockCounts);
            this.fillRatio = totalBlocks > 0 ? (double) filledBlocks / totalBlocks : 0;

            // 상위 3개 재료 추출
            this.topMaterials = blockCounts.entrySet().stream()
                .sorted((a, b) -> b.getValue().compareTo(a.getValue()))
                .limit(3)
                .map(e -> e.getKey())
                .collect(Collectors.toList());

            this.primaryMaterial = topMaterials.isEmpty() ? "none" : topMaterials.get(0);
        }

        public long getTotalBlocks() { return totalBlocks; }
        public long getFilledBlocks() { return filledBlocks; }
        public Map<String, Integer> getBlockCounts() { return blockCounts; }
        public List<String> getTopMaterials() { return topMaterials; }
        public double getFillRatio() { return fillRatio; }
        public String getPrimaryMaterial() { return primaryMaterial; }

        /**
         * 포맷팅된 요약 (AI가 이해하기 쉬운 형식)
         * 예: "filled(65%) stone(45%) oak_log(30%) oak_leaves(25%)"
         */
        public String getFormattedSummary() {
            StringBuilder sb = new StringBuilder();

            // 채움 비율
            int fillPercent = (int)(fillRatio * 100);
            sb.append("filled(").append(fillPercent).append("%)");

            // 상위 3개 재료
            if (!topMaterials.isEmpty()) {
                sb.append(" ");
                int totalFilled = filledBlocks > 0 ? (int)filledBlocks : 1;
                for (String mat : topMaterials) {
                    int count = blockCounts.get(mat);
                    int percent = (count * 100) / totalFilled;
                    String cleanName = mat.replace("block.minecraft.", "");
                    sb.append(cleanName).append("(").append(percent).append("%) ");
                }
            }

            return sb.toString().trim();
        }

        /**
         * Selection이 주로 어떤 종류인지 추정
         * "empty", "structure", "storage", "natural", "mixed"
         */
        public String estimateSelectionType() {
            if (fillRatio < 0.2) {
                return "mostly_empty";
            }

            int stoneCount = blockCounts.getOrDefault("block.minecraft.stone", 0)
                + blockCounts.getOrDefault("block.minecraft.cobblestone", 0)
                + blockCounts.getOrDefault("block.minecraft.stone_bricks", 0);

            int woodCount = blockCounts.values().stream()
                .filter(c -> c > 0).findFirst().orElse(0); // 단순화

            int leavesCount = blockCounts.getOrDefault("block.minecraft.oak_leaves", 0)
                + blockCounts.getOrDefault("block.minecraft.birch_leaves", 0)
                + blockCounts.getOrDefault("block.minecraft.spruce_leaves", 0);

            if (leavesCount > filledBlocks / 3) {
                return "natural_tree";
            }
            if (stoneCount > filledBlocks / 2) {
                return "stone_structure";
            }
            if (fillRatio > 0.8) {
                return "dense_filled";
            }

            return "mixed_structure";
        }
    }

    /**
     * Selection 영역의 블록을 분석합니다.
     *
     * @param accessor 블록 접근 인터페이스
     * @param minPos Selection 최소 좌표
     * @param maxPos Selection 최대 좌표
     * @return 분석 결과
     */
    public static AnalysisResult analyzeSelection(
        BlockAccessor accessor,
        Position minPos,
        Position maxPos
    ) {
        long sizeX = (long)(maxPos.x - minPos.x) + 1;
        long sizeY = (long)(maxPos.y - minPos.y) + 1;
        long sizeZ = (long)(maxPos.z - minPos.z) + 1;
        long totalBlocks = sizeX * sizeY * sizeZ;

        Map<String, Integer> blockCounts = new HashMap<>();
        long filledBlocks = 0;

        // 샘플링으로 효율성 개선: 큰 영역은 2×2×2 샘플링
        int sampleRate = (totalBlocks > 10000) ? 2 : 1;
        Position queryPos = new Position(0, 0, 0);

        for (int x = minPos.x; x <= maxPos.x; x += sampleRate) {
            for (int y = minPos.y; y <= maxPos.y; y += sampleRate) {
                for (int z = minPos.z; z <= maxPos.z; z += sampleRate) {
                    queryPos.set(x, y, z);
                    SelectionBlockInfo block = accessor.getBlock(queryPos);

                    if (!block.isAir()) {
                        String blockType = block.getBlockType();
                        blockCounts.put(blockType, blockCounts.getOrDefault(blockType, 0) + 1);
                        filledBlocks++;
                    }
                }
            }
        }

        // 샘플링 결과를 전체로 추정
        if (sampleRate > 1) {
            long sampleBlocks = 0;
            for (int count : blockCounts.values()) {
                sampleBlocks += count;
            }
            if (sampleBlocks > 0) {
                long scaleFactor = (long)sampleRate * sampleRate * sampleRate;
                filledBlocks = Math.min(filledBlocks * scaleFactor, totalBlocks);
                // 비율 유지
                blockCounts.replaceAll((k, v) -> (int)(v * scaleFactor));
            }
        }

        return new AnalysisResult(totalBlocks, filledBlocks, blockCounts);
    }

    /**
     * 블록 접근 인터페이스
     */
    public interface BlockAccessor {
        SelectionBlockInfo getBlock(Position pos);

        default SelectionBlockInfo getBlock(int x, int y, int z) {
            return getBlock(new Position(x, y, z));
        }
    }

    /**
     * 3D 좌표
     */
    public static class Position {
        public int x, y, z;

        public Position(int x, int y, int z) {
            this.x = x;
            this.y = y;
            this.z = z;
        }

        public Position set(int x, int y, int z) {
            this.x = x;
            this.y = y;
            this.z = z;
            return this;
        }
    }
}
