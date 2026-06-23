package dev.buildpali.ai.logic.pipeline.schema;

import dev.buildpali.ai.logic.pipeline.ModuleArtifact;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 건축 생성 응답.
 *
 * <p>최종 결과는 예측 라벨, 배치 계획, 경고/메트릭을 포함한다.</p>
 */
public final class BuildingGenerationResponse extends ModuleArtifact {

    public static final String KEY = "building.generation.response";

    private final String requestId;
    private final String modelId;
    private final boolean success;
    private final String message;
    private final List<String> warnings;
    private final List<HierarchicalVoxelPrediction> predictions;
    private final List<BlockPlacement> placements;
    private final Map<String, Object> metrics;

    private BuildingGenerationResponse(Builder builder) {
        super(KEY, buildData(builder));
        this.requestId = nz(builder.requestId, "request-unknown");
        this.modelId = nz(builder.modelId, "model-unknown");
        this.success = builder.success;
        this.message = nz(builder.message, "");
        this.warnings = immutableStrings(builder.warnings);
        this.predictions = immutablePredictions(builder.predictions);
        this.placements = immutablePlacements(builder.placements);
        this.metrics = immutableMap(builder.metrics);
    }

    public static Builder builder() {
        return new Builder();
    }

    private static Map<String, Object> buildData(Builder builder) {
        LinkedHashMap<String, Object> map = new LinkedHashMap<String, Object>();
        map.put("requestId", nz(builder.requestId, "request-unknown"));
        map.put("modelId", nz(builder.modelId, "model-unknown"));
        map.put("success", builder.success);
        map.put("message", nz(builder.message, ""));
        map.put("warningCount", builder.warnings == null ? 0 : builder.warnings.size());
        map.put("predictionCount", builder.predictions == null ? 0 : builder.predictions.size());
        map.put("placementCount", builder.placements == null ? 0 : builder.placements.size());
        return map;
    }

    private static String nz(String value, String fallback) {
        if (value == null) {
            return fallback;
        }
        String trimmed = value.trim();
        return trimmed.isEmpty() ? fallback : trimmed;
    }

    private static List<String> immutableStrings(List<String> values) {
        ArrayList<String> copy = new ArrayList<String>();
        if (values != null) {
            for (String value : values) {
                if (value != null) {
                    String trimmed = value.trim();
                    if (!trimmed.isEmpty()) {
                        copy.add(trimmed);
                    }
                }
            }
        }
        return Collections.unmodifiableList(copy);
    }

    private static List<HierarchicalVoxelPrediction> immutablePredictions(List<HierarchicalVoxelPrediction> values) {
        ArrayList<HierarchicalVoxelPrediction> copy = new ArrayList<HierarchicalVoxelPrediction>();
        if (values != null) {
            copy.addAll(values);
        }
        return Collections.unmodifiableList(copy);
    }

