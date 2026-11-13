package dev.buildpali.gui.platform.fabric.v1_21_1.client.panel;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.text.Text;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.autocomplete.BiomeAutocomplete;

/**
 * Mask presets, pattern palette slots, and biome filtering configuration state.
 */
public class MaskPatternBiomePanelState {
    private static MaskPatternBiomePanelState INSTANCE;

    public static MaskPatternBiomePanelState get() {
        if (INSTANCE == null) {
            INSTANCE = new MaskPatternBiomePanelState();
        }
        return INSTANCE;
    }

    public static String[] getMaskPresetLabels() {
        return new String[]{
            Text.translatable("gui.mask.preset.stone").getString(),
            Text.translatable("gui.mask.preset.dirt").getString(),
            Text.translatable("gui.mask.preset.air").getString(),
            Text.translatable("gui.mask.preset.water").getString(),
            Text.translatable("gui.mask.preset.wood").getString(),
            Text.translatable("gui.mask.preset.custom").getString()
        };
    }
    public static final String[] MASK_PRESET_LABELS = getMaskPresetLabels();
    public static final String[] MASK_PRESET_VALUES = {
        "#stone,cobblestone,smooth_stone,stone_bricks,mossy_stone_bricks",
        "#dirt,grass_block,coarse_dirt,podzol,rooted_dirt",
        "!#solid",
        "water,lava",
        "#logs,#leaves,#planks",
        ""
    };

    public int     maskPresetIndex    = 5;
    public String  maskCustomExpr     = "";
    public boolean maskCustomFocused  = false;
    public int     maskCustomCursor   = 0;
    public String  gmaskExpr          = "";
    public boolean gmaskFocused       = false;
    public int     gmaskCursor        = 0;
    public boolean maskEnabled        = false;
    public boolean gmaskEnabled       = false;

    public static final String[] PATTERN_COMMON_BLOCKS = {
        "stone","dirt","grass_block","sand","gravel","oak_planks","bricks",
        "stone_bricks","cobblestone","oak_log","oak_leaves","glass","white_wool",
        "terracotta","quartz_block","iron_block","gold_block","diamond_block",
        "obsidian","netherrack","end_stone","prismarine","purpur_block","hay_block"
    };

    public String[] patternSlots    = new String[]{"stone","","","","","","","",""};
    public double[] patternWeights  = new double[]{100, 0, 0, 0, 0, 0, 0, 0, 0};
    public int      patternSelected = 0;
    public boolean  patternFocused  = false;
    public int      patternCursor   = 0;

    public String buildPatternExpr() {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < 9; i++) {
            if (patternSlots[i] != null && !patternSlots[i].isEmpty() && patternWeights[i] > 0) {
                if (sb.length() > 0) sb.append(",");
                sb.append(String.format("%.0f%%%s", patternWeights[i], patternSlots[i]));
            }
        }
        return sb.length() > 0 ? sb.toString() : "stone";
    }

    public static String[] getBiomeLabels() {
        return new String[]{
            Text.translatable("gui.biome.plains").getString(),
            Text.translatable("gui.biome.desert").getString(),
            Text.translatable("gui.biome.forest").getString(),
            Text.translatable("gui.biome.taiga").getString(),
            Text.translatable("gui.biome.swamp").getString(),
            Text.translatable("gui.biome.jungle").getString(),
            Text.translatable("gui.biome.snowy_plains").getString(),
            Text.translatable("gui.biome.savanna").getString(),
            Text.translatable("gui.biome.badlands").getString(),
            Text.translatable("gui.biome.windswept_hills").getString(),
            Text.translatable("gui.biome.ocean").getString(),
            Text.translatable("gui.biome.river").getString(),
            Text.translatable("gui.biome.mushroom_fields").getString(),
            Text.translatable("gui.biome.nether_wastes").getString(),
            Text.translatable("gui.biome.soul_sand_valley").getString(),
            Text.translatable("gui.biome.crimson_forest").getString(),
            Text.translatable("gui.biome.warped_forest").getString(),
            Text.translatable("gui.biome.the_end").getString(),
            Text.translatable("gui.biome.cherry_grove").getString(),
            Text.translatable("gui.biome.mangrove_swamp").getString()
        };
    }
    public static final String[] BIOME_LABELS = getBiomeLabels();
    public static final String[] BIOME_IDS = {
        "minecraft:plains","minecraft:desert","minecraft:forest","minecraft:taiga",
        "minecraft:swamp","minecraft:jungle","minecraft:snowy_plains","minecraft:savanna",
        "minecraft:badlands","minecraft:windswept_hills","minecraft:ocean","minecraft:river",
        "minecraft:mushroom_fields","minecraft:nether_wastes","minecraft:soul_sand_valley",
        "minecraft:crimson_forest","minecraft:warped_forest","minecraft:the_end",
        "minecraft:cherry_grove","minecraft:mangrove_swamp"
    };

    public static String[] getDynamicBiomeIds() {
        String[] registered = BiomeAutocomplete.getAllBiomes();
        if (registered != null && registered.length > 0) {
            return registered;
        }
        return BIOME_IDS;
    }

    public int     biomeSelectedIndex  = 0;
    public String  biomeSearchQuery    = "";
    public boolean biomeSearchFocused  = false;
    public int     biomeSearchCursor   = 0;
    public boolean biomeReplaceMode    = false;

    public int[] filteredBiomeIndices() {
        String[] ids = getDynamicBiomeIds();
        if (biomeSearchQuery.isEmpty()) {
            int[] all = new int[ids.length];
            for (int i = 0; i < all.length; i++) all[i] = i;
            return all;
        }
        List<Integer> result = new ArrayList<>();
        String q = biomeSearchQuery.toLowerCase();
        for (int i = 0; i < ids.length; i++) {
            String id = ids[i];
            String shortName = id.indexOf(':') >= 0 ? id.substring(id.indexOf(':') + 1) : id;
            if (shortName.toLowerCase().contains(q) || id.toLowerCase().contains(q)) {
                result.add(i);
            }
        }
        int[] arr = new int[result.size()];
        for (int i = 0; i < arr.length; i++) arr[i] = result.get(i);
        return arr;
    }
}
