package dev.buildpali.gui.platform.fabric.v1_21_1.client.screen;

import dev.buildpali.gui.platform.fabric.v1_21_1.client.config.EditorConfigPersistenceManager;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.imgui.EditorWorkspaceLayout;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.imgui.EditorWorkspaceLayout.BlockId;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.imgui.EditorWorkspaceLayout.BlockPlacement;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.imgui.EditorWorkspaceLayout.Slot;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.imgui.ImGuiFit;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.imgui.ImGuiLayoutState;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.imgui.ImGuiThemeBridge;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.imgui.panels.ImGuiLayoutBoard;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.imgui.panels.ImGuiOverlayPanels;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.imgui.panels.ImGuiRightPanels;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.imgui.panels.ImGuiWidgets;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.input.ViewportRaycastManager;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.ClientPermissionStore;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.dock.PanelIcons;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.EditorState;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.ui.EditorStyle;
import imgui.ImGui;
import imgui.flag.ImGuiCol;
import imgui.flag.ImGuiCond;
import imgui.flag.ImGuiStyleVar;
import imgui.flag.ImGuiWindowFlags;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.BlockPos;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static dev.buildpali.gui.platform.fabric.v1_21_1.client.imgui.panels.ImGuiWidgets.iconTileWithEdge;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.imgui.panels.ImGuiWidgets.panelHeaderBar;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.imgui.panels.ImGuiWidgets.tr;

/**
 * Owns the activity rails, left/right dock containers, top context bar, active right-group/panel selection, and pin state.
 */
final class EditorActivityDockController {

    interface Host {
        boolean isLeftCollapsed();
        void setLeftCollapsed(boolean collapsed);
        boolean isRightCollapsed();
        void setRightCollapsed(boolean collapsed);
        boolean isTextInputActive();
        boolean openScreen(String screenId);
        boolean invokeAction(String actionId);
        void openPaletteWithCommand(String cmd);
        void renderBlock(BlockId id, float availW, boolean horizontal, EditorState st);
        void drawDockBlocks(Slot slot, float availW, boolean leadingSeparator, EditorState st);
        void saveWorkspaceLayout();
        EditorWorkspaceLayout workspaceLayout();
        ImGuiRightPanels rightPanels();
        ImGuiOverlayPanels overlayPanels();
        ImGuiLayoutBoard layoutBoard();
        Set<String> visibleControlIds();
        Map<String, String> controlTexts();
    }

    private EditorScreenId.RightGroup activeRightGroup = EditorScreenId.RightGroup.WORLD_JOBS;
    private EditorScreenId activeRightPanel = EditorScreenId.WORLD;
    /** The selection the inspector turned to last, and the block clicked last. */
    private BlockPos followed1, followed2, clickedBlock;
    /** The section shown at the top of the left dock; null when none is. */
    private EditorScreenId dockSection;

    EditorScreenId.RightGroup activeRightGroup() { return activeRightGroup; }
    void setActiveRightGroup(EditorScreenId.RightGroup group) { this.activeRightGroup = group; }

    EditorScreenId activeRightPanel() { return activeRightPanel; }
    void setActiveRightPanel(EditorScreenId panel) { this.activeRightPanel = panel; }

    void setDockSection(EditorScreenId section) { this.dockSection = section; }

    void drawTopContextBar(ImGuiLayoutState.Rect r, EditorState st, Host host) {
        List<BlockPlacement> topBlocks = host.workspaceLayout().blocksIn(Slot.TOP_CONTEXT_BAR);
        if (topBlocks.isEmpty()) return;
        ImGui.setNextWindowPos(r.x(), r.y(), ImGuiCond.Always);
        ImGui.setNextWindowSize(r.width(), r.height(), ImGuiCond.Always);
        int flags = ImGuiWindowFlags.NoTitleBar | ImGuiWindowFlags.NoResize | ImGuiWindowFlags.NoMove
            | ImGuiWindowFlags.NoCollapse | ImGuiWindowFlags.NoScrollbar | ImGuiWindowFlags.NoSavedSettings;
        ImGui.pushStyleColor(ImGuiCol.WindowBg, ImGuiThemeBridge.abgr(EditorStyle.get(EditorStyle.Token.TOOLBAR_BG)));
        ImGui.pushStyleVar(ImGuiStyleVar.WindowPadding, 6f, 3f);
        if (ImGui.begin("##BPTopContextBar", flags)) {
            for (int i = 0; i < topBlocks.size(); i++) {
                if (i > 0) ImGui.sameLine(0, 8f);
                host.renderBlock(topBlocks.get(i).id(), Math.max(120f, r.width() - 16f), true, st);
            }
        }
        ImGuiFit.end();
        ImGui.popStyleVar();
        ImGui.popStyleColor();
    }

