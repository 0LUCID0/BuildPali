package dev.buildpali.gui.platform.fabric.v1_21_1.client.imgui.panels;

import dev.buildpali.gui.platform.fabric.v1_21_1.client.imgui.ImGuiThemeBridge;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.GuiIconResources;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.ClientPermissionStore;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.ControlDensity;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.EditorState;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.tool.LeftToolCatalog;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.tool.LeftToolCatalog.ToolItem;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.tool.ToolsetGridModel;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.tool.ToolsetGridModel.Entry;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.tool.ToolsetGridModel.EntryKind;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.ui.EditorStyle;
import imgui.ImDrawList;
import imgui.ImGui;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static dev.buildpali.gui.platform.fabric.v1_21_1.client.imgui.panels.ImGuiWidgets.tr;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.imgui.panels.ImGuiWidgets.txt;

/**
 * Pure ImGui draw-list rendering, grid slot layout geometry, and tooltip helpers for {@link ImGuiToolsetLauncher}.
 */
final class ToolsetTileRenderer {

    private ToolsetTileRenderer() {}

    static void drawToolEntry(
        ImDrawList dl,
        float x,
        float y,
        float w,
        float h,
        float scale,
        boolean listMode,
        ToolItem item,
        boolean active,
        boolean locked,
        boolean hovered,
        boolean dragged,
        boolean mergeTarget
    ) {
        float sw = w * scale;
        float sh = h * scale;
        float sx = x - (sw - w) * 0.5f;
        float sy = y - (sh - h) * 0.5f;
        float rounding = ImGuiWidgets.ROUND;

        if (dragged) {
            dl.addRectFilled(sx + 2f, sy + 4f, sx + sw + 2f, sy + sh + 4f,
                ImGuiThemeBridge.abgr(withAlpha(EditorStyle.get(EditorStyle.Token.WINDOW_BG), 0xB8)), rounding);
        }

        int fill = EditorStyle.get(
            active ? (hovered ? EditorStyle.Token.CHIP_ARMED_HOVERED : EditorStyle.Token.CHIP_ARMED)
                : (dragged ? EditorStyle.Token.CHIP_ARMED
                : (hovered ? EditorStyle.Token.BUTTON_HOVERED : EditorStyle.Token.BUTTON))
        );
        if (locked) {
            fill = withAlpha(fill, 0x70);
        }
        int border = EditorStyle.get(
            (active || mergeTarget || dragged) ? EditorStyle.Token.ACCENT
                : EditorStyle.Token.BORDER
        );

        if (active || dragged || hovered) dl.addRectFilled(sx, sy, sx + sw, sy + sh, ImGuiThemeBridge.abgr(fill), rounding);
        if (mergeTarget || dragged || EditorStyle.outlined()) {
            dl.addRect(sx, sy, sx + sw, sy + sh, ImGuiThemeBridge.abgr(border), rounding);
        }

        var icon = GuiIconResources.icon16(item.iconName());
        int tint = active ? ImGuiWidgets.armedText() : EditorStyle.get(EditorStyle.Token.TEXT);
        if (locked) tint = withAlpha(EditorStyle.get(EditorStyle.Token.TEXT_MUTED), 0x88);

        if (listMode) {
            ImGuiWidgets.drawIcon(dl, icon, sx + 2f, sy, sh, sh, tint);
            float textX = sx + sh + 4f;
            float ty = sy + (float) Math.floor((sh - ImGui.getTextLineHeight()) * 0.5f);
            dl.pushClipRect(textX, sy + 1f, Math.max(textX + 4f, sx + sw - 3f), sy + sh - 1f, true);
            String label = tr(item.labelKey());
            dl.addText(textX, ty, ImGuiThemeBridge.abgr(tint), label);
            if (EditorState.get().controlDensity.showsCommand()) {
                float commandX = textX + ImGui.calcTextSize(label).x + 6f;
                dl.addText(commandX, ty, ImGuiThemeBridge.abgr(EditorStyle.get(EditorStyle.Token.TEXT_MUTED)),
                    ControlDensity.keywordsThatFit(item.commandHint(), sx + sw - 3f - commandX, s -> ImGui.calcTextSize(s).x));
            }
            dl.popClipRect();
        } else {
            float grown = Math.min(sw, sh) * (scale - 1f) * 0.5f;
            ImGuiWidgets.drawIcon(dl, icon, sx - grown, sy - grown, sw + 2f * grown, sh + 2f * grown, tint);
        }

        if (locked) {
            long lockGl = ImGuiWidgets.iconGlId(GuiIconResources.LOCK);
            if (lockGl > 0L) {
                float lsz = 7f;
                dl.addImage(lockGl, sx + sw - lsz - 1.5f, sy + sh - lsz - 1.5f,
                    sx + sw - 1.5f, sy + sh - 1.5f, 0f, 0f, 1f, 1f,
                    ImGuiThemeBridge.abgr(EditorStyle.get(EditorStyle.Token.TEXT_MUTED)));
            }
        }
    }

