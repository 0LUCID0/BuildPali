package dev.buildpali.gui.platform.fabric.v1_21_1.client.imgui.panels;

import dev.buildpali.gui.platform.fabric.v1_21_1.client.imgui.ImGuiWindowManager.WindowRect;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.imgui.ImGuiLayoutState.Rect;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.imgui.ImGuiLayoutState.LayoutFrame;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.dock.PanelIcons;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.EditorState;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.imgui.EditorWorkspaceLayout;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.imgui.EditorWorkspaceLayout.BlockId;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.imgui.EditorWorkspaceLayout.BlockPlacement;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.imgui.EditorWorkspaceLayout.Slot;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.imgui.ImGuiThemeBridge;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.GuiIconResources;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.ui.EditorStyle;
import imgui.ImDrawList;
import imgui.ImGui;
import imgui.ImVec2;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static dev.buildpali.gui.platform.fabric.v1_21_1.client.imgui.panels.ImGuiWidgets.tr;

/**
 * Interactive mobile-home-screen style workspace block board supporting live drag-and-drop
 * between layout zones, animated sibling parting, insertion placeholder preview, and a Hidden tray.
 */
public final class ImGuiLayoutBoard {

    private Map<BlockId, float[]> animRects = new LinkedHashMap<>();
    private BlockId draggingBlock = null;
    private float grabOffX = 0f;
    private float grabOffY = 0f;
    private float dragW = 90f;
    private float dragH = 26f;
    private Slot hoverSlot = null;
    private int hoverIndex = 0;
    private boolean hoverHiddenTray = false;


    private Map<BlockId, Rect> embeddedBlocks;
    private LayoutFrame frame;
    private List<WindowRect> windows = List.of();
    private WindowRect movingWindow;
    private float windowGrabX, windowGrabY;
    private float pressX, pressY;
    private boolean moved;
    private float embeddedGrabX, embeddedGrabY;

    public void recordFloatingBounds(BlockId id, Rect bounds) {
        // The whole independent window, including its title and empty space, is a drag handle in layout mode.
        embeddedBlocks.remove(id);
        embeddedBlocks.put(id, bounds);
    }

    public void beginEmbeddedFrame(LayoutFrame frame, List<WindowRect> windows) {
        this.frame = frame;
        this.windows = windows;
        if (embeddedBlocks == null) embeddedBlocks = new LinkedHashMap<>();
        embeddedBlocks.clear();

    }

    public void recordBlock(BlockId id) {
        var clip = ImGui.getWindowDrawList();
        float x = Math.max(clip.getClipRectMin().x, ImGui.getItemRectMinX());
        float y = Math.max(clip.getClipRectMin().y, ImGui.getItemRectMinY());
        float right = Math.min(clip.getClipRectMax().x, ImGui.getItemRectMaxX());
        float bottom = Math.min(clip.getClipRectMax().y, ImGui.getItemRectMaxY());
        if (right > x && bottom > y)
            embeddedBlocks.put(id, new Rect((int)x, (int)y, (int)Math.ceil(right-x), (int)Math.ceil(bottom-y)));
    }

