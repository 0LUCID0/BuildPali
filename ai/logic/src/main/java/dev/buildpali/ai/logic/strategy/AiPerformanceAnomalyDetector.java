package dev.buildpali.ai.logic.strategy;

import java.util.ArrayList;
import java.util.List;

/**
 * Detects performance anomalies between a baseline snapshot and a current snapshot.
 *
 * <p>Two anomaly types are tracked:
 * <ol>
 *   <li>Latency spike: p95 latency increased by a threshold percentage.</li>
 *   <li>Failure spike: success rate dropped by a threshold percentage-point value.</li>
 * </ol>
 */
public final class AiPerformanceAnomalyDetector {

    private static final double LATENCY_SPIKE_HIGH = 0.50;    // 50%+ increase => HIGH
    private static final double LATENCY_SPIKE_MEDIUM = 0.25;   // 25%+ increase => MEDIUM
    private static final double LATENCY_SPIKE_LOW = 0.10;      // 10%+ increase => LOW

    private static final double FAILURE_DROP_HIGH = 0.20;      // 20pp+ drop => HIGH
    private static final double FAILURE_DROP_MEDIUM = 0.10;    // 10pp+ drop => MEDIUM
    private static final double FAILURE_DROP_LOW = 0.05;       // 5pp+ drop => LOW

    private static final double MIN_BASELINE_LATENCY_MS = 10.0; // Ignore noisy low-latency baseline values

    /** Supported anomaly types. */
    public enum AnomalyType {
        /** p95 latency increased. */
        LATENCY_SPIKE,
        /** success rate dropped. */
        FAILURE_SPIKE
    }

    /** Severity levels. */
    public enum Severity {
        LOW, MEDIUM, HIGH
    }

    /** Snapshot point used for baseline/current comparison. */
    public static final class SnapshotPoint {
        public final double successRate;
        public final double averageReward;
        public final double p95LatencyMs;
        public final long timestampMs;

        public SnapshotPoint(double successRate, double averageReward, double p95LatencyMs, long timestampMs) {
            this.successRate = successRate;
            this.averageReward = averageReward;
            this.p95LatencyMs = p95LatencyMs;
            this.timestampMs = timestampMs;
        }
    }

    /** Single anomaly report item. */
    public static final class AnomalyReport {
        public final AnomalyType type;
        public final String message;
        public final Severity severity;

        public AnomalyReport(AnomalyType type, String message, Severity severity) {
            this.type = type;
            this.message = message;
            this.severity = severity;
        }

        @Override
        public String toString() {
            return "[" + severity + "] " + type.name() + ": " + message;
        }
    }

    /**
     * Compares baseline and current snapshot points and returns detected anomalies.
     */
    public List<AnomalyReport> detect(SnapshotPoint baseline, SnapshotPoint current) {
        List<AnomalyReport> anomalies = new ArrayList<>();

        if (baseline == null || current == null) {
            return anomalies;
        }

        // Detect latency spike.
        detectLatencySpike(baseline, current, anomalies);

        // Detect failure spike.
        detectFailureSpike(baseline, current, anomalies);

        return anomalies;
    }

    private void detectLatencySpike(SnapshotPoint baseline, SnapshotPoint current, List<AnomalyReport> out) {
        if (baseline.p95LatencyMs < MIN_BASELINE_LATENCY_MS) {
            return; // Baseline too small to make a meaningful comparison.
        }

        double increase = (current.p95LatencyMs - baseline.p95LatencyMs) / baseline.p95LatencyMs;
        if (increase < LATENCY_SPIKE_LOW) {
            return;
        }

        Severity severity;
        if (increase >= LATENCY_SPIKE_HIGH) {
            severity = Severity.HIGH;
        } else if (increase >= LATENCY_SPIKE_MEDIUM) {
            severity = Severity.MEDIUM;
        } else {
            severity = Severity.LOW;
        }

        String msg = String.format(
                "p95 latency spike: %.1fms -> %.1fms (+%.1f%%)",
                baseline.p95LatencyMs, current.p95LatencyMs, increase * 100.0
        );
        out.add(new AnomalyReport(AnomalyType.LATENCY_SPIKE, msg, severity));
    }

    private void detectFailureSpike(SnapshotPoint baseline, SnapshotPoint current, List<AnomalyReport> out) {
        double drop = baseline.successRate - current.successRate;
        if (drop < FAILURE_DROP_LOW) {
            return;
        }

        Severity severity;
        if (drop >= FAILURE_DROP_HIGH) {
            severity = Severity.HIGH;
        } else if (drop >= FAILURE_DROP_MEDIUM) {
            severity = Severity.MEDIUM;
        } else {
            severity = Severity.LOW;
        }

        String msg = String.format(
                "success rate drop: %.1f%% -> %.1f%% (-%.1fpp)",
                baseline.successRate * 100.0, current.successRate * 100.0, drop * 100.0
        );
        out.add(new AnomalyReport(AnomalyType.FAILURE_SPIKE, msg, severity));
    }
}


