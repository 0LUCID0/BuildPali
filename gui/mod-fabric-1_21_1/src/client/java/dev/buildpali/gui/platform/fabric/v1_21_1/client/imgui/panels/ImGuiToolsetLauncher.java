package dev.buildpali.gui.platform.fabric.v1_21_1.client.imgui.panels;

import dev.buildpali.gui.platform.fabric.v1_21_1.client.config.EditorConfigPersistenceManager;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.imgui.EditorWorkspaceLayout;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.imgui.EditorWorkspaceLayout.ShortcutItem;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.imgui.EditorWorkspaceLayout.ShortcutKind;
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
import dev.buildpali.gui.platform.fabric.v1_21_1.client.util.BuildPaliKeybindingManager;
import imgui.ImDrawList;
import imgui.ImGui;
import imgui.ImVec2;
import imgui.flag.ImGuiInputTextFlags;
import imgui.type.ImString;
import imgui.flag.ImGuiChildFlags;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.function.BiConsumer;

import static dev.buildpali.gui.platform.fabric.v1_21_1.client.imgui.panels.ImGuiWidgets.iconTile;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.imgui.panels.ImGuiWidgets.tr;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.imgui.panels.ImGuiWidgets.txt;

/**
 * Mobile-app-style animated Axiom-aligned toolset launcher for the Left Dock and Top Context Bar.
 * <p>
 * Renders promoted primary tools alongside 2x2-preview app folders, animating sibling parting,
 * drawer expansion, hover/press squircle scaling, iOS-like drag jiggle, and drag-to-reorder /
 * promote-out / merge-into-folder gestures using {@link EditorStyle.Token} colors.
 * <p>Parts: main grid draw with the folder drawer · compact and horizontal strips for the top bar · drag and drop
 * (drop modes, insert index, placeholders) · context and rename menus · tool and folder tiles with press and hover
 * animation
 */
public final class ImGuiToolsetLauncher {

    private static final float DRAG_THRESHOLD_PX = 5.0f;
    private static final float GRID_TILE_SIZE = 24f;
    private static final String CTX_POPUP_ID = "##BPToolsetCtx";

    private enum DropMode {
        NONE,
        REORDER_TOP,
        PROMOTE_TO_TOP,
        MERGE_INTO_TOOL,
        DOCK_INTO_FOLDER,
        REORDER_IN_FOLDER
    }

    // Lazy maps keep SulfurFrame hotswap safe on live BuildPaliEditorScreen instances.
    private Map<String, float[]> animRects;
    private Map<String, float[]> childAnimRects;
    private Map<String, Float> tileScales;

    private boolean expanded = true;
    private boolean initializedExpandFromState = false;
    private float accordionProgress = 1.0f;

    private String openFolderId = null;
    private boolean targetFolderOpen = false;
    private float folderOpenProgress = 0f;

    private String draggingId = null;
    private EntryKind draggingKind = null;
    private String dragSourceFolderId = null;
    private boolean dragThresholdCrossed = false;
    private float pressScreenX = 0f;
    private float pressScreenY = 0f;
    private float grabOffX = 0f;
    private float grabOffY = 0f;
    private float dragW = 34f;
    private float dragH = 34f;
    private float jiggleTime = 0f;

    private String ctxEntryId = null;
    private String ctxFolderId = null;
    private String ctxItemId = null;
    private ImString folderNameInput;

    public boolean isExpanded() {
        return expanded;
    }

    public void setExpanded(boolean expanded) {
        this.expanded = expanded;
        if (!expanded) {
            closeFolder();
        }
    }

    public String openFolderId() {
        return targetFolderOpen ? openFolderId : null;
    }

    public void openFolder(String folderId) {
        if (folderId == null || folderId.isBlank()) {
            closeFolder();
            return;
        }
        this.expanded = true;
        if (Objects.equals(openFolderId, folderId) && targetFolderOpen) return;
        if (!Objects.equals(openFolderId, folderId)) {
            if (childAnimRects != null) childAnimRects.clear();
            folderOpenProgress = 0.08f;
        }
        openFolderId = folderId;
        targetFolderOpen = true;
    }

    public void closeFolder() {
        targetFolderOpen = false;
    }