    public void draw(EditorWorkspaceLayout layout, Runnable saveWorkspaceLayout, long scene, float aspect) {
        if (layout == null) return;
        if (animRects == null) animRects = new LinkedHashMap<>();

        ImGuiWidgets.note(tr("gui.layout.drag_hint"));

        float availW = Math.max(1f, ImGui.getContentRegionAvail().x);
        float topH = 44f;
        float midH = Math.max(48f, ImGui.getContentRegionAvail().y - 106f);
        float trayH = 48f;
        float gap = 6f;
        float floatingH = trayH;
        float totalH = topH + midH + trayH + 2f * gap;

        ImVec2 origin = ImGui.getCursorScreenPos();
        ImGui.invisibleButton("##layout_board_canvas", availW, totalH);
        float bx = origin.x;
        float by = origin.y;

        float leftW = Math.min(148f, availW * 0.18f);
        float rightW = leftW;
        float midW = Math.max(1f, availW - leftW - rightW - gap * 2f);
        float midY = by + topH + gap;
        float floatingY = midY + midH + gap;
        float bottomWidth = (availW - gap) * 0.5f;

        Map<Slot, float[]> zoneRects = new LinkedHashMap<>();
        zoneRects.put(Slot.TOP_CONTEXT_BAR, new float[]{bx, by, availW, topH});
        zoneRects.put(Slot.LEFT_DOCK, new float[]{bx, midY, leftW, midH});
        zoneRects.put(Slot.FLOATING, new float[]{bx, floatingY, bottomWidth, floatingH});
        zoneRects.put(Slot.RIGHT_DOCK, new float[]{bx + leftW + gap + midW + gap, midY, rightW, midH});
        float[] trayRect = {bx + bottomWidth + gap, floatingY, bottomWidth, trayH};
        float imageW = Math.min(midW, midH * aspect);
        float imageH = imageW / aspect;
        float imageX = bx + leftW + gap + (midW - imageW) / 2f;
        float imageY = midY + (midH - imageH) / 2f;

        ImVec2 mPos = ImGui.getMousePos();
        float mx = mPos.x;
        float my = mPos.y;
        boolean leftClicked = ImGui.isMouseClicked(0);
        boolean leftDown = ImGui.isMouseDown(0);
        boolean inside = frame != null && contains(imageX, imageY, imageW, imageH, mx, my);
        float sx = frame == null ? 1f : imageW / frame.screenW();
        float sy = frame == null ? 1f : imageH / frame.screenH();
        float localX = (mx - imageX) / sx;
        float localY = (my - imageY) / sy;
        boolean pressed = ImGui.isItemHovered() && leftClicked;
        if (pressed) {
            pressX = mx;
            pressY = my;
            moved = false;
        }
        if (Math.abs(mx-pressX) + Math.abs(my-pressY) > 3f) moved = true;
        WindowRect underWindow = null;
        if (inside) {
            for (WindowRect window : windows) {
                if (contains(window.x, window.y, window.width, window.height, localX, localY)) underWindow = window;
            }
        }
        if (pressed && underWindow != null && localY < underWindow.y + ImGui.getFrameHeight()) {
            movingWindow = underWindow;
            windowGrabX = localX - movingWindow.x;
            windowGrabY = localY - movingWindow.y;
        }
        if (movingWindow != null) {
            if (moved) {
                movingWindow.x = Math.max(0f, Math.min(frame.screenW()-movingWindow.width, localX-windowGrabX));
                movingWindow.y = Math.max(0f, Math.min(frame.screenH()-movingWindow.height, localY-windowGrabY));
                movingWindow.repositionRequested = true;
            }
            if (!leftDown) movingWindow = null;
        }
        BlockId underBlock = null;
        if (inside && underWindow == null && movingWindow == null) {
            for (var entry : embeddedBlocks.entrySet()) {
                if (entry.getValue().contains(localX, localY) && (underBlock == null || underBlock.parent != entry.getKey()))
                    underBlock = entry.getKey();
            }
        }
        float dt = Math.max(0.001f, Math.min(0.1f, ImGui.getIO().getDeltaTime()));


        Map<BlockId, float[]> restTargets = computeTargetRects(layout, zoneRects, trayRect, null, null, -1);
        for (BlockId bid : BlockId.values()) {
            if (!animRects.containsKey(bid) && restTargets.containsKey(bid)) {
                animRects.put(bid, restTargets.get(bid).clone());
            }
        }

        if (pressed && underBlock != null) {
            draggingBlock = underBlock;
            Rect from = embeddedBlocks.get(underBlock);
            var size = layout.floatingPlacement(underBlock).bounds(frame.screenW(), frame.screenH());
            embeddedGrabX = Math.min(size.width()-1f, localX-from.x());
            embeddedGrabY = Math.min(size.height()-1f, localY-from.y());
            dragW = Math.min(110f, leftW);
            dragH = 24f;
            grabOffX = dragW / 2f;
            grabOffY = dragH / 2f;
        }

        // Badge click (hide or restore) takes priority over drag start.
        if (ImGui.isItemHovered() && leftClicked && draggingBlock == null && contains(bx, by, availW, totalH, mx, my)) {
            boolean handledBadge = false;
            for (BlockPlacement bp : layout.allPlacements()) {
                float[] r = animRects.get(bp.id());
                if (r == null) continue;
                float badgeX = r[0] + r[2] - 14f;
                float badgeY = r[1] + 2f;
                if (contains(badgeX, badgeY, 12f, 12f, mx, my)) {
                    if (bp.visible()) {
                        layout.setVisible(bp.id(), false);
                    } else {
                        List<BlockPlacement> inSlot = layout.blocksIn(bp.slot());
                        layout.placeAt(bp.id(), bp.slot(), inSlot.size());
                    }
                    if (saveWorkspaceLayout != null) saveWorkspaceLayout.run();
                    handledBadge = true;
                    break;
                }
                if (bp.visible() && (bp.slot() == Slot.LEFT_DOCK || bp.slot() == Slot.RIGHT_DOCK) && r[2] >= 64f) {
                    float splitX = badgeX - 14f;
                    if (contains(splitX, badgeY, 12f, 12f, mx, my)) {
                        int next = (layout.splitOf(bp.id()) + 1) % EditorWorkspaceLayout.MAX_DOCK_SPLITS;
                        layout.setSplit(bp.id(), next);
                        if (saveWorkspaceLayout != null) saveWorkspaceLayout.run();
                        handledBadge = true;
                        break;
                    }
                }
            }
            if (!handledBadge) {
                for (BlockPlacement bp : layout.allPlacements()) {
                    float[] r = animRects.get(bp.id());
                    if (r != null && contains(r[0], r[1], r[2], r[3], mx, my)) {
                        draggingBlock = bp.id();
                        embeddedGrabX = 12f;
                        embeddedGrabY = 10f;
                        grabOffX = mx - r[0];
                        grabOffY = my - r[1];
                        dragW = r[2];
                        dragH = r[3];
                        break;
                    }
                }
            }
        }

        float[] placeholderRect = null;
        if (draggingBlock != null) {
            hoverSlot = null;
            hoverHiddenTray = false;
            if (inside) {
                hoverSlot = Slot.FLOATING;
                hoverIndex = layout.blocksIn(Slot.FLOATING).size();
            } else if (contains(trayRect[0], trayRect[1], trayRect[2], trayRect[3], mx, my)) {
                hoverHiddenTray = true;
            } else {
                for (Slot s : Slot.values()) {
                    float[] zr = zoneRects.get(s);
                    if (contains(zr[0], zr[1], zr[2], zr[3], mx, my)) {
                        hoverSlot = s;
                        hoverIndex = computeInsertIndex(layout, s, draggingBlock, animRects, mx, my);
                        break;
                    }
                }
            }

            if (!leftDown) {
                float dropX = mx - grabOffX;
                float dropY = my - grabOffY;
                animRects.put(draggingBlock, new float[]{dropX, dropY, dragW, dragH});
                if (moved && hoverHiddenTray) {
                    layout.setVisible(draggingBlock, false);
                    if (saveWorkspaceLayout != null) saveWorkspaceLayout.run();
                } else if (moved && hoverSlot != null) {
                    if (inside) {
                        var size = layout.floatingPlacement(draggingBlock).bounds(frame.screenW(), frame.screenH());
                        layout.setFloatingBounds(draggingBlock, localX-embeddedGrabX, localY-embeddedGrabY,
                            size.width(), size.height(), frame.screenW(), frame.screenH());
                    }
                    if (!inside || layout.placementOf(draggingBlock) == null || layout.placementOf(draggingBlock).slot() != Slot.FLOATING)
                        layout.placeAt(draggingBlock, hoverSlot, hoverIndex);
                    if (saveWorkspaceLayout != null) saveWorkspaceLayout.run();
                }
                draggingBlock = null;
                hoverSlot = null;
                hoverHiddenTray = false;
            }
        }

        Map<BlockId, float[]> targets = computeTargetRects(
            layout, zoneRects, trayRect, null, null, -1
        );
        if (draggingBlock != null && moved && hoverSlot != null && !inside) {
            placeholderRect = computePlaceholderRect(layout, zoneRects.get(hoverSlot), hoverSlot, draggingBlock, hoverIndex);
        }

        float alpha = EditorState.get().animationAlpha(16f, dt);
        for (BlockId bid : BlockId.values()) {
            if (bid == draggingBlock) continue;
            float[] cur = animRects.computeIfAbsent(bid, k -> new float[]{bx, by, 80f, 24f});
            float[] tgt = targets.get(bid);
            if (tgt != null) {
                cur[0] += (tgt[0] - cur[0]) * alpha;
                cur[1] += (tgt[1] - cur[1]) * alpha;
                cur[2] += (tgt[2] - cur[2]) * alpha;
                cur[3] += (tgt[3] - cur[3]) * alpha;
            }
        }

        ImDrawList dl = ImGui.getWindowDrawList();
        drawZoneBox(dl, zoneRects.get(Slot.TOP_CONTEXT_BAR), tr(Slot.TOP_CONTEXT_BAR.langKey), hoverSlot == Slot.TOP_CONTEXT_BAR);
        drawZoneBox(dl, zoneRects.get(Slot.LEFT_DOCK), tr(Slot.LEFT_DOCK.langKey), hoverSlot == Slot.LEFT_DOCK);
        drawZoneBox(dl, zoneRects.get(Slot.FLOATING), tr(Slot.FLOATING.langKey), hoverSlot == Slot.FLOATING);
        if (scene != 0 && aspect > 0f) {
            var border = ImGuiThemeBridge.abgr(EditorStyle.get(EditorStyle.Token.BORDER));
            dl.addImage(scene, imageX, imageY, imageX + imageW, imageY + imageH, 0f, 1f, 1f, 0f);
            dl.addRect(imageX, imageY, imageX + imageW, imageY + imageH, border);
            Rect highlight = underBlock == null ? null : embeddedBlocks.get(underBlock);
            if (inside && moved && draggingBlock != null) {
                var size = layout.floatingPlacement(draggingBlock).bounds(frame.screenW(), frame.screenH());
                int x = Math.clamp(Math.round(localX-embeddedGrabX), 0, frame.screenW()-size.width());
                int y = Math.clamp(Math.round(localY-embeddedGrabY), 0, frame.screenH()-size.height());
                highlight = new Rect(x, y, size.width(), size.height());
            }
            if (highlight != null) {
                float x = imageX + highlight.x()*sx, y = imageY + highlight.y()*sy;
                dl.addRect(x, y, x + highlight.width()*sx, y + highlight.height()*sy,
                    ImGuiThemeBridge.abgr(EditorStyle.get(EditorStyle.Token.ACCENT)), 2f, 0, 2f);
            }
        }
        drawZoneBox(dl, zoneRects.get(Slot.RIGHT_DOCK), tr(Slot.RIGHT_DOCK.langKey), hoverSlot == Slot.RIGHT_DOCK);
        drawZoneBox(dl, trayRect, tr("gui.layout.hidden_tray"), hoverHiddenTray);

        if (placeholderRect != null) {
            int acc = EditorStyle.get(EditorStyle.Token.ACCENT);
            int phFill = (0x38 << 24) | (acc & 0x00FFFFFF);
            dl.addRectFilled(placeholderRect[0], placeholderRect[1],
                placeholderRect[0] + placeholderRect[2], placeholderRect[1] + placeholderRect[3],
                ImGuiThemeBridge.abgr(phFill), 4f);
            dl.addRect(placeholderRect[0], placeholderRect[1],
                placeholderRect[0] + placeholderRect[2], placeholderRect[1] + placeholderRect[3],
                ImGuiThemeBridge.abgr(acc), 4f, 0, 1.5f);
            String dropLbl = tr("gui.layout.drop_here");
            ImVec2 ts = ImGui.calcTextSize(dropLbl);
            dl.pushClipRect(placeholderRect[0] + 2f, placeholderRect[1],
                placeholderRect[0] + placeholderRect[2] - 2f, placeholderRect[1] + placeholderRect[3], true);
            dl.addText(
                placeholderRect[0] + Math.max(4f, (placeholderRect[2] - ts.x) * 0.5f),
                placeholderRect[1] + Math.max(2f, (placeholderRect[3] - ts.y) * 0.5f),
                ImGuiThemeBridge.abgr(acc), dropLbl);
            dl.popClipRect();
        }

        for (BlockPlacement bp : layout.allPlacements()) {
            if (bp.id() == draggingBlock) continue;
            float[] r = animRects.get(bp.id());
            if (r == null) continue;
            boolean hov = draggingBlock == null && contains(r[0], r[1], r[2], r[3], mx, my);
            boolean showSplit = bp.visible() && (bp.slot() == Slot.LEFT_DOCK || bp.slot() == Slot.RIGHT_DOCK);
            int splitIdx = showSplit ? layout.splitOf(bp.id()) : -1;
            drawBlockCard(dl, bp.id(), bp.visible(), r[0], r[1], r[2], r[3], hov, false, splitIdx);
        }

        if (draggingBlock != null && moved) {
            float fx = mx - grabOffX;
            float fy = my - grabOffY;
            float fw = dragW * 1.06f;
            float fh = dragH * 1.06f;
            fx -= (fw - dragW) * 0.5f;
            fy -= (fh - dragH) * 0.5f;
            dl.addRectFilled(fx + 3f, fy + 4f, fx + fw + 3f, fy + fh + 4f, 0x66000000, 4f);
            drawBlockCard(dl, draggingBlock, true, fx, fy, fw, fh, true, true, -1);
        }
    }

