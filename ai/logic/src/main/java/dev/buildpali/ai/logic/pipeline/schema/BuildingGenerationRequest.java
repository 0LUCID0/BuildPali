package dev.buildpali.ai.logic.pipeline.schema;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * 건축 생성 요청 입력.
 */
public final class BuildingGenerationRequest {

    private final String requestId;
    private final String modelId;
    private final String modLoader;
    private final String minecraftVersion;
    private final List<String> activeMods;
    private final List<String> allowedBlocks;
    private final List<String> forbiddenBlocks;
    private final String biome;
    private final String style;
    private final String structureType;
    private final String scale;
    private final String theme;
    private final List<String> priority;
    private final int originX;
    private final int originY;
    private final int originZ;
    private final int sizeX;
    private final int sizeY;
    private final int sizeZ;
    private final String rotation;
    private final boolean mirror;
    private final boolean grounded;
    private final int hierarchyDepth;
    private final Map<String, Object> terrainSummary;
    private final Map<String, Object> contextNotes;

    private BuildingGenerationRequest(Builder builder) {
        this.requestId = nz(builder.requestId, "request-unknown");
        this.modelId = nz(builder.modelId, "model-unknown");
        this.modLoader = nz(builder.modLoader, "unknown");
        this.minecraftVersion = nz(builder.minecraftVersion, "unknown");
        this.activeMods = immutableList(builder.activeMods);
        this.allowedBlocks = immutableList(builder.allowedBlocks);
        this.forbiddenBlocks = immutableList(builder.forbiddenBlocks);
        this.biome = nz(builder.biome, "");
        this.style = nz(builder.style, "");
        this.structureType = nz(builder.structureType, "");
        this.scale = nz(builder.scale, "");
        this.theme = nz(builder.theme, "");
        this.priority = immutableList(builder.priority);
        this.originX = builder.originX;
        this.originY = builder.originY;
        this.originZ = builder.originZ;
        this.sizeX = builder.sizeX;
        this.sizeY = builder.sizeY;
        this.sizeZ = builder.sizeZ;
        this.rotation = nz(builder.rotation, "north");
        this.mirror = builder.mirror;
        this.grounded = builder.grounded;
        this.hierarchyDepth = builder.hierarchyDepth;
        this.terrainSummary = immutableMap(builder.terrainSummary);
        this.contextNotes = immutableMap(builder.contextNotes);
    }

    public static Builder builder() {
        return new Builder();
    }

    private static String nz(String value, String fallback) {
        if (value == null) {
            return fallback;
        }
        String trimmed = value.trim();
        return trimmed.isEmpty() ? fallback : trimmed;
    }

    private static List<String> immutableList(List<String> values) {
        ArrayList<String> copy = new ArrayList<String>();
        if (values != null) {
            Set<String> seen = new LinkedHashSet<String>();
            for (String value : values) {
                if (value == null) {
                    continue;
                }
                String trimmed = value.trim();
                if (!trimmed.isEmpty() && seen.add(trimmed)) {
                    copy.add(trimmed);
                }
            }
        }
        return Collections.unmodifiableList(copy);
    }

    private static Map<String, Object> immutableMap(Map<String, Object> values) {
        LinkedHashMap<String, Object> copy = new LinkedHashMap<String, Object>();
        if (values != null) {
            copy.putAll(values);
        }
        return Collections.unmodifiableMap(copy);
    }

    public String requestId() {
        return requestId;
    }

    public String modelId() {
        return modelId;
    }

    public String modLoader() {
        return modLoader;
    }

    public String minecraftVersion() {
        return minecraftVersion;
    }

    public List<String> activeMods() {
        return activeMods;
    }

    public List<String> allowedBlocks() {
        return allowedBlocks;
    }

    public List<String> forbiddenBlocks() {
        return forbiddenBlocks;
    }

    public String biome() {
        return biome;
    }

    public String style() {
        return style;
    }

    public String structureType() {
        return structureType;
    }

    public String scale() {
        return scale;
    }

    public String theme() {
        return theme;
    }

    public List<String> priority() {
        return priority;
    }

    public int originX() {
        return originX;
    }

    public int originY() {
        return originY;
    }

    public int originZ() {
        return originZ;
    }

    public int sizeX() {
        return sizeX;
    }

    public int sizeY() {
        return sizeY;
    }

    public int sizeZ() {
        return sizeZ;
    }

    public String rotation() {
        return rotation;
    }

    public boolean mirror() {
        return mirror;
    }

    public boolean grounded() {
        return grounded;
    }

    public int hierarchyDepth() {
        return hierarchyDepth;
    }

    public Map<String, Object> terrainSummary() {
        return terrainSummary;
    }

    public Map<String, Object> contextNotes() {
        return contextNotes;
    }

    public boolean hasAllowedBlocks() {
        return !allowedBlocks.isEmpty();
    }

