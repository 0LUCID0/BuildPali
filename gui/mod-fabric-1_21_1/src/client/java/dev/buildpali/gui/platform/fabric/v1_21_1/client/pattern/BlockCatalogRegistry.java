package dev.buildpali.gui.platform.fabric.v1_21_1.client.pattern;

import dev.buildpali.gui.platform.fabric.v1_21_1.client.render.BlockColorHelper;
import net.minecraft.block.Block;
import net.minecraft.block.Blocks;
import net.minecraft.registry.Registries;
import net.minecraft.util.Identifier;

import java.util.*;

/**
 * 📦 크리에이티브 인벤토리 블록 카탈로그 레지스트리 (BlockCatalogRegistry)
 *
 * <p>마인크래프트의 {@link Registries#BLOCK}에 등록된 모든 블록을
 * 카테고리별(건축, 자연, 색상, 기능, 전체)로 인덱싱하고,
 * 실시간 검색 및 BlockState 프로퍼티 탐색을 지원한다.</p>
 */
public final class BlockCatalogRegistry {

    public enum Category {
        BUILDING("gui.pattern.cat.building", "gui.pattern.cat.building.desc"),
        NATURAL("gui.pattern.cat.natural", "gui.pattern.cat.natural.desc"),
        COLORED("gui.pattern.cat.colored", "gui.pattern.cat.colored.desc"),
        FUNCTIONAL("gui.pattern.cat.functional", "gui.pattern.cat.functional.desc"),
        ALL("gui.pattern.cat.all", "gui.pattern.cat.all.desc");

        public final String labelKey;
        public final String descKey;

        Category(String labelKey, String descKey) {
            this.labelKey = labelKey;
            this.descKey = descKey;
        }

        public net.minecraft.text.Text getLabel() {
            return net.minecraft.text.Text.translatable(labelKey);
        }

        public net.minecraft.text.Text getDescription() {
            return net.minecraft.text.Text.translatable(descKey);
        }
    }

    public record BlockCatalogEntry(String id, String displayName, int color, Block block) {}

    private static final Map<Category, List<BlockCatalogEntry>> CATEGORY_MAP = new EnumMap<>(Category.class);
    private static boolean initialized = false;

    private BlockCatalogRegistry() {}

    public static synchronized void ensureInitialized() {
        if (initialized) return;

        for (Category cat : Category.values()) {
            CATEGORY_MAP.put(cat, new ArrayList<>());
        }

        List<BlockCatalogEntry> allEntries = CATEGORY_MAP.get(Category.ALL);
        List<BlockCatalogEntry> buildingEntries = CATEGORY_MAP.get(Category.BUILDING);
        List<BlockCatalogEntry> naturalEntries = CATEGORY_MAP.get(Category.NATURAL);
        List<BlockCatalogEntry> coloredEntries = CATEGORY_MAP.get(Category.COLORED);
        List<BlockCatalogEntry> functionalEntries = CATEGORY_MAP.get(Category.FUNCTIONAL);

        for (Identifier id : Registries.BLOCK.getIds()) {
            Block block = Registries.BLOCK.get(id);
            if (block == null || block == Blocks.AIR || block == Blocks.CAVE_AIR || block == Blocks.VOID_AIR) {
                continue;
            }

            String path = id.getPath();
            String name = block.getName().getString();
            int color = BlockColorHelper.getColor(path);

            BlockCatalogEntry entry = new BlockCatalogEntry(path, name, color, block);
            allEntries.add(entry);

            // 카테고리 자동 분류 휴리스틱
            boolean classified = false;

            // 1. 색상 블록
            if (path.contains("wool") || path.contains("concrete") || path.contains("terracotta")
                    || path.contains("stained_glass") || path.contains("carpet") || path.contains("candle")
                    || path.contains("glazed_terracotta") || path.contains("banner") || path.contains("bed")) {
                coloredEntries.add(entry);
                classified = true;
            }

            // 2. 기능 / 레드스톤 블록
            if (path.contains("chest") || path.contains("furnace") || path.contains("table")
                    || path.contains("anvil") || path.contains("piston") || path.contains("observer")
                    || path.contains("lamp") || path.contains("lantern") || path.contains("door")
                    || path.contains("trapdoor") || path.contains("glass") || path.contains("rail")
                    || path.contains("hopper") || path.contains("dropper") || path.contains("dispenser")
                    || path.contains("comparator") || path.contains("repeater") || path.contains("torch")
                    || path.contains("button") || path.contains("lever") || path.contains("pressure_plate")
                    || path.contains("spawner") || path.contains("beacon") || path.contains("conduit")) {
                functionalEntries.add(entry);
                classified = true;
            }

            // 3. 자연 블록
            if (path.contains("dirt") || path.contains("grass") || path.contains("sand")
                    || path.contains("gravel") || path.contains("log") || path.contains("leaves")
                    || path.contains("ore") || path.contains("raw_") || path.contains("ice")
                    || path.contains("snow") || path.contains("netherrack") || path.contains("end_stone")
                    || path.contains("obsidian") || path.contains("basalt") || path.contains("blackstone")
                    || path.contains("deepslate") || path.contains("tuff") || path.contains("calcite")
                    || path.contains("dripstone") || path.contains("amethyst") || path.contains("moss")
                    || path.contains("mud") || path.contains("podzol") || path.contains("mycelium")
                    || path.contains("clay") || path.contains("coral") || path.contains("sponge")
                    || path.contains("flower") || path.contains("mushroom") || path.contains("sapling")) {
                naturalEntries.add(entry);
                classified = true;
            }

            // 4. 건축 블록 (돌, 판자, 벽돌류 또는 미분류 블록)
            if (!classified || path.contains("planks") || path.contains("stone") || path.contains("brick")
                    || path.contains("slab") || path.contains("stairs") || path.contains("wall")
                    || path.contains("quartz") || path.contains("purpur") || path.contains("prismarine")
                    || path.contains("copper") || path.contains("iron_block") || path.contains("gold_block")
                    || path.contains("diamond_block") || path.contains("emerald_block") || path.contains("netherite_block")) {
                buildingEntries.add(entry);
            }
        }

        initialized = true;
    }

    /**
     * 카테고리와 검색어에 따라 필터링된 블록 목록을 반환한다.
     */
    public static List<BlockCatalogEntry> query(Category category, String searchFilter) {
        ensureInitialized();
        Category cat = (category != null) ? category : Category.ALL;
        List<BlockCatalogEntry> list = CATEGORY_MAP.getOrDefault(cat, Collections.emptyList());

        if (searchFilter == null || searchFilter.isBlank()) {
            return list;
        }

        String normalized = searchFilter.trim().toLowerCase(Locale.ROOT);
        List<BlockCatalogEntry> matched = new ArrayList<>();
        for (BlockCatalogEntry e : list) {
            if (e.id().toLowerCase(Locale.ROOT).contains(normalized)
                    || e.displayName().toLowerCase(Locale.ROOT).contains(normalized)) {
                matched.add(e);
            }
        }
        return matched;
    }
}
