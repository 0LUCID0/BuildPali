package dev.buildpali.ai.logic.analysis;
import java.util.function.Predicate;


import dev.buildpali.ai.logic.analysis.TreeAnalyzer.BlockInfo;
import dev.buildpali.ai.logic.analysis.TreeAnalyzer.BlockAccessor;
import java.util.*;

/**
 * 나무 자연성 점수를 계산하는 전담 모듈.
 * TreeAnalyzer의 분석 로직을 여러 개의 작은 체크로 분리했습니다.
 */
public class TreeNaturalnessScorer {

    public static class ScoreResult {
        public final int naturalScore;
        public final int structuralScore;
        public final List<String> reasons;

        public ScoreResult(int natural, int structural, List<String> reasons) {
            this.naturalScore = natural;
            this.structuralScore = structural;
            this.reasons = reasons;
        }

        public int getTotalScore() {
            return naturalScore + structuralScore;
        }
    }

    /**
     * 모든 점수를 계산합니다.
     */
    public static ScoreResult calculateScores(BlockAccessor accessor, TreeAnalyzer.Position logPos) {
        ScoreAccumulator acc = new ScoreAccumulator();

        // 각 체크 항목 실행
        checkLeavesNearby(accessor, logPos, acc);
        checkVerticalConnection(accessor, logPos, acc);
        checkHorizontalPattern(accessor, logPos, acc);
        checkStructuralBlocks(accessor, logPos, acc);
        checkSymmetry(accessor, logPos, acc);
        checkFoundation(accessor, logPos, acc);

        return new ScoreResult(acc.naturalScore, acc.structuralScore, acc.reasons);
    }

    /**
     * 점수 누적기 (람다 함수 문제 해결).
     */
    private static class ScoreAccumulator {
        int naturalScore = 0;
        int structuralScore = 0;
        List<String> reasons = new ArrayList<>();
    }

    /**
     * 잎사귀 검사 (반경 5블록 내).
     */
    private static void checkLeavesNearby(BlockAccessor accessor, TreeAnalyzer.Position logPos, ScoreAccumulator acc) {
        int leavesCount = countNearbyBlocks(accessor, logPos, 5, BlockInfo::isLeaves);
        if (leavesCount > 3) {
            acc.naturalScore += 30;
            acc.reasons.add("Found " + leavesCount + " nearby leaves");
        } else if (leavesCount == 0) {
            acc.structuralScore += 20;
            acc.reasons.add("No leaves nearby");
        }
    }

    /**
     * 수직 연결성 검사.
     */
    private static void checkVerticalConnection(BlockAccessor accessor, TreeAnalyzer.Position logPos, ScoreAccumulator acc) {
        int verticalLogs = countVerticalConnectedLogs(accessor, logPos);
        if (verticalLogs >= 4 && verticalLogs <= 8) {
            acc.naturalScore += 20;
            acc.reasons.add("Natural vertical growth (" + verticalLogs + " logs)");
        } else if (verticalLogs > 15 || verticalLogs < 3) {
            acc.structuralScore += 15;
            acc.reasons.add("Unusual vertical pattern (" + verticalLogs + " logs)");
        }
    }

    /**
     * 수평 확장 (가지 패턴) 검사.
     */
    private static void checkHorizontalPattern(BlockAccessor accessor, TreeAnalyzer.Position logPos, ScoreAccumulator acc) {
        int horizontalLogs = countHorizontalLogs(accessor, logPos, 3);
        if (horizontalLogs >= 2 && horizontalLogs <= 6) {
            acc.naturalScore += 15;
            acc.reasons.add("Natural branching pattern");
        }
    }

    /**
     * 주변 건축 블록 검사.
     */
    private static void checkStructuralBlocks(BlockAccessor accessor, TreeAnalyzer.Position logPos, ScoreAccumulator acc) {
        int structuralBlocks = countNearbyBlocks(accessor, logPos, 2, BlockInfo::isStructuralBlock);
        if (structuralBlocks > 4) {
            acc.structuralScore += 25;
            acc.reasons.add("Surrounded by structural blocks (" + structuralBlocks + ")");
        } else if (structuralBlocks == 0) {
            acc.naturalScore += 10;
            acc.reasons.add("No structural blocks nearby");
        }
    }