    static void drawFolderEntry(
        ImDrawList dl,
        float x,
        float y,
        float w,
        float h,
        float scale,
        boolean listMode,
        ToolsetGridModel model,
        Entry folder,
        EditorState st,
        boolean hovered,
        boolean isOpen,
        boolean dockTarget
    ) {
        float sw = w * scale;
        float sh = h * scale;
        float sx = x - (sw - w) * 0.5f;
        float sy = y - (sh - h) * 0.5f;
        float rounding = ImGuiWidgets.ROUND;

        boolean anyActive = isAnyFolderChildActive(folder, st);
        int fill = EditorStyle.get(
            anyActive ? EditorStyle.Token.CHIP_ARMED
                : isOpen ? EditorStyle.Token.SELECTED
                : (hovered ? EditorStyle.Token.BUTTON_HOVERED : EditorStyle.Token.SECTION_BG)
        );
        int border = EditorStyle.get(
            (isOpen || dockTarget || anyActive) ? EditorStyle.Token.ACCENT
                : EditorStyle.Token.BORDER
        );

        if (anyActive || isOpen || hovered) dl.addRectFilled(sx, sy, sx + sw, sy + sh, ImGuiThemeBridge.abgr(fill), rounding);
        if (dockTarget || EditorStyle.outlined()) dl.addRect(sx, sy, sx + sw, sy + sh, ImGuiThemeBridge.abgr(border), rounding);

        List<String> previewIds = buildFolderPreviewIds(folder, st);
        if (listMode) {
            drawFolderTool(dl, sx + 3f, sy + 2f, sh - 4f, previewIds, st);
            float textX = sx + sh + 2f;
            float ty = sy + (float) Math.floor((sh - ImGui.getTextLineHeight()) * 0.5f);
            int txtCol = anyActive ? ImGuiWidgets.armedText() : EditorStyle.get(EditorStyle.Token.TEXT);
            dl.pushClipRect(textX, sy + 1f, Math.max(textX + 4f, sx + sw - 10f), sy + sh - 1f, true);
            dl.addText(textX, ty, ImGuiThemeBridge.abgr(txtCol), folderDisplayName(folder));
            dl.popClipRect();
            String chev = isOpen ? "v" : ">";
            dl.addText(sx + sw - 9f, ty, ImGuiThemeBridge.abgr(EditorStyle.get(EditorStyle.Token.TEXT_MUTED)), chev);
        } else {
            drawFolderTool(dl, sx, sy, Math.min(sw, sh), previewIds, st);

            // A corner says that more tools are behind this one
            int corner = anyActive ? ImGuiWidgets.armedText() : EditorStyle.get(EditorStyle.Token.TEXT_MUTED);
            float right = sx + sw - 2f, bottom = sy + sh - 2f;
            dl.addTriangleFilled(right, bottom - 5f, right, bottom, right - 5f, bottom, ImGuiThemeBridge.abgr(corner));
        }
    }

    /** A folder shows one of its tools at full size: the one in use, else the first it would offer. */
    private static void drawFolderTool(ImDrawList dl, float x, float y, float size, List<String> previewIds, EditorState st) {
        ToolItem shown = null;
        boolean active = false;
        for (String id : previewIds) {
            ToolItem tool = LeftToolCatalog.find(id);
            if (tool == null) continue;
            active = LeftToolCatalog.isItemActive(tool, st);
            if (shown == null || active) shown = tool;
            if (active) break;
        }
        if (shown == null) return;
        ImGuiWidgets.drawIcon(dl, GuiIconResources.icon16(shown.iconName()), x, y, size, size,
            active ? ImGuiWidgets.armedText() : EditorStyle.get(EditorStyle.Token.TEXT));
    }

