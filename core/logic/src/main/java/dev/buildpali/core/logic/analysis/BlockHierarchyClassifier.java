package dev.buildpali.core.logic.analysis;

import dev.buildpali.core.logic.analysis.MaterialClassifier.BlockHierarchy;
import dev.buildpali.core.logic.analysis.MaterialClassifier.BlockRole;
import dev.buildpali.core.logic.analysis.MaterialClassifier.BlockSubtype;
import dev.buildpali.core.logic.analysis.MaterialClassifier.MaterialType;

import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Classifies blocks into architectural role, family, and subtype hierarchies.
 */
public final class BlockHierarchyClassifier {

    private static final Map<String, BlockHierarchy> HIERARCHY_CACHE = new ConcurrentHashMap<>(512);

    private BlockHierarchyClassifier() {}

    /**
     * Classifies a block ID into a BlockHierarchy (role, family, subtype) with caching.
     */
    public static BlockHierarchy classifyHierarchy(String blockId) {
        if (blockId == null || blockId.isEmpty()) {
            return new BlockHierarchy(BlockRole.UNKNOWN, "unknown", BlockSubtype.UNKNOWN);
        }
        BlockHierarchy cached = HIERARCHY_CACHE.get(blockId);
        if (cached != null) return cached;
        BlockHierarchy computed = computeHierarchy(blockId);
        HIERARCHY_CACHE.put(blockId, computed);
        return computed;
    }

    private static BlockHierarchy computeHierarchy(String blockId) {
        String lower = blockId.toLowerCase(Locale.ROOT);

        // Family uses material type
        MaterialType materialType = MaterialTypeRuleEngine.classify(lower);
        String family = materialType.getId();

        BlockRole role = classifyRole(lower, materialType);
        BlockSubtype subtype = classifySubtype(lower, role);
        return new BlockHierarchy(role, family, subtype);
    }

    /**
     * Summarizes a collection of block IDs by role, family, and subtype counts.
     */
    public static Map<String, Map<String, Integer>> summarizeLayers(Collection<String> blockIds) {
        Map<String, Map<String, Integer>> summary = new LinkedHashMap<>();
        summary.put("role", new LinkedHashMap<>());
        summary.put("family", new LinkedHashMap<>());
        summary.put("subtype", new LinkedHashMap<>());

        if (blockIds == null) {
            return summary;
        }

        for (String blockId : blockIds) {
            BlockHierarchy h = classifyHierarchy(blockId);
            increment(summary.get("role"), h.role().getId());
            increment(summary.get("family"), h.family());
            increment(summary.get("subtype"), h.subtype().getId());
        }
        return summary;
    }

    private static void increment(Map<String, Integer> map, String key) {
        if (map == null || key == null || key.isEmpty()) {
            return;
        }
        map.put(key, map.getOrDefault(key, 0) + 1);
    }

    public static BlockRole classifyRole(String lower, MaterialType materialType) {
        if (lower.contains("water") || lower.contains("lava")) {
            return BlockRole.FLUID;
        }
        if (lower.contains("glass") || lower.contains("pane")) {
            return BlockRole.TRANSPARENT;
        }
        if (lower.contains("door") || lower.contains("chest") || lower.contains("furnace") ||
            lower.contains("crafting") || lower.contains("hopper") || lower.contains("barrel") ||
            lower.contains("dispenser") || lower.contains("observer") || lower.contains("piston") ||
            lower.contains("redstone")) {
            return BlockRole.FUNCTIONAL;
        }
        if (materialType == MaterialType.DECORATIVE || lower.contains("lantern") || lower.contains("candle") ||
            lower.contains("banner") || lower.contains("flower") || lower.contains("carpet") ||
            lower.contains("painting")) {
            return BlockRole.DECORATIVE;
        }
        if (materialType == MaterialType.STONE || materialType == MaterialType.WOOD ||
            materialType == MaterialType.BRICK || materialType == MaterialType.CONCRETE ||
            materialType == MaterialType.METAL || materialType == MaterialType.TERRACOTTA ||
            materialType == MaterialType.WOOL) {
            return BlockRole.STRUCTURAL;
        }
        return BlockRole.UNKNOWN;
    }

    public static BlockSubtype classifySubtype(String lower, BlockRole role) {
        if (role == BlockRole.FLUID) {
            return BlockSubtype.FLUID;
        }
        if (lower.contains("stairs")) {
            return BlockSubtype.STAIRS;
        }
        if (lower.contains("slab")) {
            return BlockSubtype.SLAB;
        }
        if (lower.contains("wall")) {
            return BlockSubtype.WALL;
        }
        if (lower.contains("log") || lower.contains("pillar")) {
            return BlockSubtype.PILLAR;
        }
        if (lower.contains("pane")) {
            return BlockSubtype.PANE;
        }
        if (lower.contains("fence")) {
            return BlockSubtype.FENCE;
        }
        if (lower.contains("trapdoor")) {
            return BlockSubtype.TRAPDOOR;
        }
        if (lower.contains("door")) {
            return BlockSubtype.DOOR;
        }
        if (lower.contains("lantern") || lower.contains("torch") || lower.contains("candle") || lower.contains("light")) {
            return BlockSubtype.LIGHT;
        }
        if (lower.contains("flower") || lower.contains("sapling") || lower.contains("crop") || lower.contains("bush") ||
            lower.contains("mushroom") || lower.contains("grass")) {
            return BlockSubtype.CROP_OR_PLANT;
        }
        if (lower.contains("chest") || lower.contains("furnace") || lower.contains("crafting") || lower.contains("hopper") ||
            lower.contains("barrel") || lower.contains("redstone") || lower.contains("dispenser") ||
            lower.contains("observer") || lower.contains("piston") || lower.contains("lever") ||
            lower.contains("button")) {
            return BlockSubtype.INTERACTIVE;
        }
        if (role == BlockRole.STRUCTURAL) {
            return BlockSubtype.FULL_BLOCK;
        }
        return BlockSubtype.UNKNOWN;
    }
}