    /** What the panels do when the tool or the selection changed, whatever parts of the editor the window has room for. */
    void followState(EditorState st, Host host) {
        // a block tool taken up from anywhere (a key, the palette, the bar) leaves the entity workspace
        if (st.entityWorkspace && st.activeTool != null && !st.activeTool.isBlank()) st.setEntityWorkspace(false);
        if (st.hasSelection && st.selectionPos1 != null && st.selectionPos2 != null
            && !(st.selectionPos1.equals(followed1) && st.selectionPos2.equals(followed2))) {
            followed1 = st.selectionPos1;
            followed2 = st.selectionPos2;
            followPick(EditorScreenId.REGION_INFO, host);
        }
    }

    void drawLeftActivityRail(ImGuiLayoutState.Rect r, Host host) {
        ImGui.setNextWindowPos(r.x(), r.y(), ImGuiCond.Always);
        ImGui.setNextWindowSize(r.width(), r.height(), ImGuiCond.Always);
        int flags = ImGuiWindowFlags.NoTitleBar | ImGuiWindowFlags.NoResize | ImGuiWindowFlags.NoMove
            | ImGuiWindowFlags.NoCollapse | ImGuiWindowFlags.NoScrollbar | ImGuiWindowFlags.NoSavedSettings;
        ImGui.pushStyleColor(ImGuiCol.WindowBg, ImGuiThemeBridge.abgr(EditorStyle.get(EditorStyle.Token.ACTIVITY_BAR)));
        ImGui.pushStyleVar(ImGuiStyleVar.WindowPadding, 2f, 3f);
        if (ImGui.begin("##BPLeftRail", flags)) {
            EditorState st = EditorState.get();
            boolean entities = st.entityWorkspace;
            if (iconTileWithEdge("##lr_tools", GuiIconResources.icon16("tools"), 18f,
                tr("gui.activity.tools"), null, !host.isLeftCollapsed() && !entities, 1)) toggleWorkspace(false, host);
            if (iconTileWithEdge("##lr_entities", GuiIconResources.icon16("armor_stand"), 18f,
                tr("gui.panel.entity.title"), null, !host.isLeftCollapsed() && entities, 1)) toggleWorkspace(true, host);
        }
        ImGuiFit.end();
        ImGui.popStyleVar();
        ImGui.popStyleColor();
    }

    /** A left bar icon: opens its workspace, or puts the dock away when that one is open. */
    private void toggleWorkspace(boolean entities, Host host) {
        boolean showing = !host.isLeftCollapsed() && EditorState.get().entityWorkspace == entities;
        if (!showing) EditorState.get().setEntityWorkspace(entities);
        host.setLeftCollapsed(showing);
    }

    void drawRightActivityRail(ImGuiLayoutState.Rect r, Host host) {
        ImGui.setNextWindowPos(r.x(), r.y(), ImGuiCond.Always);
        ImGui.setNextWindowSize(r.width(), r.height(), ImGuiCond.Always);
        int flags = ImGuiWindowFlags.NoTitleBar | ImGuiWindowFlags.NoResize | ImGuiWindowFlags.NoMove
            | ImGuiWindowFlags.NoCollapse | ImGuiWindowFlags.NoScrollbar | ImGuiWindowFlags.NoSavedSettings;
        ImGui.pushStyleColor(ImGuiCol.WindowBg, ImGuiThemeBridge.abgr(EditorStyle.get(EditorStyle.Token.ACTIVITY_BAR)));
        ImGui.pushStyleVar(ImGuiStyleVar.WindowPadding, 2f, 3f);
        if (ImGui.begin("##BPRightRail", flags)) {
            for (EditorScreenId.RightGroup group : EditorScreenId.RightGroup.values()) {
                boolean selected = activityPanelVisible(host) && group == activeRightGroup;
                if (iconTileWithEdge("##rr_" + group.name(),
                    GuiIconResources.icon16(PanelIcons.forRightGroup(group)), 18f,
                    tr(group.langKey), null, selected, 0)) {
                    if (selected) {
                        hideActivityPanel(host);
                        continue;
                    }
                    activeRightGroup = group;
                    List<EditorScreenId> panels = EditorScreenId.byRightGroup(group);
                    if (!panels.isEmpty()) activeRightPanel = lastPanelOf(group, panels);
                    revealActivityPanel(host);
                }
            }
        }
        ImGuiFit.end();
        ImGui.popStyleVar();
        ImGui.popStyleColor();
    }

