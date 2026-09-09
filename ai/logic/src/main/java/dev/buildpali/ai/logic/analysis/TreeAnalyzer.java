package dev.buildpali.ai.logic.analysis;

import java.util.*;

/**
 * 원목이 자연적인 나무인지 건축물의 기둥인지 분석하는 유틸리티.
 *
 * <p>분석 기준:</p>
 * <ul>
 *   <li>자연적인 나무: 잎사귀와 연결, 수직 성장, 불규칙한 패턴</li>
 *   <li>건축 기둥: 주변에 건축 블록, 규칙적 패턴, 잎사귀 없음</li>
 * </ul>
 *
 * @author BuildPali
 * @since 0.2.0
 */
public class TreeAnalyzer {

    /**
     * 원목 블록의 타입을 나타내는 열거형.
     */
    public enum LogType {
        /** 자연적으로 생성된 나무 */
        NATURAL_TREE,
        /** 건축물의 기둥 또는 구조물 */
        STRUCTURAL_PILLAR,
        /** 판단 불가 */
        UNKNOWN
    }

    /**
     * 블록 정보를 나타내는 인터페이스.
     * 플랫폼별로 구현해야 함.
     */
    public interface BlockInfo {
        String getBlockType();
        boolean isLog();
        boolean isLeaves();
        boolean isAir();
        boolean isStructuralBlock(); // 돌, 벽돌, 판자 등
    }

    /**
     * 3차원 좌표를 나타내는 간단한 클래스.
     */
    public static class Position {
        public final int x, y, z;

        public Position(int x, int y, int z) {
            this.x = x;
            this.y = y;
            this.z = z;
        }

        public Position offset(int dx, int dy, int dz) {
            return new Position(x + dx, y + dy, z + dz);
        }

        @Override
        public boolean equals(Object o) {
            if (this == o) return true;
            if (!(o instanceof Position)) return false;
            Position p = (Position) o;
            return x == p.x && y == p.y && z == p.z;
        }

        @Override
        public int hashCode() {
            int h = x;
            h = 31 * h + y;
            h = 31 * h + z;
            return h;
        }
    }

    /**
     * 블록 접근 인터페이스.
     * 플랫폼별로 구현해야 함.
     */
    public interface BlockAccessor {
        BlockInfo getBlock(Position pos);

        default BlockInfo getBlock(int x, int y, int z) {
            return getBlock(new Position(x, y, z));
        }
    }

    /**
     * 분석 결과를 나타내는 클래스.
     */
    public static class AnalysisResult {
        private final LogType type;
        private final double confidence;
        private final String reason;

        public AnalysisResult(LogType type, double confidence, String reason) {
            this.type = type;
            this.confidence = confidence;
            this.reason = reason;
        }

        public LogType getType() {
            return type;
        }

        public double getConfidence() {
            return confidence;
        }

        public String getReason() {
            return reason;
        }
    }

    /**
     * 주어진 위치의 원목이 자연적인 나무인지 건축 기둥인지 분석.
     *
     * @param accessor 블록 접근 인터페이스
     * @param logPos 분석할 원목의 위치
     * @return 분석 결과
     */
    public static AnalysisResult analyzeLog(BlockAccessor accessor, Position logPos) {
        BlockInfo logBlock = accessor.getBlock(logPos);

        if (!logBlock.isLog()) {
            return new AnalysisResult(LogType.UNKNOWN, 0.0, "Not a log block");
        }

        // TreeNaturalnessScorer에서 점수 계산
        TreeNaturalnessScorer.ScoreResult scores = TreeNaturalnessScorer.calculateScores(accessor, logPos);

        // 결과 판정
        LogType type;
        double confidence;
        int totalScore = scores.getTotalScore();

        if (totalScore == 0) {
            type = LogType.UNKNOWN;
            confidence = 0.0;
        } else if (scores.naturalScore > scores.structuralScore) {
            type = LogType.NATURAL_TREE;
            confidence = (double) scores.naturalScore / totalScore;
        } else if (scores.structuralScore > scores.naturalScore) {
            type = LogType.STRUCTURAL_PILLAR;
            confidence = (double) scores.structuralScore / totalScore;
        } else {
            type = LogType.UNKNOWN;
            confidence = 0.5;
        }

        String reasonText = String.join("; ", scores.reasons) +
            String.format(" (Natural: %d, Structural: %d)", scores.naturalScore, scores.structuralScore);

        return new AnalysisResult(type, confidence, reasonText);
    }
}