    static void drawFolderDrawerContainer(
        ImDrawList dl,
        float x,
        float y,
        float w,
        float h,
        float caretX,
        Entry folder,
        boolean dockHover
    ) {
        int bg = EditorStyle.get(EditorStyle.Token.POPUP_BG);
        int bdr = EditorStyle.get(dockHover ? EditorStyle.Token.ACCENT : EditorStyle.Token.BORDER);
        float r = ImGuiWidgets.ROUND;
        dl.addRectFilled(x, y, x + w, y + h, ImGuiThemeBridge.abgr(bg), r);
        dl.addRect(x, y, x + w, y + h, ImGuiThemeBridge.abgr(bdr), r, 0, dockHover ? 1.8f : 1.0f);

        // Mobile-OS upward pointer caret aligned beneath opened folder icon
        float clampedCaretX = Math.max(x + 10f, Math.min(x + w - 10f, caretX));
        dl.addTriangleFilled(clampedCaretX - 4f, y, clampedCaretX + 4f, y, clampedCaretX, y - 3.5f, ImGuiThemeBridge.abgr(bg));
        dl.addLine(clampedCaretX - 4f, y, clampedCaretX, y - 3.5f, ImGuiThemeBridge.abgr(bdr), 1.0f);
        dl.addLine(clampedCaretX, y - 3.5f, clampedCaretX + 4f, y, ImGuiThemeBridge.abgr(bdr), 1.0f);

        if (h >= 14f) {
            int hdrCol = EditorStyle.get(EditorStyle.Token.ACCENT);
            String title = folderDisplayName(folder) + " (" + folder.itemIds().size() + ")";
            dl.pushClipRect(x + 5f, y + 1f, Math.max(x + 10f, x + w - 34f), y + 15f, true);
            dl.addText(x + 5f, y + 1f, ImGuiThemeBridge.abgr(hdrCol), txt(title));
            dl.popClipRect();

            // Compact inline Ungroup (pack) + Close controls inside drawer top-right
            int quiet = EditorStyle.get(EditorStyle.Token.TEXT_MUTED);
            ImGuiWidgets.drawIcon(dl, GuiIconResources.icon16("extend_both"), x + w - 32f, y, 14f, 14f, quiet);
            ImGuiWidgets.drawIcon(dl, GuiIconResources.icon16("close"), x + w - 17f, y, 14f, 14f, quiet);
        }
    }

    static void drawDropPlaceholder(ImDrawList dl, float x, float y, float w, float h, float rounding) {
        int acc = EditorStyle.get(EditorStyle.Token.ACCENT);
        dl.addRectFilled(x, y, x + w, y + h, ImGuiThemeBridge.abgr(withAlpha(acc, 0x36)), rounding);
        dl.addRect(x, y, x + w, y + h, ImGuiThemeBridge.abgr(acc), rounding, 0, 1.4f);
    }

    static Map<String, float[]> computeTopTargets(
        List<Entry> visibleTop,
        int cols,
        float cellW,
        float cellH,
        float gap,
        int openRow,
        float drawerShiftY,
        int placeholderIdx
    ) {
        Map<String, float[]> out = new HashMap<>();
        boolean hasGap = placeholderIdx >= 0;
        int totalSlots = visibleTop.size() + (hasGap ? 1 : 0);
        int clampedGap = hasGap ? Math.max(0, Math.min(visibleTop.size(), placeholderIdx)) : -1;
        int listCursor = 0;
        for (int slot = 0; slot < totalSlots; slot++) {
            if (hasGap && slot == clampedGap) continue;
            if (listCursor >= visibleTop.size()) break;
            Entry e = visibleTop.get(listCursor++);
            int c = slot % cols;
            int r = slot / cols;
            float y = r * (cellH + gap) + (openRow >= 0 && r > openRow ? drawerShiftY : 0f);
            out.put(e.id(), new float[]{c * (cellW + gap), y, cellW, cellH});
        }
        return out;
    }

    static float[] computeTopPlaceholderRect(
        int visibleCount,
        int insertIdx,
        int cols,
        float cellW,
        float cellH,
        float gap,
        int openRow,
        float drawerShiftY
    ) {
        int clamped = Math.max(0, Math.min(visibleCount, insertIdx));
        int c = clamped % cols;
        int r = clamped / cols;
        float y = r * (cellH + gap) + (openRow >= 0 && r > openRow ? drawerShiftY : 0f);
        return new float[]{c * (cellW + gap), y, cellW, cellH};
    }

