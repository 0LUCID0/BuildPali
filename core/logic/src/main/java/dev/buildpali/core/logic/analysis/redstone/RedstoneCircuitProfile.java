package dev.buildpali.core.logic.analysis.redstone;

import java.util.ArrayList;
import java.util.Collections;
import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import dev.buildpali.api.math.MathUtil;


/** Immutable result of a redstone scan: part counts by kind, size and density, a 0-100 compactness score, and hints. */
public final class RedstoneCircuitProfile {

    public enum ComponentType {
        POWER("power"),
        SIGNAL("signal"),
        CONTROL("control"),
        ACTUATOR("actuator"),
        STORAGE("storage"),
        SUPPORT("support"),
        STRUCTURAL("structural"),
        UNKNOWN("unknown");

        private final String id;

        ComponentType(String id) {
            this.id = id;
        }

        public String getId() {
            return id;
        }
    }

    private final int totalBlocks;
    private final int redstoneRelatedBlocks;
    private final int width;
    private final int height;
    private final int length;
    private final int volume;
    private final double density;
    private final int compactnessScore;
    private final Map<ComponentType, Integer> componentCounts;
    private final Map<String, Integer> blockCounts;
    private final List<String> optimizationHints;
    private final String summary;

    public RedstoneCircuitProfile(int totalBlocks, int redstoneRelatedBlocks, int width, int height, int length,
            int volume, double density, int compactnessScore, Map<ComponentType, Integer> componentCounts,
            Map<String, Integer> blockCounts, List<String> optimizationHints, String summary) {
        this.totalBlocks = Math.max(0, totalBlocks);
        this.redstoneRelatedBlocks = Math.max(0, redstoneRelatedBlocks);
        this.width = Math.max(0, width);
        this.height = Math.max(0, height);
        this.length = Math.max(0, length);
        this.volume = Math.max(0, volume);
        this.density = density;
        this.compactnessScore = clampScore(compactnessScore);
        this.componentCounts = copyComponentCounts(componentCounts);
        this.blockCounts = copyBlockCounts(blockCounts);
        this.optimizationHints = optimizationHints == null
                ? Collections.<String>emptyList()
                : Collections.unmodifiableList(new ArrayList<String>(optimizationHints));
        this.summary = summary == null ? "" : summary;
    }

    private static Map<ComponentType, Integer> copyComponentCounts(Map<ComponentType, Integer> input) {
        Map<ComponentType, Integer> out = new EnumMap<>(ComponentType.class);
        if (input != null) {
            out.putAll(input);
        }
        return Collections.unmodifiableMap(out);
    }

    private static Map<String, Integer> copyBlockCounts(Map<String, Integer> input) {
        Map<String, Integer> out = new LinkedHashMap<>();
        if (input != null) {
            out.putAll(input);
        }
        return Collections.unmodifiableMap(out);
    }

    private static int clampScore(int value) {
        return MathUtil.clamp(value, 0, 100);
    }

    public int totalBlocks() {
        return totalBlocks;
    }

    public int redstoneRelatedBlocks() {
        return redstoneRelatedBlocks;
    }

    public int width() {
        return width;
    }

    public int height() {
        return height;
    }

    public int length() {
        return length;
    }

    public int volume() {
        return volume;
    }

    public double density() {
        return density;
    }

    public int compactnessScore() {
        return compactnessScore;
    }

    public Map<ComponentType, Integer> componentCounts() {
        return componentCounts;
    }

    public Map<String, Integer> blockCounts() {
        return blockCounts;
    }

    public List<String> optimizationHints() {
        return optimizationHints;
    }

    public String summary() {
        return summary;
    }
}
