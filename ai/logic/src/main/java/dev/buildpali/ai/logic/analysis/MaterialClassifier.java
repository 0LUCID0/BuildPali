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
     * 블록의 상위 역할 레이어.
     */
    public enum BlockRole {
        STRUCTURAL("structural"),
        DECORATIVE("decorative"),
        FUNCTIONAL("functional"),
        TRANSPARENT("transparent"),
        FLUID("fluid"),
        UNKNOWN("unknown");

        private final String id;

        BlockRole(String id) {
            this.id = id;
        }

        public String getId() {
            return id;
        }
    }

    /**
     * 블록의 형태/용도 하위 레이어.
     */
    public enum BlockSubtype {
        FULL_BLOCK("full_block"),
        STAIRS("stairs"),
        SLAB("slab"),
        WALL("wall"),
        PILLAR("pillar"),
        PANE("pane"),
        FENCE("fence"),
        DOOR("door"),
        TRAPDOOR("trapdoor"),
        LIGHT("light"),
        CROP_OR_PLANT("crop_or_plant"),
        INTERACTIVE("interactive"),
        FLUID("fluid"),
        UNKNOWN("unknown");

        private final String id;

        BlockSubtype(String id) {
            this.id = id;
        }

        public String getId() {
            return id;
        }
    }

    /**
     * 레이어 분류 결과 (role -> family -> subtype).
     */
    public static final class BlockHierarchy {
        private final BlockRole role;
        private final String family;
        private final BlockSubtype subtype;

        public BlockHierarchy(BlockRole role, String family, BlockSubtype subtype) {
            this.role = role == null ? BlockRole.UNKNOWN : role;
            this.family = family == null || family.trim().isEmpty() ? "unknown" : family.trim();
            this.subtype = subtype == null ? BlockSubtype.UNKNOWN : subtype;
        }

        public BlockRole role() {
            return role;
        }

        public String family() {
            return family;
        }

        public BlockSubtype subtype() {
            return subtype;
        }
    }

    /**
     * 재료 타입 분류
     */
    public enum MaterialType {
        WOOD("wood", "Wood"),
        STONE("stone", "Stone"),
        METAL("metal", "Metal"),
        CONCRETE("concrete", "Concrete"),
        BRICK("brick", "Brick"),
        DECORATIVE("decorative", "Decoration"),
        NATURAL("natural", "Nature"),
        UTILITY("utility", "Functional"),
        GLASS("glass", "Glass"),
        WOOL("wool", "Wool"),
        TERRACOTTA("terracotta", "Terracotta"),
        UNKNOWN("unknown", "Unknown");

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
        MEDIEVAL("medieval", "Medieval", MaterialType.STONE, MaterialType.WOOD),
        MODERN("modern", "Modern", MaterialType.CONCRETE, MaterialType.GLASS),
        RUSTIC("rustic", "Rustic", MaterialType.WOOD, MaterialType.NATURAL),
        INDUSTRIAL("industrial", "Industrial", MaterialType.METAL, MaterialType.STONE),
        JAPANESE("japanese", "Japanese", MaterialType.WOOD, MaterialType.NATURAL),
        FANTASY("fantasy", "Fantasy", MaterialType.DECORATIVE, MaterialType.STONE),
        NATURAL("natural", "Nature", MaterialType.NATURAL, MaterialType.WOOD),
        MIXED("mixed", "Mixed", MaterialType.UNKNOWN);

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

    private static final Map<String, MaterialType> MATERIAL_CACHE = new java.util.concurrent.ConcurrentHashMap<>(512);
    private static final Map<String, BlockHierarchy> HIERARCHY_CACHE = new java.util.concurrent.ConcurrentHashMap<>(512);

    /**
     * 블록 ID를 MaterialType으로 분류합니다.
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

    private static MaterialType computeMaterial(String blockId) {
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

    /**
     * 블록 ID를 레이어(role/family/subtype)로 분류.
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

        // Family는 기존 재료 분류를 재사용한다.
        MaterialType materialType = classify(lower);
        String family = materialType.getId();

        BlockRole role = classifyRole(lower, materialType);
        BlockSubtype subtype = classifySubtype(lower, role);
        return new BlockHierarchy(role, family, subtype);
    }

    /**
     * 주어진 블록 목록을 role/family/subtype 레이어별 개수로 집계.
     */
    public static Map<String, Map<String, Integer>> summarizeLayers(Collection<String> blockIds) {
        Map<String, Map<String, Integer>> summary = new LinkedHashMap<String, Map<String, Integer>>();
        summary.put("role", new LinkedHashMap<String, Integer>());
        summary.put("family", new LinkedHashMap<String, Integer>());
        summary.put("subtype", new LinkedHashMap<String, Integer>());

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

    private static BlockRole classifyRole(String lower, MaterialType materialType) {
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

    private static BlockSubtype classifySubtype(String lower, BlockRole role) {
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