    public void draw(
        EditorWorkspaceLayout workspaceLayout,
        float availW,
        boolean horizontal,
        EditorState st,
        Set<String> visibleControlIds,
        BiConsumer<ToolItem, EditorState> executeTool,
        Runnable saveWorkspaceLayout
    ) {
        if (workspaceLayout == null || st == null) return;
        ToolsetGridModel model = workspaceLayout.toolset();
        if (model == null) return;

        if (horizontal) {
            drawHorizontalStrip(workspaceLayout, model, st, visibleControlIds, executeTool, saveWorkspaceLayout);
            return;
        }

        ensureState();
        if (!initializedExpandFromState) {
            initializedExpandFromState = true;
            expanded = true;
            accordionProgress = 1.0f;
        }

        List<Entry> entries = model.entries();
        if (openFolderId != null) {
            Entry openEntry = model.findEntry(openFolderId);
            if (openEntry == null || openEntry.kind() != EntryKind.FOLDER) {
                openFolderId = null;
                targetFolderOpen = false;
                folderOpenProgress = 0f;
            }
        }

        float dt = Math.max(0.001f, Math.min(0.1f, ImGui.getIO().getDeltaTime()));
        float expAlpha = EditorState.get().animationAlpha(18f, dt);
        float rectAlpha = EditorState.get().animationAlpha(16f, dt);
        float scaleAlpha = EditorState.get().animationAlpha(20f, dt);

        accordionProgress += ((expanded ? 1.0f : 0.0f) - accordionProgress) * expAlpha;
        if (!expanded && accordionProgress < 0.015f) accordionProgress = 0f;
        if (expanded && accordionProgress > 0.985f) accordionProgress = 1f;

        drawCompactControlStrip(model, availW, st, visibleControlIds, executeTool, saveWorkspaceLayout);

        if (accordionProgress <= 0.015f) {
            drawContextMenu(workspaceLayout, model, st, executeTool, saveWorkspaceLayout);
            return;
        }

        float targetOpen = (targetFolderOpen && openFolderId != null) ? 1.0f : 0.0f;
        folderOpenProgress += (targetOpen - folderOpenProgress) * expAlpha;
        if (targetOpen == 0f && folderOpenProgress < 0.015f) {
            folderOpenProgress = 0f;
            openFolderId = null;
            childAnimRects.clear();
        }
        jiggleTime = (draggingId != null && dragThresholdCrossed) ? (jiggleTime + dt) : 0f;

        // Keep the toggle and the blocks below the launcher reachable as the catalog grows.
        float gridHeightLimit = Math.max(1f, ImGui.getWindowHeight() / 3f - 22f);
        ImGui.setNextWindowSizeConstraints(0f, 1f, Float.MAX_VALUE, gridHeightLimit);
        if (!ImGui.beginChild("##toolset_grid", availW, 0f,
                ImGuiChildFlags.AutoResizeY | ImGuiChildFlags.AlwaysAutoResize)) {
            ImGui.endChild();
            return;
        }
        ControlDensity density = st.controlDensity;
        boolean listMode = density.showsLabel();
        float safeW = Math.max(1f, ImGui.getContentRegionAvail().x);
        float gap = listMode ? 2.5f : 3.0f;
        int cols = listMode
            ? (safeW >= 135f && !density.showsCommand() ? 2 : 1)
            : Math.max(1, (int) ((safeW + gap) / (GRID_TILE_SIZE + gap)));
        float cellW = listMode ? Math.max(56f, (safeW - (cols - 1) * gap) / cols)
            : Math.min(safeW, GRID_TILE_SIZE);
        float cellH = listMode ? 18f : cellW;

        Entry activeOpenFolder = (openFolderId != null && folderOpenProgress > 0.01f) ? model.findEntry(openFolderId) : null;
        int openFolderIdx = activeOpenFolder != null ? model.indexOfEntry(activeOpenFolder.id()) : -1;
        float drawerGap = 3.0f;
        float drawerWidth = Math.max(1f, safeW - 10f);
        int drawerCols = listMode
            ? (safeW - 10f >= 135f && !density.showsCommand() ? 2 : 1)
            : Math.max(1, (int) ((drawerWidth + drawerGap) / (GRID_TILE_SIZE + drawerGap)));
        float drawerCellW = listMode
            ? Math.max(50f, (safeW - 10f - Math.max(0, drawerCols - 1) * drawerGap) / drawerCols)
            : Math.min(drawerWidth, GRID_TILE_SIZE);
        float drawerCellH = listMode ? 18f : drawerCellW;
        float drawerHeaderH = 15f;
        float drawerPadY = 3f;
        float drawerOuterGap = 3f;

        int drawerCount = activeOpenFolder != null ? activeOpenFolder.itemIds().size() : 0;
        int drawerRows = drawerCount == 0 ? 0 : (int) Math.ceil((double) drawerCount / drawerCols);
        float fullDrawerH = drawerCount == 0 ? 0f
            : drawerHeaderH + drawerPadY * 2f + drawerRows * drawerCellH + Math.max(0, drawerRows - 1) * drawerGap;
        float animDrawerH = fullDrawerH * folderOpenProgress;

        // Precompute rest top-level row count without drag gap for canvas reservation
        List<Entry> visibleTop = new ArrayList<>();
        for (Entry e : entries) {
            if (dragThresholdCrossed && dragSourceFolderId == null && e.id().equals(draggingId)) continue;
            visibleTop.add(e);
        }
        int totalSlotsPreview = Math.max(entries.size(), visibleTop.size() + (dragThresholdCrossed ? 1 : 0));
        int topRows = Math.max(1, (int) Math.ceil((double) totalSlotsPreview / cols));
        float fullCanvasH = topRows * cellH + Math.max(0, topRows - 1) * gap
            + (animDrawerH > 1f ? (animDrawerH + drawerOuterGap) : 0f);
        float animCanvasH = Math.max(1f, fullCanvasH * accordionProgress);

        ImGui.invisibleButton("##toolset_canvas", safeW, animCanvasH);
        ImVec2 itemMin = ImGui.getItemRectMin();
        float ox = itemMin.x;
        float oy = itemMin.y;
        boolean canvasHovered = ImGui.isItemHovered() && accordionProgress > 0.7f;

        ImVec2 mPos = ImGui.getMousePos();
        float mx = mPos.x;
        float my = mPos.y;
        float lmx = mx - ox;
        float lmy = my - oy;
        boolean leftClicked = ImGui.isMouseClicked(0);
        boolean leftDown = ImGui.isMouseDown(0);
        boolean rightClicked = ImGui.isMouseClicked(1);
        boolean middleClicked = ImGui.isMouseClicked(2);
        boolean popupOpen = ImGui.isPopupOpen(CTX_POPUP_ID);

        // Compute current drawer bounds in local coordinates for hit-testing / layout
        int openRow = openFolderIdx >= 0 ? (openFolderIdx / cols) : -1;
        float drawerY = openRow >= 0 ? ((openRow + 1) * cellH + openRow * gap + 4f) : 0f;

        // Evaluate active drag threshold & drop target
        DropMode dropMode = DropMode.NONE;
        String dropTargetId = null;
        int dropInsertIdx = 0;

        if (draggingId != null && leftDown && !dragThresholdCrossed) {
            float dx = mx - pressScreenX;
            float dy = my - pressScreenY;
            if (dx * dx + dy * dy >= DRAG_THRESHOLD_PX * DRAG_THRESHOLD_PX) {
                dragThresholdCrossed = true;
            }
        }

        if (draggingId != null && dragThresholdCrossed && canvasHovered) {
            // 1. Check open folder drawer area first (if open enough)
            if (activeOpenFolder != null && folderOpenProgress > 0.6f
                && lmy >= drawerY + drawerHeaderH - 2f && lmy <= drawerY + animDrawerH + 4f
                && lmx >= 0f && lmx <= safeW && draggingKind == EntryKind.TOOL) {
                if (Objects.equals(dragSourceFolderId, activeOpenFolder.id())) {
                    dropMode = DropMode.REORDER_IN_FOLDER;
                    dropTargetId = activeOpenFolder.id();
                    dropInsertIdx = computeGridInsertIndex(
                        activeOpenFolder.itemIds().size() - 1, lmx, lmy,
                        5f, drawerY + drawerHeaderH + drawerPadY - 2f, drawerCellW, drawerCellH, drawerGap, drawerCols);
                } else {
                    dropMode = DropMode.DOCK_INTO_FOLDER;
                    dropTargetId = activeOpenFolder.id();
                }
            }

            // 2. Check top-level tile merge / dock centers
            if (dropMode == DropMode.NONE && draggingKind == EntryKind.TOOL) {
                for (Entry e : entries) {
                    if (dragSourceFolderId == null && e.id().equals(draggingId)) continue;
                    if (Objects.equals(dragSourceFolderId, e.id())) continue;
                    float[] r = animRects.get(e.id());
                    if (r == null) continue;
                    if (e.kind() == EntryKind.TOOL && containsCenter(r, lmx, lmy, 0.56f)) {
                        dropMode = DropMode.MERGE_INTO_TOOL;
                        dropTargetId = e.id();
                        break;
                    }
                    if (e.kind() == EntryKind.FOLDER && containsCenter(r, lmx, lmy, 0.72f)) {
                        dropMode = DropMode.DOCK_INTO_FOLDER;
                        dropTargetId = e.id();
                        break;
                    }
                }
            }

            // 3. Fallback: top-level grid insertion (reorder or promote out of folder)
            if (dropMode == DropMode.NONE) {
                int sibCount = visibleTop.size();
                dropMode = (dragSourceFolderId != null) ? DropMode.PROMOTE_TO_TOP : DropMode.REORDER_TOP;
                dropInsertIdx = computeTopInsertIndexWithDrawer(
                    sibCount, lmx, lmy, cellW, cellH, gap, cols,
                    openRow, animDrawerH > 1f ? (animDrawerH + drawerOuterGap) : 0f);
            }
        }

        // Compute rest targets & animate rectangles smoothly
        Map<String, float[]> restTargets = computeTopTargets(
            visibleTop, cols, cellW, cellH, gap, openRow,
            animDrawerH > 1f ? (animDrawerH + drawerOuterGap) : 0f,
            (dropMode == DropMode.REORDER_TOP || dropMode == DropMode.PROMOTE_TO_TOP) ? dropInsertIdx : -1
        );
        for (Map.Entry<String, float[]> en : restTargets.entrySet()) {
            float[] cur = animRects.get(en.getKey());
            float[] tgt = en.getValue();
            if (cur == null) {
                animRects.put(en.getKey(), tgt.clone());
            } else if (!(draggingId != null && dragThresholdCrossed && dragSourceFolderId == null && en.getKey().equals(draggingId))) {
                cur[0] += (tgt[0] - cur[0]) * rectAlpha;
                cur[1] += (tgt[1] - cur[1]) * rectAlpha;
                cur[2] += (tgt[2] - cur[2]) * rectAlpha;
                cur[3] += (tgt[3] - cur[3]) * rectAlpha;
            }
        }

        List<String> drawerVisibleChildren = new ArrayList<>();
        Map<String, float[]> drawerTargets = new HashMap<>();
        float[] drawerPlaceholder = null;
        if (activeOpenFolder != null && drawerCount > 0) {
            float drawerTop = drawerY + drawerHeaderH + drawerPadY - 1f;
            for (String childId : activeOpenFolder.itemIds()) {
                if (dragThresholdCrossed && Objects.equals(dragSourceFolderId, activeOpenFolder.id()) && childId.equals(draggingId)) {
                    continue;
                }
                drawerVisibleChildren.add(childId);
            }
            int childSlots = drawerVisibleChildren.size() + (dropMode == DropMode.REORDER_IN_FOLDER ? 1 : 0);
            int childCursor = 0;
            int phSlot = Math.max(0, Math.min(drawerVisibleChildren.size(), dropInsertIdx));
            for (int slotIdx = 0; slotIdx < childSlots; slotIdx++) {
                int c = slotIdx % drawerCols;
                int r = slotIdx / drawerCols;
                float tx = 5f + c * (drawerCellW + drawerGap);
                float ty = drawerTop + r * (drawerCellH + drawerGap);
                if (dropMode == DropMode.REORDER_IN_FOLDER && slotIdx == phSlot) {
                    drawerPlaceholder = new float[]{tx, ty, drawerCellW, drawerCellH};
                    continue;
                }
                if (childCursor < drawerVisibleChildren.size()) {
                    String cid = drawerVisibleChildren.get(childCursor++);
                    drawerTargets.put(cid, new float[]{tx, ty, drawerCellW, drawerCellH});
                    float[] cur = childAnimRects.get(cid);
                    if (cur == null) {
                        childAnimRects.put(cid, new float[]{tx, ty, drawerCellW, drawerCellH});
                    } else {
                        cur[0] += (tx - cur[0]) * rectAlpha;
                        cur[1] += (ty - cur[1]) * rectAlpha;
                        cur[2] += (drawerCellW - cur[2]) * rectAlpha;
                        cur[3] += (drawerCellH - cur[3]) * rectAlpha;
                    }
                }
            }
        }

        // Handle press start (before drag threshold)
        String hoveredTooltipTitle = null;
        String hoveredTooltipDetail = null;
        if (!popupOpen && draggingId == null && canvasHovered && (leftClicked || rightClicked || middleClicked)) {
            boolean hitHandled = false;
            if (activeOpenFolder != null && folderOpenProgress > 0.7f
                && lmy >= drawerY && lmy <= drawerY + animDrawerH && lmx >= 0f && lmx <= safeW) {
                // Header action buttons in drawer
                float hdrBtnY = drawerY + 2f;
                if (leftClicked && contains(safeW - 18f, hdrBtnY, 14f, 14f, lmx, lmy)) {
                    closeFolder();
                    hitHandled = true;
                } else if (leftClicked && contains(safeW - 34f, hdrBtnY, 14f, 14f, lmx, lmy)) {
                    String fid = activeOpenFolder.id();
                    model.ungroupFolder(fid);
                    closeFolder();
                    saveWorkspaceLayout.run();
                    hitHandled = true;
                }
                if (!hitHandled) {
                    for (String childId : drawerVisibleChildren) {
                        float[] cr = childAnimRects.get(childId);
                        if (cr != null && contains(cr[0], cr[1], cr[2], cr[3], lmx, lmy)) {
                            if (rightClicked) {
                                openContextMenu(activeOpenFolder.id(), activeOpenFolder.id(), childId);
                            } else if (leftClicked) {
                                startPress(childId, EntryKind.TOOL, activeOpenFolder.id(), mx, my, cr[0] - lmx, cr[1] - lmy, cr[2], cr[3]);
                            }
                            hitHandled = true;
                            break;
                        }
                    }
                }
                if (!hitHandled && leftClicked) {
                    // Clicking empty header space does nothing destructive
                    hitHandled = true;
                }
            }

            if (!hitHandled) {
                for (Entry e : visibleTop) {
                    float[] r = animRects.get(e.id());
                    if (r == null || !contains(r[0], r[1], r[2], r[3], lmx, lmy)) continue;
                    if (rightClicked) {
                        openContextMenu(e.id(), null, e.kind() == EntryKind.TOOL ? e.id() : null);
                    } else if (middleClicked && e.kind() == EntryKind.FOLDER) {
                        activatePreferredFolderItem(model, e, st, executeTool, saveWorkspaceLayout);
                    } else if (leftClicked) {
                        startPress(e.id(), e.kind(), null, mx, my, r[0] - lmx, r[1] - lmy, r[2], r[3]);
                    }
                    break;
                }
            }
        }

        // Draw backdrop, drop placeholder, top tiles, and open folder drawer clipped to accordion height
        ImDrawList dl = ImGui.getWindowDrawList();
        dl.pushClipRect(ox - 2f, oy - 2f, ox + safeW + 2f, oy + animCanvasH + 2f, true);
        if (dropMode == DropMode.REORDER_TOP || dropMode == DropMode.PROMOTE_TO_TOP) {
            float[] ph = computeTopPlaceholderRect(
                visibleTop.size(), dropInsertIdx, cols, cellW, cellH, gap,
                openRow, animDrawerH > 1f ? (animDrawerH + drawerOuterGap) : 0f);
            drawDropPlaceholder(dl, ox + ph[0], oy + ph[1], ph[2], ph[3], listMode ? 3.5f : 5.0f);
        }

        int jiggleIdx = 0;
        for (Entry e : visibleTop) {
            float[] r = animRects.get(e.id());
            if (r == null) continue;
            if (accordionProgress > 0.7f) {
                visibleControlIds.add(e.id());
            }
            boolean hovered = !popupOpen && canvasHovered && draggingId == null
                && !(activeOpenFolder != null && folderOpenProgress > 0.7f && lmy >= drawerY && lmy <= drawerY + animDrawerH)
                && contains(r[0], r[1], r[2], r[3], lmx, lmy);
            boolean pressed = draggingId != null && !dragThresholdCrossed && dragSourceFolderId == null && e.id().equals(draggingId);
            boolean mergePulse = (dropMode == DropMode.MERGE_INTO_TOOL || dropMode == DropMode.DOCK_INTO_FOLDER)
                && Objects.equals(dropTargetId, e.id());
            float targetScale = mergePulse ? 1.12f : (pressed ? 0.93f : (hovered ? 1.06f : 1.0f));
            float scale = animateScale("top:" + e.id(), targetScale, scaleAlpha);
            float swayX = (draggingId != null && dragThresholdCrossed)
                ? (float) Math.sin(jiggleTime * 11.5 + jiggleIdx * 1.45) * 0.75f : 0f;
            float swayY = (draggingId != null && dragThresholdCrossed)
                ? (float) Math.cos(jiggleTime * 10.0 + jiggleIdx * 1.85) * 0.45f : 0f;
            jiggleIdx++;

            float drawX = ox + r[0] + swayX;
            float drawY = oy + r[1] + swayY;
            if (e.kind() == EntryKind.TOOL) {
                ToolItem item = LeftToolCatalog.find(e.id());
                if (item != null) {
                    boolean active = LeftToolCatalog.isItemActive(item, st);
                    String reqNode = ClientPermissionStore.requiredNodeForTool(item);
                    boolean locked = !ClientPermissionStore.has(reqNode);
                    drawToolEntry(dl, drawX, drawY, r[2], r[3], scale, listMode, item, active, locked, hovered, false, mergePulse);
                    if (hovered) {
                        hoveredTooltipTitle = toolTitle(item);
                        hoveredTooltipDetail = buildToolTooltipDetail(item, locked, reqNode);
                    }
                }
            } else {
                boolean isOpen = Objects.equals(openFolderId, e.id()) && folderOpenProgress > 0.05f;
                drawFolderEntry(dl, drawX, drawY, r[2], r[3], scale, listMode, model, e, st, hovered, isOpen, mergePulse);
                if (hovered) {
                    hoveredTooltipTitle = folderDisplayName(e);
                    hoveredTooltipDetail = e.itemIds().size() + " — " + tr("gui.toolset.folder_hint");
                }
            }
        }

        // Animated inline folder drawer
        if (activeOpenFolder != null && animDrawerH > 2f) {
            float[] folderRect = animRects.get(activeOpenFolder.id());
            float caretCenterX = folderRect != null ? (ox + folderRect[0] + folderRect[2] * 0.5f) : (ox + safeW * 0.5f);
            boolean dockHover = dropMode == DropMode.DOCK_INTO_FOLDER && Objects.equals(dropTargetId, activeOpenFolder.id());
            drawFolderDrawerContainer(dl, ox, oy + drawerY, safeW, animDrawerH, caretCenterX, activeOpenFolder, dockHover);

            if (folderOpenProgress > 0.35f) {
                dl.pushClipRect(ox + 1f, oy + drawerY + 1f, ox + safeW - 1f, oy + drawerY + animDrawerH - 1f, true);
                if (drawerPlaceholder != null) {
                    drawDropPlaceholder(dl, ox + drawerPlaceholder[0], oy + drawerPlaceholder[1],
                        drawerPlaceholder[2], drawerPlaceholder[3], listMode ? 3.5f : 5.0f);
                }
                for (String childId : drawerVisibleChildren) {
                    float[] cr = childAnimRects.get(childId);
                    if (cr == null) continue;
                    ToolItem child = LeftToolCatalog.find(childId);
                    if (child == null) continue;
                    if (accordionProgress > 0.7f) {
                        visibleControlIds.add(child.id());
                    }
                    boolean cHov = !popupOpen && canvasHovered && draggingId == null
                        && contains(cr[0], cr[1], cr[2], cr[3], lmx, lmy);
                    boolean cPressed = draggingId != null && !dragThresholdCrossed
                        && Objects.equals(dragSourceFolderId, activeOpenFolder.id()) && childId.equals(draggingId);
                    float cScale = animateScale("child:" + childId, cPressed ? 0.93f : (cHov ? 1.06f : 1.0f), scaleAlpha);
                    boolean cActive = LeftToolCatalog.isItemActive(child, st);
                    String reqNode = ClientPermissionStore.requiredNodeForTool(child);
                    boolean cLocked = !ClientPermissionStore.has(reqNode);
                    drawToolEntry(dl, ox + cr[0], oy + cr[1], cr[2], cr[3], cScale, listMode,
                        child, cActive, cLocked, cHov, false, false);
                    if (cHov) {
                        hoveredTooltipTitle = toolTitle(child);
                        hoveredTooltipDetail = buildToolTooltipDetail(child, cLocked, reqNode);
                    }
                }
                dl.popClipRect();
            }
        }
        dl.popClipRect();

        // Complete press / drag on mouse release
        if (draggingId != null && !leftDown) {
            if (!dragThresholdCrossed) {
                handleCleanClick(model, draggingId, draggingKind, dragSourceFolderId, st, executeTool, saveWorkspaceLayout);
            } else {
                handleDrop(model, ox, oy, mx, my, dropMode, dropTargetId, dropInsertIdx, saveWorkspaceLayout);
            }
            resetDrag();
        }

        // Render lifted floating dragged tile on ForegroundDrawList
        if (draggingId != null && dragThresholdCrossed) {
            drawFloatingDraggedTile(mx, my, listMode, model, st);
        }

        if (hoveredTooltipTitle != null && !popupOpen && draggingId == null) {
            ImGuiWidgets.tooltip(hoveredTooltipTitle, hoveredTooltipDetail);
        }

        drawContextMenu(workspaceLayout, model, st, executeTool, saveWorkspaceLayout);
        ImGui.endChild();
    }

