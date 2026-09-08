package dev.buildpali.ai.logic.global;

/**
 * 리전 설정
 *
 * 각 배포 리전의 지리적 및 기술적 정보
 */
public class RegionConfig {

    public enum Region {
        US_EAST("us-east", "US East", 37.7749, -122.4194, "America/Los_Angeles"),
        EU_WEST("eu-west", "Europe West", 51.5074, -0.1278, "Europe/London"),
        AP_SOUTHEAST("ap-southeast", "Asia Southeast", 1.3521, 103.8198, "Asia/Singapore"),
        AP_NORTHEAST("ap-northeast", "Asia Northeast", 35.6762, 139.6503, "Asia/Tokyo");

        public final String id;
        public final String displayName;
        public final double latitude;
        public final double longitude;
        public final String timezone;

        Region(String id, String name, double lat, double lon, String tz) {
            this.id = id;
            this.displayName = name;
            this.latitude = lat;
            this.longitude = lon;
            this.timezone = tz;
        }
    }

    private final String regionId;
    private final String displayName;
    private final double latitude;
    private final double longitude;
    private final String timezone;

    // 서버 정보
    private String primaryServerUrl;
    private String backupServerUrl;
    private int maxConcurrentConnections;
    private int dbPoolSize;

    // 상태
    private volatile boolean isHealthy;
    private volatile long lastHealthCheck;
    private volatile double recentLatencyMs;

    public RegionConfig(String regionId, String displayName, double latitude, double longitude) {
        this.regionId = regionId;
        this.displayName = displayName;
        this.latitude = latitude;
        this.longitude = longitude;
        this.timezone = "UTC";

        this.maxConcurrentConnections = 10000;
        this.dbPoolSize = 100;
        this.isHealthy = true;
        this.lastHealthCheck = System.currentTimeMillis();
        this.recentLatencyMs = 0;
    }

    /**
     * 두 리전 간 거리 계산 (Haversine)
     */
    public double getDistanceTo(RegionConfig other) {
        final int EARTH_RADIUS = 6371;  // km

        double lat1Rad = Math.toRadians(this.latitude);
        double lat2Rad = Math.toRadians(other.latitude);
        double deltaLat = Math.toRadians(other.latitude - this.latitude);
        double deltaLon = Math.toRadians(other.longitude - this.longitude);

        double a = Math.sin(deltaLat / 2) * Math.sin(deltaLat / 2) +
                   Math.cos(lat1Rad) * Math.cos(lat2Rad) *
                   Math.sin(deltaLon / 2) * Math.sin(deltaLon / 2);

        double c = 2 * Math.atan2(Math.sqrt(a), Math.sqrt(1 - a));
        return EARTH_RADIUS * c;
    }

    /**
     * 예상 지연시간 (거리 기반)
     */
    public double estimatedLatencyMs(RegionConfig userLocation) {
        // 거리 + 네트워크 오버헤드
        double distance = getDistanceTo(userLocation);
        double networkLatency = distance / 200.0;  // 200km per 1ms (대략)
        return networkLatency + 20;  // 기본 20ms 오버헤드
    }

    /**
     * 리전 상태 업데이트
     */
    public void updateHealth(boolean healthy, double latencyMs) {
        this.isHealthy = healthy;
        this.recentLatencyMs = latencyMs;
        this.lastHealthCheck = System.currentTimeMillis();
    }

    /**
     * Getters
     */
    public String getRegionId() { return regionId; }
    public String getDisplayName() { return displayName; }
    public double getLatitude() { return latitude; }
    public double getLongitude() { return longitude; }
    public String getTimezone() { return timezone; }
    public boolean isHealthy() { return isHealthy; }
    public double getRecentLatencyMs() { return recentLatencyMs; }

    /**
     * Setters
     */
    public void setPrimaryServerUrl(String url) { this.primaryServerUrl = url; }
    public void setBackupServerUrl(String url) { this.backupServerUrl = url; }
    public void setMaxConcurrentConnections(int max) { this.maxConcurrentConnections = max; }

    /**
     * 리전 정보 출력
     */
    public String toString() {
        return String.format(
            "🌍 Region: %s (%s)\n" +
            "  Coordinates: %.2f, %.2f\n" +
            "  Status: %s (latency: %.0fms)\n" +
            "  Max concurrent: %d\n",
            displayName,
            regionId,
            latitude,
            longitude,
            isHealthy ? "✅ Healthy" : "❌ Down",
            recentLatencyMs,
            maxConcurrentConnections
        );
    }
}

