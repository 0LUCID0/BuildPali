package dev.buildpali.core.platform.fabric.v1_21_1.service;

import dev.buildpali.core.platform.fabric.v1_21_1.BuildPaliCoreFabricMod;
import dev.buildpali.core.platform.fabric.v1_21_1.config.BuildPaliConfig;
import dev.buildpali.core.platform.fabric.v1_21_1.event.ToolEventHandler;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.registry.Registries;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.util.Identifier;

import java.util.Locale;

/**
 * Single source of truth for resolving configured selection wand ({@code wandItemId})
 * and navigation wand ({@code navWandItemId}) items, plus per-player {@code /bp tool} bindings.
 */
public final class WandItems {

    private WandItems() {}

    /** Parses and normalizes an item identifier string, returning {@code null} when blank, invalid, or {@code air}. */
    public static Identifier resolveIdentifier(String itemId) {
        if (itemId == null || itemId.isBlank()) return null;
        String trimmed = itemId.trim().toLowerCase(Locale.ROOT);
        Identifier id = Identifier.tryParse(trimmed.contains(":") ? trimmed : "minecraft:" + trimmed);
        if (id == null || "minecraft".equals(id.getNamespace()) && "air".equals(id.getPath())) {
            return null;
        }
        return id;
    }

    /** Resolves {@code itemId} against Minecraft's item registry, falling back when blank/unknown/air. */
    public static Item resolveItem(String itemId, Item fallback) {
        Identifier id = resolveIdentifier(itemId);
        if (id == null) return fallback;
        return Registries.ITEM.getOrEmpty(id).filter(item -> item != Items.AIR).orElse(fallback);
    }

    /** Currently configured selection wand item (defaults to {@link Items#WOODEN_AXE}). */
    public static Item selWandItem() {
        BuildPaliConfig config = BuildPaliCoreFabricMod.getConfig();
        return config == null ? Items.WOODEN_AXE : resolveItem(config.getWandItemId(), Items.WOODEN_AXE);
    }

    /** Currently configured navigation wand item (defaults to {@link Items#COMPASS}). */
    public static Item navWandItem() {
        BuildPaliConfig config = BuildPaliCoreFabricMod.getConfig();
        return config == null ? Items.COMPASS : resolveItem(config.getNavWandItemId(), Items.COMPASS);
    }

    public static boolean isConfiguredSelWand(ItemStack stack) {
        return stack != null && !stack.isEmpty() && stack.isOf(selWandItem());
    }

    public static boolean isConfiguredNavWand(ItemStack stack) {
        return stack != null && !stack.isEmpty() && stack.isOf(navWandItem());
    }

    public static boolean isBoundTool(ServerPlayerEntity player, ItemStack stack, ToolEventHandler.ToolType type) {
        if (player == null || stack == null || stack.isEmpty()) return false;
        String itemId = Registries.ITEM.getId(stack.getItem()).toString();
        ToolEventHandler.ToolBinding binding = ToolEventHandler.getToolBinding(player.getUuidAsString(), itemId);
        return binding != null && (binding.leftClick == type || binding.rightClick == type);
    }

    public static boolean isSelWand(ServerPlayerEntity player, ItemStack stack) {
        return isConfiguredSelWand(stack) || isBoundTool(player, stack, ToolEventHandler.ToolType.SEL_WAND);
    }

    public static boolean isNavWand(ServerPlayerEntity player, ItemStack stack) {
        return isConfiguredNavWand(stack) || isBoundTool(player, stack, ToolEventHandler.ToolType.NAV_WAND);
    }
}
