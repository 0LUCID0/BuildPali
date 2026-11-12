package dev.buildpali.gui.platform.fabric.v1_21_1.client.performance;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * 메모리 프로파일링 모듈
 * 힙 메모리 사용량, GC 이벤트, 메모리 누수를 추적
 */
public class MemoryProfiler {
    private static final Logger LOGGER = LoggerFactory.getLogger("buildpali-memory");

    private static final Runtime runtime = Runtime.getRuntime();

    // 메모리 통계
    private static long lastTotalMemory = 0;
    private static long lastFreeMemory = 0;
    private static long lastUsedMemory = 0;
    private static long peakUsedMemory = 0;

    // GC 추적
    private static int gcCount = 0;
    private static long lastGcTime = System.currentTimeMillis();

    // 메모리 샘플링
    private static final int SAMPLE_SIZE = 100;
    private static final long[] memoryHistory = new long[SAMPLE_SIZE];
    private static int sampleIndex = 0;

    private static boolean enabled = true;

    /**
     * 메모리 프로파일링 업데이트 (매 프레임 호출)
     */
    public static void update() {
        if (!enabled) return;

        long totalMemory = runtime.totalMemory();
        long freeMemory = runtime.freeMemory();
        long usedMemory = totalMemory - freeMemory;

        // GC 감지 (메모리 급감)
        if (lastUsedMemory > 0 && usedMemory < lastUsedMemory * 0.7) {
            gcCount++;
            lastGcTime = System.currentTimeMillis();
            LOGGER.debug("GC detected - Memory dropped: {}MB -> {}MB",
                toMB(lastUsedMemory), toMB(usedMemory));
        }

        // 피크 메모리 추적
        if (usedMemory > peakUsedMemory) {
            peakUsedMemory = usedMemory;
        }

        // 메모리 히스토리 저장
        memoryHistory[sampleIndex] = usedMemory;
        sampleIndex = (sampleIndex + 1) % SAMPLE_SIZE;

        lastTotalMemory = totalMemory;
        lastFreeMemory = freeMemory;
        lastUsedMemory = usedMemory;
    }

    /**
     * 현재 사용 중인 메모리 (바이트)
     */
    public static long getUsedMemory() {
        return lastUsedMemory;
    }

    /**
     * 현재 사용 중인 메모리 (MB)
     */
    public static long getUsedMemoryMB() {
        return toMB(lastUsedMemory);
    }

    /**
     * 전체 할당된 메모리 (MB)
     */
    public static long getTotalMemoryMB() {
        return toMB(lastTotalMemory);
    }

    /**
     * 최대 가용 메모리 (MB)
     */
    public static long getMaxMemoryMB() {
        return toMB(runtime.maxMemory());
    }

    /**
     * 사용 가능한 메모리 (MB)
     */
    public static long getFreeMemoryMB() {
        return toMB(lastFreeMemory);
    }

    /**
     * 피크 메모리 사용량 (MB)
     */
    public static long getPeakMemoryMB() {
        return toMB(peakUsedMemory);
    }

    /**
     * 메모리 사용률 (%)
     */
    public static float getMemoryUsagePercent() {
        long maxMemory = runtime.maxMemory();
        return (float) lastUsedMemory / maxMemory * 100;
    }

    /**
     * GC 발생 횟수
     */
    public static int getGCCount() {
        return gcCount;
    }

    /**
     * 마지막 GC 이후 경과 시간 (ms)
     */
    public static long getTimeSinceLastGC() {
        return System.currentTimeMillis() - lastGcTime;
    }

    /**
     * 평균 메모리 사용량 (MB)
     */
    public static long getAverageMemoryMB() {
        long total = 0;
        int count = 0;

        for (long memory : memoryHistory) {
            if (memory > 0) {
                total += memory;
                count++;
            }
        }

        return count > 0 ? toMB(total / count) : 0;
    }

