package dev.buildpali.ai.logic.advanced;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Unit tests for anomaly detector behavior.
 */
class AiPerformanceAnomalyDetectorTest {

    private final AiPerformanceAnomalyDetector detector = new AiPerformanceAnomalyDetector();

    @Test
    void noAnomalyWhenDataIsNull() {
        assertTrue(detector.detect(null, null).isEmpty());
        assertTrue(detector.detect(null, point(0.8, 0.5, 100)).isEmpty());
        assertTrue(detector.detect(point(0.8, 0.5, 100), null).isEmpty());
    }

    @Test
    void noAnomalyWhenMetricsStable() {
        AiPerformanceAnomalyDetector.SnapshotPoint baseline = point(0.80, 0.50, 200.0);
        AiPerformanceAnomalyDetector.SnapshotPoint current  = point(0.82, 0.52, 210.0); // 5% increase => below LOW threshold

        List<AiPerformanceAnomalyDetector.AnomalyReport> anomalies = detector.detect(baseline, current);
        assertTrue(anomalies.isEmpty());
    }

    @Test
    void detectsHighLatencySpike() {
        AiPerformanceAnomalyDetector.SnapshotPoint baseline = point(0.80, 0.50, 200.0);
        AiPerformanceAnomalyDetector.SnapshotPoint current  = point(0.80, 0.50, 350.0); // 75% increase => HIGH

        List<AiPerformanceAnomalyDetector.AnomalyReport> anomalies = detector.detect(baseline, current);
        assertEquals(1, anomalies.size());
        assertEquals(AiPerformanceAnomalyDetector.AnomalyType.LATENCY_SPIKE, anomalies.get(0).type);
        assertEquals(AiPerformanceAnomalyDetector.Severity.HIGH, anomalies.get(0).severity);
    }

    @Test
    void detectsMediumLatencySpike() {
        AiPerformanceAnomalyDetector.SnapshotPoint baseline = point(0.80, 0.50, 200.0);
        AiPerformanceAnomalyDetector.SnapshotPoint current  = point(0.80, 0.50, 270.0); // 35% increase => MEDIUM

        List<AiPerformanceAnomalyDetector.AnomalyReport> anomalies = detector.detect(baseline, current);
        assertEquals(1, anomalies.size());
        assertEquals(AiPerformanceAnomalyDetector.Severity.MEDIUM, anomalies.get(0).severity);
    }

    @Test
    void detectsHighFailureSpike() {
        AiPerformanceAnomalyDetector.SnapshotPoint baseline = point(0.80, 0.50, 200.0);
        AiPerformanceAnomalyDetector.SnapshotPoint current  = point(0.55, 0.35, 200.0); // 25pp drop => HIGH

        List<AiPerformanceAnomalyDetector.AnomalyReport> anomalies = detector.detect(baseline, current);
        boolean hasFailureSpike = anomalies.stream()
                .anyMatch(a -> a.type == AiPerformanceAnomalyDetector.AnomalyType.FAILURE_SPIKE
                        && a.severity == AiPerformanceAnomalyDetector.Severity.HIGH);
        assertTrue(hasFailureSpike);
    }

    @Test
    void detectsBothAnomaliesSimultaneously() {
        AiPerformanceAnomalyDetector.SnapshotPoint baseline = point(0.80, 0.50, 200.0);
        AiPerformanceAnomalyDetector.SnapshotPoint current  = point(0.50, 0.30, 400.0); // latency +100% and success -30pp

        List<AiPerformanceAnomalyDetector.AnomalyReport> anomalies = detector.detect(baseline, current);
        assertEquals(2, anomalies.size());
    }

    @Test
    void noLatencyAnomalyWhenBaselineTooSmall() {
        // Baseline latency is too small and should be treated as noise.
        AiPerformanceAnomalyDetector.SnapshotPoint baseline = point(0.80, 0.50, 5.0); // 5ms - below MIN_BASELINE
        AiPerformanceAnomalyDetector.SnapshotPoint current  = point(0.80, 0.50, 20.0);

        List<AiPerformanceAnomalyDetector.AnomalyReport> anomalies = detector.detect(baseline, current);
        boolean hasLatency = anomalies.stream()
                .anyMatch(a -> a.type == AiPerformanceAnomalyDetector.AnomalyType.LATENCY_SPIKE);
        assertFalse(hasLatency);
    }

    private static AiPerformanceAnomalyDetector.SnapshotPoint point(double successRate, double avgReward, double p95Latency) {
        return new AiPerformanceAnomalyDetector.SnapshotPoint(successRate, avgReward, p95Latency, System.currentTimeMillis());
    }
}