    private static void drawZoneBox(ImDrawList dl, float[] zr, String title, boolean activeTarget) {
        int bg = EditorStyle.get(activeTarget ? EditorStyle.Token.SECTION_BG : EditorStyle.Token.ACTIVITY_BAR);
        int bdr = EditorStyle.get(activeTarget ? EditorStyle.Token.ACCENT : EditorStyle.Token.BORDER);
        dl.addRectFilled(zr[0], zr[1], zr[0] + zr[2], zr[1] + zr[3], ImGuiThemeBridge.abgr(bg), 4f);
        dl.addRect(zr[0], zr[1], zr[0] + zr[2], zr[1] + zr[3],
            ImGuiThemeBridge.abgr(bdr), 4f, 0, activeTarget ? 1.5f : 1.0f);
        int hdrCol = EditorStyle.get(activeTarget ? EditorStyle.Token.ACCENT : EditorStyle.Token.TEXT_MUTED);
        dl.pushClipRect(zr[0] + 4f, zr[1] + 2f, zr[0] + zr[2] - 4f, zr[1] + 18f, true);
        dl.addText(zr[0] + 6f, zr[1] + 3f, ImGuiThemeBridge.abgr(hdrCol), title);
        dl.popClipRect();
    }

    private static void drawBlockCard(
        ImDrawList dl,
        BlockId id,
        boolean visible,
        float x,
        float y,
        float w,
        float h,
        boolean hovered,
        boolean dragged,
        int splitIdx
    ) {
        int fill = EditorStyle.get(
            dragged ? EditorStyle.Token.CHIP_ARMED
                : (!visible ? EditorStyle.Token.WINDOW_BG
                    : (hovered ? EditorStyle.Token.BUTTON_HOVERED : EditorStyle.Token.BUTTON))
        );
        int border = EditorStyle.get(
            (dragged || hovered) ? EditorStyle.Token.ACCENT : EditorStyle.Token.BORDER
        );
        dl.addRectFilled(x, y, x + w, y + h, ImGuiThemeBridge.abgr(fill), 4f);
        dl.addRect(x, y, x + w, y + h, ImGuiThemeBridge.abgr(border), 4f, 0, dragged ? 1.5f : 1.0f);

        float cy = y + (float) Math.floor((h - ImGui.getTextLineHeight()) * 0.5f);
        float textLeft = x + 6f;
        if (w >= 42f) {
            ImGuiWidgets.drawIcon(dl, GuiIconResources.icon16(iconName(id)), x + 2f, y, 18f, h,
                EditorStyle.get(visible ? EditorStyle.Token.TEXT : EditorStyle.Token.TEXT_MUTED));
            textLeft = x + 22f;
        }
        String label = tr(id.langKey);
        int txtCol = EditorStyle.get(visible ? EditorStyle.Token.TEXT : EditorStyle.Token.TEXT_MUTED);
        boolean showSplitBadge = !dragged && splitIdx >= 0 && w >= 64f;
        float clipRight = Math.max(textLeft + 4f, x + w - (showSplitBadge ? 28f : 16f));
        dl.pushClipRect(textLeft, y + 1f, clipRight, y + h - 1f, true);
        dl.addText(textLeft, cy, ImGuiThemeBridge.abgr(txtCol), label);
        dl.popClipRect();

        if (showSplitBadge) {
            int sCol = EditorStyle.get(splitIdx > 0 ? EditorStyle.Token.ACCENT : EditorStyle.Token.TEXT_MUTED);
            dl.addText(x + w - 24f, y + 2f, ImGuiThemeBridge.abgr(sCol), String.valueOf(splitIdx + 1));
        }

        if (!dragged && w >= 28f) {
            String badge = visible ? "x" : "+";
            int bCol = EditorStyle.get(visible ? EditorStyle.Token.TEXT_MUTED : EditorStyle.Token.ACCENT);
            dl.addText(x + w - 11f, y + 2f, ImGuiThemeBridge.abgr(bCol), badge);
        }
    }