    private void drawCompactControlStrip(
        ToolsetGridModel model,
        float availW,
        EditorState st,
        Set<String> visibleControlIds,
        BiConsumer<ToolItem, EditorState> executeTool,
        Runnable saveWorkspaceLayout
    ) {
        float safeW = Math.max(88f, availW);
        float stripH = 22f;
        float pad = 2f;
        ImVec2 pos = ImGui.getCursorScreenPos();
        ImDrawList dl = ImGui.getWindowDrawList();

        dl.addRectFilled(pos.x, pos.y, pos.x + safeW, pos.y + stripH,
            ImGuiThemeBridge.abgr(EditorStyle.get(EditorStyle.Token.SECTION_BG)), 4.0f);
        dl.addRect(pos.x, pos.y, pos.x + safeW, pos.y + stripH,
            ImGuiThemeBridge.abgr(EditorStyle.get(EditorStyle.Token.BORDER)), 4.0f);

        String toggleLbl = tr(expanded ? "gui.toolset.collapse" : "gui.toolset.expand");
        float toggleBtnW = 18f;
        float viewBtnSz = 16f;
        float rightUsed = toggleBtnW + (expanded ? (viewBtnSz + 3f) : 0f) + pad * 2f;
        float recentBudget = Math.max(0f, safeW - rightUsed - 4f);
        int maxRecent = Math.min(4, (int) Math.floor((recentBudget + 2f) / 20f));

        List<String> recentIds = model.recentToolIds();
        float rx = pos.x + pad;
        float ry = pos.y + pad;
        int drawn = 0;
        for (int i = 0; i < recentIds.size() && drawn < maxRecent; i++) {
            ToolItem rItem = LeftToolCatalog.find(recentIds.get(i));
            if (rItem == null) continue;
            if (drawn > 0) rx += 2f;
            visibleControlIds.add(rItem.id());
            boolean active = LeftToolCatalog.isItemActive(rItem, st);
            String reqNode = ClientPermissionStore.requiredNodeForTool(rItem);
            boolean locked = !ClientPermissionStore.has(reqNode);
            ImGui.setCursorScreenPos(rx, ry);
            if (ImGuiWidgets.iconTileLocked("##rec_" + rItem.id(),
                GuiIconResources.icon16(rItem.iconName()), 18f,
                toolTitle(rItem), rItem.commandHint() + "\n" + tr("gui.toolset.recent"),
                active, locked, reqNode)) {
                if (locked) {
                    ClientPermissionStore.notifyDenied(reqNode);
                } else {
                    model.recordRecentTool(rItem.id());
                    executeTool.accept(rItem, st);
                    saveWorkspaceLayout.run();
                }
            }
            rx += 18f;
            drawn++;
        }

        float tx = pos.x + safeW - pad - toggleBtnW;
        if (expanded) {
            ControlDensity next = st.controlDensity.next();
            ImGui.setCursorScreenPos(tx - viewBtnSz - 3f, pos.y + 3f);
            if (iconTile("##toolset_view_toggle", GuiIconResources.icon16(next.icon), viewBtnSz,
                tr(next.langKey), tr("gui.toolset.drag_hint"), false)) {
                st.controlDensity = next;
                EditorConfigPersistenceManager.autoSaveSettings();
            }
        }

        ImGui.setCursorScreenPos(tx, pos.y + 2f);
        if (iconTile("##toolset_acc_toggle", GuiIconResources.icon16(expanded ? "arrow_up" : "arrow_down"),
                toggleBtnW, toggleLbl, null, expanded)) {
            setExpanded(!expanded);
        }

        ImGui.setCursorScreenPos(pos.x, pos.y + stripH + (accordionProgress > 0.015f ? 3f : 0f));
        ImGui.dummy(safeW, 0f);
    }

