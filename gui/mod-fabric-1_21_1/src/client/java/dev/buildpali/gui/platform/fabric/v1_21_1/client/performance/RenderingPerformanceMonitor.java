package dev.buildpali.gui.platform.fabric.v1_21_1.client.performance;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;

/**
 * 렌더링 성능 모니터링 모듈
 * FPS, 드로우 콜, 렌더링 시간 등을 추적하여 병목 지점 식별
 */
public class RenderingPerformanceMonitor {
    private static final Logger LOGGER = LoggerFactory.getLogger("buildpali-performance");

    // FPS 추적
    private static long lastFrameTime = System.nanoTime();
    private static final Deque<Long> frameTimes = new ArrayDeque<>(100);
    private static int frameCount = 0;
    private static float currentFPS = 60.0f;
    private static float averageFPS = 60.0f;
    private static float minFPS = 60.0f;
    private static float maxFPS = 60.0f;

    // 렌더 호출 추적
    private static int drawCallsThisFrame = 0;
    private static int totalDrawCalls = 0;
    private static int averageDrawCalls = 0;

    // 렌더링 시간 추적
    private static long frameStartTime = 0;
    private static long frameEndTime = 0;
    private static float frameTimeMs = 16.67f; // 60 FPS 기준
    private static float averageFrameTimeMs = 16.67f;

    // 섹션별 성능 추적
    private static final Map<String, Long> sectionTimings = new HashMap<>();
    private static final Map<String, Long> sectionStartTimes = new HashMap<>();

    // 성능 모니터링 활성화 여부
    private static boolean enabled = true;
    private static boolean detailedLogging = false;

    /**
     * 프레임 시작 표시
     */
    public static void startFrame() {
        if (!enabled) return;

        frameStartTime = System.nanoTime();
        drawCallsThisFrame = 0;
    }

    /**
     * 프레임 종료 및 성능 계산
     */
    public static void endFrame() {
        if (!enabled) return;

        frameEndTime = System.nanoTime();
        long frameDuration = frameEndTime - frameStartTime;

        // FPS 계산
        frameCount++;
        frameTimes.addLast(frameDuration);
        if (frameTimes.size() > 100) {
            frameTimes.removeFirst();
        }

        // 현재 FPS
        currentFPS = 1_000_000_000.0f / frameDuration;

        // 평균 FPS (최근 100 프레임)
        long totalTime = 0;
        for (Long time : frameTimes) {
            totalTime += time;
        }
        averageFPS = 1_000_000_000.0f / (totalTime / (float) frameTimes.size());

        // 최소/최대 FPS 업데이트
        if (currentFPS < minFPS) minFPS = currentFPS;
        if (currentFPS > maxFPS) maxFPS = currentFPS;

        // 프레임 시간 (ms)
        frameTimeMs = frameDuration / 1_000_000.0f;
        averageFrameTimeMs = (totalTime / frameTimes.size()) / 1_000_000.0f;

        // 드로우 콜 통계
        totalDrawCalls += drawCallsThisFrame;
        averageDrawCalls = totalDrawCalls / frameCount;

        // 1초마다 로그 (60프레임)
        if (detailedLogging && frameCount % 60 == 0) {
            logPerformanceStats();
        }
    }

    /**
     * 드로우 콜 기록
     */
    public static void recordDrawCall() {
        if (!enabled) return;
        drawCallsThisFrame++;
    }

    /**
     * 드로우 콜 여러 개 기록
     */
    public static void recordDrawCalls(int count) {
        if (!enabled) return;
        drawCallsThisFrame += count;
    }

    /**
     * 섹션 타이밍 시작
     */
    public static void startSection(String sectionName) {
        if (!enabled) return;
        sectionStartTimes.put(sectionName, System.nanoTime());
    }

    /**
     * 섹션 타이밍 종료
     */
    public static void endSection(String sectionName) {
        if (!enabled) return;

        Long startTime = sectionStartTimes.get(sectionName);
        if (startTime != null) {
            long duration = System.nanoTime() - startTime;
            sectionTimings.put(sectionName, duration);
            sectionStartTimes.remove(sectionName);
        }
    }

    /**
     * 현재 FPS
     */
    public static float getCurrentFPS() {
        return currentFPS;
    }

    /**
     * 평균 FPS
     */
    public static float getAverageFPS() {
        return averageFPS;
    }

    /**
     * 최소 FPS
     */
    public static float getMinFPS() {
        return minFPS;
    }

    /**
     * 최대 FPS
     */
    public static float getMaxFPS() {
        return maxFPS;
    }

    /**
     * 현재 프레임 시간 (ms)
     */
    public static float getFrameTimeMs() {
        return frameTimeMs;
    }

