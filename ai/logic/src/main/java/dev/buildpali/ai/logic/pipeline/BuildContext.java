package dev.buildpali.ai.logic.pipeline;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * 모듈 실행에 필요한 환경 정보. 빌더 패턴 사용.
 */
public final class BuildContext {

    private final String goal;
    private final String subGoal;
    private final String playerName;
    private final String localeCode;
    private final String worldId;
    private final int anchorX;
    private final int anchorY;
    private final int anchorZ;
    private final int groundLevel;
    private final String biome;
    private final String environmentSummary;
    private final Map<String, ModuleArtifact> artifacts;
    private final String userFeedback;

    private BuildContext(Builder b) {
        this.goal = nz(b.goal);
        this.subGoal = nz(b.subGoal);
        this.playerName = nz(b.playerName);
        this.localeCode = b.localeCode == null ? "en_us" : b.localeCode;
        this.worldId = nz(b.worldId);
        this.anchorX = b.anchorX;
        this.anchorY = b.anchorY;
        this.anchorZ = b.anchorZ;
        this.groundLevel = b.groundLevel;
        this.biome = nz(b.biome);
        this.environmentSummary = nz(b.environmentSummary);
        this.artifacts = b.artifacts == null
                ? Collections.<String, ModuleArtifact>emptyMap()
                : Collections.unmodifiableMap(new LinkedHashMap<>(b.artifacts));
        this.userFeedback = nz(b.userFeedback);
    }

    private static String nz(String s) { return s == null ? "" : s; }

    public String goal() { return goal; }
    public String subGoal() { return subGoal; }
    public String playerName() { return playerName; }
    public String localeCode() { return localeCode; }
    public String worldId() { return worldId; }
    public int anchorX() { return anchorX; }
    public int anchorY() { return anchorY; }
    public int anchorZ() { return anchorZ; }
    public int groundLevel() { return groundLevel; }
    public String biome() { return biome; }
    public String environmentSummary() { return environmentSummary; }
    public Map<String, ModuleArtifact> artifacts() { return artifacts; }
    public String userFeedback() { return userFeedback; }

    /** 이 컨텍스트를 토대로 새 아티팩트 맵을 머지한 신규 컨텍스트 반환. */
    public BuildContext withMergedArtifacts(Map<String, ModuleArtifact> newArtifacts) {
        Builder b = toBuilder();
        if (b.artifacts == null) b.artifacts = new LinkedHashMap<>();
        if (newArtifacts != null) b.artifacts.putAll(newArtifacts);
        return b.build();
    }

    public Builder toBuilder() {
        Builder b = new Builder();
        b.goal = goal;
        b.subGoal = subGoal;
        b.playerName = playerName;
        b.localeCode = localeCode;
        b.worldId = worldId;
        b.anchorX = anchorX;
        b.anchorY = anchorY;
        b.anchorZ = anchorZ;
        b.groundLevel = groundLevel;
        b.biome = biome;
        b.environmentSummary = environmentSummary;
        b.artifacts = new LinkedHashMap<>(artifacts);
        b.userFeedback = userFeedback;
        return b;
    }

    public static Builder builder() {
        return new Builder();
    }

    public static final class Builder {
        private String goal;
        private String subGoal;
        private String playerName;
        private String localeCode;
        private String worldId;
        private int anchorX;
        private int anchorY;
        private int anchorZ;
        private int groundLevel;
        private String biome;
        private String environmentSummary;
        private Map<String, ModuleArtifact> artifacts;
        private String userFeedback;

        public Builder goal(String v) { this.goal = v; return this; }
        public Builder subGoal(String v) { this.subGoal = v; return this; }
        public Builder playerName(String v) { this.playerName = v; return this; }
        public Builder localeCode(String v) { this.localeCode = v; return this; }
        public Builder worldId(String v) { this.worldId = v; return this; }
        public Builder anchor(int x, int y, int z) { this.anchorX = x; this.anchorY = y; this.anchorZ = z; return this; }
        public Builder groundLevel(int v) { this.groundLevel = v; return this; }
        public Builder biome(String v) { this.biome = v; return this; }
        public Builder environmentSummary(String v) { this.environmentSummary = v; return this; }
        public Builder artifacts(Map<String, ModuleArtifact> v) {
            this.artifacts = v == null ? null : new LinkedHashMap<>(v);
            return this;
        }
        public Builder addArtifact(String key, ModuleArtifact value) {
            if (this.artifacts == null) this.artifacts = new LinkedHashMap<>();
            this.artifacts.put(key, value);
            return this;
        }
        public Builder userFeedback(String v) { this.userFeedback = v; return this; }

        public BuildContext build() { return new BuildContext(this); }
    }
}

