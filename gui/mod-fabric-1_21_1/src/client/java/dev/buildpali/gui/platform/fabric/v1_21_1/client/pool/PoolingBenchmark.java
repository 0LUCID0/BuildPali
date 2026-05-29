package dev.buildpali.gui.platform.fabric.v1_21_1.client.pool;

import dev.buildpali.gui.platform.fabric.v1_21_1.client.performance.MemoryProfiler;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * 객체 풀링 성능 벤치마크
 *
 * 풀링 전후 성능 비교를 위한 도구
 */
public class PoolingBenchmark {
    private static final Logger LOGGER = LoggerFactory.getLogger("buildpali-pool-benchmark");

    private static long totalAllocations = 0;
    private static long pooledAllocations = 0;
    private static long startTime = 0;
    private static long startMemory = 0;

    /**
     * 벤치마크 시작
     */
    public static void start() {
        startTime = System.currentTimeMillis();
        startMemory = MemoryProfiler.getUsedMemoryMB();
        totalAllocations = 0;
        pooledAllocations = 0;

        // 풀 통계 리셋
        ObjectPoolManager.resetAllStatistics();

        LOGGER.info("=== Pooling Benchmark Started ===");
        LOGGER.info("Start memory: {}MB", startMemory);
    }

    /**
     * 일반 할당 기록
     */
    public static void recordAllocation() {
        totalAllocations++;
    }

    /**
     * 풀 사용 기록
     */
    public static void recordPooledAllocation() {
        pooledAllocations++;
    }

    /**
     * 벤치마크 종료 및 결과 출력
     */
    public static void end() {
        long endTime = System.currentTimeMillis();
        long endMemory = MemoryProfiler.getUsedMemoryMB();
        long duration = endTime - startTime;
        long memoryDelta = endMemory - startMemory;

        LOGGER.info("=== Pooling Benchmark Results ===");
        LOGGER.info("Duration: {}ms", duration);
        LOGGER.info("Memory delta: {}MB", memoryDelta);
        LOGGER.info("Total allocations: {}", totalAllocations);
        LOGGER.info("Pooled allocations: {}", pooledAllocations);
        LOGGER.info("Pool reuse rate: {:.1f}%", ObjectPoolManager.getTotalReuseRate());

        // 풀 상세 통계
        ObjectPoolManager.logAllStatistics();

        // 추정 절감량
        if (duration > 0) {
            float allocPerSecond = (float) totalAllocations / (duration / 1000f);
            LOGGER.info("Allocation rate: {:.1f}/sec", allocPerSecond);
        }

        LOGGER.info("=================================");
    }

    /**
     * 현재 통계 스냅샷
     */
    public static String getSnapshot() {
        StringBuilder sb = new StringBuilder();
        sb.append("Alloc: ").append(totalAllocations);
        sb.append(" | Pooled: ").append(pooledAllocations);
        sb.append(" | Reuse: ").append(String.format("%.1f%%", ObjectPoolManager.getTotalReuseRate()));
        return sb.toString();
    }
}

