package dev.buildpali.ai.logic.simulation;

import java.util.*;
import java.util.concurrent.atomic.AtomicLong;
import java.util.stream.Collectors;
import dev.buildpali.api.math.MathUtil;


/**
 * 오프라인 시뮬레이션 성능 지표 수집
 */
public class SimulationMetrics {

    private final long startTime;
    private final AtomicLong blocksPlaced = new AtomicLong(0);
    private final AtomicLong operations = new AtomicLong(0);
    private final Map<String, Long> operationTimes = Collections.synchronizedMap(new LinkedHashMap<>());
    private final List<String> executedCommands = Collections.synchronizedList(new ArrayList<>());

    // 품질 지표
    private double symmetryScore = 0.0;
    private double styleConsistency = 0.0;
    private double patternRecognition = 0.0;
    private int successCount = 0;
    private int failureCount = 0;

    public SimulationMetrics() {
        this.startTime = System.currentTimeMillis();
    }

    /**
     * 블록 배치 기록
     */
    public void recordBlockPlacement(int count) {
        blocksPlaced.addAndGet(count);
    }

    /**
     * 작업 기록
     */
    public void recordOperation(String operationName, long durationMs) {
        operations.incrementAndGet();
        operationTimes.put(operationName + "_" + operations.get(), durationMs);
        executedCommands.add(operationName);
    }

    /**
     * 성공 기록
     */
    public void recordSuccess() {
        successCount++;
    }

    /**
     * 실패 기록
     */
    public void recordFailure() {
        failureCount++;
    }

    /**
     * 경과 시간 (ms)
     */
    public long getElapsedTime() {
        return System.currentTimeMillis() - startTime;
    }

    /**
     * 총 블록 배치 수
     */
    public long getTotalBlocksPlaced() {
        return blocksPlaced.get();
    }

    /**
     * 총 작업 수
     */
    public long getTotalOperations() {
        return operations.get();
    }

    /**
     * 평균 작업 시간 (ms)
     */
    public double getAverageOperationTime() {
        if (operationTimes.isEmpty()) return 0;
        long total = operationTimes.values().stream()
            .mapToLong(Long::longValue)
            .sum();
        return (double) total / operationTimes.size();
    }

    /**
     * 초당 블록 배치 속도
     */
    public double getBlocksPerSecond() {
        long elapsed = Math.max(getElapsedTime(), 1);
        return (getTotalBlocksPlaced() * 1000.0) / elapsed;
    }

    /**
     * 성공률 (%)
     */
    public double getSuccessRate() {
        int total = successCount + failureCount;
        return total > 0 ? (successCount * 100.0) / total : 0.0;
    }

    /**
     * 신뢰도 점수 (0-100)
     * 종합 품질 지표
     */
    public double getConfidenceScore() {
        double base = getSuccessRate();  // 0-100
        double symmetry = symmetryScore * 0.15;  // 15% 가중치
        double style = styleConsistency * 0.15;  // 15% 가중치
        double pattern = patternRecognition * 0.15;  // 15% 가중치
        return Math.min(100, base * 0.55 + symmetry + style + pattern);
    }

    /**
     * 대칭성 점수 설정 (0-100)
     */
    public void setSymmetryScore(double score) {
        this.symmetryScore = MathUtil.clamp(score, 0.0, 100.0);
    }

    /**
     * 스타일 일치도 설정 (0-100)
     */
    public void setStyleConsistency(double consistency) {
        this.styleConsistency = MathUtil.clamp(consistency, 0.0, 100.0);
    }

    /**
     * 패턴 인식 점수 설정 (0-100)
     */
    public void setPatternRecognition(double score) {
        this.patternRecognition = MathUtil.clamp(score, 0.0, 100.0);
    }

    public double getSymmetryScore() {
        return symmetryScore;
    }

    public double getStyleConsistency() {
        return styleConsistency;
    }

    public double getPatternRecognition() {
        return patternRecognition;
    }

    /**
     * 실행된 명령어 목록
     */
    public List<String> getExecutedCommands() {
        return new ArrayList<>(executedCommands);
    }

    /**
     * 명령어 별 작업 시간
     */
    public Map<String, Long> getOperationTimes() {
        return new LinkedHashMap<>(operationTimes);
    }

    /**
     * 가장 오래 걸린 작업 Top 5
     */
    public List<Map.Entry<String, Long>> getTopSlowOperations(int limit) {
        return operationTimes.entrySet().stream()
            .sorted((a, b) -> Long.compare(b.getValue(), a.getValue()))
            .limit(limit)
            .collect(Collectors.toList());
    }

    /**
     * 상세 리포트
     */
    public String generateReport() {
        StringBuilder sb = new StringBuilder();
        sb.append("=== Simulation Performance Report ===\n\n");

        sb.append("⏱️  Time Metrics\n");
        sb.append(String.format("  Elapsed time: %.2fs\n", getElapsedTime() / 1000.0));
        sb.append(String.format("  Avg task time: %.2fms\n", getAverageOperationTime()));

        sb.append("\n📊 Throughput Metrics\n");
        sb.append(String.format("  Total blocks placed: %d\n", getTotalBlocksPlaced()));
        sb.append(String.format("  Total tasks: %d\n", getTotalOperations()));
        sb.append(String.format("  Placement rate: %.2f blocks/s\n", getBlocksPerSecond()));

        sb.append("\n✅ Result Metrics\n");
        sb.append(String.format("  Success: %d\n", successCount));
        sb.append(String.format("  Failure: %d\n", failureCount));
        sb.append(String.format("  Success rate: %.1f%%\n", getSuccessRate()));

        sb.append("\n🎯 Quality Metrics\n");
        sb.append(String.format("  Symmetry: %.1f\n", symmetryScore));
        sb.append(String.format("  Style match: %.1f\n", styleConsistency));
        sb.append(String.format("  Pattern recognition: %.1f\n", patternRecognition));
        sb.append(String.format("  Overall confidence: %.1f/100\n", getConfidenceScore()));

        sb.append("\n🐢 Top 5 Slowest Tasks\n");
        getTopSlowOperations(5).forEach(e ->
            sb.append(String.format("  %s: %.2fms\n", e.getKey(), (double) e.getValue()))
        );

        return sb.toString();
    }

    @Override
    public String toString() {
        return String.format(
            "SimulationMetrics[blocks=%d ops=%d success_rate=%.1f%% confidence=%.1f]",
            getTotalBlocksPlaced(),
            getTotalOperations(),
            getSuccessRate(),
            getConfidenceScore()
        );
    }
}

