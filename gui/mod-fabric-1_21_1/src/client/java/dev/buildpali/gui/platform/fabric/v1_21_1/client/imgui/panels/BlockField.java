package dev.buildpali.gui.platform.fabric.v1_21_1.client.imgui.panels;

import dev.buildpali.gui.platform.fabric.v1_21_1.client.imgui.ImGuiFit;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.imgui.ImGuiMinecraftOverlay;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.imgui.ImGuiThemeBridge;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.pattern.BlockStateText;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.GuiIconResources;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.RecentBlocks;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.ui.EditorStyle;
import imgui.ImGui;
import imgui.ImVec2;
import imgui.type.ImString;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static dev.buildpali.gui.platform.fabric.v1_21_1.client.imgui.panels.ImGuiWidgets.tr;

/** A box to type a block in, with the block's icon before it that opens the block list: every field that takes a block. */
public final class BlockField {

    private static final float LIST_W = 268f, LIST_H = 230f;

    /** One list is open at a time. */
    private static final BlockCatalogGrid LIST = new BlockCatalogGrid();
    private static boolean finished;
    /** The middle of hotbar slot {@code index} in the pattern window, as drawn last. */
    public static float[] hotbarSlotAt(int index) {
        return HotbarRow.slotAt(index);
    }

    /** The middle of each field's icon as drawn last, for tests. */
    private static final Map<String, float[]> ICONS = new HashMap<>();

    private BlockField() {}

    public static float[] iconAt(String id) {
        return ICONS.get(id);
    }

    /** The middle of a block's icon in the block list drawn last, for tests; null when it is not listed. */
    public static float[] listedAt(String block) {
        return BlockCatalogGrid.iconAt(block);
    }

    /** Types into the open list's search box, for tests. */
    public static void search(String text) {
        LIST.search.set(text);
    }

    /** Whether the field drawn last was left with a change, or a block was picked from its list (typing goes on otherwise). */
    static boolean finished() {
        return finished;
    }

    /**
     * Draws the field, {@code width} wide. A click in the list writes that block, Shift+click one more behind
     * {@code more} ("|" in a mask, "," in a pattern; null where only one block goes). True when the text changed.
     */
    static boolean draw(String id, String hint, ImString text, float width, String more) {
        float h = ImGui.getFrameHeight();
        ImVec2 at = ImGui.getCursorScreenPos();
        ICONS.put(id, new float[]{at.x + h / 2, at.y + h / 2});
        if (ImGui.invisibleButton("##bf_icon_" + id, h, h)) {
            LIST.search.set("");
            ImGui.openPopup("##bf_list_" + id);
        }
        boolean hovered = ImGui.isItemHovered();
        var dl = ImGui.getWindowDrawList();
        dl.addRectFilled(at.x, at.y, at.x + h, at.y + h,
            ImGuiThemeBridge.abgr(EditorStyle.get(hovered ? EditorStyle.Token.BUTTON_HOVERED : EditorStyle.Token.BUTTON)), 2f);
        String first = blocks(text.get(), more).stream().filter(b -> BlockStateRows.blockOf(b) != null).findFirst().orElse(null);
        float icon = Math.min(16f, h - 2f), inset = (h - icon) / 2;
        if (first != null) ImGuiMinecraftOverlay.submitBlock(first, at.x + inset, at.y + inset, icon);
        else ImGuiWidgets.drawIcon(dl, GuiIconResources.CUBE, at.x + inset, at.y + inset, icon, icon, EditorStyle.get(EditorStyle.Token.TEXT_MUTED));
        if (hovered) ImGuiWidgets.tooltip(tr("gui.block_field.pick"), null);

        ImGui.sameLine(0, 4f);
        ImGui.setNextItemWidth(Math.max(40f, width - h - 4f));
        boolean changed = ImGui.inputTextWithHint("##" + id, hint, text);
        finished = ImGui.isItemDeactivatedAfterEdit();

        // under the field it fills, or over it near the bottom of the screen
        float under = at.y + h + 2f, tall = LIST_H + 2f * ImGui.getStyle().getWindowPaddingY();
        boolean room = under + tall <= ImGui.getIO().getDisplaySizeY() || at.y - 2f < tall;
        if (ImGui.isPopupOpen("##bf_list_" + id)) ImGui.setNextWindowPos(at.x, room ? under : at.y - 2f - tall);
        if (!ImGuiFit.beginPopup("##bf_list_" + id)) return changed;
        boolean[] picked = {false};
        if (ImGui.beginChild("##bf_grid", LIST_W, LIST_H, false)) {
            LIST.draw(true, new BlockCatalogGrid.Host() {
                @Override
                public boolean chosen(String block) {
                    return blocks(text.get(), more).stream().anyMatch(b -> BlockStateText.id(b).equals(block));
                }

                @Override
                public void pick(String block, boolean besides) {
                    text.set(besides && more != null ? BlockStateText.toggled(text.get(), block, more.charAt(0)) : block);
                    RecentBlocks.note(List.of(block));
                    picked[0] = true;
                    if (!besides || more == null) ImGui.closeCurrentPopup();
                }

                @Override
                public String hint() {
                    return tr(more == null ? "gui.block_field.hint" : "gui.block_field.hint_more");
                }
            });
        }
        ImGuiFit.endChild();
        ImGuiFit.endPopup();
        finished |= picked[0];
        return changed || picked[0];
    }

    private static List<String> blocks(String text, String more) {
        return more != null ? BlockStateText.listed(text, more.charAt(0)) : text.isBlank() ? List.of() : List.of(text.trim());
    }
}
