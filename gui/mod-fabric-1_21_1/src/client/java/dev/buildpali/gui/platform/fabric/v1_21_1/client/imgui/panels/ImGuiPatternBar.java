package dev.buildpali.gui.platform.fabric.v1_21_1.client.imgui.panels;

import dev.buildpali.gui.platform.fabric.v1_21_1.client.imgui.ImGuiMinecraftOverlay;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.imgui.ImGuiThemeBridge;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.pattern.BlockPatternModel;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.render.BlockColorHelper;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.ui.EditorStyle;
import imgui.ImDrawList;
import imgui.ImGui;
import imgui.ImVec2;
import imgui.flag.ImGuiInputTextFlags;
import imgui.type.ImString;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

import static dev.buildpali.gui.platform.fabric.v1_21_1.client.imgui.panels.ImGuiWidgets.tooltip;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.imgui.panels.ImGuiWidgets.tr;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.imgui.panels.ImGuiWidgets.txt;

/**
 * Draws proportional Minecraft block pattern bars with block icons, share percentages, and click-to-edit inline input.
 */
public final class ImGuiPatternBar {

    private static String activePatternEditId = null;
    private static ImString patternEditBuf = new ImString("", 256);
    private static boolean focusPatternEditPending = false;
    private static int patternEditOpenedFrame = -1;

    private ImGuiPatternBar() {}

    /** Cancels any active inline material-bar text edit; returns true if one was open. */
    public static boolean cancelEdit() {
        if (activePatternEditId == null) return false;
        activePatternEditId = null;
        focusPatternEditPending = false;
        return true;
    }

    /**
     * Proportional Minecraft block pattern bar matching BuildPali's original {@code PatternBar}:
     * colored block segments, queued 3D Minecraft block icons via {@link ImGuiMinecraftOverlay}, and crisp shares.
     */
    public static boolean draw(String id, String pattern, float width, float height) {
        float w = Math.max(40f, width);
        float h = Math.max(16f, height);
        ImVec2 pos = ImGui.getCursorScreenPos();
        boolean clicked = ImGui.invisibleButton(id, w, h);
        boolean hovered = ImGui.isItemHovered();

        ImDrawList dl = ImGui.getWindowDrawList();
        int wellBg = EditorStyle.get(EditorStyle.Token.WINDOW_BG);
        int border = EditorStyle.get(hovered ? EditorStyle.Token.ACCENT : EditorStyle.Token.BORDER);
        dl.addRectFilled(pos.x, pos.y, pos.x + w, pos.y + h, ImGuiThemeBridge.abgr(wellBg), 2.0f);

        BlockPatternModel model = new BlockPatternModel();
        model.loadFromPatternString(pattern == null || pattern.isBlank() ? "stone" : pattern);
        double total = model.getTotalWeight();
        List<BlockPatternModel.PatternEntry> entries = model.getEntries();

        List<double[]> segs = new ArrayList<>();
        if (total > 0) {
            float inner = Math.max(1f, w - 2f);
            double acc = 0.0;
            float lastX = 1f;
            int lastShown = -1;
            for (int i = 0; i < entries.size(); i++) {
                if (entries.get(i).getWeight() > 0) lastShown = i;
            }
            for (int i = 0; i < entries.size(); i++) {
                double wt = entries.get(i).getWeight();
                if (wt <= 0) continue;
                acc += wt;
                float right = (i == lastShown) ? (w - 1f) : (1f + Math.round(inner * acc / total));
                if (right > lastX) {
                    segs.add(new double[]{i, lastX, right});
                }
                lastX = right;
            }
        }

        float textH = ImGui.getTextLineHeight();
        int divCol = ImGuiThemeBridge.abgr(EditorStyle.withAlpha(wellBg, 0xAA));
        for (double[] s : segs) {
            int idx = (int) s[0];
            float sx0 = pos.x + (float) s[1];
            float sx1 = pos.x + (float) s[2];
            var entry = entries.get(idx);
            int color = EditorStyle.withAlpha(BlockColorHelper.getColor(entry.getBlockId()), 0xFF);
            dl.addRectFilled(sx0, pos.y + 1f, sx1, pos.y + h - 1f, ImGuiThemeBridge.abgr(color), 0f);
            if ((float) s[2] < w - 1f) {
                dl.addLine(sx1 - 1f, pos.y + 1f, sx1 - 1f, pos.y + h - 1f, divCol, 1.0f);
            }

            float segW = sx1 - sx0;
            float iconPx = Math.min(14f, Math.max(10f, h - 4f));
            String share = shareText(model, entry.getWeight());
            ImVec2 ts = ImGui.calcTextSize(txt(share));
            boolean showText = segW >= ts.x + 4f;
            boolean showIcon = segW >= iconPx + 4f + (showText ? ts.x + 2f : 0f);
            float used = (showIcon ? iconPx : 0f) + (showIcon && showText ? 2f : 0f) + (showText ? ts.x : 0f);
            float left = sx0 + Math.max(2f, (segW - used) * 0.5f);
            if (showIcon) {
                float iy = pos.y + (float) Math.floor((h - iconPx) * 0.5f);
                ImGuiMinecraftOverlay.submitBlock(entry.getBlockId(), left, iy, iconPx);
                left += iconPx + 2f;
            }
            if (showText) {
                float ty = pos.y + (float) Math.floor((h - textH) * 0.5f);
                int fg = EditorStyle.contrastTextOn(color);
                dl.pushClipRect(sx0 + 1f, pos.y + 1f, sx1 - 1f, pos.y + h - 1f, true);
                dl.addText(left, ty, ImGuiThemeBridge.abgr(fg), txt(share));
                dl.popClipRect();
            }
        }
        dl.addRect(pos.x, pos.y, pos.x + w, pos.y + h, ImGuiThemeBridge.abgr(border), 2.0f);
        if (hovered) {
            tooltip(pattern == null || pattern.isBlank() ? "stone" : pattern, tr("gui.pattern.bar.open_tip"));
        }
        return clicked;
    }

