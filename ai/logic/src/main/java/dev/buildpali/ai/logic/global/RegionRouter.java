package dev.buildpali.ai.logic.global;

import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.stream.Collectors;

/**
 * 리전 라우터
 *
 * 사용자 위치와 리전 상태를 기반으로 최적의 리전 선택
 */
public class RegionRouter {

    private Map<String, RegionConfig> regions = new ConcurrentHashMap<>();
    private Map<String, Integer> routingStats = new ConcurrentHashMap<>();

    /**
     * 리전 추가
     */
    public void addRegion(RegionConfig region) {
        regions.put(region.getRegionId(), region);
        routingStats.put(region.getRegionId(), 0);
    }

    /**
     * 최적 리전 선택
     */
    public String selectOptimalRegion(GlobalDeploymentManager.UserLocation userLocation) {
        // 1. 건강한 리전만 고려
        List<RegionConfig> healthyRegions = regions.values().stream()
            .filter(RegionConfig::isHealthy)
            .collect(Collectors.toList());

        if (healthyRegions.isEmpty()) {
            // 모두 장애 시 첫 리전 반환
            return regions.keySet().iterator().next();
        }

        // 2. 지연시간 기반 선택
        RegionConfig optimalRegion = healthyRegions.stream()
            .min(Comparator.comparingDouble(r ->
                estimateLatency(r, userLocation)
            ))
            .orElse(healthyRegions.get(0));

        // 3. 라우팅 통계 업데이트
        routingStats.merge(optimalRegion.getRegionId(), 1, Integer::sum);

        return optimalRegion.getRegionId();
    }

    /**
     * 지연시간 예상
     */
    private double estimateLatency(RegionConfig region, GlobalDeploymentManager.UserLocation userLocation) {
        // 사용자 위치 기반 리전과의 거리 계산
        RegionConfig userRegion = new RegionConfig(
            "user",
            "User location",
            userLocation.latitude,
            userLocation.longitude
        );

        double networkLatency = region.estimatedLatencyMs(userRegion);

        // 리전 부하에 따른 가중치
        double loadFactor = 1.0;  // 0.5 (가벼움) ~ 2.0 (과부하)

        return networkLatency * loadFactor + region.getRecentLatencyMs();
    }

    /**
     * 라우팅 통계
     */
    public Map<String, Integer> getRoutingStatistics() {
        return new HashMap<>(routingStats);
    }

    /**
     * 라우팅 리포트
     */
    public String getRoutingReport() {
        StringBuilder sb = new StringBuilder();
        sb.append("📊 Routing Statistics\n\n");

        int totalRequests = routingStats.values().stream().mapToInt(Integer::intValue).sum();

        routingStats.forEach((regionId, count) -> {
            double percentage = totalRequests > 0 ? (double) count / totalRequests * 100 : 0;
            RegionConfig region = regions.get(regionId);
            String displayName = region != null ? region.getDisplayName() : regionId;
            sb.append(String.format(
                "%s: %d (%.1f%%)\n",
                displayName,
                count,
                percentage
            ));
        });

        sb.append(String.format("\nTotal requests: %d\n", totalRequests));

        return sb.toString();
    }
}

