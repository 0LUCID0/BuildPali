package dev.buildpali.ai.logic.analysis;

import java.util.Locale;

/**
 * 블록 ID 명명 규칙(Minecraft naming convention)만으로 동일 재질의 형태 변형을 유도하는 순수 유틸리티.
 * <p>
 * 하드코딩 0 원칙: 특정 재질을 "추천"하거나 대체하지 않습니다. 호출자가 이미 선택한 재질에서
 * 계단/반블록/담장/울타리/문 등 형태 변형의 ID만 규칙적으로 계산합니다.
 * 유도할 수 없는 경우 {@code null}을 반환하여 호출자가 판단(실패 보고 또는 개구부 처리)하도록 합니다.
 * </p>
 */
public final class BlockVariantDeriver {

    /** 형태 변형 종류. */
    public enum Shape { FULL, STAIRS, SLAB, WALL, FENCE, DOOR, PILLAR }

    /** 재질 계열을 판정할 때 제거하는 형태 접미사 (게임 명명 규칙). */
    private static final String[] SHAPE_SUFFIXES = {
            "_stairs", "_slab", "_wall", "_fence_gate", "_fence", "_trapdoor", "_door",
            "_pressure_plate", "_button", "_pane", "_hanging_sign", "_wall_sign", "_sign"
    };

    /** 목재 계열 판정 접미사. */
    private static final String[] WOOD_SUFFIXES = {"_planks", "_log", "_wood", "_stem", "_hyphae"};

    private BlockVariantDeriver() {}

    /** 블록 상태(`[...]`)를 제거하고 네임스페이스를 보장한 기본 ID. */
    public static String baseId(String blockId) {
        if (blockId == null) return null;
        String id = blockId.trim();
        int bracket = id.indexOf('[');
        if (bracket >= 0) id = id.substring(0, bracket);
        int brace = id.indexOf('{');
        if (brace >= 0) id = id.substring(0, brace);
        if (id.isEmpty()) return null;
        return id.contains(":") ? id.toLowerCase(Locale.ROOT) : "minecraft:" + id.toLowerCase(Locale.ROOT);
    }

    public static String namespace(String blockId) {
        String base = baseId(blockId);
        if (base == null) return "minecraft";
        return base.substring(0, base.indexOf(':'));
    }

    public static String path(String blockId) {
        String base = baseId(blockId);
        if (base == null) return "";
        return base.substring(base.indexOf(':') + 1);
    }

    /** 블록 상태 또는 형태 접미사가 있어 완전한 정육면체가 아닌 블록인지 여부. */
    public static boolean isShapedVariant(String blockId) {
        if (blockId == null) return false;
        if (blockId.indexOf('[') >= 0) return true;
        String p = path(blockId);
        for (String s : SHAPE_SUFFIXES) {
            if (p.endsWith(s)) return true;
        }
        return false;
    }

    /** 목재 계열(판자/원목/줄기) 블록인지 여부. */
    public static boolean isWoodFamily(String blockId) {
        String p = stripShape(path(blockId));
        if (p.startsWith("stripped_")) p = p.substring("stripped_".length());
        for (String s : WOOD_SUFFIXES) {
            if (p.endsWith(s)) return true;
        }
        return false;
    }

    /**
     * 재질 계열 줄기(stem). 형태·가공 접미사를 제거하여 같은 재질의 변형들을 하나의 계열로 묶습니다.
     * 예: {@code oak_planks, oak_stairs, stripped_oak_log -> oak}, {@code stone_bricks, stone_brick_wall -> stone_brick}.
     */
    public static String materialStem(String blockId) {
        String p = stripShape(path(blockId));
        if (p.startsWith("stripped_")) p = p.substring("stripped_".length());
        for (String s : WOOD_SUFFIXES) {
            if (p.endsWith(s)) return p.substring(0, p.length() - s.length());
        }
        if (p.endsWith("_block")) return p.substring(0, p.length() - "_block".length());
        if (p.endsWith("bricks") || p.endsWith("tiles")) return p.substring(0, p.length() - 1);
        return p;
    }

    /**
     * 선택된 재질에서 요청 형태의 블록 ID를 명명 규칙으로 유도합니다.
     *
     * @return 유도된 블록 ID, 또는 규칙상 해당 형태가 정의되지 않는 경우 {@code null}
     */
    public static String derive(String blockId, Shape shape) {
        String base = baseId(blockId);
        if (base == null || shape == null) return null;
        if (shape == Shape.FULL) return base;

        String ns = namespace(base);
        String stem = materialStem(base);
        boolean wood = isWoodFamily(base);
        if (stem.isEmpty()) return null;

        switch (shape) {
            case STAIRS:
                return ns + ":" + stem + "_stairs";
            case SLAB:
                return ns + ":" + stem + "_slab";
            case WALL:
                return wood ? null : ns + ":" + stem + "_wall";
            case FENCE:
                return ns + ":" + stem + (wood ? "_fence" : "_wall");
            case DOOR:
                if (wood) return ns + ":" + stem + "_door";
                if (stem.contains("copper")) return ns + ":" + stem.substring(stem.indexOf("copper")) + "_door";
                return null;
            case PILLAR:
                if (wood) return ns + ":" + stem + ("crimson".equals(stem) || "warped".equals(stem) ? "_stem" : "bamboo".equals(stem) ? "_block" : "_log");
                return base;
            default:
                return null;
        }
    }

    private static String stripShape(String p) {
        for (String s : SHAPE_SUFFIXES) {
            if (p.endsWith(s)) return p.substring(0, p.length() - s.length());
        }
        return p;
    }
}
