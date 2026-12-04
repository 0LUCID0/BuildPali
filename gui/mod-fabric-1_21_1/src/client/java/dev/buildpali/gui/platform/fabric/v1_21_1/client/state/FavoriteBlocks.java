package dev.buildpali.gui.platform.fabric.v1_21_1.client.state;

import dev.buildpali.gui.integration.CommandContextHelper;
import net.minecraft.client.MinecraftClient;
import net.minecraft.registry.Registries;
import net.minecraft.text.Text;

import java.util.ArrayList;
import java.util.List;

/** The favourite blocks (up to 32, newest first): the pattern editor's favourites category. */
public final class FavoriteBlocks {

    private static final List<String> BLOCKS = new ArrayList<>(List.of(
        "minecraft:stone", "minecraft:stone_bricks", "minecraft:deepslate_tiles", "minecraft:smooth_quartz",
        "minecraft:oak_planks", "minecraft:spruce_planks", "minecraft:cherry_planks", "minecraft:dark_oak_stairs",
        "minecraft:glass", "minecraft:iron_bars", "minecraft:lantern", "minecraft:sea_lantern",
        "minecraft:moss_block", "minecraft:glowstone", "minecraft:terracotta", "minecraft:obsidian"
    ));

    private FavoriteBlocks() {}

    public static List<String> get() {
        return List.copyOf(BLOCKS);
    }

    public static boolean contains(String blockId) {
        String norm = normalizeBlockId(blockId);
        return !norm.isEmpty() && BLOCKS.contains(norm);
    }

    /** Toggles favorite status; returns {@code true} if added, {@code false} if removed or blank. */
    public static boolean toggle(String blockId) {
        String norm = normalizeBlockId(blockId);
        if (norm.isEmpty()) return false;
        if (BLOCKS.remove(norm)) {
            return false;
        }
        BLOCKS.add(0, norm);
        if (BLOCKS.size() > 32) {
            BLOCKS.remove(BLOCKS.size() - 1);
        }
        return true;
    }

    private static String normalizeBlockId(String blockId) {
        if (blockId == null || blockId.isBlank()) return "";
        String s = blockId.trim();
        int bracket = s.indexOf('[');
        if (bracket >= 0) s = s.substring(0, bracket).trim();
        if (s.isEmpty()) return "";
        return s.contains(":") ? s : "minecraft:" + s;
    }

    /** Adds the block the viewport looks at; says so (or that nothing is looked at). */
    public static void addLookedAt() {
        var target = CommandContextHelper.getCrosshairTarget();
        var mc = MinecraftClient.getInstance();
        if (mc.world == null || target == null) {
            EditorState.get().showToast(Text.translatable("gui.panel.common.no_target").getString(), true);
            return;
        }
        String id = Registries.BLOCK.getId(mc.world.getBlockState(target).getBlock()).toString();
        if (BLOCKS.contains(id)) return;
        BLOCKS.add(0, id);
        if (BLOCKS.size() > 32) BLOCKS.remove(BLOCKS.size() - 1);
        EditorState.get().showToast(Text.translatable("gui.toast.fav_added", id).getString(), false);
    }
}
