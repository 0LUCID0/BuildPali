package dev.buildpali.gui.platform.fabric.v1_21_1.client.screen;

import dev.buildpali.gui.platform.fabric.v1_21_1.client.imgui.EditorWorkspaceLayout;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.imgui.EditorWorkspaceLayout.BlockId;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.imgui.EditorWorkspaceLayout.BlockPlacement;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.imgui.EditorWorkspaceLayout.Slot;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.imgui.ImGuiFit;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.imgui.ImGuiSceneFramebuffer;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.imgui.ImGuiThemeBridge;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.imgui.WorkspaceLayoutHistory;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.imgui.panels.ImGuiLayoutBoard;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.imgui.panels.ImGuiOverlayPanels;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.imgui.panels.ImGuiWidgets;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.ui.EditorStyle;
import imgui.ImGui;
import imgui.flag.ImGuiWindowFlags;

import java.util.ArrayList;
import java.util.List;

import static dev.buildpali.gui.platform.fabric.v1_21_1.client.imgui.panels.ImGuiWidgets.tr;

/**
 * Renders a side dock's workspace blocks across up to three vertical split panes and optional tab stacks.
 */
final class WorkspaceDockRenderer {

    @FunctionalInterface
    interface BlockRenderer {
        void render(BlockId id, float availW);
    }

    private WorkspaceDockRenderer() {}

    static void drawDockBlocks(EditorWorkspaceLayout layout, Slot slot, float availW,
                               boolean leadingSeparator, BlockRenderer renderer, Runnable onSave) {
        int splits = layout.splitCount(slot);
        List<Integer> activeSplits = new ArrayList<>();
        for (int s = 0; s < splits; s++) {
            if (!layout.blocksIn(slot, s).isEmpty()) activeSplits.add(s);
        }
        if (activeSplits.size() <= 1) {
            int only = activeSplits.isEmpty() ? 0 : activeSplits.get(0);
            drawDockStacks(layout, slot, only, availW, leadingSeparator, renderer, onSave);
            return;
        }
        if (leadingSeparator) ImGui.separator();
        float availH = Math.max(80f, ImGui.getContentRegionAvail().y);
        float gap = ImGui.getStyle().getItemSpacingY();
        float paneH = Math.max(40f, (availH - gap * (activeSplits.size() - 1)) / activeSplits.size());
        for (int i = 0; i < activeSplits.size(); i++) {
            int splitIdx = activeSplits.get(i);
            if (ImGui.beginChild("##bp_dock_split_" + slot.name() + "_" + splitIdx, availW, paneH, true)) {
                float innerW = Math.max(60f, ImGui.getContentRegionAvail().x);
                drawDockStacks(layout, slot, splitIdx, innerW, false, renderer, onSave);
            }
            ImGuiFit.endChild();
        }
    }

    private static void drawDockStacks(EditorWorkspaceLayout layout, Slot slot, int split, float availW,
                                       boolean leadingSeparator, BlockRenderer renderer, Runnable onSave) {
        List<List<BlockPlacement>> stacks = layout.tabStacksIn(slot, split);
        for (int i = 0; i < stacks.size(); i++) {
            if (leadingSeparator || i > 0) ImGui.separator();
            List<BlockPlacement> stack = stacks.get(i);
            if (stack.size() == 1) {
                renderer.render(stack.get(0).id(), availW);
                continue;
            }
            String group = layout.tabGroupOf(stack.get(0).id());
            BlockId active = layout.activeTab(group);
            boolean found = false;
            for (BlockPlacement bp : stack) {
                if (bp.id() == active) { found = true; break; }
            }
            if (!found) active = stack.get(0).id();
            for (int t = 0; t < stack.size(); t++) {
                BlockId id = stack.get(t).id();
                if (t > 0) ImGui.sameLine();
                String label = tr(id.langKey) + "##docktab_" + group + "_" + id.name();
                if (id == active) {
                    if (ImGuiWidgets.primaryButton(label)) {
                        layout.setActiveTab(group, id);
                    }
                } else if (ImGuiWidgets.secondaryButton(label)) {
                    layout.setActiveTab(group, id);
                    active = id;
                    onSave.run();
                }
            }
            renderer.render(active, availW);
        }
    }

    static void drawWorkspaceEditor(int width, int height, ImGuiOverlayPanels overlayPanels,
                                    EditorWorkspaceLayout workspaceLayout, WorkspaceLayoutHistory history,
                                    ImGuiLayoutBoard layoutBoard, ImGuiSceneFramebuffer workspacePreview,
                                    Runnable onUndo, Runnable onRedo, Runnable onSave) {
        ImGui.getBackgroundDrawList().addRectFilled(0, 0, width, height,
            ImGuiThemeBridge.abgr(EditorStyle.get(EditorStyle.Token.WINDOW_BG) | 0xff000000));
        ImGui.setNextWindowPos(0, 0);
        ImGui.setNextWindowSize(width, height);
        if (ImGui.begin("##workspaceEditor", ImGuiWindowFlags.NoDecoration | ImGuiWindowFlags.NoSavedSettings
                | ImGuiWindowFlags.NoMove)) {
            if (ImGui.button(tr("gui.done"))) overlayPanels.editingWorkspace = false;
            ImGui.sameLine();
            ImGui.beginDisabled(!history.canUndo());
            if (ImGui.button(tr("gui.panel.actions.undo") + "##layout_undo")) onUndo.run();
            ImGui.endDisabled();
            ImGui.sameLine();
            ImGui.beginDisabled(!history.canRedo());
            if (ImGui.button(tr("gui.panel.actions.redo") + "##layout_redo")) onRedo.run();
            ImGui.endDisabled();
            ImGui.sameLine();
            if (ImGui.button(tr("gui.layout.components"))) ImGui.openPopup("##workspace_components");
            if (ImGuiFit.beginPopup("##workspace_components")) {
                for (BlockId parent : List.of(BlockId.SELECTION_ACTIONS, BlockId.GLOBAL_ACTIONS, BlockId.ACTIVITY_PANEL)) {
                    if (!ImGui.beginMenu(tr(parent.langKey))) continue;
                    for (BlockId unit : BlockId.values()) {
                        if (unit.parent != parent) continue;
                        boolean detached = workspaceLayout.placementOf(unit) != null;
                        if (ImGui.menuItem(tr(unit.langKey), "", detached)) {
                            if (detached) workspaceLayout.restoreToParent(unit);
                            else workspaceLayout.placeAt(unit, Slot.FLOATING, 0);
                            onSave.run();
                        }
                    }
                    ImGui.endMenu();
                }
                ImGuiFit.endPopup();
            }
            layoutBoard.draw(workspaceLayout, onSave, workspacePreview.textureId(),
                (float) workspacePreview.logicalWidth() / Math.max(1, workspacePreview.logicalHeight()));
        }
        ImGuiFit.end();
    }
}