    private void drawHorizontalStrip(
        EditorWorkspaceLayout workspaceLayout,
        ToolsetGridModel model,
        EditorState st,
        Set<String> visibleControlIds,
        BiConsumer<ToolItem, EditorState> executeTool,
        Runnable saveWorkspaceLayout
    ) {
        List<Entry> entries = model.entries();
        for (int i = 0; i < entries.size(); i++) {
            Entry e = entries.get(i);
            if (i > 0) ImGui.sameLine(0, 3f);
            visibleControlIds.add(e.id());
            if (e.kind() == EntryKind.TOOL) {
                ToolItem item = LeftToolCatalog.find(e.id());
                if (item == null) continue;
                String reqNode = ClientPermissionStore.requiredNodeForTool(item);
                boolean locked = !ClientPermissionStore.has(reqNode);
                boolean active = LeftToolCatalog.isItemActive(item, st);
                if (ImGuiWidgets.iconTileLocked("##htool_" + item.id(),
                    GuiIconResources.icon16(item.iconName()), 20f,
                    toolTitle(item), item.commandHint(), active, locked, reqNode)) {
                    if (locked) ClientPermissionStore.notifyDenied(reqNode);
                    else {
                        model.recordRecentTool(item.id());
                        executeTool.accept(item, st);
                        saveWorkspaceLayout.run();
                    }
                }
            } else {
                String pref = model.preferredItemForFolder(e.id());
                ToolItem prefItem = LeftToolCatalog.find(pref);
                String icName = prefItem != null ? prefItem.iconName() : "folder";
                boolean anyActive = isAnyFolderChildActive(e, st);
                if (iconTile("##hfold_" + e.id(), GuiIconResources.icon16(icName), 20f,
                    folderDisplayName(e), tr("gui.toolset.folder_hint"), anyActive)) {
                    ImGui.openPopup("##BPFolderTopPopup_" + e.id());
                }
                if (ImGui.isItemClicked(1)) ImGui.openPopup("##BPFolderTopPopup_" + e.id());
                if (ImGui.beginPopup("##BPFolderTopPopup_" + e.id())) {
                    drawRenameMenu(model, e, saveWorkspaceLayout);
                    List<String> children = e.itemIds();
                    for (int ci = 0; ci < children.size(); ci++) {
                        ToolItem child = LeftToolCatalog.find(children.get(ci));
                        if (child == null) continue;
                        visibleControlIds.add(child.id());
                        if (ci > 0) ImGui.sameLine(0, 3f);
                        String reqNode = ClientPermissionStore.requiredNodeForTool(child);
                        boolean locked = !ClientPermissionStore.has(reqNode);
                        boolean cActive = LeftToolCatalog.isItemActive(child, st);
                        if (ImGuiWidgets.iconTileLocked("##htf_" + child.id(),
                            GuiIconResources.icon16(child.iconName()), 22f,
                            toolTitle(child), child.commandHint(), cActive, locked, reqNode)) {
                            if (locked) {
                                ClientPermissionStore.notifyDenied(reqNode);
                            } else {
                                model.rememberLastUsed(e.id(), child.id());
                                model.recordRecentTool(child.id());
                                executeTool.accept(child, st);
                                saveWorkspaceLayout.run();
                            }
                            ImGui.closeCurrentPopup();
                        }
                    }
                    ImGui.endPopup();
                }
            }
        }
    }

