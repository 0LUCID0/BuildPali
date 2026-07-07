package dev.buildpali.gui.platform.fabric.v1_21_1.client.creative;

import net.minecraft.block.Block;
import net.minecraft.registry.Registries;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * 시각적 속성 필터 패널
 *
 * 기능 6: Visual Property Filter
 * - 슬라이더, 콤보박스, 토글 UI로 블록 필터링
 * - 빛 밝기, 폭발 저항, 재질, 불타는 여부 등
 */
public class BlockPropertyFilter {

    // 필터 설정
    public static class FilterSettings {
        // 밝기 필터 (0-15)
        public int minLightLevel = 0;
        public int maxLightLevel = 15;
        public boolean filterByLight = false;

        // 폭발 저항 필터
        public float minBlastResistance = 0.0f;
        public float maxBlastResistance = 1000.0f;
        public boolean filterByBlastResistance = false;

        // 경도 필터
        public float minHardness = 0.0f;
        public float maxHardness = 100.0f;
        public boolean filterByHardness = false;

        // 재질 필터
        public Set<ColorFilterSystem.MaterialType> allowedMaterials = new HashSet<>();
        public boolean filterByMaterial = false;

        // 속성 필터
        public boolean requiresTransparent = false;
        public boolean requiresOpaque = false;
        public boolean requiresSolid = false;
        public boolean requiresNonSolid = false;
        public boolean requiresFlammable = false;
        public boolean requiresNonFlammable = false;

        // 텍스트 검색
        public String searchText = "";

        /**
         * 설정 초기화
         */
        public void reset() {
            minLightLevel = 0;
            maxLightLevel = 15;
            filterByLight = false;

            minBlastResistance = 0.0f;
            maxBlastResistance = 1000.0f;
            filterByBlastResistance = false;

            minHardness = 0.0f;
            maxHardness = 100.0f;
            filterByHardness = false;

            allowedMaterials.clear();
            filterByMaterial = false;

            requiresTransparent = false;
            requiresOpaque = false;
            requiresSolid = false;
            requiresNonSolid = false;
            requiresFlammable = false;
            requiresNonFlammable = false;

            searchText = "";
        }

        /**
         * 활성화된 필터가 있는지 확인
         */
        public boolean hasActiveFilters() {
            return filterByLight || filterByBlastResistance || filterByHardness ||
                   filterByMaterial || requiresTransparent || requiresOpaque ||
                   requiresSolid || requiresNonSolid || requiresFlammable ||
                   requiresNonFlammable || !searchText.isEmpty();
        }
    }

    private final FilterSettings settings = new FilterSettings();
    private List<Block> cachedResults = null;
    private boolean cacheDirty = true;

    /**
     * 필터 설정 가져오기
     */
    public FilterSettings getSettings() {
        return settings;
    }

    /**
     * 필터링된 블록 리스트 가져오기
     */
    public List<Block> getFilteredBlocks() {
        if (!cacheDirty && cachedResults != null) {
            return new ArrayList<>(cachedResults);
        }

        List<Block> results = Registries.BLOCK.stream()
            .filter(this::passesFilter)
            .collect(Collectors.toList());

        cachedResults = results;
        cacheDirty = false;

        return new ArrayList<>(results);
    }