    private static List<BlockPlacement> immutablePlacements(List<BlockPlacement> values) {
        ArrayList<BlockPlacement> copy = new ArrayList<BlockPlacement>();
        if (values != null) {
            copy.addAll(values);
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

    public boolean success() {
        return success;
    }

    public String message() {
        return message;
    }

    public List<String> warnings() {
        return warnings;
    }

    public List<HierarchicalVoxelPrediction> predictions() {
        return predictions;
    }

    public List<BlockPlacement> placements() {
        return placements;
    }

    public Map<String, Object> metrics() {
        return metrics;
    }

    public int predictionCount() {
        return predictions.size();
    }

    public int placementCount() {
        return placements.size();
    }

    @Override
    public String summary() {
        return KEY + "{" +
                "requestId=" + requestId +
                ", modelId=" + modelId +
                ", success=" + success +
                ", warningCount=" + warnings.size() +
                ", predictionCount=" + predictions.size() +
                ", placementCount=" + placements.size() +
                '}';
    }

    public static final class Builder {
        private String requestId;
        private String modelId;
        private boolean success = true;
        private String message;
        private List<String> warnings = new ArrayList<String>();
        private List<HierarchicalVoxelPrediction> predictions = new ArrayList<HierarchicalVoxelPrediction>();
        private List<BlockPlacement> placements = new ArrayList<BlockPlacement>();
        private Map<String, Object> metrics = new LinkedHashMap<String, Object>();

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

        public Builder success(boolean value) {
            this.success = value;
            return this;
        }

        public Builder message(String value) {
            this.message = value;
            return this;
        }

        public Builder warnings(List<String> values) {
            this.warnings = values == null ? new ArrayList<String>() : new ArrayList<String>(values);
            return this;
        }

        public Builder addWarning(String value) {
            if (value != null && !value.trim().isEmpty()) {
                this.warnings.add(value.trim());
            }
            return this;
        }

        public Builder predictions(List<HierarchicalVoxelPrediction> values) {
            this.predictions = values == null ? new ArrayList<HierarchicalVoxelPrediction>() : new ArrayList<HierarchicalVoxelPrediction>(values);
            return this;
        }

        public Builder addPrediction(HierarchicalVoxelPrediction value) {
            if (value != null) {
                this.predictions.add(value);
            }
            return this;
        }

        public Builder placements(List<BlockPlacement> values) {
            this.placements = values == null ? new ArrayList<BlockPlacement>() : new ArrayList<BlockPlacement>(values);
            return this;
        }

        public Builder addPlacement(BlockPlacement value) {
            if (value != null) {
                this.placements.add(value);
            }
            return this;
        }

        public Builder metrics(Map<String, Object> values) {
            this.metrics = values == null ? new LinkedHashMap<String, Object>() : new LinkedHashMap<String, Object>(values);
            return this;
        }

        public Builder metric(String key, Object value) {
            if (key != null && !key.trim().isEmpty()) {
                this.metrics.put(key.trim(), value);
            }
            return this;
        }

        public BuildingGenerationResponse build() {
            return new BuildingGenerationResponse(this);
        }
    }

    public static final class HierarchicalVoxelPrediction {
        private final int x;
        private final int y;
        private final int z;
        private final boolean occupied;
        private final String role;
        private final String family;
        private final String subtype;
        private final String blockId;
        private final Map<String, String> blockState;

        public HierarchicalVoxelPrediction(int x, int y, int z,
                                           boolean occupied,
                                           String role,
                                           String family,
                                           String subtype,
                                           String blockId,
                                           Map<String, String> blockState) {
            this.x = x;
            this.y = y;
            this.z = z;
            this.occupied = occupied;
            this.role = nz(role, "");
            this.family = nz(family, "");
            this.subtype = nz(subtype, "");
            this.blockId = nz(blockId, "");
            this.blockState = immutableStringMap(blockState);
        }

        public int x() { return x; }
        public int y() { return y; }
        public int z() { return z; }
        public boolean occupied() { return occupied; }
        public String role() { return role; }
        public String family() { return family; }
        public String subtype() { return subtype; }
        public String blockId() { return blockId; }
        public Map<String, String> blockState() { return blockState; }
    }

    public static final class BlockPlacement {
        private final int x;
        private final int y;
        private final int z;
        private final String blockId;
        private final Map<String, String> blockState;

        public BlockPlacement(int x, int y, int z, String blockId, Map<String, String> blockState) {
            this.x = x;
            this.y = y;
            this.z = z;
            this.blockId = nz(blockId, "");
            this.blockState = immutableStringMap(blockState);
        }

        public int x() { return x; }
        public int y() { return y; }
        public int z() { return z; }
        public String blockId() { return blockId; }
        public Map<String, String> blockState() { return blockState; }
    }

    private static Map<String, String> immutableStringMap(Map<String, String> values) {
        LinkedHashMap<String, String> copy = new LinkedHashMap<String, String>();
        if (values != null) {
            for (Map.Entry<String, String> entry : values.entrySet()) {
                if (entry.getKey() != null) {
                    copy.put(entry.getKey(), entry.getValue());
                }
            }
        }
        return Collections.unmodifiableMap(copy);
    }
}