    @Override
    public String toString() {
        return "BuildingGenerationRequest{" +
                "requestId='" + requestId + '\'' +
                ", modelId='" + modelId + '\'' +
                ", modLoader='" + modLoader + '\'' +
                ", minecraftVersion='" + minecraftVersion + '\'' +
                ", style='" + style + '\'' +
                ", structureType='" + structureType + '\'' +
                ", scale='" + scale + '\'' +
                ", origin=(" + originX + ',' + originY + ',' + originZ + ')' +
                ", size=(" + sizeX + ',' + sizeY + ',' + sizeZ + ')' +
                ", rotation='" + rotation + '\'' +
                ", mirror=" + mirror +
                ", grounded=" + grounded +
                ", hierarchyDepth=" + hierarchyDepth +
                '}';
    }

    public static final class Builder {
        private String requestId;
        private String modelId;
        private String modLoader;
        private String minecraftVersion;
        private List<String> activeMods = new ArrayList<String>();
        private List<String> allowedBlocks = new ArrayList<String>();
        private List<String> forbiddenBlocks = new ArrayList<String>();
        private String biome;
        private String style;
        private String structureType;
        private String scale;
        private String theme;
        private List<String> priority = new ArrayList<String>();
        private int originX;
        private int originY;
        private int originZ;
        private int sizeX = 1;
        private int sizeY = 1;
        private int sizeZ = 1;
        private String rotation;
        private boolean mirror;
        private boolean grounded = true;
        private int hierarchyDepth = 5;
        private Map<String, Object> terrainSummary = new LinkedHashMap<String, Object>();
        private Map<String, Object> contextNotes = new LinkedHashMap<String, Object>();

        private Builder() {
        }

        public Builder requestId(String value) {
            this.requestId = value;
            return this;
        }

        public Builder modelId(String value) {
            this.modelId = value;
            return this;
        }

        public Builder modLoader(String value) {
            this.modLoader = value;
            return this;
        }

        public Builder minecraftVersion(String value) {
            this.minecraftVersion = value;
            return this;
        }

        public Builder activeMods(List<String> values) {
            this.activeMods = values == null ? new ArrayList<String>() : new ArrayList<String>(values);
            return this;
        }

        public Builder addActiveMod(String value) {
            if (value != null && !value.trim().isEmpty()) {
                this.activeMods.add(value.trim());
            }
            return this;
        }

        public Builder allowedBlocks(List<String> values) {
            this.allowedBlocks = values == null ? new ArrayList<String>() : new ArrayList<String>(values);
            return this;
        }

        public Builder addAllowedBlock(String value) {
            if (value != null && !value.trim().isEmpty()) {
                this.allowedBlocks.add(value.trim());
            }
            return this;
        }

        public Builder forbiddenBlocks(List<String> values) {
            this.forbiddenBlocks = values == null ? new ArrayList<String>() : new ArrayList<String>(values);
            return this;
        }

        public Builder addForbiddenBlock(String value) {
            if (value != null && !value.trim().isEmpty()) {
                this.forbiddenBlocks.add(value.trim());
            }
            return this;
        }

        public Builder biome(String value) {
            this.biome = value;
            return this;
        }

        public Builder style(String value) {
            this.style = value;
            return this;
        }

        public Builder structureType(String value) {
            this.structureType = value;
            return this;
        }

        public Builder scale(String value) {
            this.scale = value;
            return this;
        }

        public Builder theme(String value) {
            this.theme = value;
            return this;
        }

        public Builder priority(List<String> values) {
            this.priority = values == null ? new ArrayList<String>() : new ArrayList<String>(values);
            return this;
        }

        public Builder addPriority(String value) {
            if (value != null && !value.trim().isEmpty()) {
                this.priority.add(value.trim());
            }
            return this;
        }

        public Builder origin(int x, int y, int z) {
            this.originX = x;
            this.originY = y;
            this.originZ = z;
            return this;
        }

        public Builder size(int x, int y, int z) {
            this.sizeX = x;
            this.sizeY = y;
            this.sizeZ = z;
            return this;
        }

        public Builder rotation(String value) {
            this.rotation = value;
            return this;
        }

        public Builder mirror(boolean value) {
            this.mirror = value;
            return this;
        }

        public Builder grounded(boolean value) {
            this.grounded = value;
            return this;
        }

        public Builder hierarchyDepth(int value) {
            this.hierarchyDepth = value;
            return this;
        }

        public Builder terrainSummary(Map<String, Object> values) {
            this.terrainSummary = values == null ? new LinkedHashMap<String, Object>() : new LinkedHashMap<String, Object>(values);
            return this;
        }

        public Builder terrainValue(String key, Object value) {
            if (key != null && !key.trim().isEmpty()) {
                this.terrainSummary.put(key.trim(), value);
            }
            return this;
        }

        public Builder contextNotes(Map<String, Object> values) {
            this.contextNotes = values == null ? new LinkedHashMap<String, Object>() : new LinkedHashMap<String, Object>(values);
            return this;
        }

        public Builder contextNote(String key, Object value) {
            if (key != null && !key.trim().isEmpty()) {
                this.contextNotes.put(key.trim(), value);
            }
            return this;
        }

        public BuildingGenerationRequest build() {
            return new BuildingGenerationRequest(this);
        }
    }
}