    /**
     * Click-to-edit material bar: renders {@link #draw} until clicked, then swaps inline to a focused
     * text box. Returns the edited non-blank pattern string on Enter or blur commit, else {@code null}.
     */
    public static String drawEditable(String id, String pattern, float width, float height) {
        if (patternEditBuf == null) patternEditBuf = new ImString("", 256);
        if (!id.equals(activePatternEditId)) {
            if (draw(id, pattern, width, height)) {
                activePatternEditId = id;
                patternEditBuf.set(pattern == null ? "" : pattern);
                focusPatternEditPending = true;
                patternEditOpenedFrame = ImGui.getFrameCount();
            }
            return null;
        }

        if (focusPatternEditPending) {
            ImGui.setKeyboardFocusHere();
            focusPatternEditPending = false;
        }
        ImGui.setNextItemWidth(Math.max(40f, width));
        int flags = ImGuiInputTextFlags.EnterReturnsTrue | ImGuiInputTextFlags.AutoSelectAll;
        boolean enter = ImGui.inputText("##pat_txt_" + id, patternEditBuf, flags);
        boolean committed = enter || ImGui.isItemDeactivatedAfterEdit();
        if (committed) {
            activePatternEditId = null;
            String next = patternEditBuf.get().trim();
            return next.isEmpty() ? null : next;
        }
        if (!ImGui.isItemActive() && ImGui.getFrameCount() > patternEditOpenedFrame + 2) {
            activePatternEditId = null;
        }
        return null;
    }

    private static String shareText(BlockPatternModel m, double weight) {
        if (BlockPatternModel.integerMode) return String.valueOf(Math.round(weight));
        double pct = m.getTotalWeight() > 0 ? weight / m.getTotalWeight() * 100.0 : 0.0;
        return Math.abs(pct - Math.round(pct)) < 0.05 ? Math.round(pct) + "%" : String.format(Locale.ROOT, "%.1f%%", pct);
    }
}
