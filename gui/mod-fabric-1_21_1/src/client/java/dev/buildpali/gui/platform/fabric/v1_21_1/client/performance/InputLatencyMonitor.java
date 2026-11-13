package dev.buildpali.gui.platform.fabric.v1_21_1.client.performance;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import java.util.Locale;

/**
 * 입력 지연 측정 도구
 *
 * 사용자 입력부터 화면 반영까지의 시간을 측정하여
 * UI 반응성을 모니터링합니다.
 */
public class InputLatencyMonitor {
    private static final Logger LOGGER = LoggerFactory.getLogger("buildpali-input-latency");

    private static long lastInputTime = 0;
    private static long lastRenderTime = 0;
    private static long totalLatency = 0;
    private static int sampleCount = 0;
    private static long minLatency = Long.MAX_VALUE;
    private static long maxLatency = 0;

    private static boolean enabled = true;
    private static final int MAX_SAMPLES = 1000;

    /**
     * 입력 이벤트 기록
     */
    public static void recordInput() {
        if (!enabled) return;
        lastInputTime = System.nanoTime();
    }

    /**
     * 렌더링 완료 기록
     */
    public static void recordRender() {
        if (!enabled || lastInputTime == 0) return;

        lastRenderTime = System.nanoTime();
        long latencyNs = lastRenderTime - lastInputTime;
        long latencyMs = latencyNs / 1_000_000;

        // 통계 업데이트
        totalLatency += latencyMs;
        sampleCount++;

        if (latencyMs < minLatency) minLatency = latencyMs;
        if (latencyMs > maxLatency) maxLatency = latencyMs;

        // 샘플이 너무 많으면 리셋
        if (sampleCount >= MAX_SAMPLES) {
            resetStatistics();
        }

        // 목표 초과 시 경고 (16ms = 1 프레임)
        if (latencyMs > 16) {
            LOGGER.debug("High input latency: {}ms", latencyMs);
        }

        lastInputTime = 0; // 리셋
    }

    /**
     * 평균 지연 시간 (ms)
     */
    public static float getAverageLatency() {
        if (sampleCount == 0) return 0;
        return (float) totalLatency / sampleCount;
    }

    /**
     * 최소 지연 시간 (ms)
     */
    public static long getMinLatency() {
        return minLatency == Long.MAX_VALUE ? 0 : minLatency;
    }

    /**
     * 최대 지연 시간 (ms)
     */
    public static long getMaxLatency() {
        return maxLatency;
    }

    /**
     * 마지막 지연 시간 (ms)
     */
    public static long getLastLatency() {
        if (lastRenderTime == 0 || lastInputTime == 0) return 0;
        return (lastRenderTime - lastInputTime) / 1_000_000;
    }

    /**
     * 통계 리셋
     */
    public static void resetStatistics() {
        totalLatency = 0;
        sampleCount = 0;
        minLatency = Long.MAX_VALUE;
        maxLatency = 0;
        LOGGER.debug("Input latency statistics reset");
    }

    /**
     * 활성화/비활성화
     */
    public static void setEnabled(boolean enable) {
        enabled = enable;
        LOGGER.debug("Input latency monitoring {}", enable ? "enabled" : "disabled");
    }

    /**
     * 통계 로깅
     */
    public static void logStatistics() {
        if (sampleCount == 0) {
            LOGGER.info("No input latency samples collected");
            return;
        }

        LOGGER.info("=== Input Latency Statistics ===");
        LOGGER.info("Samples: {}", sampleCount);
        LOGGER.info(String.format(Locale.ROOT, "Average: %.1fms", getAverageLatency()));
        LOGGER.info("Min: {}ms", getMinLatency());
        LOGGER.info("Max: {}ms", getMaxLatency());
        LOGGER.info("Target: < 16ms (60 FPS)");

        float avg = getAverageLatency();
        if (avg < 16) {
            LOGGER.info("Status: [GOOD] (within 1 frame)");
        } else if (avg < 33) {
            LOGGER.warn("Status: [WARN] WARNING (1-2 frames)");
        } else {
            LOGGER.error("Status: [BAD] (> 2 frames)");
        }
    }

    /**
     * 통계 문자열
     */
    public static String getStatistics() {
        if (sampleCount == 0) return "Latency: N/A";
        return String.format("Latency: %.1fms (min: %d, max: %d)",
            getAverageLatency(), getMinLatency(), getMaxLatency());
    }

    /**
     * 목표 달성 여부
     */
    public static boolean isTargetMet() {
        return getAverageLatency() < 16.0f;
    }
}

