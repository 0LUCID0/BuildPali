package dev.buildpali.gui.platform.fabric.v1_21_1.client.pool;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * 전역 객체 풀 관리자
 */
public class ObjectPoolManager {
    private static final Logger LOGGER = LoggerFactory.getLogger("buildpali-pool-manager");

    // 일반적인 객체 풀들
    private static ObjectPool<StringBuilder> stringBuilderPool;
    private static ObjectPool<java.util.ArrayList<?>> arrayListPool;
    private static ObjectPool<java.util.HashMap<?, ?>> hashMapPool;
    private static ObjectPool<java.util.HashSet<?>> hashSetPool;

    static {
        // StringBuilder 풀 (문자열 조작용)
        stringBuilderPool = new ObjectPool<>(
            () -> new StringBuilder(256),
            10,
            50
        );

        // ArrayList 풀 (임시 리스트용)
        arrayListPool = new ObjectPool<>(
            java.util.ArrayList::new,
            10,
            50
        );

        // HashMap 풀 (임시 맵용)
        hashMapPool = new ObjectPool<>(
            java.util.HashMap::new,
            5,
            25
        );

        // HashSet 풀 (임시 세트용)
        hashSetPool = new ObjectPool<>(
            java.util.HashSet::new,
            5,
            25
        );
    }

    /**
     * StringBuilder 가져오기
     */
    public static StringBuilder acquireStringBuilder() {
        StringBuilder sb = stringBuilderPool.acquire();
        sb.setLength(0); // 초기화
        return sb;
    }

    /**
     * StringBuilder 반환
     */
    public static void releaseStringBuilder(StringBuilder sb) {
        stringBuilderPool.release(sb);
    }

    /**
     * ArrayList 가져오기
     */
    @SuppressWarnings("unchecked")
    public static <T> java.util.ArrayList<T> acquireArrayList() {
        java.util.ArrayList<?> list = arrayListPool.acquire();
        list.clear(); // 초기화
        return (java.util.ArrayList<T>) list;
    }

    /**
     * ArrayList 반환
     */
    public static void releaseArrayList(java.util.ArrayList<?> list) {
        arrayListPool.release(list);
    }

    /**
     * HashMap 가져오기
     */
    @SuppressWarnings("unchecked")
    public static <K, V> java.util.HashMap<K, V> acquireHashMap() {
        java.util.HashMap<?, ?> map = hashMapPool.acquire();
        map.clear(); // 초기화
        return (java.util.HashMap<K, V>) map;
    }

    /**
     * HashMap 반환
     */
    public static void releaseHashMap(java.util.HashMap<?, ?> map) {
        hashMapPool.release(map);
    }

    /**
     * HashSet 가져오기
     */
    @SuppressWarnings("unchecked")
    public static <T> java.util.HashSet<T> acquireHashSet() {
        java.util.HashSet<?> set = hashSetPool.acquire();
        set.clear(); // 초기화
        return (java.util.HashSet<T>) set;
    }

    /**
     * HashSet 반환
     */
    public static void releaseHashSet(java.util.HashSet<?> set) {
        hashSetPool.release(set);
    }

    /**
     * 모든 풀 통계 로깅
     */
    public static void logAllStatistics() {
        LOGGER.info("=== Object Pool Statistics ===");
        LOGGER.info("StringBuilder Pool:");
        stringBuilderPool.logStatistics();
        LOGGER.info("ArrayList Pool:");
        arrayListPool.logStatistics();
        LOGGER.info("HashMap Pool:");
        hashMapPool.logStatistics();
        LOGGER.info("HashSet Pool:");
        hashSetPool.logStatistics();
    }

    /**
     * 모든 풀 통계 리셋
     */
    public static void resetAllStatistics() {
        stringBuilderPool.resetStatistics();
        arrayListPool.resetStatistics();
        hashMapPool.resetStatistics();
        hashSetPool.resetStatistics();
        LOGGER.debug("All pool statistics reset");
    }

    /**
     * 모든 풀 정리
     */
    public static void clearAllPools() {
        stringBuilderPool.clear();
        arrayListPool.clear();
        hashMapPool.clear();
        hashSetPool.clear();
        LOGGER.debug("All pools cleared");
    }

    /**
     * 총 재사용률
     */
    public static float getTotalReuseRate() {
        float sbRate = stringBuilderPool.getReuseRate();
        float alRate = arrayListPool.getReuseRate();
        float hmRate = hashMapPool.getReuseRate();
        float hsRate = hashSetPool.getReuseRate();
        return (sbRate + alRate + hmRate + hsRate) / 4;
    }
}