    void drawLeftDock(ImGuiLayoutState.Rect r, EditorState st, Host host) {
        ImGui.setNextWindowPos(r.x(), r.y(), ImGuiCond.Always);
        ImGui.setNextWindowSize(r.width(), r.height(), ImGuiCond.Always);
        int flags = ImGuiWindowFlags.NoTitleBar | ImGuiWindowFlags.NoResize | ImGuiWindowFlags.NoMove
            | ImGuiWindowFlags.NoCollapse | ImGuiWindowFlags.NoSavedSettings;
        if (ImGui.begin("##BPLeftDock", flags | ImGuiWindowFlags.NoBringToFrontOnFocus)) {
            panelHeaderBar(tr(st.entityWorkspace ? "gui.panel.entity.title" : "gui.activity.tools"),
                null,
                () -> host.setLeftCollapsed(true));
            if (st.entityWorkspace) {
                host.visibleControlIds().add("workspace.entities");
                host.rightPanels().entities.drawWorkspace(st, host::openScreen);
                ImGuiFit.end();
                return;
            }
            if (dockSection != null) {
                host.visibleControlIds().add("section." + dockSection.id);
                panelHeaderBar(tr(dockSection.langKey), null, () -> dockSection = null);
                host.overlayPanels().drawReplaceSection(st, () -> { });
                ImGui.separator();
            }
            List<BlockPlacement> leftBlocks = host.workspaceLayout().blocksIn(Slot.LEFT_DOCK);
            if (leftBlocks.isEmpty()) {
                ImGuiWidgets.paragraph(tr("gui.layout.empty_left"));
            } else {
                host.drawDockBlocks(Slot.LEFT_DOCK, Math.max(60f, ImGui.getContentRegionAvail().x), false, st);
            }
        }
        ImGuiFit.end();
    }

    void drawRightDock(ImGuiLayoutState.Rect r, EditorState st, Host host) {
        ImGui.setNextWindowPos(r.x(), r.y(), ImGuiCond.Always);
        ImGui.setNextWindowSize(r.width(), r.height(), ImGuiCond.Always);
        int flags = ImGuiWindowFlags.NoTitleBar | ImGuiWindowFlags.NoResize | ImGuiWindowFlags.NoMove
            | ImGuiWindowFlags.NoCollapse | ImGuiWindowFlags.NoSavedSettings;
        if (ImGui.begin("##BPRightDock", flags | ImGuiWindowFlags.NoBringToFrontOnFocus)) {
            boolean inspector = activeRightGroup == EditorScreenId.RightGroup.INSPECTOR;
            String title = rightDockTitle(r.width());
            host.controlTexts().put("dock.right.title", title);
            panelHeaderBar(title,
                inspector ? st.inspectorPinned : null,
                inspector ? () -> togglePin(st) : null,
                () -> host.setRightCollapsed(true));

            List<BlockPlacement> rightBlocks = host.workspaceLayout().blocksIn(Slot.RIGHT_DOCK);
            if (!rightBlocks.isEmpty()) {
                host.drawDockBlocks(Slot.RIGHT_DOCK, Math.max(60f, ImGui.getContentRegionAvail().x), true, st);
            }
        }
        ImGuiFit.end();
    }

    boolean activityPanelVisible(Host host) {
        return blockVisible(BlockId.ACTIVITY_PANEL, host);
    }

    boolean blockVisible(BlockId block, Host host) {
        var placement = host.workspaceLayout().placementOf(block);
        return placement != null && placement.visible() && switch (placement.slot()) {
            case LEFT_DOCK -> !host.isLeftCollapsed();
            case RIGHT_DOCK -> !host.isRightCollapsed();
            default -> true;
        };
    }

    /** The panel of the activity that was open last, if it may still be opened; else the first that may. */
    private static EditorScreenId lastPanelOf(EditorScreenId.RightGroup group, List<EditorScreenId> panels) {
        List<String> last = List.of(EditorState.get().lastRightPanels.split(","));
        EditorScreenId first = null;
        for (EditorScreenId panel : panels) {
            if (!ClientPermissionStore.has(ClientPermissionStore.requiredNodeForScreen(panel))) continue;
            if (last.contains(panel.id)) return panel;
            if (first == null) first = panel;
        }
        return first == null ? panels.get(0) : first;
    }

    void followPick(EditorScreenId panel, Host host) {
        if (EditorState.get().inspectorPinned || host.isTextInputActive()
            || !ClientPermissionStore.has(ClientPermissionStore.requiredNodeForScreen(panel))) return;
        if (activeRightGroup == EditorScreenId.RightGroup.INSPECTOR) activeRightPanel = panel;
        rememberPanel(panel);
    }

    void togglePin(EditorState st) {
        st.inspectorPinned = !st.inspectorPinned;
        BlockHitResult hit = ViewportRaycastManager.getCurrentHit();
        st.inspectorBlock = !st.inspectorPinned || activeRightPanel != EditorScreenId.TARGET ? null
            : clickedBlock != null ? clickedBlock
            : hit != null && hit.getType() == HitResult.Type.BLOCK ? hit.getBlockPos() : null;
    }