    private void handleCleanClick(
        ToolsetGridModel model,
        String id,
        EntryKind kind,
        String sourceFolderId,
        EditorState st,
        BiConsumer<ToolItem, EditorState> executeTool,
        Runnable saveWorkspaceLayout
    ) {
        if (kind == EntryKind.FOLDER && sourceFolderId == null) {
            if (ImGui.getIO().getKeyShift()) {
                Entry folder = model.findEntry(id);
                if (folder != null) {
                    activatePreferredFolderItem(model, folder, st, executeTool, saveWorkspaceLayout);
                }
            } else if (Objects.equals(openFolderId, id) && targetFolderOpen) {
                closeFolder();
            } else {
                openFolder(id);
            }
            return;
        }
        ToolItem item = LeftToolCatalog.find(id);
        if (item == null) return;
        String reqNode = ClientPermissionStore.requiredNodeForTool(item);
        if (!ClientPermissionStore.has(reqNode)) {
            ClientPermissionStore.notifyDenied(reqNode);
            return;
        }
        if (sourceFolderId != null) {
            model.rememberLastUsed(sourceFolderId, item.id());
            closeFolder();
        }
        model.recordRecentTool(item.id());
        saveWorkspaceLayout.run();
        executeTool.accept(item, st);
    }

    private void handleDrop(
        ToolsetGridModel model,
        float ox,
        float oy,
        float mx,
        float my,
        DropMode mode,
        String targetId,
        int insertIdx,
        Runnable saveWorkspaceLayout
    ) {
        if (mode == DropMode.NONE) return;
        float dropLocalX = mx - grabOffX - ox;
        float dropLocalY = my - grabOffY - oy;
        boolean changed = false;

        switch (mode) {
            case REORDER_TOP -> changed = model.reorderTopLevel(draggingId, insertIdx);
            case PROMOTE_TO_TOP -> {
                changed = model.promoteFromFolder(dragSourceFolderId, draggingId, insertIdx);
                if (changed) {
                    animRects.put(draggingId, new float[]{dropLocalX, dropLocalY, dragW, dragH});
                    if (model.findEntry(dragSourceFolderId) == null) {
                        closeFolder();
                    }
                }
            }
            case REORDER_IN_FOLDER -> changed = model.reorderInFolder(targetId, draggingId, insertIdx);
            case DOCK_INTO_FOLDER -> {
                changed = model.dockIntoFolder(draggingId, dragSourceFolderId, targetId);
                if (changed && dragSourceFolderId != null && model.findEntry(dragSourceFolderId) == null) {
                    closeFolder();
                }
            }
            case MERGE_INTO_TOOL -> {
                String newFolderId = model.mergeIntoFolder(draggingId, dragSourceFolderId, targetId);
                changed = newFolderId != null;
                if (changed) {
                    float[] targetRect = animRects.get(targetId);
                    if (targetRect != null) {
                        animRects.put(newFolderId, targetRect.clone());
                    }
                    if (dragSourceFolderId != null && model.findEntry(dragSourceFolderId) == null) {
                        closeFolder();
                    }
                    openFolder(newFolderId);
                }
            }
            default -> { }
        }

        if (changed) {
            if (dragSourceFolderId == null && mode == DropMode.REORDER_TOP) {
                animRects.put(draggingId, new float[]{dropLocalX, dropLocalY, dragW, dragH});
            }
            saveWorkspaceLayout.run();
        }
    }

