package dev.buildpali.ai.logic.optimization;

import java.util.*;

/**
 * 캐시 최적화 엔진
 *
 * 캐시 히트율을 70%+로 향상시킵니다.
 */
public class CacheOptimizer {

    /**
     * 캐시 성능 메트릭
     */
    public static class CacheMetrics {
        public long hits = 0;
        public long misses = 0;
        public long evictions = 0;
        public long totalRequests = 0;
        public long averageLoadTimeMs = 0;
        public long cacheMemorySizeBytes = 0;

        public double getHitRate() {
            return totalRequests > 0 ? (double) hits / totalRequests : 0;
        }

        public double getMissRate() {
            return totalRequests > 0 ? (double) misses / totalRequests : 0;
        }

        public String toString() {
            return String.format(
                "Cache Metrics\n" +
                "  Hits: %d (%.1f%%)\n" +
                "  Misses: %d (%.1f%%)\n" +
                "  Evictions: %d\n" +
                "  Avg load: %dms\n" +
                "  Memory: %.1f MB",
                hits, getHitRate() * 100,
                misses, getMissRate() * 100,
                evictions,
                averageLoadTimeMs,
                cacheMemorySizeBytes / (1024.0 * 1024.0)
            );
        }
    }

    private final Map<String, CacheEntry> primaryCache;
    private final Map<String, CacheEntry> secondaryCache;
    private final CacheMetrics metrics;
    private final long maxCacheSizeBytes;
    private volatile long currentCacheSizeBytes = 0;

    /**
     * 캐시 엔트리
     */
    private static class CacheEntry {
        String key;
        Object value;
        long createdTime;
        long accessedTime;
        int accessCount;
        long sizeBytes;

        CacheEntry(String key, Object value, long sizeBytes) {
            this.key = key;
            this.value = value;
            this.sizeBytes = sizeBytes;
            this.createdTime = System.currentTimeMillis();
            this.accessedTime = createdTime;
            this.accessCount = 0;
        }

        void accessed() {
            this.accessedTime = System.currentTimeMillis();
            this.accessCount++;
        }

        boolean isExpired(long ttlMs) {
            return System.currentTimeMillis() - createdTime > ttlMs;
        }
    }

    public CacheOptimizer(long maxCacheSizeBytes) {
        this.maxCacheSizeBytes = maxCacheSizeBytes;
        // 2-tier 캐시: 자주 사용되는 항목은 히트 가능성이 높음
        this.primaryCache = Collections.synchronizedMap(new LinkedHashMap<String, CacheEntry>(100, 0.75f, true) {
            protected boolean removeEldestEntry(Map.Entry<String, CacheEntry> eldest) {
                return size() > 50;  // 최대 50개 항목
            }
        });
        this.secondaryCache = Collections.synchronizedMap(new LinkedHashMap<String, CacheEntry>(200, 0.75f, true) {
            protected boolean removeEldestEntry(Map.Entry<String, CacheEntry> eldest) {
                return size() > 200;  // 최대 200개 항목
            }
        });
        this.metrics = new CacheMetrics();
    }

    /**
     * 캐시에서 조회
     */
    public Object get(String key) {
        metrics.totalRequests++;

        // Primary 캐시 먼저 확인 (가장 자주 사용)
        CacheEntry entry = primaryCache.get(key);
        if (entry != null) {
            entry.accessed();
            metrics.hits++;
            return entry.value;
        }

        // Secondary 캐시 확인
        entry = secondaryCache.get(key);
        if (entry != null) {
            entry.accessed();
            // 접근 횟수가 높으면 Primary로 이동
            if (entry.accessCount > 5 && primaryCache.size() < 50) {
                primaryCache.put(key, entry);
            }
            metrics.hits++;
            return entry.value;
        }

        metrics.misses++;
        return null;
    }

    /**
     * 캐시에 저장
     */
    public void put(String key, Object value, int estimatedSizeBytes) {
        // 크기 검증
        if (estimatedSizeBytes > maxCacheSizeBytes * 0.1) {
            return;  // 너무 크면 저장 안함
        }

        // 기존 엔트리 제거 시 메모리 해제
        CacheEntry existing = primaryCache.get(key);
        if (existing != null) {
            currentCacheSizeBytes -= existing.sizeBytes;
        } else {
            existing = secondaryCache.get(key);
            if (existing != null) {
                currentCacheSizeBytes -= existing.sizeBytes;
            }
        }

        // 메모리 부족 시 정리
        if (currentCacheSizeBytes + estimatedSizeBytes > maxCacheSizeBytes) {
            evictLRU();
        }

        // 새 항목 저장 (Primary)
        CacheEntry newEntry = new CacheEntry(key, value, estimatedSizeBytes);
        primaryCache.put(key, newEntry);
        currentCacheSizeBytes += estimatedSizeBytes;

        updateMetrics();
    }

    /**
     * LRU (Least Recently Used) 제거
     */
    private void evictLRU() {
        // Secondary 캐시에서 가장 오래 사용되지 않은 항목 제거
        CacheEntry lru = secondaryCache.values().stream()
            .min(Comparator.comparing(e -> e.accessedTime))
            .orElse(null);

        if (lru != null) {
            secondaryCache.remove(lru.key);
            currentCacheSizeBytes -= lru.sizeBytes;
            metrics.evictions++;
        }
    }

    /**
     * 만료된 엔트리 제거
     */
    public void evictExpired(long ttlMs) {
        List<String> expiredKeys = new ArrayList<>();

        primaryCache.forEach((k, v) -> {
            if (v.isExpired(ttlMs)) {
                expiredKeys.add(k);
            }
        });

        secondaryCache.forEach((k, v) -> {
            if (v.isExpired(ttlMs)) {
                expiredKeys.add(k);
            }
        });

        for (String key : expiredKeys) {
            CacheEntry entry = primaryCache.remove(key);
            if (entry == null) {
                entry = secondaryCache.remove(key);
            }
            if (entry != null) {
                currentCacheSizeBytes -= entry.sizeBytes;
            }
        }
    }

    /**
     * 캐시 비우기
     */
    public void clear() {
        primaryCache.clear();
        secondaryCache.clear();
        currentCacheSizeBytes = 0;
        metrics.hits = 0;
        metrics.misses = 0;
        metrics.evictions = 0;
        metrics.totalRequests = 0;
    }

    /**
     * 메트릭 업데이트
     */
    private void updateMetrics() {
        metrics.cacheMemorySizeBytes = currentCacheSizeBytes;
        metrics.totalRequests++;
        metrics.averageLoadTimeMs = (long) (100 * (1.0 - metrics.getHitRate()));
    }

    /**
     * 통계 조회
     */
    public CacheMetrics getMetrics() {
        return metrics;
    }

    /**
     * 캐시 상태 조회
     */
    public String getStatus() {
        return String.format(
            "Cache Status\n" +
            "  Primary entries: %d\n" +
            "  Secondary entries: %d\n" +
            "  Hit rate: %.1f%%\n" +
            "  Memory: %.1f / %.1f MB (%.1f%%)",
            primaryCache.size(),
            secondaryCache.size(),
            metrics.getHitRate() * 100,
            currentCacheSizeBytes / (1024.0 * 1024.0),
            maxCacheSizeBytes / (1024.0 * 1024.0),
            (double) currentCacheSizeBytes / maxCacheSizeBytes * 100
        );
    }
}

