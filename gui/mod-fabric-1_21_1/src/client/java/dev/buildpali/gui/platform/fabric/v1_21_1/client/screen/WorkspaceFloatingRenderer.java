package dev.buildpali.gui.platform.fabric.v1_21_1.client.screen;

import dev.buildpali.gui.platform.fabric.v1_21_1.client.imgui.EditorWorkspaceLayout;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.imgui.EditorWorkspaceLayout.BlockId;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.imgui.EditorWorkspaceLayout.Slot;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.imgui.ImGuiFit;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.imgui.ImGuiLayoutState;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.imgui.panels.ImGuiLayoutBoard;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.imgui.panels.ImGuiWidgets;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.EditorState;
import imgui.ImGui;
import imgui.ImVec2;
import imgui.flag.ImGuiCond;
import imgui.flag.ImGuiWindowFlags;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;

import static dev.buildpali.gui.platform.fabric.v1_21_1.client.imgui.panels.ImGuiWidgets.tr;

/**
 * Renders floating workspace blocks and the minimize/restore strip shown when both docks are collapsed.
 */
final class WorkspaceFloatingRenderer {

    private boolean boundsDirty;

    interface Host {
        void renderBlock(BlockId id, float availW, boolean horizontal, EditorState st);
        void saveWorkspaceLayout();
    }

    void draw(EditorState st, int width, int height, boolean editing, boolean bothCollapsed,
              EditorWorkspaceLayout workspaceLayout, ImGuiLayoutBoard layoutBoard,
              Set<BlockId> minimizedFloating, List<ImGuiLayoutState.Rect> floatingBlockRects, Host host) {
        boolean down = ImGui.isMouseDown(0);
        if (!bothCollapsed && !minimizedFloating.isEmpty()) {
            minimizedFloating.clear();
        }
        if (bothCollapsed && !minimizedFloating.isEmpty() && !editing) {
            float rx = 12f;
            float ry = Math.max(40f, height - 56f);
            ImGui.setNextWindowPos(rx, ry, ImGuiCond.Always);
            int barFlags = ImGuiWindowFlags.NoTitleBar | ImGuiWindowFlags.NoResize | ImGuiWindowFlags.NoMove
                | ImGuiWindowFlags.NoCollapse | ImGuiWindowFlags.AlwaysAutoResize | ImGuiWindowFlags.NoSavedSettings;
            if (ImGui.begin("##BPMinimizedFloating", barFlags)) {
                int i = 0;
                for (BlockId minId : new ArrayList<>(minimizedFloating)) {
                    if (i++ > 0) ImGui.sameLine();
                    if (ImGuiWidgets.secondaryButton(tr(minId.langKey) + "##restore_min_" + minId.name())) {
                        minimizedFloating.remove(minId);
                    }
                }
            }
            ImGuiFit.end();
        }
        for (var block : workspaceLayout.blocksIn(Slot.FLOATING)) {
            var id = block.id();
            if (bothCollapsed && !editing && minimizedFloating.contains(id)) continue;
            var bounds = workspaceLayout.floatingPlacement(id).bounds(width, height);
            int cond = editing || !down ? ImGuiCond.Always : ImGuiCond.Appearing;
            ImGui.setNextWindowPos(bounds.x(), bounds.y(), cond);
            ImGui.setNextWindowSize(bounds.width(), bounds.height(), cond);
            ImGui.setNextWindowSizeConstraints(Math.min(65, width), Math.min(38, height), width, height);
            if (ImGui.begin(tr(id.langKey) + "###floating_" + id.name(), ImGuiWindowFlags.NoCollapse
                    | ImGuiWindowFlags.NoSavedSettings)) {
                ImVec2 pos = ImGui.getWindowPos(), size = ImGui.getWindowSize();
                var actual = new ImGuiLayoutState.Rect(Math.round(pos.x), Math.round(pos.y),
                    Math.round(size.x), Math.round(size.y));
                floatingBlockRects.add(actual);
                if (bothCollapsed && !editing) {
                    if (ImGuiWidgets.secondaryButton("_##min_" + id.name())) {
                        minimizedFloating.add(id);
                    }
                }
                host.renderBlock(id, Math.max(30f, ImGui.getContentRegionAvail().x), false, st);
                if (editing && layoutBoard != null) layoutBoard.recordFloatingBounds(id, actual);
                if (!editing && down && ImGui.isWindowFocused() && !actual.equals(bounds)) {
                    workspaceLayout.setFloatingBounds(id, pos.x, pos.y, size.x, size.y, width, height);
                    boundsDirty = true;
                }
            }
            ImGuiFit.end();
        }
        if (!down && boundsDirty) {
            boundsDirty = false;
            host.saveWorkspaceLayout();
        }
    }
}
