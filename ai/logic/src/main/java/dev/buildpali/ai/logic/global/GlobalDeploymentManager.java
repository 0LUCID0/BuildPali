package dev.buildpali.ai.logic.global;

import java.time.LocalDateTime;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 글로벌 배포 관리자
 *
 * 다중 리전에 동시 배포하고 자동 페일오버를 관리합니다.
 */
public class GlobalDeploymentManager {

    private static final org.slf4j.Logger LOG = org.slf4j.LoggerFactory.getLogger("buildpali-ai");

    /**
     * 배포 결과
     */
    public static class DeploymentResult {
        public String version;
        public LocalDateTime deployTime;
        public Map<String, RegionDeploymentStatus> regionStatuses;
        public boolean allSuccessful;
        public double averageLatency;

        public DeploymentResult(String version) {
            this.version = version;
            this.deployTime = LocalDateTime.now();
            this.regionStatuses = new LinkedHashMap<>();
            this.allSuccessful = true;
            this.averageLatency = 0;
        }

        public String getStatus() {
            if (allSuccessful) return "ALL_SUCCESSFUL";
            if (regionStatuses.values().stream().anyMatch(s -> s.successful))
                return "PARTIAL_SUCCESS";
            return "FAILED";
        }

        public Map<String, Double> getLatency() {
            Map<String, Double> latencies = new LinkedHashMap<>();
            regionStatuses.forEach((region, status) ->
                latencies.put(region, status.latency)
            );
            return latencies;
        }

        public String toString() {
            StringBuilder sb = new StringBuilder();
            sb.append(String.format("Version %s Deployment Result\n", version));
            sb.append(String.format("Status: %s\n", getStatus()));
            sb.append(String.format("Avg latency: %.0fms\n\n", averageLatency));

            regionStatuses.forEach((region, status) -> {
                sb.append(String.format(
                    "%s: %s (%.0fms)\n",
                    region,
                    status.successful ? "✅" : "❌",
                    status.latency
                ));
            });

            return sb.toString();
        }
    }

    /**
     * 리전별 배포 상태
     */
    public static class RegionDeploymentStatus {
        public String regionId;
        public boolean successful;
        public double latency;
        public String message;

        public RegionDeploymentStatus(String regionId) {
            this.regionId = regionId;
            this.successful = false;
            this.latency = 0;
            this.message = "Pending";
        }
    }

    private final Map<String, RegionConfig> regions = new ConcurrentHashMap<>();
    private final RegionRouter router;
    private List<DeploymentResult> deploymentHistory = new ArrayList<>();

    public GlobalDeploymentManager() {
        this.router = new RegionRouter();
    }

    /**
     * 리전 추가
     */
    public void addRegion(String regionId, RegionConfig config) {
        regions.put(regionId, config);
        router.addRegion(config);
        LOG.info("{}", String.format("✅ Region added: %s", config.getDisplayName()));
    }

    /**
     * 모든 리전에 배포
     */
    public DeploymentResult deployToAllRegions(String version) {
        DeploymentResult result = new DeploymentResult(version);

        LOG.info("{}", String.format("\n🚀 Global deployment starting: %s\n", version));

        double totalLatency = 0;
        int successCount = 0;

        for (Map.Entry<String, RegionConfig> entry : regions.entrySet()) {
            String regionId = entry.getKey();
            RegionConfig region = entry.getValue();

            RegionDeploymentStatus status = deployToRegion(regionId, version);
            result.regionStatuses.put(regionId, status);

            if (status.successful) {
                successCount++;
                totalLatency += status.latency;
            } else {
                result.allSuccessful = false;
            }
        }

        result.averageLatency = successCount > 0 ? totalLatency / successCount : 0;

        LOG.info("{}", result);
        deploymentHistory.add(result);

        return result;
    }

    /**
     * 개별 리전 배포
     */
    private RegionDeploymentStatus deployToRegion(String regionId, String version) {
        RegionDeploymentStatus status = new RegionDeploymentStatus(regionId);
        RegionConfig region = regions.get(regionId);

        if (region == null) {
            status.message = "No regions";
            return status;
        }

        try {
            // 배포 시뮬레이션
            long startTime = System.currentTimeMillis();

            // 1. 상태 확인
            if (!region.isHealthy()) {
                status.message = "Region failure";
                return status;
            }

            // 2. 배포 실행
            Thread.sleep(100);  // 배포 시뮬레이션

            // 3. 헬스 체크
            double latency = region.getRecentLatencyMs();
            if (latency > 500) {
                status.message = "High latency";
                return status;
            }

            // 4. 완료
            status.successful = true;
            status.latency = System.currentTimeMillis() - startTime;
            status.message = String.format("Deployment complete (%.0fms)", status.latency);

            LOG.info("{}", String.format(
                "  ✅ %s: Deployment successful (%.0fms)",
                region.getDisplayName(),
                status.latency
            ));

        } catch (Exception e) {
            status.message = "Deployment failed: " + e.getMessage();
            LOG.info("{}", String.format(
                "  ❌ %s: Deployment failed - %s",
                region.getDisplayName(),
                e.getMessage()
            ));
        }

        return status;
    }

    /**
     * 최적 리전 선택
     */
    public String selectOptimalRegion(UserLocation userLocation) {
        return router.selectOptimalRegion(userLocation);
    }

    /**
     * 리전 상태 업데이트
     */
    public void updateRegionHealth(String regionId, boolean healthy, double latency) {
        RegionConfig region = regions.get(regionId);
        if (region != null) {
            region.updateHealth(healthy, latency);
        }
    }

    /**
     * 모든 리전 조회
     */
    public Collection<RegionConfig> getAllRegions() {
        return regions.values();
    }

    /**
     * 배포 히스토리
     */
    public List<DeploymentResult> getDeploymentHistory() {
        return new ArrayList<>(deploymentHistory);
    }

    /**
     * 글로벌 상태 리포트
     */
    public String getGlobalStatusReport() {
        StringBuilder sb = new StringBuilder();
        sb.append("🌍 Global System Status\n\n");

        int healthyCount = (int) regions.values().stream()
            .filter(RegionConfig::isHealthy)
            .count();

        sb.append(String.format("Healthy regions: %d/%d\n\n", healthyCount, regions.size()));

        for (RegionConfig region : regions.values()) {
            sb.append(region.toString()).append("\n");
        }

        return sb.toString();
    }

    /**
     * 사용자 위치
     */
    public static class UserLocation {
        public double latitude;
        public double longitude;

        public UserLocation(double lat, double lon) {
            this.latitude = lat;
            this.longitude = lon;
        }
    }
}