    void pickBlock(BlockPos at, Host host) {
        clickedBlock = at;
        if (!EditorState.get().inspectorPinned) {
            EditorState.get().inspectorBlock = at;
        }
        followPick(EditorScreenId.TARGET, host);
    }

    private void rememberPanel(EditorScreenId panel) {
        if (panel.rightGroup == null) return;
        List<String> kept = new ArrayList<>();
        for (String id : EditorState.get().lastRightPanels.split(",")) {
            EditorScreenId other = EditorScreenId.find(id);
            if (other != null && other.rightGroup != panel.rightGroup) kept.add(other.id);
        }
        kept.add(panel.id);
        String now = String.join(",", kept);
        if (now.equals(EditorState.get().lastRightPanels)) return;
        EditorState.get().lastRightPanels = now;
        EditorConfigPersistenceManager.autoSaveSettings();
    }

    private void hideActivityPanel(Host host) {
        switch (host.workspaceLayout().placementOf(BlockId.ACTIVITY_PANEL).slot()) {
            case RIGHT_DOCK -> host.setRightCollapsed(true);
            case LEFT_DOCK -> host.setLeftCollapsed(true);
            default -> {
                host.workspaceLayout().setVisible(BlockId.ACTIVITY_PANEL, false);
                host.saveWorkspaceLayout();
            }
        }
    }

    private String rightDockTitle(float width) {
        String panel = tr(activeRightPanel.langKey), group = tr(activeRightGroup.langKey);
        String both = group + " / " + panel;
        return group.equals(panel) || ImGui.calcTextSize(both).x > width - 24f ? panel : both;
    }

    void revealActivityPanel(Host host) {
        rememberPanel(activeRightPanel);
        BlockId detached = BlockId.forPanel(activeRightPanel);
        EditorWorkspaceLayout workspaceLayout = host.workspaceLayout();
        BlockId target = detached != null && workspaceLayout.placementOf(detached) != null ? detached : BlockId.ACTIVITY_PANEL;
        var placement = workspaceLayout.placementOf(target);
        if (!placement.visible()) {
            workspaceLayout.setVisible(target, true);
            host.saveWorkspaceLayout();
        }
        if (placement.slot() == Slot.RIGHT_DOCK) host.setRightCollapsed(false);
        if (placement.slot() == Slot.LEFT_DOCK) host.setLeftCollapsed(false);
    }

    void drawActivityPanel(EditorState st, boolean horizontal, Host host) {
        if (horizontal) {
            if (ImGuiWidgets.smallButton(tr(activeRightPanel.langKey))) ImGui.openPopup("##activity_details");
            if (!ImGuiFit.beginPopup("##activity_details")) return;
        }
        host.rightPanels().drawPinnedQuickBar(st);
        ImGui.separator();

        List<EditorScreenId> groupPanels = EditorScreenId.byRightGroup(activeRightGroup);
        // an activity with one panel needs no tabs: the dock's title already names it
        for (int i = 0; groupPanels.size() > 1 && i < groupPanels.size(); i++) {
            EditorScreenId p = groupPanels.get(i);
            if (i > 0) ImGui.sameLine(0, 4f);
            boolean sel = p == activeRightPanel;
            String reqNode = ClientPermissionStore.requiredNodeForScreen(p);
            boolean locked = !ClientPermissionStore.has(reqNode);
            if (ImGuiWidgets.textTab(tr(p.langKey) + "##rp_" + p.id, sel, locked, reqNode)) {
                if (locked) ClientPermissionStore.notifyDenied(reqNode);
                else { activeRightPanel = p; revealActivityPanel(host); }
            }
        }

        if (groupPanels.size() > 1) ImGui.dummy(0f, 2f);

        BlockId body = BlockId.forPanel(activeRightPanel);
        if (body != null && host.workspaceLayout().placementOf(body) == null) {
            ImGui.beginGroup();
            drawPanelComponent(activeRightPanel, st, host);
            ImGui.endGroup();
            ImGuiLayoutBoard layoutBoard = host.layoutBoard();
            if (layoutBoard != null && host.overlayPanels().editingWorkspace) layoutBoard.recordBlock(body);
        }
        if (horizontal) ImGuiFit.endPopup();
    }

    void drawPanelComponent(EditorScreenId panel, EditorState st, Host host) {
        String permission = ClientPermissionStore.requiredNodeForScreen(panel);
        if (ClientPermissionStore.has(permission)) {
            host.rightPanels().drawPanelBody(panel, st, host.visibleControlIds(),
                host::openScreen, host::invokeAction, host::openPaletteWithCommand);
        } else {
            ImGuiWidgets.note(ClientPermissionStore.lockedText("gui.permission.locked_panel", permission));
        }
    }
}
