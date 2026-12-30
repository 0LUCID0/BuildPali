package dev.buildpali.core.logic.analysis;

import dev.buildpali.core.logic.analysis.MaterialClassifier.MaterialType;

import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Engine for classifying block identifiers into primary material types.
 */
public final class MaterialTypeRuleEngine {

    private static final Map<String, MaterialType> MATERIAL_CACHE = new ConcurrentHashMap<>(512);

    private MaterialTypeRuleEngine() {}

    /**
     * Classifies a block ID into a MaterialType with caching.
     */
    public static MaterialType classify(String blockId) {
        if (blockId == null || blockId.isEmpty()) {
            return MaterialType.UNKNOWN;
        }
        MaterialType cached = MATERIAL_CACHE.get(blockId);
        if (cached != null) return cached;
        MaterialType computed = computeMaterial(blockId);
        MATERIAL_CACHE.put(blockId, computed);
        return computed;
    }

    /**
     * Computes the MaterialType for a block ID based on keyword heuristics.
     */
    public static MaterialType computeMaterial(String blockId) {
        String lower = blockId.toLowerCase(Locale.ROOT);

        // Wood (목재)
        if (lower.contains("log") || lower.contains("wood") ||
            lower.contains("planks") || lower.contains("fence") ||
            (lower.contains("door") && !lower.contains("iron")) ||
            lower.contains("stem") || lower.contains("hyphae") ||
            lower.contains("bamboo")) {
            return MaterialType.WOOD;
        }

        // Stone (석재)
        if (lower.contains("stone") || lower.contains("cobblestone") ||
            lower.contains("andesite") || lower.contains("diorite") ||
            lower.contains("granite") || lower.contains("basalt") ||
            lower.contains("deepslate") || lower.contains("blackstone") ||
            lower.contains("tuff") || lower.contains("calcite") ||
            lower.contains("dripstone") || lower.contains("sandstone")) {
            return MaterialType.STONE;
        }

        // Brick (벽돌)
        if (lower.contains("brick") && !lower.contains("nether")) {
            return MaterialType.BRICK;
        }

        // Metal (금속)
        if (lower.contains("iron") || lower.contains("gold") ||
            lower.contains("copper") || lower.contains("netherite") ||
            lower.contains("chain")) {
            return MaterialType.METAL;
        }

        // Concrete (콘크리트)
        if (lower.contains("concrete")) {
            return MaterialType.CONCRETE;
        }

        // Glass (유리)
        if (lower.contains("glass")) {
            return MaterialType.GLASS;
        }

        // Wool (양모)
        if (lower.contains("wool") || lower.contains("carpet")) {
            return MaterialType.WOOL;
        }

        // Terracotta (테라코타)
        if (lower.contains("terracotta")) {
            return MaterialType.TERRACOTTA;
        }

        // Decorative (장식)
        if (lower.contains("flower") || lower.contains("torch") ||
            lower.contains("lantern") || lower.contains("candle") ||
            lower.contains("banner") || lower.contains("painting")) {
            return MaterialType.DECORATIVE;
        }

        // Natural (자연)
        if (lower.contains("dirt") || lower.contains("grass") ||
            lower.contains("sand") || lower.contains("gravel") ||
            lower.contains("leaves") || lower.contains("vine") ||
            lower.contains("moss")) {
            return MaterialType.NATURAL;
        }

        // Utility (기능)
        if (lower.contains("chest") || lower.contains("furnace") ||
            lower.contains("crafting") || lower.contains("barrel") ||
            lower.contains("hopper") || lower.contains("dispenser")) {
            return MaterialType.UTILITY;
        }

        return MaterialType.UNKNOWN;
    }

    /**
     * Aggregates block counts by their classified material types.
     */
    public static Map<MaterialType, Integer> analyzeMaterials(Map<String, Integer> blockCounts) {
        Map<MaterialType, Integer> materialCounts = new HashMap<>();
        if (blockCounts == null) return materialCounts;

        for (Map.Entry<String, Integer> entry : blockCounts.entrySet()) {
            MaterialType type = classify(entry.getKey());
            materialCounts.put(type, materialCounts.getOrDefault(type, 0) + entry.getValue());
        }

        return materialCounts;
    }
}
