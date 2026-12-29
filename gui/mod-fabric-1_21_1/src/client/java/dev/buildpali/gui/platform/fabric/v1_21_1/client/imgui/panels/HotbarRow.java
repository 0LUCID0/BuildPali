package dev.buildpali.gui.platform.fabric.v1_21_1.client.imgui.panels;

import dev.buildpali.gui.platform.fabric.v1_21_1.client.imgui.ImGuiMinecraftOverlay;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.imgui.ImGuiThemeBridge;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.EditorState;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.ui.EditorStyle;
import imgui.ImDrawList;
import imgui.ImGui;
import imgui.ImVec2;
import imgui.flag.ImGuiCond;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.entity.player.PlayerInventory;
import net.minecraft.item.BlockItem;
import net.minecraft.item.ItemStack;
import net.minecraft.registry.Registries;
import net.minecraft.screen.PlayerScreenHandler;
import net.minecraft.screen.slot.SlotActionType;

import static dev.buildpali.gui.platform.fabric.v1_21_1.client.imgui.panels.ImGuiWidgets.tr;

/**
 * The player's real hotbar, drawn joined as in the game: what the hand and hotbar materials would place, changed by
 * dragging a listed block onto a slot or one slot onto another.
 */
final class HotbarRow {

    private static final int SLOTS = PlayerInventory.getHotbarSize();
    private static final float LARGEST = 20f;
    private static final String SLOT_PAYLOAD = "BP_HOTBAR_SLOT", BLOCK_PAYLOAD = "BP_LISTED_BLOCK";
    /** Where the row was drawn last, for tests. */
    private static float rowX, rowY, rowSlot;

    private HotbarRow() {}

    /** The middle of slot {@code index} (0..8) as drawn last. */
    static float[] slotAt(int index) {
        return rowSlot == 0 ? null : new float[]{rowX + (index + 0.5f) * rowSlot, rowY + rowSlot / 2};
    }

    /**
     * Draws the nine slots; a click gives the slot's block (null: none), a right click holds the slot.
     *
     * @param hand   the material places the held block
     * @param hotbar the material places every block here
     */
    static String draw(boolean hand, boolean hotbar) {
        var player = MinecraftClient.getInstance().player;
        if (player == null) return null;
        PlayerInventory inventory = player.getInventory();
        float slot = (float) Math.floor(Math.min(LARGEST, ImGui.getContentRegionAvail().x / SLOTS));
        ImVec2 at = ImGui.getCursorScreenPos();
        rowX = at.x;
        rowY = at.y;
        rowSlot = slot;
        ImDrawList dl = ImGui.getWindowDrawList();
        String picked = null;
        for (int i = 0; i < SLOTS; i++) {
            if (i > 0) ImGui.sameLine(0, 0f);
            ItemStack stack = inventory.getStack(i);
            String block = stack.getItem() instanceof BlockItem item ? Registries.BLOCK.getId(item.getBlock()).toString() : null;
            boolean held = i == inventory.selectedSlot;
            float x = at.x + i * slot;
            if (ImGui.invisibleButton("##hotbar_" + i, slot, slot) && block != null) picked = block;
            if (ImGui.isItemClicked(1)) inventory.selectedSlot = i;
            boolean hovered = ImGui.isItemHovered();
            if (!stack.isEmpty() && ImGui.beginDragDropSource()) {
                ImGui.setDragDropPayload(SLOT_PAYLOAD, Integer.valueOf(i), ImGuiCond.Once);
                dragged(stack);
                ImGui.endDragDropSource();
            }
            if (ImGui.beginDragDropTarget()) {
                Integer from = ImGui.acceptDragDropPayload(SLOT_PAYLOAD, Integer.class);
                String listed = ImGui.acceptDragDropPayload(BLOCK_PAYLOAD, String.class);
                if (from != null && from != i) swap(player, from, i);
                if (listed != null) put(player, i, listed);
                ImGui.endDragDropTarget();
            }
            boolean placed = block != null && (hotbar || hand && held);
            dl.addRectFilled(x, at.y, x + slot, at.y + slot, color(placed ? EditorStyle.Token.CHIP_ARMED
                : hovered && block != null ? EditorStyle.Token.BUTTON_HOVERED : EditorStyle.Token.BUTTON));
            dl.addRect(x, at.y, x + slot, at.y + slot, color(EditorStyle.Token.BORDER));
            if (!stack.isEmpty()) {
                ImGuiMinecraftOverlay.submit(stack, x + 2f, at.y + 2f, slot - 4f);
                // a tool or food places nothing
                if (block == null) dl.addRectFilled(x + 1f, at.y + 1f, x + slot - 1f, at.y + slot - 1f,
                    ImGuiThemeBridge.abgr(EditorStyle.withAlpha(EditorStyle.get(EditorStyle.Token.BUTTON), 0xA0)));
            }
            if (hovered) {
                String title = stack.isEmpty() ? tr("gui.pattern.hotbar.slot", i + 1) : stack.getName().getString();
                ImGuiWidgets.tooltip(title, tr(block != null ? "gui.pattern.hotbar.tip" : "gui.pattern.hotbar.no_block")
                    + (held ? "\n" + tr("gui.pattern.hotbar.held") : ""));
            }
        }
        // last, over the neighbours' edges
        float x = at.x + inventory.selectedSlot * slot;
        dl.addRect(x, at.y, x + slot, at.y + slot, color(EditorStyle.Token.ACCENT), 0f, 0, 2f);
        return picked;
    }

    /** Call after a listed block's button: dragging it offers the block to the hotbar. */
    static void dragBlock(String block) {
        if (!ImGui.beginDragDropSource()) return;
        ImGui.setDragDropPayload(BLOCK_PAYLOAD, block, ImGuiCond.Once);
        dragged(ImGuiMinecraftOverlay.stackOf(block));
        ImGui.endDragDropSource();
    }

    private static void dragged(ItemStack stack) {
        ImVec2 at = ImGui.getCursorScreenPos();
        ImGui.dummy(16f, 16f);
        ImGuiMinecraftOverlay.submit(stack, at.x, at.y, 16f);
        ImGui.sameLine(0, 4f);
        ImGui.textUnformatted(ImGuiWidgets.txt(stack.getName().getString()));
    }

    /** The game's own number-key swap, so it works in survival too. */
    private static void swap(ClientPlayerEntity player, int from, int to) {
        var interaction = MinecraftClient.getInstance().interactionManager;
        if (interaction == null || player.currentScreenHandler != player.playerScreenHandler) return;
        interaction.clickSlot(player.playerScreenHandler.syncId, PlayerScreenHandler.HOTBAR_START + from, to, SlotActionType.SWAP, player);
    }

    /** A new item can only be taken in creative, as in the game. */
    private static void put(ClientPlayerEntity player, int slot, String block) {
        var interaction = MinecraftClient.getInstance().interactionManager;
        if (interaction == null) return;
        var known = BlockStateRows.blockOf(block);
        ItemStack stack = known == null ? ItemStack.EMPTY : new ItemStack(known.asItem());
        if (!player.isCreative() || stack.isEmpty()) {
            EditorState.get().showToast(tr(stack.isEmpty() ? "gui.pattern.hotbar.no_item" : "gui.pattern.hotbar.creative"), true);
            return;
        }
        player.getInventory().setStack(slot, stack);
        interaction.clickCreativeStack(stack, PlayerScreenHandler.HOTBAR_START + slot);
    }

    private static int color(EditorStyle.Token token) {
        return ImGuiThemeBridge.abgr(EditorStyle.get(token));
    }
}
