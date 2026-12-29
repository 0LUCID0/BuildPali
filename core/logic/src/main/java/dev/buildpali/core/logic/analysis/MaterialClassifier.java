package dev.buildpali.core.logic.analysis;

import java.util.*;

/**
 * What a block is made of and used for: its material, and its role, family and shape.
 *
 * <p>The entry to the block rules; {@link MaterialTypeRuleEngine} and {@link BlockHierarchyClassifier} hold them.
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
