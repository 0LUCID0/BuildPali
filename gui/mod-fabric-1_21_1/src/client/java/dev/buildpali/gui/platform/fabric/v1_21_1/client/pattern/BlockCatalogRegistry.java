package dev.buildpali.gui.platform.fabric.v1_21_1.client.pattern;

import dev.buildpali.gui.platform.fabric.v1_21_1.client.render.BlockColorHelper;
import net.minecraft.block.Block;
import net.minecraft.block.Blocks;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.registry.Registries;
import net.minecraft.util.Identifier;

import java.util.*;
import net.minecraft.text.Text;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.FavoriteBlocks;

/**
 *  크리에이티브 인벤토리 블록 카탈로그 레지스트리 (BlockCatalogRegistry)
 *
 * <p>마인크래프트의 {@link Registries#BLOCK}에 등록된 모든 배치 가능한 블록을
 * 카테고리별(건축, 자연, 색상, 기능, 전체)로 분류하고,
 * 핵심 건축 자재(Stone, Planks, Concrete, Dirt 등)를 최우선 순위로 정렬하여 인덱싱한다.</p>
 */
public final class BlockCatalogRegistry {

    public enum Category {
        ALL("gui.pattern.cat.all", "gui.pattern.cat.all.desc"),
        BUILDING("gui.pattern.cat.building", "gui.pattern.cat.building.desc"),
        NATURAL("gui.pattern.cat.natural", "gui.pattern.cat.natural.desc"),
        COLORED("gui.pattern.cat.colored", "gui.pattern.cat.colored.desc"),
        FUNCTIONAL("gui.pattern.cat.functional", "gui.pattern.cat.functional.desc"),
        FAVORITES("gui.pattern.cat.favorites", "gui.pattern.cat.favorites.desc");

        public final String labelKey;
        public final String descKey;

        Category(String labelKey, String descKey) {
            this.labelKey = labelKey;
            this.descKey = descKey;
        }

        public Text getLabel() {
            return Text.translatable(labelKey);
        }

        public Text getDescription() {
            return Text.translatable(descKey);
        }
    }

    public record BlockCatalogEntry(String id, String displayName, int color, Block block, ItemStack displayStack) {}

    private static final Map<Category, List<BlockCatalogEntry>> CATEGORY_MAP = new EnumMap<>(Category.class);
    private static boolean initialized = false;

    private BlockCatalogRegistry() {}

    private static int getPriority(String path) {
        // Tier 0: 가장 핵심적인 기본 마인크래프트 원형 건축 블록 (최우선 노출)
        if (path.equals("stone") || path.equals("smooth_stone") || path.equals("cobblestone") || path.equals("mossy_cobblestone")
                || path.equals("granite") || path.equals("polished_granite") || path.equals("diorite") || path.equals("polished_diorite")
                || path.equals("andesite") || path.equals("polished_andesite") || path.equals("deepslate") || path.equals("cobbled_deepslate")
                || path.equals("polished_deepslate") || path.equals("deepslate_bricks") || path.equals("deepslate_tiles")
                || path.equals("stone_bricks") || path.equals("mossy_stone_bricks") || path.equals("bricks") || path.equals("mud_bricks")
                || path.endsWith("_planks") || path.equals("glass") || path.equals("tinted_glass")
                || path.endsWith("_concrete") || path.endsWith("_wool") || path.endsWith("_terracotta")
                || path.equals("terracotta") || path.equals("grass_block") || path.equals("dirt") || path.equals("coarse_dirt")
                || path.equals("sand") || path.equals("red_sand") || path.equals("gravel") || path.equals("clay")
                || path.endsWith("_log") || path.endsWith("_leaves") || path.equals("sandstone") || path.equals("smooth_sandstone")
                || path.equals("red_sandstone") || path.equals("smooth_red_sandstone") || path.equals("quartz_block") || path.equals("smooth_quartz")
                || path.equals("purpur_block") || path.equals("purpur_pillar") || path.equals("prismarine") || path.equals("dark_prismarine")
                || path.equals("prismarine_bricks") || path.equals("sea_lantern") || path.equals("glowstone") || path.equals("shroomlight")
                || path.equals("lantern") || path.equals("iron_block") || path.equals("gold_block") || path.equals("copper_block")
                || path.equals("diamond_block") || path.equals("emerald_block") || path.equals("netherite_block")
                || path.equals("obsidian") || path.equals("crying_obsidian") || path.equals("netherrack") || path.equals("basalt")
                || path.equals("blackstone") || path.equals("end_stone") || path.equals("water") || path.equals("lava")) {
            return 0;
        }

        // Tier 1: 가공 블록 (계단, 반블록, 담장, 콘크리트 가루, 색유리, 광석)
        if (path.contains("slab") || path.contains("stairs") || path.contains("wall") || path.contains("wood")
                || path.contains("concrete_powder") || path.contains("stained_glass") || path.contains("glazed_terracotta")
                || path.contains("ore") || path.contains("raw_") || path.contains("block")) {
            return 1;
        }

        // Tier 2: 기타 일반 블록
        return 2;
    }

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