    private void drawContextMenu(
        EditorWorkspaceLayout workspaceLayout,
        ToolsetGridModel model,
        EditorState st,
        BiConsumer<ToolItem, EditorState> executeTool,
        Runnable saveWorkspaceLayout
    ) {
        if (!ImGui.beginPopup(CTX_POPUP_ID)) return;

        Entry entry = ctxEntryId != null ? model.findEntry(ctxEntryId) : null;
        if (ctxFolderId != null && ctxItemId != null) {
            ToolItem child = LeftToolCatalog.find(ctxItemId);
            if (child != null) {
                if (ImGui.menuItem(tr("gui.toolset.promote"))) {
                    int fIdx = model.indexOfEntry(ctxFolderId);
                    model.promoteFromFolder(ctxFolderId, child.id(), Math.max(0, fIdx));
                    if (model.findEntry(ctxFolderId) == null) closeFolder();
                    saveWorkspaceLayout.run();
                }
                boolean pinned = workspaceLayout.hasShortcut(child.id());
                if (ImGui.menuItem(tr(pinned ? "gui.layout.unpin" : "gui.layout.pin"))) {
                    workspaceLayout.toggleShortcut(
                        new ShortcutItem("tool:" + child.id(), tr(child.labelKey()), ShortcutKind.TOOL, child.id()));
                    saveWorkspaceLayout.run();
                }
                ImGui.separator();
                ImGui.textDisabled(txt(child.commandHint()));
            }
        } else if (entry != null && entry.kind() == EntryKind.TOOL) {
            ToolItem item = LeftToolCatalog.find(entry.id());
            if (item != null) {
                boolean pinned = workspaceLayout.hasShortcut(item.id());
                if (ImGui.menuItem(tr(pinned ? "gui.layout.unpin" : "gui.layout.pin"))) {
                    workspaceLayout.toggleShortcut(
                        new ShortcutItem("tool:" + item.id(), tr(item.labelKey()), ShortcutKind.TOOL, item.id()));
                    saveWorkspaceLayout.run();
                }
                if (ImGui.beginMenu(tr("gui.toolset.move_to_folder"))) {
                    for (Entry f : model.entries()) {
                        if (f.kind() != EntryKind.FOLDER) continue;
                        if (ImGui.menuItem(folderDisplayName(f) + "##mv_" + f.id())) {
                            model.dockIntoFolder(item.id(), null, f.id());
                            saveWorkspaceLayout.run();
                        }
                    }
                    ImGui.endMenu();
                }
                ImGui.separator();
                ImGui.textDisabled(txt(item.commandHint()));
            }
        } else if (entry != null && entry.kind() == EntryKind.FOLDER) {
            drawRenameMenu(model, entry, saveWorkspaceLayout);
            if (ImGui.menuItem(tr("gui.toolset.activate_last"))) {
                activatePreferredFolderItem(model, entry, st, executeTool, saveWorkspaceLayout);
            }
            if (ImGui.menuItem(tr("gui.toolset.ungroup"))) {
                model.ungroupFolder(entry.id());
                if (Objects.equals(openFolderId, entry.id())) closeFolder();
                saveWorkspaceLayout.run();
            }
        }

        ImGui.separator();
        if (ImGui.menuItem(tr("gui.toolset.reset"))) {
            model.resetDefaults();
            closeFolder();
            animRects.clear();
            childAnimRects.clear();
            saveWorkspaceLayout.run();
        }
        ImGui.endPopup();
    }

    private void drawRenameMenu(ToolsetGridModel model, Entry folder, Runnable saveWorkspaceLayout) {
        if (!ImGui.beginMenu(tr("gui.toolset.rename"))) return;
        String current = folderDisplayName(folder);
        if (ImGui.isWindowAppearing() || folderNameInput == null) {
            folderNameInput = new ImString(current, Math.max(256, current.length() * 4 + 1));
            ImGui.setKeyboardFocusHere();
        }
        ImGui.setNextItemWidth(155f);
        boolean enter = ImGui.inputText("##folder_name", folderNameInput,
            ImGuiInputTextFlags.AutoSelectAll | ImGuiInputTextFlags.EnterReturnsTrue);
        ImGui.sameLine();
        boolean apply = iconTile("##apply_folder_name", GuiIconResources.icon16("check"), 18f,
            tr("gui.common.apply"), null, false);
        if (enter || apply) {
            String name = folderNameInput.get().strip();
            if (!name.equals(current) && model.renameFolder(folder.id(), name)) saveWorkspaceLayout.run();
            ImGui.closeCurrentPopup();
        }
        ImGui.endMenu();
    }

