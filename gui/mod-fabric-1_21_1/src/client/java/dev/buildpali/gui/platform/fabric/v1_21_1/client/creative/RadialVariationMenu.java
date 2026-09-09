package dev.buildpali.gui.platform.fabric.v1_21_1.client.creative;

import net.minecraft.block.Block;
import net.minecraft.registry.Registries;
import net.minecraft.util.Identifier;

import java.util.ArrayList;
import java.util.List;

/**
 * 방사형 베리에이션 퀵 메뉴
 *
 * 기능 7: Radial Menu
 * - 블록 우클릭으로 원형 메뉴 표시
 * - 해당 블록의 파생형(계단, 반블록, 담장 등) 즉시 선택
 */
public class RadialVariationMenu {

    // 메뉴 상태
    private boolean isActive = false;
    private Block centerBlock = null;
    private List<BlockVariation> variations = new ArrayList<>();

    private int menuX = 0;
    private int menuY = 0;
    private int selectedIndex = -1;

    private static final int MENU_RADIUS = 80;
    private static final int ITEM_SIZE = 32;

    public static class BlockVariation {
        public final Block block;
        public final String type; // "stairs", "slab", "wall", "fence", etc.
        public final double angle; // 배치 각도 (라디안)
        public final int offsetX;
        public final int offsetY;

        public BlockVariation(Block block, String type, double angle) {
            this.block = block;
            this.type = type;
            this.angle = angle;
            this.offsetX = (int) Math.round(Math.cos(angle) * MENU_RADIUS);
            this.offsetY = (int) Math.round(Math.sin(angle) * MENU_RADIUS);
        }
    }

    /**
     * 메뉴 활성화
     */
    public void activate(Block block, int mouseX, int mouseY) {
        if (block == null) return;

        this.centerBlock = block;
        this.menuX = mouseX;
        this.menuY = mouseY;
        this.isActive = true;
        this.selectedIndex = -1;

        // 베리에이션 찾기
        this.variations = findVariations(block);
    }

    /**
     * 메뉴 비활성화
     */
    public void deactivate() {
        this.isActive = false;
        this.centerBlock = null;
        this.variations.clear();
        this.selectedIndex = -1;
    }

    /**
     * 메뉴 활성 상태
     */
    public boolean isActive() {
        return isActive;
    }

    /**
     * 마우스 위치로 선택된 아이템 업데이트
     */
    public void updateSelection(int mouseX, int mouseY) {
        if (!isActive || variations.isEmpty()) return;

        int dx = mouseX - menuX;
        int dy = mouseY - menuY;
        double distance = Math.sqrt(dx * dx + dy * dy);

        // 중앙 너무 가까우면 선택 안함
        if (distance < 20) {
            selectedIndex = -1;
            return;
        }

        // 각도 계산
        double angle = Math.atan2(dy, dx);
        if (angle < 0) angle += 2 * Math.PI;

        // 가장 가까운 베리에이션 찾기
        int closestIndex = -1;
        double minAngleDiff = Double.MAX_VALUE;

        for (int i = 0; i < variations.size(); i++) {
            double varAngle = variations.get(i).angle;
            double diff = Math.abs(angle - varAngle);

            // 각도 차이가 최소인 것 선택
            if (diff < minAngleDiff) {
                minAngleDiff = diff;
                closestIndex = i;
            }
        }

        // 각도 차이가 너무 크면 선택 안함
        if (minAngleDiff < Math.PI / variations.size()) {
            selectedIndex = closestIndex;
        } else {
            selectedIndex = -1;
        }
    }

    /**
     * 선택된 블록 가져오기
     */
    public Block getSelectedBlock() {
        if (selectedIndex >= 0 && selectedIndex < variations.size()) {
            return variations.get(selectedIndex).block;
        }
        return centerBlock;
    }

    /**
     * 메뉴 렌더링 정보 가져오기
     */
    public List<BlockVariation> getVariations() {
        return new ArrayList<>(variations);
    }

    public int getMenuX() {
        return menuX;
    }

    public int getMenuY() {
        return menuY;
    }

    public int getSelectedIndex() {
        return selectedIndex;
    }

    /**
     * 블록의 베리에이션 찾기
     */
    private List<BlockVariation> findVariations(Block baseBlock) {
        List<BlockVariation> result = new ArrayList<>();

        String baseId = Registries.BLOCK.getId(baseBlock).getPath();
        String baseMaterial = extractBaseMaterial(baseId);

        if (baseMaterial == null) return result;

        // 베리에이션 타입별로 검색
        String[] variationTypes = {
            "stairs", "slab", "wall", "fence", "fence_gate",
            "button", "pressure_plate", "door", "trapdoor"
        };

        int index = 0;
        for (String type : variationTypes) {
            Block variant = findBlockVariant(baseMaterial, type);
            if (variant != null && variant != baseBlock) {
                double angle = (2 * Math.PI * index) / variationTypes.length;
                result.add(new BlockVariation(variant, type, angle));
                index++;
            }
        }

        // 원형으로 재배치
        for (int i = 0; i < result.size(); i++) {
            double angle = (2 * Math.PI * i) / result.size();
            result.set(i, new BlockVariation(
                result.get(i).block,
                result.get(i).type,
                angle
            ));
        }

        return result;
    }

    /**
     * 기본 재질 추출 (예: "oak_planks" -> "oak")
     */
    private String extractBaseMaterial(String blockId) {
        // 일반적인 패턴들
        String[] patterns = {
            "_planks", "_log", "_wood", "_stairs", "_slab", "_wall",
            "_fence", "_fence_gate", "_button", "_pressure_plate",
            "_door", "_trapdoor", "_sign", "_hanging_sign"
        };

        for (String pattern : patterns) {
            if (blockId.endsWith(pattern)) {
                return blockId.substring(0, blockId.length() - pattern.length());
            }
        }

        // 콘크리트, 테라코타 등
        if (blockId.endsWith("_concrete")) {
            return blockId.substring(0, blockId.length() - "_concrete".length());
        }
        if (blockId.endsWith("_terracotta")) {
            return blockId.substring(0, blockId.length() - "_terracotta".length());
        }
        if (blockId.endsWith("_wool")) {
            return blockId.substring(0, blockId.length() - "_wool".length());
        }

        return blockId; // 그대로 반환
    }

    /**
     * 특정 베리에이션 블록 찾기
     */
    private Block findBlockVariant(String baseMaterial, String variantType) {
        String[] possibleIds = {
            baseMaterial + "_" + variantType,
            variantType + "_" + baseMaterial // 일부 블록은 순서가 다름
        };

        for (String id : possibleIds) {
            try {
                Identifier identifier = Identifier.of("minecraft", id);
                if (Registries.BLOCK.containsId(identifier)) {
                    return Registries.BLOCK.get(identifier);
                }
            } catch (Exception ignored) {
            }
        }

        return null;
    }

    /**
     * 메뉴 아이템 위치 계산
     */
    public int getItemX(int index) {
        if (index < 0 || index >= variations.size()) return menuX;

        BlockVariation variation = variations.get(index);
        return menuX + variation.offsetX - ITEM_SIZE / 2;
    }

    public int getItemY(int index) {
        if (index < 0 || index >= variations.size()) return menuY;

        BlockVariation variation = variations.get(index);
        return menuY + variation.offsetY - ITEM_SIZE / 2;
    }

    public int getItemSize() {
        return ITEM_SIZE;
    }
}