    static int computeTopInsertIndexWithDrawer(
        int count,
        float lx,
        float ly,
        float cellW,
        float cellH,
        float gap,
        int cols,
        int openRow,
        float drawerShiftY
    ) {
        float stepY = cellH + gap;
        float effY = ly;
        if (openRow >= 0 && drawerShiftY > 0f) {
            float drawerTop = (openRow + 1) * stepY;
            if (ly > drawerTop + drawerShiftY) {
                effY = ly - drawerShiftY;
            } else if (ly > drawerTop) {
                effY = openRow * stepY + cellH;
            }
        }
        return computeGridInsertIndex(count, lx, effY, 0f, 0f, cellW, cellH, gap, cols);
    }

    static int computeGridInsertIndex(
        int count,
        float lx,
        float ly,
        float offX,
        float offY,
        float cellW,
        float cellH,
        float gap,
        int cols
    ) {
        float stepX = cellW + gap;
        float stepY = cellH + gap;
        int row = Math.max(0, (int) Math.floor((ly - offY) / stepY));
        int col = Math.max(0, Math.min(cols - 1, (int) Math.floor((lx - offX + cellW * 0.5f) / stepX)));
        int idx = row * cols + col;
        return Math.max(0, Math.min(count, idx));
    }

    static List<String> buildFolderPreviewIds(Entry folder, EditorState st) {
        List<String> ids = new ArrayList<>(folder.itemIds());
        String activeId = null;
        for (String id : ids) {
            ToolItem ti = LeftToolCatalog.find(id);
            if (ti != null && LeftToolCatalog.isItemActive(ti, st)) {
                activeId = id;
                break;
            }
        }
        if (activeId != null && ids.indexOf(activeId) >= 4) {
            ids.remove(activeId);
            ids.add(0, activeId);
        }
        return ids;
    }

    static boolean isAnyFolderChildActive(Entry folder, EditorState st) {
        for (String cid : folder.itemIds()) {
            ToolItem ti = LeftToolCatalog.find(cid);
            if (ti != null && LeftToolCatalog.isItemActive(ti, st)) return true;
        }
        return false;
    }

    /** Whether every tool and folder name can be read whole in a cell this wide. */
    static boolean namesFit(List<Entry> entries, float cellW) {
        for (Entry e : entries) {
            // the icon and its gap before the name, the arrow after it
            boolean fits = e.kind() == EntryKind.FOLDER
                ? ImGui.calcTextSize(folderDisplayName(e)).x <= cellW - 18f - 2f - 10f
                : toolNamesFit(List.of(e.id()), cellW);
            if (!fits) return false;
        }
        return true;
    }

    static boolean toolNamesFit(List<String> toolIds, float cellW) {
        for (String id : toolIds) {
            ToolItem tool = LeftToolCatalog.find(id);
            if (tool != null && ImGui.calcTextSize(tr(tool.labelKey())).x > cellW - 18f - 4f - 3f) return false;
        }
        return true;
    }

    static String folderDisplayName(Entry folder) {
        if (folder.customLabel() != null && !folder.customLabel().isBlank()) {
            return folder.customLabel();
        }
        String key = (folder.labelKey() == null || folder.labelKey().isBlank())
            ? "gui.toolset.folder.custom" : folder.labelKey();
        return tr(key);
    }

    static String buildToolTooltipDetail(ToolItem item, boolean locked, String reqNode) {
        StringBuilder sb = new StringBuilder();
        if (item.commandHint() != null && !item.commandHint().isBlank()) {
            sb.append(item.commandHint());
        }
        String pinHint = tr("gui.toolset.context_hint");
        if (!pinHint.isBlank()) {
            if (!sb.isEmpty()) sb.append('\n');
            sb.append(pinHint);
        }
        if (locked) {
            String lockNote = ClientPermissionStore.lockedText("gui.permission.locked_hint", reqNode);
            if (!sb.isEmpty()) sb.append('\n');
            sb.append(lockNote);
        }
        return sb.toString();
    }

    static boolean contains(float rx, float ry, float rw, float rh, float px, float py) {
        return px >= rx && px <= rx + rw && py >= ry && py <= ry + rh;
    }

    static boolean containsCenter(float[] r, float px, float py, float ratio) {
        float cx = r[0] + r[2] * 0.5f;
        float cy = r[1] + r[3] * 0.5f;
        float hw = r[2] * ratio * 0.5f;
        float hh = r[3] * ratio * 0.5f;
        return Math.abs(px - cx) <= hw && Math.abs(py - cy) <= hh;
    }

    static int withAlpha(int argb, int alphaByte) {
        return (argb & 0x00FFFFFF) | ((alphaByte & 0xFF) << 24);
    }
}
