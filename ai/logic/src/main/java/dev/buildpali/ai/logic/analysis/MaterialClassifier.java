package dev.buildpali.ai.logic.analysis;

import java.util.*;

/**
 * 블록을 재료 타입별로 분류합니다.
 * AI가 건축 스타일과 재료를 이해하기 위한 분류 시스템.
 *
 * @author BuildPali Team
 * @since 0.3.0
 */
public class MaterialClassifier {

    /**
     * 재료 타입 분류
     */
    public enum MaterialType {
        WOOD("wood", "목재"),
        STONE("stone", "석재"),
        METAL("metal", "금속"),
        CONCRETE("concrete", "콘크리트"),
        BRICK("brick", "벽돌"),
        DECORATIVE("decorative", "장식"),
        NATURAL("natural", "자연"),
        UTILITY("utility", "기능"),
        GLASS("glass", "유리"),
        WOOL("wool", "양모"),
        TERRACOTTA("terracotta", "테라코타"),
        UNKNOWN("unknown", "알 수 없음");

        private final String id;
        private final String displayName;

        MaterialType(String id, String displayName) {
            this.id = id;
            this.displayName = displayName;
        }

        public String getId() { return id; }
        public String getDisplayName() { return displayName; }
    }

    /**
     * 건축 스타일 분류
     */
    public enum BuildingStyle {
        MEDIEVAL("medieval", "중세", MaterialType.STONE, MaterialType.WOOD),
        MODERN("modern", "현대", MaterialType.CONCRETE, MaterialType.GLASS),
        RUSTIC("rustic", "시골풍", MaterialType.WOOD, MaterialType.NATURAL),
        INDUSTRIAL("industrial", "산업", MaterialType.METAL, MaterialType.STONE),
        JAPANESE("japanese", "일본풍", MaterialType.WOOD, MaterialType.NATURAL),
        FANTASY("fantasy", "판타지", MaterialType.DECORATIVE, MaterialType.STONE),
        NATURAL("natural", "자연", MaterialType.NATURAL, MaterialType.WOOD),
        MIXED("mixed", "혼합", MaterialType.UNKNOWN);

        private final String id;
        private final String displayName;
        private final MaterialType[] primaryMaterials;

        BuildingStyle(String id, String displayName, MaterialType... primaryMaterials) {
            this.id = id;
            this.displayName = displayName;
            this.primaryMaterials = primaryMaterials;
        }

        public String getId() { return id; }
        public String getDisplayName() { return displayName; }
        public MaterialType[] getPrimaryMaterials() { return primaryMaterials; }
    }

