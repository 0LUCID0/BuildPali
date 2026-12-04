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
        FAVORITES("gui.pattern.cat.favorites", "gui.pattern.cat.favorites.desc"),
        WOOD("gui.pattern.cat.wood", "gui.pattern.cat.wood.desc"),
        METAL_LIGHT("gui.pattern.cat.metal_light", "gui.pattern.cat.metal_light.desc");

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

    /** Display order for category tabs without breaking existing enum ordinal layout on hotswap. */
    public static final Category[] DISPLAY_ORDER = {
        Category.ALL,
        Category.BUILDING,
        Category.WOOD,
        Category.COLORED,
        Category.NATURAL,
        Category.METAL_LIGHT,
        Category.FUNCTIONAL,
        Category.FAVORITES
    };

    public enum ShapeFilter {
        ALL("gui.pattern.shape.all"),
        FULL("gui.pattern.shape.full"),
        SLAB("gui.pattern.shape.slab"),
        STAIRS("gui.pattern.shape.stairs"),
        WALL_FENCE("gui.pattern.shape.wall"),
        GLASS("gui.pattern.shape.glass"),
        LIGHT("gui.pattern.shape.light");

        public final String labelKey;

        ShapeFilter(String labelKey) {
            this.labelKey = labelKey;
        }
    }

    public enum ColorFilter {
        ALL("gui.pattern.color.all", 0x00000000),
        WHITE("gui.pattern.color.white", 0xFFF2F2F2),
        LIGHT_GRAY("gui.pattern.color.light_gray", 0xFF9D9D97),
        GRAY("gui.pattern.color.gray", 0xFF4E5357),
        BLACK("gui.pattern.color.black", 0xFF202026),
        BROWN("gui.pattern.color.brown", 0xFF7B4E2B),
        RED("gui.pattern.color.red", 0xFFB02E26),
        ORANGE("gui.pattern.color.orange", 0xFFF9801D),
        YELLOW("gui.pattern.color.yellow", 0xFFFED83D),
        LIME("gui.pattern.color.lime", 0xFF80C71F),
        GREEN("gui.pattern.color.green", 0xFF476C23),
        CYAN("gui.pattern.color.cyan", 0xFF169C9C),
        LIGHT_BLUE("gui.pattern.color.light_blue", 0xFF3AB3DA),
        BLUE("gui.pattern.color.blue", 0xFF3C44AA),
        PURPLE("gui.pattern.color.purple", 0xFF8932B8),
        MAGENTA("gui.pattern.color.magenta", 0xFFC74EBD),
        PINK("gui.pattern.color.pink", 0xFFF38BAA);

        public final String labelKey;
        public final int swatchRgb;

        ColorFilter(String labelKey, int swatchRgb) {
            this.labelKey = labelKey;
            this.swatchRgb = swatchRgb;
        }
    }

    public record BlockCatalogEntry(String id, String displayName, int color, Block block, ItemStack displayStack) {}

    private static final int CATALOG_VERSION = 2;
    private static volatile Map<Category, List<BlockCatalogEntry>> CATEGORY_MAP = new HashMap<>();
    private static boolean initialized = false;
    private static int builtVersion = 0;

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

    public static synchronized void invalidate() {
        initialized = false;
        CATEGORY_MAP = new HashMap<>();
    }

    public static synchronized void ensureInitialized() {
        if (initialized && builtVersion == CATALOG_VERSION && CATEGORY_MAP != null && !CATEGORY_MAP.isEmpty()) return;

        Map<Category, List<BlockCatalogEntry>> rebuilt = new HashMap<>();
        for (Category cat : Category.values()) {
            rebuilt.put(cat, new ArrayList<>());
        }

        List<BlockCatalogEntry> allEntries = rebuilt.get(Category.ALL);
        List<BlockCatalogEntry> buildingEntries = rebuilt.get(Category.BUILDING);
        List<BlockCatalogEntry> naturalEntries = rebuilt.get(Category.NATURAL);
        List<BlockCatalogEntry> coloredEntries = rebuilt.get(Category.COLORED);
        List<BlockCatalogEntry> functionalEntries = rebuilt.get(Category.FUNCTIONAL);
        List<BlockCatalogEntry> woodEntries = rebuilt.get(Category.WOOD);
        List<BlockCatalogEntry> metalLightEntries = rebuilt.get(Category.METAL_LIGHT);

        for (Identifier id : Registries.BLOCK.getIds()) {
            Block block = Registries.BLOCK.get(id);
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
                    stack = new ItemStack(Items.BARRIER);
                }
            }

            String name = block.getName().getString();
            int color = BlockColorHelper.getColor(path);

            BlockCatalogEntry entry = new BlockCatalogEntry("minecraft".equals(id.getNamespace()) ? path : id.toString(), name, color, block, stack);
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

            // 2. 목재 / 숲 자재
            if (path.contains("planks") || path.contains("_log") || path.contains("_wood")
                    || path.contains("_stem") || path.contains("hyphae") || path.contains("bamboo")
                    || path.contains("fence") || path.contains("bookshelf") || path.contains("barrel")
                    || path.contains("scaffolding") || path.contains("beehive") || path.contains("_sign")
                    || ((path.contains("door") || path.contains("trapdoor")) && !path.contains("iron") && !path.contains("copper"))) {
                woodEntries.add(entry);
                classified = true;
            }

            // 3. 금속 / 유리 / 조명
            if (path.contains("copper") || path.contains("iron") || path.contains("gold")
                    || path.contains("diamond") || path.contains("emerald") || path.contains("netherite")
                    || path.contains("anvil") || path.contains("chain") || path.contains("bars")
                    || path.contains("grate") || path.contains("bulb") || path.contains("glass")
                    || path.contains("lantern") || path.contains("glowstone") || path.contains("sea_lantern")
                    || path.contains("shroomlight") || path.contains("froglight") || path.contains("torch")
                    || path.contains("lamp") || path.contains("candle") || path.contains("beacon")
                    || path.contains("end_rod")) {
                metalLightEntries.add(entry);
                classified = true;
            }

            // 4. 기능 / 레드스톤 / 가구 블록
            if (path.contains("chest") || path.contains("furnace") || path.contains("table")
                    || path.contains("anvil") || path.contains("piston") || path.contains("observer")
                    || path.contains("lamp") || path.contains("lantern") || path.contains("door")
                    || path.contains("trapdoor") || path.contains("rail") || path.contains("hopper")
                    || path.contains("dropper") || path.contains("dispenser") || path.contains("comparator")
                    || path.contains("repeater") || path.contains("torch") || path.contains("button")
                    || path.contains("lever") || path.contains("pressure_plate") || path.contains("spawner")
                    || path.contains("beacon") || path.contains("conduit") || path.contains("campfire")
                    || path.contains("bell") || path.contains("barrel") || path.contains("bookshelf")
                    || path.contains("lectern") || path.contains("crafter")) {
                functionalEntries.add(entry);
                classified = true;
            }

            // 5. 자연 블록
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

            // 6. 건축 블록 (돌, 벽돌, 구조 가공품 또는 미분류 블록)
            if (!classified || path.contains("planks") || path.contains("stone") || path.contains("brick")
                    || path.contains("cobble") || path.contains("deepslate") || path.contains("blackstone")
                    || path.contains("basalt") || path.contains("tuff") || path.contains("calcite")
                    || path.contains("slab") || path.contains("stairs") || path.contains("wall")
                    || path.contains("quartz") || path.contains("purpur") || path.contains("prismarine")
                    || path.contains("sandstone")) {
                buildingEntries.add(entry);
            }
        }

        // 전체 카테고리별 우선순위 및 이름 가나다/알파벳 순 정렬
        Comparator<BlockCatalogEntry> comp = Comparator
                .comparingInt((BlockCatalogEntry e) -> getPriority(e.id()))
                .thenComparing(BlockCatalogEntry::displayName, String.CASE_INSENSITIVE_ORDER);

        for (List<BlockCatalogEntry> list : rebuilt.values()) {
            list.sort(comp);
        }

        CATEGORY_MAP = rebuilt;
        builtVersion = CATALOG_VERSION;
        initialized = true;
    }

    /**
     * 카테고리와 검색어에 따라 필터링된 블록 목록을 반환한다.
     */
    public static List<BlockCatalogEntry> query(Category category, String searchFilter) {
        return query(category, ShapeFilter.ALL, ColorFilter.ALL, searchFilter);
    }

    /**
     * 카테고리, 형태, 색상 및 다중 토큰 검색어에 따라 필터링된 블록 목록을 반환한다.
     */
    public static List<BlockCatalogEntry> query(
            Category category,
            ShapeFilter shape,
            ColorFilter color,
            String searchFilter
    ) {
        ensureInitialized();
        Category cat = (category != null) ? category : Category.ALL;
        ShapeFilter sf = (shape != null) ? shape : ShapeFilter.ALL;
        ColorFilter cf = (color != null) ? color : ColorFilter.ALL;
        Map<Category, List<BlockCatalogEntry>> map = CATEGORY_MAP != null ? CATEGORY_MAP : Collections.emptyMap();
        List<BlockCatalogEntry> list = map.getOrDefault(cat, Collections.emptyList());
        if (cat == Category.FAVORITES) {
            list = new ArrayList<>();
            List<BlockCatalogEntry> all = map.getOrDefault(Category.ALL, Collections.emptyList());
            for (String id : FavoriteBlocks.get()) {
                String path = id.startsWith("minecraft:") ? id.substring(10) : id;
                for (BlockCatalogEntry e : all) {
                    if (e.id().equals(path)) {
                        list.add(e);
                        break;
                    }
                }
            }
        }

        String[] tokens = (searchFilter == null || searchFilter.isBlank())
                ? new String[0]
                : searchFilter.trim().toLowerCase(Locale.ROOT).split("\\s+");

        if (sf == ShapeFilter.ALL && cf == ColorFilter.ALL && tokens.length == 0) {
            return list;
        }

        List<BlockCatalogEntry> matched = new ArrayList<>();
        for (BlockCatalogEntry e : list) {
            if (sf != ShapeFilter.ALL && !matchesShape(e.id(), sf)) continue;
            if (cf != ColorFilter.ALL && !matchesColor(e, cf)) continue;
            if (tokens.length > 0 && !matchesTokens(e, tokens)) continue;
            matched.add(e);
        }
        return matched;
    }

    private static boolean matchesTokens(BlockCatalogEntry e, String[] tokens) {
        String idLower = e.id().toLowerCase(Locale.ROOT);
        String nameLower = e.displayName().toLowerCase(Locale.ROOT);
        for (String tok : tokens) {
            if (!idLower.contains(tok) && !nameLower.contains(tok)) {
                return false;
            }
        }
        return true;
    }

    private static boolean matchesShape(String path, ShapeFilter sf) {
        return switch (sf) {
            case ALL -> true;
            case SLAB -> path.endsWith("_slab") || path.contains("_slab_");
            case STAIRS -> path.endsWith("_stairs");
            case WALL_FENCE -> path.endsWith("_wall") || path.endsWith("_fence") || path.endsWith("_fence_gate")
                    || path.endsWith("_bars") || path.endsWith("_pane");
            case GLASS -> path.contains("glass") || path.contains("pane") || path.equals("ice")
                    || path.equals("packed_ice") || path.equals("blue_ice");
            case LIGHT -> path.contains("lantern") || path.contains("glowstone") || path.contains("shroomlight")
                    || path.contains("froglight") || path.contains("torch") || path.contains("lamp")
                    || path.contains("candle") || path.contains("beacon") || path.contains("end_rod")
                    || path.contains("bulb") || path.equals("magma_block") || path.equals("lava");
            case FULL -> !path.endsWith("_slab") && !path.endsWith("_stairs") && !path.endsWith("_wall")
                    && !path.endsWith("_fence") && !path.endsWith("_fence_gate") && !path.endsWith("_button")
                    && !path.endsWith("_pressure_plate") && !path.endsWith("_door") && !path.endsWith("_trapdoor")
                    && !path.endsWith("_pane") && !path.endsWith("_carpet") && !path.endsWith("_banner")
                    && !path.endsWith("_sign") && !path.endsWith("_torch") && !path.endsWith("_rail");
        };
    }

    private static boolean matchesColor(BlockCatalogEntry e, ColorFilter cf) {
        if (cf == ColorFilter.ALL) return true;
        ColorFilter inferred = inferColorFilter(e.id().toLowerCase(Locale.ROOT), e.color());
        return inferred == cf;
    }

    private static ColorFilter inferColorFilter(String id, int argb) {
        if (id.contains("light_gray_")) return ColorFilter.LIGHT_GRAY;
        if (id.contains("light_blue_")) return ColorFilter.LIGHT_BLUE;
        if (id.contains("white_")) return ColorFilter.WHITE;
        if (id.contains("gray_")) return ColorFilter.GRAY;
        if (id.contains("black_")) return ColorFilter.BLACK;
        if (id.contains("brown_")) return ColorFilter.BROWN;
        if (id.contains("red_")) return ColorFilter.RED;
        if (id.contains("orange_")) return ColorFilter.ORANGE;
        if (id.contains("yellow_")) return ColorFilter.YELLOW;
        if (id.contains("lime_")) return ColorFilter.LIME;
        if (id.contains("green_")) return ColorFilter.GREEN;
        if (id.contains("cyan_")) return ColorFilter.CYAN;
        if (id.contains("blue_")) return ColorFilter.BLUE;
        if (id.contains("purple_")) return ColorFilter.PURPLE;
        if (id.contains("magenta_")) return ColorFilter.MAGENTA;
        if (id.contains("pink_")) return ColorFilter.PINK;

        if (id.contains("quartz") || id.contains("calcite") || id.contains("bone") || id.contains("snow") || id.contains("diorite")) {
            return ColorFilter.WHITE;
        }
        if (id.contains("deepslate") || id.contains("obsidian") || id.contains("blackstone") || id.contains("coal") || id.contains("netherite")) {
            return ColorFilter.BLACK;
        }
        if (id.contains("basalt") || id.contains("cobble") || id.contains("tuff")) {
            return ColorFilter.GRAY;
        }
        if (id.equals("stone") || id.startsWith("stone_") || id.contains("andesite") || id.contains("iron") || id.contains("gravel")) {
            return ColorFilter.LIGHT_GRAY;
        }
        if (id.contains("spruce") || id.contains("dark_oak") || id.contains("mud") || id.contains("dirt") || id.contains("soul_") || id.contains("mangrove")) {
            return ColorFilter.BROWN;
        }
        if (id.contains("cherry") || id.contains("azalea")) return ColorFilter.PINK;
        if (id.contains("amethyst") || id.contains("purpur")) return ColorFilter.PURPLE;
        if (id.contains("crimson") || id.contains("nether_brick") || id.contains("netherrack") || id.contains("redstone") || id.equals("bricks")) {
            return ColorFilter.RED;
        }
        if (id.contains("copper") || id.contains("acacia") || id.contains("terracotta") || id.contains("lava") || id.contains("granite")) {
            return id.contains("oxidized") ? ColorFilter.CYAN : id.contains("weathered") ? ColorFilter.GREEN : ColorFilter.ORANGE;
        }
        if (id.contains("gold") || id.contains("sand") || id.contains("hay") || id.contains("birch") || id.contains("oak") || id.contains("bamboo")) {
            return ColorFilter.YELLOW;
        }
        if (id.contains("warped") || id.contains("prismarine") || id.contains("diamond")) {
            return ColorFilter.CYAN;
        }
        if (id.contains("moss") || id.contains("leaves") || id.contains("grass") || id.contains("emerald") || id.contains("cactus")) {
            return ColorFilter.GREEN;
        }
        if (id.contains("lapis") || id.contains("water")) return ColorFilter.BLUE;

        // HSV bucket fallback from rendered block tint
        float r = ((argb >>> 16) & 0xFF) / 255.0f;
        float g = ((argb >>> 8) & 0xFF) / 255.0f;
        float b = (argb & 0xFF) / 255.0f;
        float max = Math.max(r, Math.max(g, b));
        float min = Math.min(r, Math.min(g, b));
        float d = max - min;
        float s = max <= 1e-4f ? 0f : d / max;
        if (s < 0.14f) {
            if (max > 0.78f) return ColorFilter.WHITE;
            if (max > 0.48f) return ColorFilter.LIGHT_GRAY;
            if (max > 0.24f) return ColorFilter.GRAY;
            return ColorFilter.BLACK;
        }
        float h;
        if (max == r) h = 60f * (((g - b) / d) % 6f);
        else if (max == g) h = 60f * (((b - r) / d) + 2f);
        else h = 60f * (((r - g) / d) + 4f);
        if (h < 0f) h += 360f;
        if (h < 15f || h >= 342f) return ColorFilter.RED;
        if (h < 38f) return max < 0.55f ? ColorFilter.BROWN : ColorFilter.ORANGE;
        if (h < 68f) return ColorFilter.YELLOW;
        if (h < 105f) return ColorFilter.LIME;
        if (h < 160f) return ColorFilter.GREEN;
        if (h < 192f) return ColorFilter.CYAN;
        if (h < 220f) return ColorFilter.LIGHT_BLUE;
        if (h < 258f) return ColorFilter.BLUE;
        if (h < 292f) return ColorFilter.PURPLE;
        if (h < 322f) return ColorFilter.MAGENTA;
        return ColorFilter.PINK;
    }
}
