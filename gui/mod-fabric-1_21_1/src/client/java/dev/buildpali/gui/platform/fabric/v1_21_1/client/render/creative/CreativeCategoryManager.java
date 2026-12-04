package dev.buildpali.gui.platform.fabric.v1_21_1.client.render.creative;

import net.minecraft.component.DataComponentTypes;
import net.minecraft.item.*;
import net.minecraft.registry.Registries;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.text.Text;

/**
 * 크리에이티브 카테고리 관리 클래스
 * 책임:
 * - 카테고리 정의 및 필터링
 * - 활성화된 카테고리 관리
 * - 카테고리별 아이템 필터링
 */
public class CreativeCategoryManager {

    public enum CreativeCategory {
        BUILDING("gui.creative.category.building") {
            @Override
            boolean matches(Item item) { return item instanceof BlockItem; }
        },
        REDSTONE("gui.creative.category.redstone") {
            @Override
            boolean matches(Item item) {
                return item == Items.REDSTONE || item == Items.REDSTONE_TORCH ||
                    item == Items.REDSTONE_LAMP || item == Items.REDSTONE_BLOCK ||
                    item == Items.REPEATER || item == Items.COMPARATOR ||
                    item == Items.DISPENSER || item == Items.DROPPER ||
                    item == Items.OBSERVER || item == Items.PISTON ||
                    item == Items.STICKY_PISTON || item == Items.LEVER;
            }
        },
        TRANSPORTATION("gui.creative.category.transportation") {
            @Override
            boolean matches(Item item) {
                return item == Items.RAIL || item == Items.POWERED_RAIL ||
                    item == Items.DETECTOR_RAIL || item == Items.ACTIVATOR_RAIL ||
                    item == Items.MINECART || item == Items.CHEST_MINECART ||
                    item == Items.FURNACE_MINECART || item == Items.TNT_MINECART ||
                    item == Items.HOPPER_MINECART;
            }
        },
        TOOLS("gui.creative.category.tools") {
            @Override
            boolean matches(Item item) {
                return item instanceof ToolItem || item instanceof ShearsItem ||
                    item instanceof FlintAndSteelItem || item == Items.FISHING_ROD;
            }
        },
        COMBAT("gui.creative.category.combat") {
            @Override
            boolean matches(Item item) {
                return item instanceof SwordItem || item instanceof ArmorItem ||
                    item instanceof BowItem || item instanceof CrossbowItem ||
                    item instanceof TridentItem || item instanceof ShieldItem;
            }
        },
        FOOD("gui.creative.category.food") {
            @Override
            boolean matches(Item item) {
                // Minecraft 1.21.1에서 음식 아이템 확인
                return item.getComponents().contains(DataComponentTypes.FOOD);
            }
        },
        BREWING("gui.creative.category.brewing") {
            @Override
            boolean matches(Item item) {
                return item == Items.BREWING_STAND || item == Items.CAULDRON ||
                    item == Items.POTION || item == Items.SPLASH_POTION ||
                    item == Items.LINGERING_POTION || item == Items.NETHER_WART ||
                    item == Items.GLOWSTONE_DUST;
            }
        },
        MISC("gui.creative.category.misc") {
            @Override
            boolean matches(Item item) {
                return item instanceof SpawnEggItem ||
                    item == Items.SADDLE || item == Items.NAME_TAG ||
                    item == Items.PAINTING || item == Items.ITEM_FRAME ||
                    item == Items.ARMOR_STAND || item == Items.LEAD;
            }
        };

        private final String translationKey;
        CreativeCategory(String translationKey) { this.translationKey = translationKey; }
        abstract boolean matches(Item item);
        public String getLabel() { return Text.translatable(translationKey).getString(); }
    }

    private static final CreativeCategory[] CATEGORY_ORDER = CreativeCategory.values();
    private final Map<CreativeCategory, Boolean> categoryEnabled = new LinkedHashMap<>();
    private List<ItemStack> cachedCreativeItems = List.of();
    private long cachedCategoryMask = -1;

    public CreativeCategoryManager() {
        // 기본적으로 모든 카테고리 활성화
        for (CreativeCategory category : CATEGORY_ORDER) {
            categoryEnabled.put(category, true);
        }
    }

    /**
     * 카테고리 목록 반환
     */
    public CreativeCategory[] getCategories() {
        return CATEGORY_ORDER;
    }

    /**
     * 카테고리 활성화 맵 반환
     */
    public Map<CreativeCategory, Boolean> getEnabledMap() {
        return categoryEnabled;
    }

    /**
     * 카테고리 활성화/비활성화
     */
    public void toggleCategory(CreativeCategory category) {
        boolean current = Boolean.TRUE.equals(categoryEnabled.get(category));
        categoryEnabled.put(category, !current);
        cachedCreativeItems = List.of(); // 캐시 무효화
    }

    /**
     * 필터링된 아이템 목록 반환
     */
    public List<ItemStack> getFilteredItems() {
        long currentMask = computeCategoryMask();

        if (!cachedCreativeItems.isEmpty() && currentMask == cachedCategoryMask) {
            return cachedCreativeItems;
        }

        cachedCategoryMask = currentMask;
        List<ItemStack> result = new ArrayList<>();

        for (Item item : Registries.ITEM) {
            if (matchesSelectedCategory(item)) {
                ItemStack stack = new ItemStack(item);
                stack.setCount(64);
                result.add(stack);
            }
        }

        result.sort(Comparator.comparing(stack ->
            Registries.ITEM.getId(stack.getItem()).toString()));

        cachedCreativeItems = result;
        return result;
    }

    /**
     * 카테고리 마스크 계산
     */
    private long computeCategoryMask() {
        long mask = 0;
        for (int i = 0; i < CATEGORY_ORDER.length; i++) {
            if (Boolean.TRUE.equals(categoryEnabled.get(CATEGORY_ORDER[i]))) {
                mask |= (1L << i);
            }
        }
        return mask;
    }

    /**
     * 아이템이 선택된 카테고리에 속하는지 확인
     */
    private boolean matchesSelectedCategory(Item item) {
        if (item == Items.AIR) return false;

        for (CreativeCategory category : CATEGORY_ORDER) {
            if (Boolean.TRUE.equals(categoryEnabled.get(category)) && category.matches(item)) {
                return true;
            }
        }

        return false;
    }

    /**
     * 캐시 초기화
     */
    public void clearCache() {
        cachedCreativeItems = List.of();
    }
}