    /**
     * 규칙성 (대칭성) 검사.
     */
    private static void checkSymmetry(BlockAccessor accessor, TreeAnalyzer.Position logPos, ScoreAccumulator acc) {
        double symmetry = calculateSymmetry(accessor, logPos);
        if (symmetry > 0.7) {
            acc.structuralScore += 20;
            acc.reasons.add("High symmetry pattern (building-like)");
        } else if (symmetry < 0.3) {
            acc.naturalScore += 15;
            acc.reasons.add("Irregular pattern (natural-like)");
        }
    }

    /**
     * 기둥 하단 (토대) 검사.
     */
    private static void checkFoundation(BlockAccessor accessor, TreeAnalyzer.Position logPos, ScoreAccumulator acc) {
        BlockInfo baseBlock = findBase(accessor, logPos);
        if (baseBlock != null) {
            String baseType = baseBlock.getBlockType();
            if (baseType.contains("dirt") || baseType.contains("grass") || baseType.contains("podzol")) {
                acc.naturalScore += 15;
                acc.reasons.add("Growing on natural ground");
            } else if (baseType.contains("stone") || baseType.contains("brick") ||
                       baseType.contains("concrete") || baseType.contains("planks")) {
                acc.structuralScore += 15;
                acc.reasons.add("Built on artificial foundation");
            }
        }
    }

    // ==================== Helper Methods ====================

    public static int countNearbyBlocks(BlockAccessor accessor, TreeAnalyzer.Position center, int radius,
                                        Predicate<BlockInfo> predicate) {
        int count = 0;
        int cx = center.x;
        int cy = center.y;
        int cz = center.z;
        int radiusSq = radius * radius;

        for (int dx = -radius; dx <= radius; dx++) {
            int x = cx + dx;
            int dxSq = dx * dx;
            for (int dz = -radius; dz <= radius; dz++) {
                int xzSq = dxSq + dz * dz;
                int z = cz + dz;
                for (int dy = -radius; dy <= radius; dy++) {
                    if (dx == 0 && dy == 0 && dz == 0) continue;
                    BlockInfo block = accessor.getBlock(x, cy + dy, z);
                    if (predicate.test(block)) count++;
                }
            }
        }
        return count;
    }

    public static int countVerticalConnectedLogs(BlockAccessor accessor, TreeAnalyzer.Position start) {
        int count = 1;
        int x = start.x;
        int y = start.y;
        int z = start.z;

        int curY = y + 1;
        while (accessor.getBlock(x, curY, z).isLog() && count < 30) {
            count++;
            curY++;
        }

        curY = y - 1;
        while (accessor.getBlock(x, curY, z).isLog() && count < 30) {
            count++;
            curY--;
        }

        return count;
    }

    public static int countHorizontalLogs(BlockAccessor accessor, TreeAnalyzer.Position center, int radius) {
        int count = 0;
        int cx = center.x;
        int cy = center.y;
        int cz = center.z;

        for (int dx = -radius; dx <= radius; dx++) {
            int x = cx + dx;
            for (int dz = -radius; dz <= radius; dz++) {
                if (dx == 0 && dz == 0) continue;
                if (accessor.getBlock(x, cy, cz + dz).isLog()) count++;
            }
        }
        return count;
    }

    public static double calculateSymmetry(BlockAccessor accessor, TreeAnalyzer.Position center) {
        int matchCount = 0;
        int totalPairs = 0;
        int cx = center.x;
        int cy = center.y;
        int cz = center.z;

        // X축 대칭
        for (int dist = 1; dist <= 3; dist++) {
            boolean left = accessor.getBlock(cx - dist, cy, cz).isLog();
            boolean right = accessor.getBlock(cx + dist, cy, cz).isLog();
            if (left == right) matchCount++;
            totalPairs++;
        }

        // Z축 대칭
        for (int dist = 1; dist <= 3; dist++) {
            boolean front = accessor.getBlock(cx, cy, cz - dist).isLog();
            boolean back = accessor.getBlock(cx, cy, cz + dist).isLog();
            if (front == back) matchCount++;
            totalPairs++;
        }

        return totalPairs > 0 ? (double) matchCount / totalPairs : 0.0;
    }

    public static BlockInfo findBase(BlockAccessor accessor, TreeAnalyzer.Position start) {
        int x = start.x;
        int y = start.y;
        int z = start.z;
        int maxDepth = 30;
        int depth = 0;

        while (accessor.getBlock(x, y, z).isLog() && depth < maxDepth) {
            y--;
            depth++;
        }

        BlockInfo baseBlock = accessor.getBlock(x, y, z);
        return baseBlock.isAir() ? null : baseBlock;
    }
}