    /**
     * 평균 프레임 시간 (ms)
     */
    public static float getAverageFrameTimeMs() {
        return averageFrameTimeMs;
    }

    /**
     * 이번 프레임 드로우 콜 수
     */
    public static int getDrawCallsThisFrame() {
        return drawCallsThisFrame;
    }

    /**
     * 평균 드로우 콜 수
     */
    public static int getAverageDrawCalls() {
        return averageDrawCalls;
    }

    /**
     * 섹션 타이밍 가져오기 (ns)
     */
    public static long getSectionTiming(String sectionName) {
        return sectionTimings.getOrDefault(sectionName, 0L);
    }

    /**
     * 섹션 타이밍 가져오기 (ms)
     */
    public static float getSectionTimingMs(String sectionName) {
        return getSectionTiming(sectionName) / 1_000_000.0f;
    }

    /**
     * 성능 통계 로깅
     */
    public static void logPerformanceStats() {
        LOGGER.info("=== Rendering Performance ===");
        LOGGER.info(String.format(Locale.ROOT, "FPS: Current=%.1f, Avg=%.1f, Min=%.1f, Max=%.1f",
            currentFPS, averageFPS, minFPS, maxFPS));
        LOGGER.info(String.format(Locale.ROOT, "Frame Time: Current=%.2fms, Avg=%.2fms",
            frameTimeMs, averageFrameTimeMs));
        LOGGER.info("Draw Calls: Current={}, Avg={}",
            drawCallsThisFrame, averageDrawCalls);

        if (!sectionTimings.isEmpty()) {
            LOGGER.info("Section Timings:");
            sectionTimings.forEach((name, time) -> {
                LOGGER.info(String.format(Locale.ROOT, "  %s: %.2fms", name, time / 1_000_000.0f));
            });
        }
    }

    /**
     * 성능 통계 리셋
     */
    public static void resetStats() {
        frameCount = 0;
        totalDrawCalls = 0;
        averageDrawCalls = 0;
        minFPS = currentFPS;
        maxFPS = currentFPS;
        frameTimes.clear();
        sectionTimings.clear();
        sectionStartTimes.clear();
        LOGGER.debug("Performance stats reset");
    }

    /**
     * 성능 모니터링 활성화/비활성화
     */
    public static void setEnabled(boolean enable) {
        enabled = enable;
        LOGGER.debug("Performance monitoring {}", enable ? "enabled" : "disabled");
    }

    /**
     * 상세 로깅 활성화/비활성화
     */
    public static void setDetailedLogging(boolean enable) {
        detailedLogging = enable;
        LOGGER.debug("Detailed logging {}", enable ? "enabled" : "disabled");
    }

    /**
     * 성능 보고서 생성 (디버그용)
     */
    public static String generateReport() {
        StringBuilder report = new StringBuilder();
        report.append("=== Rendering Performance Report ===\n");
        report.append(String.format("Total Frames: %d\n", frameCount));
        report.append(String.format("FPS: Current=%.1f, Avg=%.1f, Min=%.1f, Max=%.1f\n",
            currentFPS, averageFPS, minFPS, maxFPS));
        report.append(String.format("Frame Time: Current=%.2fms, Avg=%.2fms\n",
            frameTimeMs, averageFrameTimeMs));
        report.append(String.format("Draw Calls: Current=%d, Avg=%d\n",
            drawCallsThisFrame, averageDrawCalls));

        if (!sectionTimings.isEmpty()) {
            report.append("\nSection Timings:\n");
            sectionTimings.forEach((name, time) -> {
                report.append(String.format("  %s: %.2fms\n", name, time / 1_000_000.0f));
            });
        }

        return report.toString();
    }

    /**
     * 성능 등급 평가
     */
    public static String getPerformanceGrade() {
        if (averageFPS >= 60) return "Excellent (A+)";
        if (averageFPS >= 50) return "Good (A)";
        if (averageFPS >= 40) return "Fair (B)";
        if (averageFPS >= 30) return "Poor (C)";
        return "Very Poor (D)";
    }

    /**
     * 병목 지점 식별
     */
    public static String identifyBottleneck() {
        if (averageDrawCalls > 1000) {
            return "Too many draw calls (>1000) - Consider batching";
        }
        if (averageFrameTimeMs > 33) {
            return "Frame time too high (>33ms) - GPU or CPU bottleneck";
        }
        if (averageFPS < 30) {
            return "Low FPS (<30) - Check rendering complexity";
        }
        return "No obvious bottleneck detected";
    }

    /**
     * 성능 모니터링이 활성화되어 있는지 확인
     */
    public static boolean isEnabled() {
        return enabled;
    }
}

