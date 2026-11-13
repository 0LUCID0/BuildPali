package dev.buildpali.gui.platform.fabric.v1_21_1.client.pool;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.function.Supplier;
import java.util.Locale;

/**
 * 객체 풀링 시스템
 * 자주 생성/삭제되는 객체를 재사용하여 GC 압력 감소
 */
public class ObjectPool<T> {
    private static final Logger LOGGER = LoggerFactory.getLogger("buildpali-pool");

    private final Deque<T> pool;
    private final Supplier<T> factory;
    private final int maxSize;
    private int totalCreated = 0;
    private int totalReused = 0;
    private int totalReturned = 0;

    /**
     * 객체 풀 생성
     *
     * @param factory 새 객체 생성 팩토리
     * @param initialSize 초기 풀 크기
     * @param maxSize 최대 풀 크기
     */
    public ObjectPool(Supplier<T> factory, int initialSize, int maxSize) {
        this.factory = factory;
        this.maxSize = maxSize;
        this.pool = new ArrayDeque<>(initialSize);

        // 초기 객체 생성
        for (int i = 0; i < initialSize; i++) {
            pool.add(factory.get());
            totalCreated++;
        }

        LOGGER.debug("Object pool created: initial={}, max={}", initialSize, maxSize);
    }

    /**
     * 풀에서 객체 가져오기
     */
    public T acquire() {
        T obj = pool.poll();

        if (obj == null) {
            // 풀이 비어있으면 새 객체 생성
            obj = factory.get();
            totalCreated++;
        } else {
            totalReused++;
        }

        return obj;
    }

    /**
     * 객체를 풀에 반환
     */
    public void release(T obj) {
        if (obj == null) return;

        if (pool.size() < maxSize) {
            pool.add(obj);
            totalReturned++;
        }
        // 최대 크기 초과 시 객체 버림 (GC 대상)
    }

    /**
     * 현재 풀 크기
     */
    public int getSize() {
        return pool.size();
    }

    /**
     * 총 생성된 객체 수
     */
    public int getTotalCreated() {
        return totalCreated;
    }

    /**
     * 재사용된 객체 수
     */
    public int getTotalReused() {
        return totalReused;
    }

    /**
     * 반환된 객체 수
     */
    public int getTotalReturned() {
        return totalReturned;
    }

    /**
     * 재사용률 (%)
     */
    public float getReuseRate() {
        int total = totalCreated + totalReused;
        if (total == 0) return 0;
        return (float) totalReused / total * 100;
    }

    /**
     * 풀 정리
     */
    public void clear() {
        pool.clear();
        LOGGER.debug("Object pool cleared");
    }

    /**
     * 통계 로깅
     */
    public void logStatistics() {
        LOGGER.info(String.format(Locale.ROOT, "Pool Stats - Size: %s/%s, Created: %s, Reused: %s (%.1f%%), Returned: %s",
            pool.size(), maxSize, totalCreated, totalReused, getReuseRate(), totalReturned));
    }

    /**
     * 통계 리셋
     */
    public void resetStatistics() {
        totalCreated = 0;
        totalReused = 0;
        totalReturned = 0;
    }
}

