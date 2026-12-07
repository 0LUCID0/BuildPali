package dev.buildpali.gui.platform.fabric.v1_21_1.client.imgui;

import com.mojang.blaze3d.systems.RenderSystem;
import dev.buildpali.core.logic.edit.mask.MaskParser;
import imgui.ImDrawList;
import imgui.ImGui;
import imgui.ImVec2;
import net.minecraft.block.Block;
import net.minecraft.block.Blocks;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.registry.Registries;
import net.minecraft.util.Identifier;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** Renders Minecraft item models into atlas pages sampled by their owning ImGui draw lists. */
public final class ImGuiMinecraftOverlay {
    private static final int ICON = 16;
    private static final int COLUMNS = 8;
    private static final int PAGE_SIZE = ICON * COLUMNS;
    private static final int CAPACITY = COLUMNS * COLUMNS;
    private static final List<ImGuiSceneFramebuffer> PAGES = new ArrayList<>();
    private static final List<ItemStack> ITEMS = new ArrayList<>();
    private static final Map<ItemStack, Integer> SLOTS = new java.util.IdentityHashMap<>();
    private static final Map<String, ItemStack> STACK_CACHE = new HashMap<>();
    private static double scaleFactor;

    private ImGuiMinecraftOverlay() {}

    public static void beginFrame(double scale) {
        ITEMS.clear();
        SLOTS.clear();
        scaleFactor = scale;
    }
    /** Resolves a block ID or pattern token (e.g. {@code "weight(60,stone[axis=x])"}) to its display {@link ItemStack}. */
    public static ItemStack stackOf(String blockIdOrPattern) {
        if (blockIdOrPattern == null || blockIdOrPattern.isBlank()) {
            return new ItemStack(Items.STONE);
        }
        String first = MaskParser.splitTop(blockIdOrPattern, ',', false).get(0).trim();
        while (first.startsWith("(") && first.endsWith(")") && first.length() >= 2) {
            first = MaskParser.splitTop(first.substring(1, first.length() - 1), ',', false).get(0).trim();
        }
        if (first.toLowerCase(java.util.Locale.ROOT).startsWith("weight(") && first.endsWith(")")) {
            List<String> wArgs = MaskParser.splitTop(first.substring("weight(".length(), first.length() - 1), ',', false);
            if (wArgs.size() == 2) first = wArgs.get(1).trim();
        }
        int pct = first.indexOf('%');
        if (pct >= 0) first = first.substring(pct + 1).trim();
        int state = first.indexOf('[');
        if (state >= 0) first = first.substring(0, state).trim();
        if (first.isEmpty() || first.startsWith("#") || first.startsWith("$")
                || first.startsWith("^") || "*".equals(first) || first.contains("(")) {
            return new ItemStack(Items.STONE);
        }
        return STACK_CACHE.computeIfAbsent(first, key -> {
            Identifier ident = Identifier.tryParse(key.contains(":") ? key : "minecraft:" + key);
            if (ident == null || !Registries.BLOCK.containsId(ident)) {
                return new ItemStack(Items.BARRIER);
            }
            Block block = Registries.BLOCK.get(ident);
            if (block == Blocks.WATER) return new ItemStack(Items.WATER_BUCKET);
            if (block == Blocks.LAVA) return new ItemStack(Items.LAVA_BUCKET);
            if (block == Blocks.AIR || block == Blocks.CAVE_AIR || block == Blocks.VOID_AIR) {
                return new ItemStack(Items.GLASS);
            }
            ItemStack stack = new ItemStack(block.asItem());
            return stack.isEmpty() ? new ItemStack(Items.BARRIER) : stack;
        });
    }

    public static void submitBlock(String blockIdOrPattern, float x, float y, float size) {
        if (size <= 2f) return;
        ImDrawList dl = ImGui.getWindowDrawList();
        ImVec2 min = dl.getClipRectMin();
        ImVec2 max = dl.getClipRectMax();
        if (x >= max.x || y >= max.y || x + size <= min.x || y + size <= min.y) return;

        ItemStack stack = stackOf(blockIdOrPattern);
        Integer slot = SLOTS.get(stack);
        if (slot == null) {
            slot = ITEMS.size();
            ITEMS.add(stack);
            SLOTS.put(stack, slot);
        }
        int pageIndex = slot / CAPACITY;
        if (pageIndex == PAGES.size()) PAGES.add(new ImGuiSceneFramebuffer());
        long texture = PAGES.get(pageIndex).ensureTexture(PAGE_SIZE, PAGE_SIZE, scaleFactor);
        float u = (slot % COLUMNS) / (float) COLUMNS;
        float v = 1f - (slot % CAPACITY / COLUMNS) / (float) COLUMNS;
        float step = 1f / COLUMNS;
        dl.addImage(texture, x, y, x + size, y + size, u, v, u + step, v - step);
    }

    public static void renderItems(DrawContext context) {
        for (int first = 0; first < ITEMS.size(); first += CAPACITY) {
            final int start = first;
            PAGES.get(first / CAPACITY).render(context, PAGE_SIZE, PAGE_SIZE, scaleFactor, ctx -> {
                RenderSystem.enableDepthTest();
                int count = Math.min(CAPACITY, ITEMS.size() - start);
                for (int i = 0; i < count; i++) {
                    ctx.drawItem(ITEMS.get(start + i), (i % COLUMNS) * ICON, (i / COLUMNS) * ICON);
                }
            });
        }
    }

    public static void dispose() {
        for (ImGuiSceneFramebuffer page : PAGES) page.dispose();
        PAGES.clear();
        ITEMS.clear();
        SLOTS.clear();
        STACK_CACHE.clear();
    }
}
