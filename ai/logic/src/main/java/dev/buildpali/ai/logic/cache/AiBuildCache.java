package dev.buildpali.ai.logic.cache;

import java.util.*;
import java.util.stream.Collectors;

/**
 * AI 요청 캐싱 및 성능 최적화 시스템
 * - 유사 요청 패턴화
 * - 빌드 결과 재사용
 * - 실패 패턴 학습
 */
public final class AiBuildCache {

    /**
     * 캐시된 빌드 결과
     */
    static class CachedBuild {
        final String requestHash;
        final String buildStyle;
        final List<String> commandSequence;
        final int successScore;  // 0-100
        final long timestamp;
        int reuseCount;

        CachedBuild(String requestHash, String buildStyle, List<String> commands, int successScore) {
            this.requestHash = requestHash;
            this.buildStyle = buildStyle;
            this.commandSequence = Collections.unmodifiableList(new ArrayList<>(commands));
            this.successScore = successScore;
            this.timestamp = System.currentTimeMillis();
            this.reuseCount = 0;
        }

        void recordReuse() { this.reuseCount++; }

        boolean isRecent() {
            long ageMs = System.currentTimeMillis() - timestamp;
            return ageMs < 86400000;  // 24시간 이내
        }

        boolean isHighQuality() {
            return successScore >= 75 && reuseCount >= 2;
        }
    }

    private final Map<String, CachedBuild> buildCache = new LinkedHashMap<>();
    private final int maxCacheSize;
    private long totalCacheHits = 0;
    private long totalCacheMisses = 0;

    public AiBuildCache(int maxCacheSize) {
        this.maxCacheSize = maxCacheSize;
    }

    /**
     * 요청을 해시하여 캐시 키 생성
     */
    public static String hashRequest(String buildStyle, String contextInfo, String userRequest) {
        return (buildStyle + "|" + contextInfo).hashCode() + "_" + userRequest.hashCode();
    }

    /**
     * 유사한 빌드 결과가 캐시에 있는지 확인
     */
    public Optional<CachedBuild> lookupSimilar(String requestHash) {
        CachedBuild cached = buildCache.get(requestHash);
        if (cached != null && cached.isRecent()) {
            cached.recordReuse();
            totalCacheHits++;
            return Optional.of(cached);
        }
        totalCacheMisses++;
        return Optional.empty();
    }

    /**
     * 빌드 결과를 캐시에 저장
     */
    public void cacheBuild(String requestHash, String buildStyle, List<String> commands, int successScore) {
        if (buildCache.size() >= maxCacheSize) {
            // LRU 제거: 재사용 횟수가 적은 것 제거
            String lruKey = buildCache.entrySet().stream()
                .min(Comparator.comparingInt(e -> e.getValue().reuseCount))
                .map(Map.Entry::getKey)
                .orElse(null);
            if (lruKey != null) {
                buildCache.remove(lruKey);
            }
        }

        buildCache.put(requestHash, new CachedBuild(requestHash, buildStyle, commands, successScore));
    }

    /**
     * 고품질 캐시 추출 (성공률 높고 자주 재사용된 것)
     */
    public List<CachedBuild> getHighQualityPatterns() {
        return buildCache.values().stream()
            .filter(CachedBuild::isHighQuality)
            .sorted((a, b) -> Integer.compare(b.successScore, a.successScore))
            .collect(Collectors.toList());
    }

    /**
     * 캐시 통계
     */
    public String getCacheStats() {
        double hitRate = totalCacheHits + totalCacheMisses > 0
            ? (100.0 * totalCacheHits) / (totalCacheHits + totalCacheMisses)
            : 0;

        return String.format(
            "Cache Statistics:\n" +
            "  • Hits: %d | Misses: %d | Hit rate: %.1f%%\n" +
            "  • Cache size: %d/%d\n" +
            "  • High-quality patterns: %d",
            totalCacheHits,
            totalCacheMisses,
            hitRate,
            buildCache.size(),
            maxCacheSize,
            getHighQualityPatterns().size()
        );
    }

    /**
     * 월드 상태 스냅샷 (변경 감지용)
     */
    static class WorldSnapshot {
        final long timestamp;
        final Map<String, Integer> blockCounts;  // 블록 타입별 개수
        final int totalBlocks;

        WorldSnapshot(Map<String, Integer> blockCounts) {
            this.timestamp = System.currentTimeMillis();
            this.blockCounts = new HashMap<>(blockCounts);
            this.totalBlocks = blockCounts.values().stream().mapToInt(Integer::intValue).sum();
        }

        Map<String, Integer> getChanges(WorldSnapshot previous) {
            Map<String, Integer> changes = new HashMap<>();
            for (Map.Entry<String, Integer> entry : blockCounts.entrySet()) {
                int prev = previous.blockCounts.getOrDefault(entry.getKey(), 0);
                int diff = entry.getValue() - prev;
                if (diff != 0) {
                    changes.put(entry.getKey(), diff);
                }
            }
            return changes;
        }

        boolean isDifferent(WorldSnapshot other) {
            return !this.blockCounts.equals(other.blockCounts);
        }
    }

    private WorldSnapshot lastSnapshot;

    public void recordWorldSnapshot(Map<String, Integer> blockCounts) {
        this.lastSnapshot = new WorldSnapshot(blockCounts);
    }

    public boolean hasWorldChanged(Map<String, Integer> currentBlockCounts) {
        if (lastSnapshot == null) return true;
        WorldSnapshot current = new WorldSnapshot(currentBlockCounts);
        return current.isDifferent(lastSnapshot);
    }

    /**
     * 반복 요청 최적화: 동일한 요청이 연속된 경우
     */
    static class RequestPattern {
        String pattern;
        int count;
        long firstSeen;

        RequestPattern(String pattern) {
            this.pattern = pattern;
            this.count = 1;
            this.firstSeen = System.currentTimeMillis();
        }

        boolean isRepeating() {
            return count >= 3 && (System.currentTimeMillis() - firstSeen) < 60000;  // 60초 내 3회 이상
        }
    }

    private final Map<String, RequestPattern> requestPatterns = new LinkedHashMap<>();

    public void recordRequest(String normalizedRequest) {
        RequestPattern pattern = requestPatterns.computeIfAbsent(
            normalizedRequest,
            k -> new RequestPattern(k)
        );
        pattern.count++;
    }

    public Optional<String> detectRepeatingRequest() {
        return requestPatterns.values().stream()
            .filter(RequestPattern::isRepeating)
            .max(Comparator.comparingInt(p -> p.count))
            .map(p -> p.pattern);
    }
}