    private static int computeInsertIndex(
        EditorWorkspaceLayout layout,
        Slot slot,
        BlockId dragging,
        Map<BlockId, float[]> curRects,
        float mx,
        float my
    ) {
        List<BlockPlacement> siblings = new ArrayList<>();
        for (BlockPlacement bp : layout.blocksIn(slot)) {
            if (bp.id() != dragging) siblings.add(bp);
        }
        boolean horizontal = slot == Slot.TOP_CONTEXT_BAR || slot == Slot.FLOATING;
        int idx = 0;
        for (BlockPlacement sib : siblings) {
            float[] r = curRects.get(sib.id());
            if (r == null) continue;
            float center = horizontal ? (r[0] + r[2] * 0.5f) : (r[1] + r[3] * 0.5f);
            float cursor = horizontal ? mx : my;
            if (cursor > center) {
                idx++;
            }
        }
        return idx;
    }

    private static Map<BlockId, float[]> computeTargetRects(
        EditorWorkspaceLayout layout,
        Map<Slot, float[]> zoneRects,
        float[] trayRect,
        BlockId dragging,
        Slot hoverSlot,
        int hoverIdx
    ) {
        Map<BlockId, float[]> out = new LinkedHashMap<>();
        for (Slot slot : Slot.values()) {
            float[] zr = zoneRects.get(slot);
            List<BlockId> items = new ArrayList<>();
            for (BlockPlacement bp : layout.blocksIn(slot)) {
                if (bp.id() != dragging) items.add(bp.id());
            }
            boolean hasGap = dragging != null && hoverSlot == slot;
            int totalSlots = items.size() + (hasGap ? 1 : 0);
            if (totalSlots == 0) continue;

            if (slot == Slot.TOP_CONTEXT_BAR || slot == Slot.FLOATING) {
                float padX = 5f;
                float topOff = 18f;
                float innerW = Math.max(40f, zr[2] - 2f * padX);
                float cellGap = 4f;
                float cardW = Math.max(36f, (innerW - Math.max(0, totalSlots - 1) * cellGap) / totalSlots);
                float cardH = Math.max(18f, zr[3] - topOff - 4f);
                int slotPos = 0;
                for (int i = 0; i < totalSlots; i++) {
                    if (hasGap && i == Math.max(0, Math.min(items.size(), hoverIdx))) {
                        continue;
                    }
                    if (slotPos < items.size()) {
                        BlockId id = items.get(slotPos++);
                        out.put(id, new float[]{zr[0] + padX + i * (cardW + cellGap), zr[1] + topOff, cardW, cardH});
                    }
                }
            } else {
                float padX = 5f;
                float topOff = 18f;
                float innerW = Math.max(40f, zr[2] - 2f * padX);
                float cellGap = 3f;
                float availH = Math.max(20f, zr[3] - topOff - 4f);
                float cardH = Math.min(24f, Math.max(15f, (availH - Math.max(0, totalSlots - 1) * cellGap) / totalSlots));
                int slotPos = 0;
                for (int i = 0; i < totalSlots; i++) {
                    if (hasGap && i == Math.max(0, Math.min(items.size(), hoverIdx))) {
                        continue;
                    }
                    if (slotPos < items.size()) {
                        BlockId id = items.get(slotPos++);
                        out.put(id, new float[]{zr[0] + padX, zr[1] + topOff + i * (cardH + cellGap), innerW, cardH});
                    }
                }
            }
        }

        List<BlockId> hidden = new ArrayList<>();
        for (BlockPlacement bp : layout.allPlacements()) {
            if (!bp.visible() && bp.id() != dragging) hidden.add(bp.id());
        }
        if (!hidden.isEmpty()) {
            float padX = 5f;
            float topOff = 18f;
            float innerW = Math.max(40f, trayRect[2] - 2f * padX);
            float cellGap = 4f;
            float cardW = Math.min(115f, Math.max(40f, (innerW - Math.max(0, hidden.size() - 1) * cellGap) / hidden.size()));
            float cardH = Math.max(18f, trayRect[3] - topOff - 4f);
            for (int i = 0; i < hidden.size(); i++) {
                out.put(hidden.get(i), new float[]{trayRect[0] + padX + i * (cardW + cellGap), trayRect[1] + topOff, cardW, cardH});
            }
        }
        return out;
    }

