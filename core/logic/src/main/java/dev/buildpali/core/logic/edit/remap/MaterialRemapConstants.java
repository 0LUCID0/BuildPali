package dev.buildpali.core.logic.edit.remap;

import java.util.Locale;

/**
 * Constants and helpers for material remapping.
 */
public final class MaterialRemapConstants {

    private MaterialRemapConstants() {}

    /** All vanilla wood types for easy remapping */
    public static final String[] WOOD_TYPES = {
        "oak", "spruce", "birch", "jungle", "acacia", "dark_oak",
        "mangrove", "cherry", "bamboo", "crimson", "warped"
    };

    /** All vanilla stone types */
    public static final String[] STONE_TYPES = {
        "stone", "cobblestone", "mossy_cobblestone", "granite", "polished_granite",
        "diorite", "polished_diorite", "andesite", "polished_andesite",
        "deepslate", "cobbled_deepslate", "polished_deepslate",
        "blackstone", "polished_blackstone"
    };

    /** All 16 Minecraft dye colors */
    public static final String[] COLOR_TYPES = {
        "white", "orange", "magenta", "light_blue", "yellow", "lime", "pink", "gray",
        "light_gray", "cyan", "purple", "blue", "brown", "green", "red", "black"
    };

    /** Common color block suffixes */
    public static final String[] COLOR_SUFFIXES = {
        "_wool", "_carpet", "_concrete", "_concrete_powder", "_terracotta",
        "_glazed_terracotta", "_stained_glass", "_stained_glass_pane",
        "_bed", "_candle", "_candle_cake", "_banner", "_wall_banner", "_shulker_box"
    };

    /** Common block suffixes that should have properties preserved */
    public static final String[] STATEFUL_SUFFIXES = {
        "_stairs", "_slab", "_door", "_trapdoor", "_fence_gate",
        "_button", "_pressure_plate", "_sign", "_wall_sign",
        "_hanging_sign", "_wall_hanging_sign",
        "_fence", "_wall", "_log", "_wood",
        "_bed", "_candle", "_banner", "_wall_banner", "_glazed_terracotta", "_shulker_box"
    };

    /**
     * Checks if a block ID likely has state properties that need preservation.
     */
    public static boolean hasStateProperties(String blockId) {
        String lower = blockId.toLowerCase(Locale.ROOT);
        for (String suffix : STATEFUL_SUFFIXES) {
            if (lower.endsWith(suffix)) {
                return true;
            }
        }
        return false;
    }
}