    /**
     * 블록이 필터를 통과하는지 확인
     */
    @SuppressWarnings("deprecation")
    private boolean passesFilter(Block block) {
        String id = Registries.BLOCK.getId(block).getPath();

        // 공기 블록 제외
        if (id.equals("air") || id.equals("cave_air") || id.equals("void_air")) {
            return false;
        }

        // 텍스트 검색
        if (!settings.searchText.isEmpty()) {
            String search = settings.searchText.toLowerCase();
            if (!id.toLowerCase().contains(search)) {
                return false;
            }
        }

        try {
            // 밝기 필터
            if (settings.filterByLight) {
                int lightLevel = block.getDefaultState().getLuminance();
                if (lightLevel < settings.minLightLevel || lightLevel > settings.maxLightLevel) {
                    return false;
                }
            }

            // 폭발 저항 필터
            if (settings.filterByBlastResistance) {
                float resistance = block.getBlastResistance();
                if (resistance < settings.minBlastResistance || resistance > settings.maxBlastResistance) {
                    return false;
                }
            }

            // 경도 필터
            if (settings.filterByHardness) {
                float hardness = block.getHardness();
                if (hardness < 0) hardness = 0; // -1은 파괴 불가
                if (hardness < settings.minHardness || hardness > settings.maxHardness) {
                    return false;
                }
            }

            // 재질 필터
            if (settings.filterByMaterial && !settings.allowedMaterials.isEmpty()) {
                ColorFilterSystem.MaterialType materialType =
                    ColorFilterSystem.getBlockColor(block).material;
                if (!settings.allowedMaterials.contains(materialType)) {
                    return false;
                }
            }

            // 투명도 필터
            if (settings.requiresTransparent && block.getDefaultState().isOpaque()) {
                return false;
            }
            if (settings.requiresOpaque && !block.getDefaultState().isOpaque()) {
                return false;
            }

            // 고체 필터
            if (settings.requiresSolid && !block.getDefaultState().isSolid()) {
                return false;
            }
            if (settings.requiresNonSolid && block.getDefaultState().isSolid()) {
                return false;
            }

            // 가연성 필터 (휴리스틱 기반)
            boolean isFlammable = isFlammableBlock(id);
            if (settings.requiresFlammable && !isFlammable) {
                return false;
            }
            if (settings.requiresNonFlammable && isFlammable) {
                return false;
            }

        } catch (Exception e) {
            // 오류 발생 시 필터 통과하지 못함
            return false;
        }

        return true;
    }

    /**
     * 가연성 블록 판단 (휴리스틱)
     */
    private boolean isFlammableBlock(String id) {
        return id.contains("wood") || id.contains("planks") || id.contains("log") ||
               id.contains("leaves") || id.contains("wool") || id.contains("carpet") ||
               id.contains("bookshelf") || id.contains("hay") || id.contains("bamboo");
    }

    /**
     * 필터 변경 알림 (캐시 무효화)
     */
    public void markDirty() {
        cacheDirty = true;
    }

    /**
     * 프리셋 적용
     */
    public void applyPreset(FilterPreset preset) {
        if (preset == null) return;

        settings.reset();

        switch (preset) {
            case LIGHT_SOURCES:
                settings.filterByLight = true;
                settings.minLightLevel = 1;
                break;

            case EXPLOSION_RESISTANT:
                settings.filterByBlastResistance = true;
                settings.minBlastResistance = 10.0f;
                break;

            case DECORATIVE:
                settings.requiresNonSolid = true;
                break;

            case BUILDING_BLOCKS:
                settings.requiresSolid = true;
                settings.requiresOpaque = true;
                break;

            case TRANSPARENT:
                settings.requiresTransparent = true;
                break;

            case WOOD_MATERIALS:
                settings.filterByMaterial = true;
                settings.allowedMaterials.add(ColorFilterSystem.MaterialType.WOOD);
                break;

            case STONE_MATERIALS:
                settings.filterByMaterial = true;
                settings.allowedMaterials.add(ColorFilterSystem.MaterialType.STONE);
                break;

            case FLAMMABLE:
                settings.requiresFlammable = true;
                break;
        }

        markDirty();
    }

    public enum FilterPreset {
        LIGHT_SOURCES("광원 블록"),
        EXPLOSION_RESISTANT("폭발 저항"),
        DECORATIVE("장식용"),
        BUILDING_BLOCKS("건축용"),
        TRANSPARENT("투명 블록"),
        WOOD_MATERIALS("나무 재질"),
        STONE_MATERIALS("돌 재질"),
        FLAMMABLE("가연성");

        public final String displayName;

        FilterPreset(String displayName) {
            this.displayName = displayName;
        }
    }
}