    /**
     * 블록 ID를 MaterialType으로 분류합니다.
     */
    public static MaterialType classify(String blockId) {
        if (blockId == null || blockId.isEmpty()) {
            return MaterialType.UNKNOWN;
        }

        String lower = blockId.toLowerCase();

        // Wood (목재)
        if (lower.contains("log") || lower.contains("wood") ||
            lower.contains("planks") || lower.contains("fence") ||
            lower.contains("door") && lower.contains("oak") ||
            lower.contains("door") && lower.contains("spruce") ||
            lower.contains("door") && lower.contains("birch")) {
            return MaterialType.WOOD;
        }

        // Stone (석재)
        if (lower.contains("stone") || lower.contains("cobblestone") ||
            lower.contains("andesite") || lower.contains("diorite") ||
            lower.contains("granite") || lower.contains("basalt") ||
            lower.contains("deepslate") || lower.contains("blackstone")) {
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
     * 블록 집합을 분석하여 주요 재료 타입을 추출합니다.
     */
    public static Map<MaterialType, Integer> analyzeMaterials(Map<String, Integer> blockCounts) {
        Map<MaterialType, Integer> materialCounts = new HashMap<>();

        for (Map.Entry<String, Integer> entry : blockCounts.entrySet()) {
            MaterialType type = classify(entry.getKey());
            materialCounts.put(type, materialCounts.getOrDefault(type, 0) + entry.getValue());
        }

        return materialCounts;
    }

    /**
     * 재료 구성을 기반으로 건축 스타일을 추정합니다.
     */
    public static BuildingStyle estimateStyle(Map<MaterialType, Integer> materialCounts) {
        if (materialCounts.isEmpty()) {
            return BuildingStyle.MIXED;
        }

        // 가장 많은 재료 2개 찾기
        List<Map.Entry<MaterialType, Integer>> sorted = new ArrayList<>(materialCounts.entrySet());
        sorted.sort((a, b) -> b.getValue().compareTo(a.getValue()));

        MaterialType primary = sorted.get(0).getKey();
        MaterialType secondary = sorted.size() > 1 ? sorted.get(1).getKey() : MaterialType.UNKNOWN;

        int total = materialCounts.values().stream().mapToInt(Integer::intValue).sum();
        int primaryCount = sorted.get(0).getValue();
        double primaryRatio = (double) primaryCount / total;

        // 주요 재료가 70% 이상이면 그에 맞는 스타일
        if (primaryRatio > 0.7) {
            if (primary == MaterialType.STONE) {
                return BuildingStyle.MEDIEVAL;
            }
            if (primary == MaterialType.WOOD) {
                return BuildingStyle.RUSTIC;
            }
            if (primary == MaterialType.CONCRETE) {
                return BuildingStyle.MODERN;
            }
            if (primary == MaterialType.NATURAL) {
                return BuildingStyle.NATURAL;
            }
        }

        // 조합으로 스타일 추정
        if (primary == MaterialType.STONE && secondary == MaterialType.WOOD) {
            return BuildingStyle.MEDIEVAL;
        }
        if (primary == MaterialType.CONCRETE && secondary == MaterialType.GLASS) {
            return BuildingStyle.MODERN;
        }
        if (primary == MaterialType.WOOD && secondary == MaterialType.NATURAL) {
            return BuildingStyle.RUSTIC;
        }
        if (primary == MaterialType.METAL && secondary == MaterialType.STONE) {
            return BuildingStyle.INDUSTRIAL;
        }
        if (primary == MaterialType.WOOD && secondary == MaterialType.DECORATIVE) {
            return BuildingStyle.JAPANESE;
        }

        return BuildingStyle.MIXED;
    }

    /**
     * 재료 구성을 포맷팅된 문자열로 반환합니다.
     * 예: "stone(60%) wood(30%) decorative(10%)"
     */
    public static String formatMaterialSummary(Map<MaterialType, Integer> materialCounts) {
        int total = materialCounts.values().stream().mapToInt(Integer::intValue).sum();
        if (total == 0) {
            return "empty";
        }

        StringBuilder sb = new StringBuilder();
        materialCounts.entrySet().stream()
            .filter(e -> e.getKey() != MaterialType.UNKNOWN)
            .sorted((a, b) -> b.getValue().compareTo(a.getValue()))
            .limit(3)
            .forEach(e -> {
                if (sb.length() > 0) sb.append(" ");
                int percent = (e.getValue() * 100) / total;
                sb.append(e.getKey().getId()).append("(").append(percent).append("%)");
            });

        return sb.toString();
    }

    /**
     * 스타일에 맞는 추천 블록을 제안합니다.
     */
    public static List<String> suggestBlocks(BuildingStyle style) {
        Map<BuildingStyle, List<String>> suggestions = new HashMap<>();

        suggestions.put(BuildingStyle.MEDIEVAL, Arrays.asList(
            "stone_bricks", "cobblestone", "oak_log", "spruce_log", "oak_planks"
        ));
        suggestions.put(BuildingStyle.MODERN, Arrays.asList(
            "white_concrete", "black_concrete", "glass", "iron_block", "quartz_block"
        ));
        suggestions.put(BuildingStyle.RUSTIC, Arrays.asList(
            "oak_log", "spruce_log", "oak_planks", "cobblestone", "dirt"
        ));
        suggestions.put(BuildingStyle.INDUSTRIAL, Arrays.asList(
            "iron_block", "stone", "cobblestone", "iron_bars", "chain"
        ));
        suggestions.put(BuildingStyle.JAPANESE, Arrays.asList(
            "dark_oak_log", "dark_oak_planks", "stone", "cherry_log", "bamboo"
        ));
        suggestions.put(BuildingStyle.FANTASY, Arrays.asList(
            "purpur_block", "end_stone_bricks", "prismarine", "sea_lantern", "glowstone"
        ));
        suggestions.put(BuildingStyle.NATURAL, Arrays.asList(
            "oak_log", "dirt", "grass_block", "moss_block", "leaves"
        ));

        return suggestions.getOrDefault(style, Arrays.asList("stone", "oak_planks"));
    }
}