    /**
     * 메모리 누수 의심 여부
     */
    public static boolean isPossibleMemoryLeak() {
        // 평균 메모리가 최대 메모리의 80% 이상이고
        // GC가 자주 발생하면 메모리 누수 의심
        float avgUsage = (float) getAverageMemoryMB() / getMaxMemoryMB() * 100;
        long timeSinceGC = getTimeSinceLastGC();

        return avgUsage > 80 && timeSinceGC < 1000;
    }

    /**
     * GC 강제 실행 (디버그용)
     */
    public static void forceGC() {
        LOGGER.info("Forcing garbage collection...");
        long beforeGC = getUsedMemoryMB();
        System.gc();

        try {
            Thread.sleep(100); // GC가 완료될 때까지 대기
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }

        update();
        long afterGC = getUsedMemoryMB();
        LOGGER.info("GC completed - Freed {}MB", beforeGC - afterGC);
    }

    /**
     * 메모리 통계 로깅
     */
    public static void logStatistics() {
        LOGGER.info("=== Memory Statistics ===");
        LOGGER.info("Used: {}MB / {}MB ({}%)",
            getUsedMemoryMB(), getMaxMemoryMB(),
            String.format("%.1f", getMemoryUsagePercent()));
        LOGGER.info("Average: {}MB", getAverageMemoryMB());
        LOGGER.info("Peak: {}MB", getPeakMemoryMB());
        LOGGER.info("GC Count: {} (Last: {}ms ago)",
            gcCount, getTimeSinceLastGC());

        if (isPossibleMemoryLeak()) {
            LOGGER.warn("[WARN] Possible memory leak detected!");
        }
    }

    /**
     * 메모리 상태 등급
     */
    public static String getMemoryGrade() {
        float usage = getMemoryUsagePercent();

        if (usage < 50) return "Excellent (A+)";
        if (usage < 65) return "Good (A)";
        if (usage < 75) return "Fair (B)";
        if (usage < 85) return "Poor (C)";
        return "Critical (D)";
    }

    /**
     * 메모리 최적화 제안
     */
    public static String getSuggestion() {
        float usage = getMemoryUsagePercent();

        if (usage > 85) {
            return "Critical: Force GC or increase heap size";
        } else if (usage > 75) {
            return "High: Review object allocations";
        } else if (isPossibleMemoryLeak()) {
            return "Warning: Possible memory leak detected";
        } else if (gcCount > 100) {
            return "Frequent GC: Consider object pooling";
        }

        return "Memory usage is healthy";
    }

    /**
     * 통계 리셋
     */
    public static void resetStatistics() {
        gcCount = 0;
        peakUsedMemory = 0;
        sampleIndex = 0;
        for (int i = 0; i < SAMPLE_SIZE; i++) {
            memoryHistory[i] = 0;
        }
        LOGGER.debug("Memory statistics reset");
    }

    /**
     * 프로파일링 활성화/비활성화
     */
    public static void setEnabled(boolean enable) {
        enabled = enable;
        LOGGER.debug("Memory profiling {}", enable ? "enabled" : "disabled");
    }

    /**
     * 메모리 보고서 생성
     */
    public static String generateReport() {
        StringBuilder report = new StringBuilder();
        report.append("=== Memory Profile Report ===\n");
        report.append(String.format("Used: %dMB / %dMB (%.1f%%)\n",
            getUsedMemoryMB(), getMaxMemoryMB(), getMemoryUsagePercent()));
        report.append(String.format("Average: %dMB\n", getAverageMemoryMB()));
        report.append(String.format("Peak: %dMB\n", getPeakMemoryMB()));
        report.append(String.format("GC Events: %d (Last: %dms ago)\n",
            gcCount, getTimeSinceLastGC()));
        report.append(String.format("Grade: %s\n", getMemoryGrade()));
        report.append(String.format("Suggestion: %s\n", getSuggestion()));

        return report.toString();
    }

    /**
     * 바이트를 MB로 변환
     */
    private static long toMB(long bytes) {
        return bytes / 1024 / 1024;
    }

    /**
     * 프로파일링이 활성화되어 있는지 확인
     */
    public static boolean isEnabled() {
        return enabled;
    }
}