    private static void drawToolEntry(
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
        float rounding = listMode ? 3.5f : 5.0f;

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
                : (hovered ? EditorStyle.Token.ACCENT : EditorStyle.Token.BORDER)
        );

        dl.addRectFilled(sx, sy, sx + sw, sy + sh, ImGuiThemeBridge.abgr(fill), rounding);
        dl.addRect(sx, sy, sx + sw, sy + sh,
            ImGuiThemeBridge.abgr(border), rounding, 0, (active || mergeTarget || dragged) ? 1.5f : 1.0f);

        long iconGl = ImGuiWidgets.iconGlId(GuiIconResources.icon16(item.iconName()));
        int tint = active ? 0xFFFFFFFF : EditorStyle.get(EditorStyle.Token.TEXT);
        if (locked) tint = withAlpha(EditorStyle.get(EditorStyle.Token.TEXT_MUTED), 0x88);

        if (listMode) {
            if (iconGl > 0L) {
                float isz = Math.min(13f, sh - 4f);
                float iy = sy + (float) Math.floor((sh - isz) * 0.5f);
                dl.addImage(iconGl, sx + 4f, iy, sx + 4f + isz, iy + isz, 0f, 0f, 1f, 1f, ImGuiThemeBridge.abgr(tint));
            }
            float textX = sx + 19f;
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
            if (iconGl > 0L) {
                float isz = Math.min(16f, Math.max(11f, Math.min(sw, sh) * 0.62f)) * scale;
                float ix = Math.round(sx + (sw - isz) * 0.5f);
                float iy = Math.round(sy + (sh - isz) * 0.5f);
                dl.addImage(iconGl, ix, iy, ix + isz, iy + isz, 0f, 0f, 1f, 1f, ImGuiThemeBridge.abgr(tint));
            }
            if (active && !locked) {
                float pillW = Math.min(11f, sw * 0.36f);
                float px0 = sx + (sw - pillW) * 0.5f;
                dl.addRectFilled(px0, sy + sh - 2.6f, px0 + pillW, sy + sh - 1.0f,
                    ImGuiThemeBridge.abgr(EditorStyle.get(EditorStyle.Token.ACCENT)), 1.0f);
            }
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

    private static void drawFolderEntry(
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
        float rounding = listMode ? 3.5f : 5.5f;

        boolean anyActive = isAnyFolderChildActive(folder, st);
        int fill = EditorStyle.get(
            (anyActive || isOpen) ? EditorStyle.Token.CHIP_ARMED
                : (hovered ? EditorStyle.Token.BUTTON_HOVERED : EditorStyle.Token.SECTION_BG)
        );
        int border = EditorStyle.get(
            (isOpen || dockTarget || anyActive) ? EditorStyle.Token.ACCENT
                : (hovered ? EditorStyle.Token.ACCENT : EditorStyle.Token.BORDER)
        );

        dl.addRectFilled(sx, sy, sx + sw, sy + sh, ImGuiThemeBridge.abgr(fill), rounding);
        dl.addRect(sx, sy, sx + sw, sy + sh,
            ImGuiThemeBridge.abgr(border), rounding, 0, (isOpen || dockTarget || anyActive) ? 1.5f : 1.0f);

        List<String> previewIds = buildFolderPreviewIds(folder, st);
        if (listMode) {
            drawMini2x2Mosaic(dl, sx + 3f, sy + 2f, sh - 4f, previewIds, st);
            float textX = sx + sh + 2f;
            float ty = sy + (float) Math.floor((sh - ImGui.getTextLineHeight()) * 0.5f);
            int txtCol = (anyActive || isOpen) ? 0xFFFFFFFF : EditorStyle.get(EditorStyle.Token.TEXT);
            dl.pushClipRect(textX, sy + 1f, Math.max(textX + 4f, sx + sw - 10f), sy + sh - 1f, true);
            dl.addText(textX, ty, ImGuiThemeBridge.abgr(txtCol), folderDisplayName(folder));
            dl.popClipRect();
            String chev = isOpen ? "v" : ">";
            dl.addText(sx + sw - 9f, ty, ImGuiThemeBridge.abgr(EditorStyle.get(EditorStyle.Token.TEXT_MUTED)), chev);
        } else {
            float innerPad = Math.max(2.5f, Math.min(sw, sh) * 0.11f);
            float mosaicSz = Math.min(sw, sh) - innerPad * 2f;
            float mx0 = sx + (sw - mosaicSz) * 0.5f;
            float my0 = sy + (sh - mosaicSz) * 0.5f;
            drawMini2x2Mosaic(dl, mx0, my0, mosaicSz, previewIds, st);

            // Subtle folder indicator dot in bottom-right corner
            int dotCol = EditorStyle.get((anyActive || isOpen) ? EditorStyle.Token.ACCENT : EditorStyle.Token.TEXT_MUTED);
            dl.addCircleFilled(sx + sw - 3.5f, sy + sh - 3.5f, 1.5f, ImGuiThemeBridge.abgr(dotCol));
        }
    }

    private static void drawMini2x2Mosaic(
        ImDrawList dl,
        float x,
        float y,
        float size,
        List<String> previewIds,
        EditorState st
    ) {
        float subGap = Math.max(1.0f, size * 0.08f);
        float cell = (size - subGap) * 0.5f;
        int cellBg = ImGuiThemeBridge.abgr(withAlpha(EditorStyle.get(EditorStyle.Token.WINDOW_BG), 0x88));
        int cellActiveBg = ImGuiThemeBridge.abgr(withAlpha(EditorStyle.get(EditorStyle.Token.ACCENT), 0x55));

        int count = Math.min(4, previewIds.size());
        for (int i = 0; i < count; i++) {
            int c = i % 2;
            int r = i / 2;
            float cx = x + c * (cell + subGap);
            float cy = y + r * (cell + subGap);
            ToolItem ti = LeftToolCatalog.find(previewIds.get(i));
            if (ti == null) continue;
            boolean active = LeftToolCatalog.isItemActive(ti, st);
            dl.addRectFilled(cx, cy, cx + cell, cy + cell, active ? cellActiveBg : cellBg, 2.0f);
            long glId = ImGuiWidgets.iconGlId(GuiIconResources.icon16(ti.iconName()));
            if (glId > 0L) {
                float pad = Math.max(0.5f, cell * 0.08f);
                int tint = active ? 0xFFFFFFFF : EditorStyle.get(EditorStyle.Token.TEXT);
                dl.addImage(glId, cx + pad, cy + pad, cx + cell - pad, cy + cell - pad,
                    0f, 0f, 1f, 1f, ImGuiThemeBridge.abgr(tint));
            }
        }
    }

    private static void drawFolderDrawerContainer(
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
        float r = 5.5f;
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
            long ungroupGl = ImGuiWidgets.iconGlId(GuiIconResources.icon16("extend_both"));
            if (ungroupGl > 0L) {
                dl.addImage(ungroupGl, x + w - 30f, y + 2f, x + w - 20f, y + 12f,
                    0f, 0f, 1f, 1f, ImGuiThemeBridge.abgr(EditorStyle.get(EditorStyle.Token.TEXT_MUTED)));
            }
            long closeGl = ImGuiWidgets.iconGlId(GuiIconResources.icon16("close"));
            if (closeGl > 0L) {
                dl.addImage(closeGl, x + w - 15f, y + 2f, x + w - 5f, y + 12f,
                    0f, 0f, 1f, 1f, ImGuiThemeBridge.abgr(EditorStyle.get(EditorStyle.Token.TEXT_MUTED)));
            }
        }
    }