    private static float[] computePlaceholderRect(
        EditorWorkspaceLayout layout,
        float[] zr,
        Slot slot,
        BlockId dragging,
        int hoverIdx
    ) {
        int count = 0;
        for (BlockPlacement bp : layout.blocksIn(slot)) {
            if (bp.id() != dragging) count++;
        }
        int totalSlots = count + 1;
        int clamped = Math.max(0, Math.min(count, hoverIdx));
        float padX = 5f;
        float topOff = 18f;
        if (slot == Slot.TOP_CONTEXT_BAR || slot == Slot.FLOATING) {
            float innerW = Math.max(40f, zr[2] - 2f * padX);
            float cellGap = 4f;
            float cardW = Math.max(36f, (innerW - Math.max(0, totalSlots - 1) * cellGap) / totalSlots);
            float cardH = Math.max(18f, zr[3] - topOff - 4f);
            return new float[]{zr[0] + padX + clamped * (cardW + cellGap), zr[1] + topOff, cardW, cardH};
        }
        float innerW = Math.max(40f, zr[2] - 2f * padX);
        float cellGap = 3f;
        float availH = Math.max(20f, zr[3] - topOff - 4f);
        float cardH = Math.min(24f, Math.max(15f, (availH - Math.max(0, totalSlots - 1) * cellGap) / totalSlots));
        return new float[]{zr[0] + padX, zr[1] + topOff + clamped * (cardH + cellGap), innerW, cardH};
    }

    private static boolean contains(float rx, float ry, float rw, float rh, float px, float py) {
        return px >= rx && px <= rx + rw && py >= ry && py <= ry + rh;
    }

    private static String iconName(BlockId id) {
        return switch (id) {
            case MATERIAL_BAR -> "palette";
            case CATEGORIES -> "tools";
            case SHORTCUTS -> "sparkles";
            case TOOL_OPTIONS -> "settings";
            case SELECTION_ACTIONS -> "selection";
            case GLOBAL_ACTIONS -> "command";
            case ACTIVITY_PANEL -> "settings";
            default -> id.panel == null ? id.icon : PanelIcons.forScreen(id.panel);
        };
    }
}
