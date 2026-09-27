package dev.buildpali.ai.logic.analysis;

import java.util.*;

/**
 * 블록을 재료 타입별로 분류합니다.
 * AI가 건축 스타일과 재료를 이해하기 위한 분류 시스템.
 *
 * 단일 책임 원칙(SRP)에 따라 구체적 분류 및 스타일 추정은
 * {@link MaterialTypeRuleEngine}, {@link BlockHierarchyClassifier}, {@link BuildingStyleAnalyzer}로 위임합니다.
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

    /**
     * 블록 ID를 MaterialType으로 분류합니다.
     */
    public static MaterialType classify(String blockId) {
        return MaterialTypeRuleEngine.classify(blockId);
    }

    /**
     * 블록 집합을 분석하여 주요 재료 타입을 추출합니다.
     */
    public static Map<MaterialType, Integer> analyzeMaterials(Map<String, Integer> blockCounts) {
        return MaterialTypeRuleEngine.analyzeMaterials(blockCounts);
    }

    /**
     * 재료 구성을 기반으로 건축 스타일을 추정합니다.
     */
    public static BuildingStyle estimateStyle(Map<MaterialType, Integer> materialCounts) {
        return BuildingStyleAnalyzer.estimateStyle(materialCounts);
    }

    /**
     * 재료 구성을 포맷팅된 문자열로 반환합니다.
     * 예: "stone(60%) wood(30%) decorative(10%)"
     */
    public static String formatMaterialSummary(Map<MaterialType, Integer> materialCounts) {
        return BuildingStyleAnalyzer.formatMaterialSummary(materialCounts);
    }

    /**
     * 스타일에 맞는 추천 블록을 제안합니다.
     */
    public static List<String> suggestBlocks(BuildingStyle style) {
        return BuildingStyleAnalyzer.suggestBlocks(style);
    }

    /**
     * 블록 ID를 레이어(role/family/subtype)로 분류.
     */
    public static BlockHierarchy classifyHierarchy(String blockId) {
        return BlockHierarchyClassifier.classifyHierarchy(blockId);
    }

    /**
     * 주어진 블록 목록을 role/family/subtype 레이어별 개수로 집계.
     */
    public static Map<String, Map<String, Integer>> summarizeLayers(Collection<String> blockIds) {
        return BlockHierarchyClassifier.summarizeLayers(blockIds);
    }
}
