package dev.buildpali.gui.platform.fabric.v1_21_1.client.render;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import java.util.HashMap;
import java.util.Map;

/**
 * 렌더링 캐시 관리 모듈
 * 정적 콘텐츠를 캐시하여 불필요한 재렌더링 방지
 */
public class RenderCacheManager {
    private static final Logger LOGGER = LoggerFactory.getLogger("buildpali-cache");

    /**
     * 캐시 항목
     */
    private static class CacheEntry {
        Object data;
        long timestamp;
        long accessCount;
        boolean dirty;

        CacheEntry(Object data) {
            this.data = data;
            this.timestamp = System.currentTimeMillis();
            this.accessCount = 0;
            this.dirty = false;
        }

        void markDirty() {
            this.dirty = true;
        }

        void markClean() {
            this.dirty = false;
            this.timestamp = System.currentTimeMillis();
        }

        void access() {
            this.accessCount++;
        }
    }

    // 캐시 저장소
    private static final Map<String, CacheEntry> cache = new HashMap<>();
    private static boolean cacheEnabled = true;
    private static long cacheHits = 0;
    private static long cacheMisses = 0;
    private static int maxCacheSize = 1000;

    /**
     * 캐시에 데이터 저장
     */
    public static void put(String key, Object data) {
        if (!cacheEnabled) return;

        // 캐시 크기 제한 확인
        if (cache.size() >= maxCacheSize) {
            evictOldestEntry();
        }

        CacheEntry entry = cache.get(key);
        if (entry != null) {
            entry.data = data;
            entry.markClean();
        } else {
            cache.put(key, new CacheEntry(data));
        }
    }

    /**
     * 캐시에서 데이터 가져오기
     */
    public static Object get(String key) {
        if (!cacheEnabled) {
            cacheMisses++;
            return null;
        }

        CacheEntry entry = cache.get(key);
        if (entry != null && !entry.dirty) {
            entry.access();
            cacheHits++;
            return entry.data;
        }

        cacheMisses++;
        return null;
    }

    /**
     * 캐시 항목이 유효한지 확인
     */
    public static boolean isValid(String key) {
        if (!cacheEnabled) return false;

        CacheEntry entry = cache.get(key);
        return entry != null && !entry.dirty;
    }

    /**
     * 캐시 항목을 더티로 표시 (재렌더링 필요)
     */
    public static void markDirty(String key) {
        CacheEntry entry = cache.get(key);
        if (entry != null) {
            entry.markDirty();
        }
    }

    /**
     * 모든 캐시를 더티로 표시
     */
    public static void markAllDirty() {
        for (CacheEntry entry : cache.values()) {
            entry.markDirty();
        }
        LOGGER.debug("All cache entries marked dirty");
    }

    /**
     * 특정 캐시 항목 제거
     */
    public static void remove(String key) {
        cache.remove(key);
    }

    /**
     * 모든 캐시 클리어
     */
    public static void clear() {
        int size = cache.size();
        cache.clear();
        cacheHits = 0;
        cacheMisses = 0;
        LOGGER.info("Cache cleared ({} entries removed)", size);
    }

    /**
     * 오래된 항목 제거 (LRU)
     */
    private static void evictOldestEntry() {
        if (cache.isEmpty()) return;

        String oldestKey = null;
        long oldestTime = Long.MAX_VALUE;

        for (Map.Entry<String, CacheEntry> entry : cache.entrySet()) {
            if (entry.getValue().timestamp < oldestTime) {
                oldestTime = entry.getValue().timestamp;
                oldestKey = entry.getKey();
            }
        }

        if (oldestKey != null) {
            cache.remove(oldestKey);
            LOGGER.debug("Evicted cache entry: {}", oldestKey);
        }
    }

    /**
     * 캐시 적중률
     */
    public static float getHitRate() {
        long total = cacheHits + cacheMisses;
        if (total == 0) return 0.0f;
        return (float) cacheHits / total;
    }

    /**
     * 캐시 크기
     */
    public static int getSize() {
        return cache.size();
    }

    /**
     * 캐시 적중 횟수
     */
    public static long getCacheHits() {
        return cacheHits;
    }

    /**
     * 캐시 미스 횟수
     */
    public static long getCacheMisses() {
        return cacheMisses;
    }

    /**
     * 캐시 활성화/비활성화
     */
    public static void setEnabled(boolean enabled) {
        cacheEnabled = enabled;
        LOGGER.info("Cache {}", enabled ? "enabled" : "disabled");
    }

    /**
     * 최대 캐시 크기 설정
     */
    public static void setMaxCacheSize(int size) {
        maxCacheSize = size;
        LOGGER.info("Max cache size set to: {}", size);
    }

    /**
     * 캐시 통계
     */
    public static String getStatistics() {
        StringBuilder stats = new StringBuilder();
        stats.append("=== Render Cache Statistics ===\n");
        stats.append(String.format("Cache Size: %d / %d\n", cache.size(), maxCacheSize));
        stats.append(String.format("Cache Hits: %d\n", cacheHits));
        stats.append(String.format("Cache Misses: %d\n", cacheMisses));
        stats.append(String.format("Hit Rate: %.1f%%\n", getHitRate() * 100));

        // 가장 많이 액세스된 항목
        String mostAccessed = null;
        long maxAccess = 0;
        for (Map.Entry<String, CacheEntry> entry : cache.entrySet()) {
            if (entry.getValue().accessCount > maxAccess) {
                maxAccess = entry.getValue().accessCount;
                mostAccessed = entry.getKey();
            }
        }

        if (mostAccessed != null) {
            stats.append(String.format("Most Accessed: %s (%d times)\n", mostAccessed, maxAccess));
        }

        return stats.toString();
    }

    /**
     * 캐시 통계 리셋
     */
    public static void resetStatistics() {
        cacheHits = 0;
        cacheMisses = 0;
        LOGGER.info("Cache statistics reset");
    }

    /**
     * 더티 항목 수
     */
    public static int getDirtyCount() {
        int count = 0;
        for (CacheEntry entry : cache.values()) {
            if (entry.dirty) count++;
        }
        return count;
    }

    /**
     * 캐시가 활성화되어 있는지 확인
     */
    public static boolean isEnabled() {
        return cacheEnabled;
    }
}
