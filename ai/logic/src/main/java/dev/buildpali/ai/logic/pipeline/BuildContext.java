package dev.buildpali.ai.logic.pipeline;

import dev.buildpali.api.world.BlockRegistryQuery;
import dev.buildpali.api.world.TexturePaletteQuery;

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
    private final BlockRegistryQuery registryQuery;
    private final TexturePaletteQuery textureQuery;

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
        this.registryQuery = b.registryQuery;
        this.textureQuery = b.textureQuery;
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
    public BlockRegistryQuery registryQuery() { return registryQuery; }
    public TexturePaletteQuery textureQuery() { return textureQuery; }

    /** 특정 키의 아티팩트를 안전하게 조회합니다. */
    public ModuleArtifact getArtifact(String key) {
        return artifacts.get(key);
    }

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
        b.registryQuery = registryQuery;
        b.textureQuery = textureQuery;
        return b;
    }

    public static Builder builder() { return new Builder(); }

    public static final class Builder {
        private String goal;
        private String subGoal;
        private String playerName;
        private String localeCode;
        private String worldId;
        private int anchorX;
        private int anchorY;
        private int anchorZ;
        private int groundLevel = 64;
        private String biome;
        private String environmentSummary;
        private Map<String, ModuleArtifact> artifacts;
        private String userFeedback;
        private BlockRegistryQuery registryQuery;
        private TexturePaletteQuery textureQuery;

        public Builder goal(String s) { this.goal = s; return this; }
        public Builder subGoal(String s) { this.subGoal = s; return this; }
        public Builder playerName(String s) { this.playerName = s; return this; }
        public Builder localeCode(String s) { this.localeCode = s; return this; }
        public Builder worldId(String s) { this.worldId = s; return this; }
        public Builder anchor(int x, int y, int z) {
            this.anchorX = x; this.anchorY = y; this.anchorZ = z;
            return this;
        }
        public Builder groundLevel(int y) { this.groundLevel = y; return this; }
        public Builder biome(String s) { this.biome = s; return this; }
        public Builder environmentSummary(String s) { this.environmentSummary = s; return this; }
        public Builder artifacts(Map<String, ModuleArtifact> m) { this.artifacts = m; return this; }
        public Builder artifact(String key, ModuleArtifact a) {
            if (this.artifacts == null) this.artifacts = new LinkedHashMap<>();
            this.artifacts.put(key, a);
            return this;
        }
        public Builder addArtifact(String key, ModuleArtifact a) {
            return artifact(key, a);
        }
        public Builder userFeedback(String s) { this.userFeedback = s; return this; }
        public Builder registryQuery(BlockRegistryQuery q) { this.registryQuery = q; return this; }
        public Builder textureQuery(TexturePaletteQuery q) { this.textureQuery = q; return this; }
        public BuildContext build() { return new BuildContext(this); }
    }
}
