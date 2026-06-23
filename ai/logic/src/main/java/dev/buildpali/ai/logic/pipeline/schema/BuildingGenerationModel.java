package dev.buildpali.ai.logic.pipeline.schema;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Set;

/**
 * 건축 생성 모델의 메타데이터.
 */
public final class BuildingGenerationModel {

    private final String id;
    private final String displayName;
    private final String version;
    private final String provider;
    private final String description;
    private final Set<String> capabilities;
    private final Set<String> supportedRoles;
    private final Set<String> supportedFamilies;
    private final Set<String> supportedSubtypes;
    private final int maxSizeX;
    private final int maxSizeY;
    private final int maxSizeZ;
    private final boolean occupancyFirst;
    private final boolean hierarchicalLabels;
    private final Map<String, Object> constraints;

    private BuildingGenerationModel(Builder builder) {
        this.id = nz(builder.id, "unknown");
        this.displayName = nz(builder.displayName, this.id);
        this.version = nz(builder.version, "0.0.0");
        this.provider = nz(builder.provider, "unknown");
        this.description = nz(builder.description, "");
        this.capabilities = immutableSet(builder.capabilities);
        this.supportedRoles = immutableSet(builder.supportedRoles);
        this.supportedFamilies = immutableSet(builder.supportedFamilies);
        this.supportedSubtypes = immutableSet(builder.supportedSubtypes);
        this.maxSizeX = builder.maxSizeX;
        this.maxSizeY = builder.maxSizeY;
        this.maxSizeZ = builder.maxSizeZ;
        this.occupancyFirst = builder.occupancyFirst;
        this.hierarchicalLabels = builder.hierarchicalLabels;
        this.constraints = immutableMap(builder.constraints);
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

    private static Set<String> immutableSet(Set<String> values) {
        LinkedHashSet<String> copy = new LinkedHashSet<String>();
        if (values != null) {
            for (String value : values) {
                if (value != null && !value.trim().isEmpty()) {
                    copy.add(value.trim());
                }
            }
        }
        return Collections.unmodifiableSet(copy);
    }

    private static Map<String, Object> immutableMap(Map<String, Object> values) {
        LinkedHashMap<String, Object> copy = new LinkedHashMap<String, Object>();
        if (values != null) {
            copy.putAll(values);
        }
        return Collections.unmodifiableMap(copy);
    }

    public String id() {
        return id;
    }

    public String displayName() {
        return displayName;
    }

    public String version() {
        return version;
    }

    public String provider() {
        return provider;
    }

    public String description() {
        return description;
    }

    public Set<String> capabilities() {
        return capabilities;
    }

    public Set<String> supportedRoles() {
        return supportedRoles;
    }

    public Set<String> supportedFamilies() {
        return supportedFamilies;
    }

    public Set<String> supportedSubtypes() {
        return supportedSubtypes;
    }

    public int maxSizeX() {
        return maxSizeX;
    }

    public int maxSizeY() {
        return maxSizeY;
    }

    public int maxSizeZ() {
        return maxSizeZ;
    }

    public boolean occupancyFirst() {
        return occupancyFirst;
    }

    public boolean hierarchicalLabels() {
        return hierarchicalLabels;
    }

    public Map<String, Object> constraints() {
        return constraints;
    }

    public boolean supportsCapability(String capability) {
        return capability != null && capabilities.contains(capability.trim());
    }

    @Override
    public String toString() {
        return "BuildingGenerationModel{" +
                "id='" + id + '\'' +
                ", displayName='" + displayName + '\'' +
                ", version='" + version + '\'' +
                ", provider='" + provider + '\'' +
                ", capabilities=" + capabilities +
                ", supportedRoles=" + supportedRoles +
                ", supportedFamilies=" + supportedFamilies +
                ", supportedSubtypes=" + supportedSubtypes +
                ", maxSizeX=" + maxSizeX +
                ", maxSizeY=" + maxSizeY +
                ", maxSizeZ=" + maxSizeZ +
                ", occupancyFirst=" + occupancyFirst +
                ", hierarchicalLabels=" + hierarchicalLabels +
                '}';
    }

    public static final class Builder {
        private String id;
        private String displayName;
        private String version;
        private String provider;
        private String description;
        private Set<String> capabilities = new LinkedHashSet<String>();
        private Set<String> supportedRoles = new LinkedHashSet<String>();
        private Set<String> supportedFamilies = new LinkedHashSet<String>();
        private Set<String> supportedSubtypes = new LinkedHashSet<String>();
        private int maxSizeX = 128;
        private int maxSizeY = 128;
        private int maxSizeZ = 128;
        private boolean occupancyFirst = true;
        private boolean hierarchicalLabels = true;
        private Map<String, Object> constraints = new LinkedHashMap<String, Object>();

        private Builder() {
        }

        public Builder id(String value) {
            this.id = value;
            return this;
        }

        public Builder displayName(String value) {
            this.displayName = value;
            return this;
        }

        public Builder version(String value) {
            this.version = value;
            return this;
        }

        public Builder provider(String value) {
            this.provider = value;
            return this;
        }

        public Builder description(String value) {
            this.description = value;
            return this;
        }

        public Builder capabilities(Set<String> values) {
            this.capabilities = values == null ? new LinkedHashSet<String>() : new LinkedHashSet<String>(values);
            return this;
        }

        public Builder addCapability(String value) {
            if (value != null && !value.trim().isEmpty()) {
                this.capabilities.add(value.trim());
            }
            return this;
        }

        public Builder supportedRoles(Set<String> values) {
            this.supportedRoles = values == null ? new LinkedHashSet<String>() : new LinkedHashSet<String>(values);
            return this;
        }

        public Builder addSupportedRole(String value) {
            if (value != null && !value.trim().isEmpty()) {
                this.supportedRoles.add(value.trim());
            }
            return this;
        }

        public Builder supportedFamilies(Set<String> values) {
            this.supportedFamilies = values == null ? new LinkedHashSet<String>() : new LinkedHashSet<String>(values);
            return this;
        }

        public Builder addSupportedFamily(String value) {
            if (value != null && !value.trim().isEmpty()) {
                this.supportedFamilies.add(value.trim());
            }
            return this;
        }

        public Builder supportedSubtypes(Set<String> values) {
            this.supportedSubtypes = values == null ? new LinkedHashSet<String>() : new LinkedHashSet<String>(values);
            return this;
        }

        public Builder addSupportedSubtype(String value) {
            if (value != null && !value.trim().isEmpty()) {
                this.supportedSubtypes.add(value.trim());
            }
            return this;
        }

        public Builder maxSizeX(int value) {
            this.maxSizeX = value;
            return this;
        }

        public Builder maxSizeY(int value) {
            this.maxSizeY = value;
            return this;
        }

        public Builder maxSizeZ(int value) {
            this.maxSizeZ = value;
            return this;
        }

        public Builder occupancyFirst(boolean value) {
            this.occupancyFirst = value;
            return this;
        }

        public Builder hierarchicalLabels(boolean value) {
            this.hierarchicalLabels = value;
            return this;
        }

        public Builder constraints(Map<String, Object> values) {
            this.constraints = values == null ? new LinkedHashMap<String, Object>() : new LinkedHashMap<String, Object>(values);
            return this;
        }

        public Builder constraint(String key, Object value) {
            if (key != null && !key.trim().isEmpty()) {
                this.constraints.put(key.trim(), value);
            }
            return this;
        }

        public BuildingGenerationModel build() {
            return new BuildingGenerationModel(this);
        }
    }
}

