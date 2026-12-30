package dev.buildpali.gui.platform.fabric.v1_21_1.client.imgui.panels;

import dev.buildpali.gui.common.tree.VirtualTreeState;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.imgui.ImGuiFit;
import imgui.ImDrawList;
import imgui.ImGui;
import imgui.flag.ImGuiCol;

import java.util.List;

/**
 * Virtualized ImGui tree renderer that draws only the visible slice of flattened {@link VirtualTreeState.Row} entries.
 */
public final class ImGuiVirtualTree {

    private ImGuiVirtualTree() {}

    /** Draws {@code roots} inside a scrollable child region and returns the id of the row clicked this frame, or null. */
    public static String draw(String id, VirtualTreeState state, List<VirtualTreeState.Node> roots, float height) {
        List<VirtualTreeState.Row> rows = state.flatten(roots);
        float availW = Math.max(80f, ImGui.getContentRegionAvail().x);
        float rowH = Math.max(16f, ImGui.getTextLineHeight() + 4f);
        float indentW = availW < 180f ? 8f : 12f;
        String clicked = null;

        if (ImGui.beginChild(id, availW, height, true)) {
            float scrollY = ImGui.getScrollY();
            int first = Math.max(0, (int) Math.floor(scrollY / rowH) - 1);
            int visibleCount = Math.max(1, (int) Math.ceil(height / rowH) + 3);
            int last = Math.min(rows.size(), first + visibleCount);

            if (first > 0) ImGui.dummy(0f, first * rowH);
            ImDrawList dl = ImGui.getWindowDrawList();
            for (int i = first; i < last; i++) {
                VirtualTreeState.Row row = rows.get(i);
                float x0 = ImGui.getCursorScreenPosX();
                float y0 = ImGui.getCursorScreenPosY();
                float rowW = Math.max(40f, ImGui.getContentRegionAvail().x);
                boolean selected = row.id().equals(state.selectedId());
                if (ImGui.invisibleButton(id + "_r_" + i, rowW, rowH)) {
                    if (row.folder() && ImGui.getMousePosX() < x0 + row.depth() * indentW + 14f) {
                        state.toggle(row.id());
                    } else {
                        state.select(row.id());
                        clicked = row.id();
                    }
                }
                boolean hovered = ImGui.isItemHovered();
                if (selected || hovered) {
                    int bg = ImGui.getColorU32(selected ? ImGuiCol.HeaderActive : ImGuiCol.HeaderHovered);
                    dl.addRectFilled(x0, y0, x0 + rowW, y0 + rowH, bg, 2f);
                }
                float tx = x0 + row.depth() * indentW + 4f;
                if (row.folder()) {
                    float cx = tx + 3f, cy = y0 + rowH * 0.5f;
                    int triCol = ImGui.getColorU32(ImGuiCol.TextDisabled);
                    if (row.expanded()) dl.addTriangleFilled(cx - 3f, cy - 1.5f, cx + 3f, cy - 1.5f, cx, cy + 2.5f, triCol);
                    else dl.addTriangleFilled(cx - 1.5f, cy - 3f, cx + 2.5f, cy, cx - 1.5f, cy + 3f, triCol);
                }
                float labelX = tx + 11f;
                float badgeW = row.badge().isEmpty() ? 0f : ImGui.calcTextSize(row.badge()).x + 6f;
                float maxLabelW = Math.max(16f, x0 + rowW - labelX - badgeW - 4f);
                String shown = ImGuiWidgets.firstLine(ImGuiWidgets.txt(row.label()), maxLabelW);
                float ty = y0 + (float) Math.floor((rowH - ImGui.getTextLineHeight()) * 0.5f);
                dl.addText(labelX, ty, ImGui.getColorU32(ImGuiCol.Text), shown);
                if (!row.badge().isEmpty()) {
                    dl.addText(x0 + rowW - badgeW + 2f, ty, ImGui.getColorU32(ImGuiCol.TextDisabled), row.badge());
                }
            }
            if (last < rows.size()) ImGui.dummy(0f, (rows.size() - last) * rowH);
        }
        ImGuiFit.endChild();
        return clicked;
    }
}
