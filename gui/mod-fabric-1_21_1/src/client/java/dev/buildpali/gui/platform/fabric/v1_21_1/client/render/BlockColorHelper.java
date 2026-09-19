package dev.buildpali.gui.platform.fabric.v1_21_1.client.render;

/**
 * 블록 ID → 대표 색상 매핑.
 *
 * <p>패턴 팔레트 슬롯, 자동완성 드롭다운 등에서
 * 블록을 색상으로 시각적으로 구분하는 데 사용.</p>
 */
public final class BlockColorHelper {

    private BlockColorHelper() {}

    /**
     * 블록 ID에 대응하는 UI 표시색 반환.
     * Axiom의 블록 팔레트 색상 구분과 유사한 시각 효과.
     *
     * @param blockId 블록 ID (예: "stone", "minecraft:oak_log")
     * @return ARGB 색상 값
     */
    public static int getColor(String blockId) {
        if (blockId == null || blockId.isEmpty()) return 0xFF555555;
        String id = blockId.replace("minecraft:", "").toLowerCase();
        // a real block: its texture's colour; the name rules below are the fallback
        try {
            net.minecraft.util.Identifier key = net.minecraft.util.Identifier.tryParse(
                blockId.contains(":") ? blockId.toLowerCase() : "minecraft:" + id);
            if (key != null && net.minecraft.registry.Registries.BLOCK.containsId(key)) {
                int tex = BlockTextureColors.color(net.minecraft.registry.Registries.BLOCK.get(key));
                if (tex >= 0) return 0xFF000000 | tex;
            }
        } catch (Throwable ignored) {
            // no game running (a unit test): the name rules
        }

        // 돌류
        if (id.contains("stone") || id.contains("cobble") || id.contains("andesite")
                || id.contains("diorite") || id.contains("granite")) return 0xFF8A8A8A;
        // 흙/잔디
        if (id.contains("dirt") || id.contains("grass") || id.contains("podzol")
                || id.contains("mycelium")) return 0xFF8B6040;
        // 나무류
        if (id.contains("log") || id.contains("wood") || id.contains("plank")
                || id.contains("oak") || id.contains("birch") || id.contains("spruce")
                || id.contains("jungle") || id.contains("acacia") || id.contains("dark_oak")) return 0xFFA0622A;
        // 잎/식물
        if (id.contains("leaf") || id.contains("leaves") || id.contains("fern")
                || id.contains("grass_blade") || id.contains("vine")) return 0xFF4A8A3A;
        // 모래/자갈
        if (id.contains("sand") || id.contains("gravel") || id.contains("clay")) return 0xFFD4C280;
        // 벽돌
        if (id.contains("brick") || id.contains("nether_brick")) return 0xFFA05040;
        // 유리
        if (id.contains("glass")) return 0xFFB0E8FF;
        // 광석
        if (id.contains("iron")) return 0xFFCCCCCC;
        if (id.contains("gold")) return 0xFFFFD700;
        if (id.contains("diamond")) return 0xFF40D0E8;
        if (id.contains("emerald")) return 0xFF20D060;
        if (id.contains("redstone")) return 0xFFFF3030;
        if (id.contains("coal")) return 0xFF303030;
        if (id.contains("lapis")) return 0xFF2040C0;
        // 특수
        if (id.contains("obsidian")) return 0xFF1A0A2A;
        if (id.contains("netherrack") || id.contains("nether")) return 0xFF6A2020;
        if (id.contains("end_stone") || id.contains("purpur")) return 0xFFD0C070;
        if (id.contains("quartz")) return 0xFFF0EFE8;
        if (id.contains("wool") || id.contains("carpet")) return 0xFFE8E0D0;
        if (id.contains("concrete")) return 0xFF909090;
        if (id.contains("terracotta")) return 0xFFC05A3A;
        if (id.contains("prismarine") || id.contains("sea")) return 0xFF40A080;
        if (id.contains("water") || id.contains("ice") || id.contains("snow")) return 0xFF80C0FF;
        if (id.contains("lava") || id.contains("magma")) return 0xFFFF6020;
        if (id.contains("air") || id.isEmpty()) return 0x44FFFFFF;

        // 기본 (해시 기반 색상)
        int hash = id.hashCode();
        int r = 80 + (Math.abs(hash >> 16) % 120);
        int g = 80 + (Math.abs(hash >> 8)  % 120);
        int b = 80 + (Math.abs(hash)        % 120);
        return 0xFF000000 | (r << 16) | (g << 8) | b;
    }

    /**
     * 색상이 밝은지 어두운지 판단해 텍스트 색상 반환.
     * 밝은 배경 = 검은 텍스트, 어두운 배경 = 흰 텍스트.
     */
    public static int getTextColor(int bgColor) {
        int r = (bgColor >> 16) & 0xFF;
        int g = (bgColor >>  8) & 0xFF;
        int b = bgColor & 0xFF;
        double luminance = (0.299 * r + 0.587 * g + 0.114 * b) / 255.0;
        return luminance > 0.5 ? 0xFF111111 : 0xFFEEEEEE;
    }
}