            // 기술적/비배치성 더미 블록 제외 (피스톤헤드, 포탈 내부, 자라나는 줄기 등)
            if (block == Blocks.MOVING_PISTON || block == Blocks.PISTON_HEAD
                    || block == Blocks.NETHER_PORTAL || block == Blocks.END_PORTAL || block == Blocks.END_GATEWAY
                    || block == Blocks.FIRE || block == Blocks.SOUL_FIRE
                    || block == Blocks.FROSTED_ICE || block == Blocks.BUBBLE_COLUMN
                    || block == Blocks.ATTACHED_PUMPKIN_STEM || block == Blocks.ATTACHED_MELON_STEM
                    || block == Blocks.PUMPKIN_STEM || block == Blocks.MELON_STEM) {
                continue;
            }

            String path = id.getPath();

            // 아이템 표현형 결정 (액체 및 특수 블록 매핑)
            ItemStack stack = new ItemStack(block.asItem());
            if (stack.isEmpty()) {
                if (block == Blocks.WATER) {
                    stack = new ItemStack(Items.WATER_BUCKET);
                } else if (block == Blocks.LAVA) {
                    stack = new ItemStack(Items.LAVA_BUCKET);
                } else if (block == Blocks.POWDER_SNOW) {
                    stack = new ItemStack(Items.POWDER_SNOW_BUCKET);
                } else {
                    // 아이템도 없고 액체 버킷도 없는 벽면 토치류 등 비정상 블록 제외
                    continue;
                }
            }

            String name = block.getName().getString();
            int color = BlockColorHelper.getColor(path);

            BlockCatalogEntry entry = new BlockCatalogEntry(path, name, color, block, stack);
            allEntries.add(entry);

            // 카테고리 자동 분류 휴리스틱
            boolean classified = false;

            // 1. 색상 블록
            if (path.contains("wool") || path.contains("concrete") || path.contains("terracotta")
                    || path.contains("stained_glass") || path.contains("carpet") || path.contains("candle")
                    || path.contains("glazed_terracotta") || path.contains("banner") || path.contains("bed")
                    || path.contains("shulker_box")) {
                coloredEntries.add(entry);
                classified = true;
            }

            // 2. 기능 / 레드스톤 / 조명 블록
            if (path.contains("chest") || path.contains("furnace") || path.contains("table")
                    || path.contains("anvil") || path.contains("piston") || path.contains("observer")
                    || path.contains("lamp") || path.contains("lantern") || path.contains("door")
                    || path.contains("trapdoor") || path.contains("glass") || path.contains("rail")
                    || path.contains("hopper") || path.contains("dropper") || path.contains("dispenser")
                    || path.contains("comparator") || path.contains("repeater") || path.contains("torch")
                    || path.contains("button") || path.contains("lever") || path.contains("pressure_plate")
                    || path.contains("spawner") || path.contains("beacon") || path.contains("conduit")
                    || path.contains("glowstone") || path.contains("sea_lantern") || path.contains("shroomlight")
                    || path.contains("campfire") || path.contains("bell") || path.contains("barrel")
                    || path.contains("bookshelf") || path.contains("lectern")) {
                functionalEntries.add(entry);
                classified = true;
            }

            // 3. 자연 블록
            if (path.contains("dirt") || path.contains("grass") || path.contains("sand")
                    || path.contains("gravel") || path.contains("log") || path.contains("leaves")
                    || path.contains("wood") || path.contains("ore") || path.contains("raw_")
                    || path.contains("ice") || path.contains("snow") || path.contains("netherrack")
                    || path.contains("end_stone") || path.contains("obsidian") || path.contains("basalt")
                    || path.contains("blackstone") || path.contains("deepslate") || path.contains("tuff")
                    || path.contains("calcite") || path.contains("dripstone") || path.contains("amethyst")
                    || path.contains("moss") || path.contains("mud") || path.contains("podzol")
                    || path.contains("mycelium") || path.contains("clay") || path.contains("coral")
                    || path.contains("sponge") || path.contains("flower") || path.contains("mushroom")
                    || path.contains("sapling") || path.contains("cactus") || path.contains("melon")
                    || path.contains("pumpkin") || path.contains("water") || path.contains("lava")) {
                naturalEntries.add(entry);
                classified = true;
            }

            // 4. 건축 블록 (돌, 판자, 벽돌류 또는 미분류 블록)
            if (!classified || path.contains("planks") || path.contains("stone") || path.contains("brick")
                    || path.contains("slab") || path.contains("stairs") || path.contains("wall")
                    || path.contains("quartz") || path.contains("purpur") || path.contains("prismarine")
                    || path.contains("copper") || path.contains("iron_block") || path.contains("gold_block")
                    || path.contains("diamond_block") || path.contains("emerald_block") || path.contains("netherite_block")
                    || path.contains("sandstone")) {
                buildingEntries.add(entry);
            }
        }

        // 전체 카테고리별 우선순위 및 이름 가나다/알파벳 순 정렬
        Comparator<BlockCatalogEntry> comp = Comparator
                .comparingInt((BlockCatalogEntry e) -> getPriority(e.id()))
                .thenComparing(BlockCatalogEntry::displayName, String.CASE_INSENSITIVE_ORDER);

        for (List<BlockCatalogEntry> list : CATEGORY_MAP.values()) {
            list.sort(comp);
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
        if (cat == Category.FAVORITES) {
            // the favourites, in their order, as the catalog has them
            list = new ArrayList<>();
            List<BlockCatalogEntry> all = CATEGORY_MAP.getOrDefault(Category.ALL, Collections.emptyList());
            for (String id : FavoriteBlocks.get()) {
                String path = id.startsWith("minecraft:") ? id.substring(10) : id;
                for (BlockCatalogEntry e : all) if (e.id().equals(path)) { list.add(e); break; }
            }
        }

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