    private void drawFloatingDraggedTile(float mx, float my, boolean listMode, ToolsetGridModel model, EditorState st) {
        ImDrawList fg = ImGui.getForegroundDrawList();
        float fx = mx - grabOffX;
        float fy = my - grabOffY;
        if (draggingKind == EntryKind.TOOL) {
            ToolItem item = LeftToolCatalog.find(draggingId);
            if (item != null) {
                drawToolEntry(fg, fx, fy, dragW, dragH, 1.08f, listMode, item,
                    LeftToolCatalog.isItemActive(item, st), false, true, true, false);
            }
        } else {
            Entry folder = model.findEntry(draggingId);
            if (folder != null) {
                drawFolderEntry(fg, fx, fy, dragW, dragH, 1.08f, listMode, model, folder, st, true, false, false);
            }
        }
    }

    private static void drawDropPlaceholder(ImDrawList dl, float x, float y, float w, float h, float rounding) {
        int acc = EditorStyle.get(EditorStyle.Token.ACCENT);
        dl.addRectFilled(x, y, x + w, y + h, ImGuiThemeBridge.abgr(withAlpha(acc, 0x36)), rounding);
        dl.addRect(x, y, x + w, y + h, ImGuiThemeBridge.abgr(acc), rounding, 0, 1.4f);
    }

    private void ensureState() {
        if (animRects == null) animRects = new HashMap<>();
        if (childAnimRects == null) childAnimRects = new HashMap<>();
        if (tileScales == null) tileScales = new HashMap<>();
    }

    private float animateScale(String key, float target, float alpha) {
        float cur = tileScales.getOrDefault(key, 1.0f);
        float next = cur + (target - cur) * alpha;
        tileScales.put(key, next);
        return next;
    }

    private void startPress(String id, EntryKind kind, String srcFolderId, float mx, float my, float gx, float gy, float w, float h) {
        draggingId = id;
        draggingKind = kind;
        dragSourceFolderId = srcFolderId;
        dragThresholdCrossed = false;
        pressScreenX = mx;
        pressScreenY = my;
        grabOffX = Math.max(4f, Math.min(w - 4f, -gx));
        grabOffY = Math.max(4f, Math.min(h - 4f, -gy));
        dragW = w;
        dragH = h;
    }

    private void resetDrag() {
        draggingId = null;
        draggingKind = null;
        dragSourceFolderId = null;
        dragThresholdCrossed = false;
    }

    private void openContextMenu(String entryId, String folderId, String itemId) {
        ctxEntryId = entryId;
        ctxFolderId = folderId;
        ctxItemId = itemId;
        ImGui.openPopup(CTX_POPUP_ID);
    }

    private void activatePreferredFolderItem(
        ToolsetGridModel model,
        Entry folder,
        EditorState st,
        BiConsumer<ToolItem, EditorState> executeTool,
        Runnable saveWorkspaceLayout
    ) {
        String prefId = model.preferredItemForFolder(folder.id());
        ToolItem ti = LeftToolCatalog.find(prefId);
        if (ti == null) return;
        String reqNode = ClientPermissionStore.requiredNodeForTool(ti);
        if (!ClientPermissionStore.has(reqNode)) {
            ClientPermissionStore.notifyDenied(reqNode);
            return;
        }
        model.rememberLastUsed(folder.id(), ti.id());
        model.recordRecentTool(ti.id());
        saveWorkspaceLayout.run();
        executeTool.accept(ti, st);
        closeFolder();
    }

    private static Map<String, float[]> computeTopTargets(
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

    private static float[] computeTopPlaceholderRect(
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

    private static int computeTopInsertIndexWithDrawer(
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

    private static int computeGridInsertIndex(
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

    private static List<String> buildFolderPreviewIds(Entry folder, EditorState st) {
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

    private static boolean isAnyFolderChildActive(Entry folder, EditorState st) {
        for (String cid : folder.itemIds()) {
            ToolItem ti = LeftToolCatalog.find(cid);
            if (ti != null && LeftToolCatalog.isItemActive(ti, st)) return true;
        }
        return false;
    }

    private static String folderDisplayName(Entry folder) {
        if (folder.customLabel() != null && !folder.customLabel().isBlank()) {
            return folder.customLabel();
        }
        String key = (folder.labelKey() == null || folder.labelKey().isBlank())
            ? "gui.toolset.folder.custom" : folder.labelKey();
        return tr(key);
    }

    /** A tool's name with the key that takes it. */
    public static String toolTitle(ToolItem item) {
        return ImGuiWidgets.withKey(tr(item.labelKey()), BuildPaliKeybindingManager.get().hint(item.keyAction()));
    }

    private static String buildToolTooltipDetail(ToolItem item, boolean locked, String reqNode) {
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
            String lockNote = dev.buildpali.gui.platform.fabric.v1_21_1.client.util.GuiText.tr(
                "gui.permission.locked_hint", reqNode == null ? "" : reqNode).getString();
            if (!sb.isEmpty()) sb.append('\n');
            sb.append(lockNote);
        }
        return sb.toString();
    }

    private static boolean contains(float rx, float ry, float rw, float rh, float px, float py) {
        return px >= rx && px <= rx + rw && py >= ry && py <= ry + rh;
    }

    private static boolean containsCenter(float[] r, float px, float py, float ratio) {
        float cx = r[0] + r[2] * 0.5f;
        float cy = r[1] + r[3] * 0.5f;
        float hw = r[2] * ratio * 0.5f;
        float hh = r[3] * ratio * 0.5f;
        return Math.abs(px - cx) <= hw && Math.abs(py - cy) <= hh;
    }

    private static int withAlpha(int argb, int alphaByte) {
        return (argb & 0x00FFFFFF) | ((alphaByte & 0xFF) << 24);
    }
}
