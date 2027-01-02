package dev.buildpali.gui.platform.fabric.v1_21_1.client.screen;

import net.minecraft.util.math.BlockPos;
import java.util.List;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.tool.LastToolEdit;
import dev.buildpali.gui.integration.GuiEditorPackets;
import dev.buildpali.gui.integration.SystemCommandHelper;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.autocomplete.BiomeAutocomplete;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.config.EditorConfigPersistenceManager;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.imgui.EditorWorkspaceLayout;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.imgui.EditorWorkspaceLayout.BlockId;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.imgui.EditorWorkspaceLayout.Slot;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.imgui.ImGuiThemeBridge;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.imgui.ImGuiWindowManager;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.imgui.panels.ImGuiEntityPanels;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.imgui.panels.ImGuiOverlayPanels;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.imgui.panels.ImGuiToolsetLauncher;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.ControlDensity;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.CurrentMaterial;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.EditorState;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.JobListStore;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.tool.BrushToolLogic;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.tool.QuickToolRegistry;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.ui.EditorStyle;

import java.util.ArrayList;
import java.util.Locale;

/**
 * Routes semantic editor action identifiers (from panels, toolbars, and tests) to state mutations and commands.
 */
final class EditorActionDispatcher {

    interface Host {
        void togglePin(EditorState st);
        void closeDockSection();
        boolean isLeftCollapsed();
        void setLeftCollapsed(boolean collapsed);
        boolean isRightCollapsed();
        void setRightCollapsed(boolean collapsed);
        void setSectionOpenAsPopup(boolean popup);
        void setSettingsCategory(String category);
        void saveWorkspaceLayout();
        EditorWorkspaceLayout workspaceLayout();
        ImGuiOverlayPanels overlayPanels();
        ImGuiWindowManager windowManager();
        ImGuiToolsetLauncher toolsetLauncher();
    }

    private EditorActionDispatcher() {}

    static boolean invoke(String actionId, Host host) {
        if (actionId == null || actionId.isBlank()) return false;
        EditorState st = EditorState.get();
        ImGuiOverlayPanels overlayPanels = host.overlayPanels();
        ImGuiWindowManager windowManager = host.windowManager();
        ImGuiToolsetLauncher toolsetLauncher = host.toolsetLauncher();
        EditorWorkspaceLayout workspaceLayout = host.workspaceLayout();

        if (actionId.startsWith("entity.kind.")) {
            ImGuiEntityPanels.toggleKind(st, actionId.substring("entity.kind.".length()));
            return true;
        }
        if ("inspector.pin".equals(actionId)) {
            host.togglePin(st);
            return true;
        }
        if ("section.close".equals(actionId)) {
            host.closeDockSection();
            return true;
        }
        if (overlayPanels.runAction(actionId)) return true;
        if (QuickToolRegistry.find(actionId) != null) {
            QuickToolRegistry.toggle(actionId, st);
            return true;
        }
        if ("header.toggle_left".equals(actionId)) {
            host.setLeftCollapsed(!host.isLeftCollapsed());
            return true;
        }
        if ("header.toggle_right".equals(actionId)) {
            host.setRightCollapsed(!host.isRightCollapsed());
            return true;
        }
        if ("settings.section_open.popup".equals(actionId)) {
            host.setSectionOpenAsPopup(true);
            st.sectionOpenAsPopup = true;
            return true;
        }
        if ("settings.section_open.dock".equals(actionId)) {
            host.setSectionOpenAsPopup(false);
            st.sectionOpenAsPopup = false;
            return true;
        }
        if (actionId.startsWith("layout.tool_options.")) {
            String rawSlot = actionId.substring("layout.tool_options.".length()).toUpperCase(Locale.ROOT);
            try {
                Slot slot = Slot.valueOf(rawSlot);
                workspaceLayout.setSlot(BlockId.TOOL_OPTIONS, slot);
                host.saveWorkspaceLayout();
                return true;
            } catch (IllegalArgumentException ignored) {
                return false;
            }
        }
        if (actionId.startsWith("panel.sel.mode.")) {
            String m = actionId.substring("panel.sel.mode.".length());
            QuickToolRegistry.rememberSelectionTool(switch (m) {
                case "magic" -> "magic_select";
                case "free" -> "freehand_select";
                case "lasso" -> "lasso_select";
                case "ruler" -> "ruler";
                default -> "region_select";
            });
            switch (m) {
                case "magic" -> st.activateMagicSelectTool();
                case "free" -> st.activateFreehandSelectTool();
                case "lasso" -> st.activateLassoTool();
                case "ruler" -> st.activateRulerTool();
                default -> st.activateBoxSelectTool();
            }
            return true;
        }
        if (actionId.startsWith("panel.shape.type.")) {
            String shape = actionId.substring("panel.shape.type.".length());
            st.shapePreviewType = shape;
            st.activateShapeTool(shape, CurrentMaterial.get(), st.shapePreviewRadius, st.shapePreviewHeight);
            return true;
        }
        if (actionId.startsWith("panel.line.mode.")) {
            String m = actionId.substring("panel.line.mode.".length());
            QuickToolRegistry.rememberLineMode(m);
            switch (m) {
                case "catenary" -> st.activateCatenaryTool();
                case "gradient" -> st.activateGradientTool();
                case "sweep" -> QuickToolRegistry.armBrush(st, "sweep");
                case "path" -> st.activatePathTool();
                case "slope" -> st.activateSlopeTool();
                default -> st.activateLineTool();
            }
            return true;
        }
        if ("panel.path.build".equals(actionId)) {
            if (!st.pathPoints.isEmpty()) {
                List<BlockPos> points = new ArrayList<>(st.pathPoints);
                LastToolEdit.run(() -> GuiEditorPackets.path(points, CurrentMaterial.get(), st.pathThickness, st.pathTension, st.pathOptions()));
            }
            return true;
        }
        if ("panel.world.mode.clent".equals(actionId)) {
            QuickToolRegistry.rememberBiomeClentMode(true);
            st.activateClentaminator(st.clentMode);
            return true;
        }
        if ("panel.world.mode.biome".equals(actionId)) {
            QuickToolRegistry.rememberBiomeClentMode(false);
            st.activateBiomeTool(st.biomeToolId, false);
            return true;
        }
        if (actionId.startsWith("panel.clent.mode.")) {
            st.clentMode = actionId.substring("panel.clent.mode.".length());
            st.activateClentaminator(st.clentMode);
            return true;
        }
        if ("biome.picker_open".equals(actionId)) {
            overlayPanels.setPickerModeBiome();
            windowManager.openPopup(EditorScreenId.PICKER);
            return true;
        }
        if (actionId.startsWith("picker.")
                && windowManager.activePopup() == EditorScreenId.PICKER
                && overlayPanels.isBiomePickerMode()) {
            String biomeId = actionId.substring("picker.".length());
            if (!BiomeAutocomplete.isBiomeKnown(biomeId)) {
                return false;
            }
            st.biomeToolId = biomeId;
            st.activateBiomeTool(biomeId, false);
            windowManager.closePopup();
            return true;
        }
        if ("feature.mode.paint".equals(actionId)) {
            st.brushType = "feature";
            BrushToolLogic.armBrushPaint(st);
            return true;
        }
        if (actionId.startsWith("settings.cat.")) {
            host.setSettingsCategory(actionId.substring("settings.cat.".length()));
            return true;
        }
        if ("settings.theme.preset.light".equals(actionId)) {
            EditorStyle.setPreset(EditorStyle.LIGHT);
            ImGuiThemeBridge.markDirty();
            EditorConfigPersistenceManager.autoSaveSettings();
            return true;
        }
        if ("catalog.gold_block".equals(actionId)) {
            CurrentMaterial.set("gold_block");
            return true;
        }
        if ("pattern.mode_int".equals(actionId)) {
            overlayPanels.pattern.toggleUnits();
            return true;
        }
        if ("pattern.mix".equals(actionId) || "pattern.one".equals(actionId)) {
            overlayPanels.pattern.setMixing("pattern.mix".equals(actionId));
            return true;
        }
        if ("pattern.apply".equals(actionId)) {
            overlayPanels.pattern.apply();
            return true;
        }
        if ("toolset.expand".equals(actionId)) {
            toolsetLauncher.setExpanded(true);
            return true;
        }
        if ("toolset.collapse".equals(actionId)) {
            toolsetLauncher.setExpanded(false);
            return true;
        }
        if ("toolset.toggle_expand".equals(actionId)) {
            toolsetLauncher.setExpanded(!toolsetLauncher.isExpanded());
            return true;
        }
        if (actionId.startsWith("toolset.open_folder.")) {
            String folderId = actionId.substring("toolset.open_folder.".length());
            if (workspaceLayout.toolset().findEntry(folderId) != null) {
                toolsetLauncher.openFolder(folderId);
                return true;
            }
            return false;
        }
        if ("toolset.close_folder".equals(actionId)) {
            toolsetLauncher.closeFolder();
            return true;
        }
        for (ControlDensity density : ControlDensity.values()) {
            if (!density.langKey.equals("gui." + actionId)) continue;
            EditorState.get().controlDensity = density;
            return true;
        }
        if ("toolset.reset".equals(actionId)) {
            workspaceLayout.toolset().resetDefaults();
            toolsetLauncher.closeFolder();
            toolsetLauncher.setExpanded(true);
            host.saveWorkspaceLayout();
            return true;
        }
        if (actionId.startsWith("toolset.promote.")) {
            String rest = actionId.substring("toolset.promote.".length());
            int sep = rest.indexOf('.');
            if (sep > 0 && sep + 1 < rest.length()) {
                String folderId = rest.substring(0, sep);
                String itemId = rest.substring(sep + 1);
                if (workspaceLayout.toolset().promoteFromFolder(folderId, itemId, 0)) {
                    if (workspaceLayout.toolset().findEntry(folderId) == null) {
                        toolsetLauncher.closeFolder();
                    }
                    host.saveWorkspaceLayout();
                    return true;
                }
            }
            return false;
        }
        if (actionId.startsWith("jobs.item.toggle.")) {
            String num = actionId.substring("jobs.item.toggle.".length());
            if (JobListStore.jobs().stream().anyMatch(j -> j.paused() && num.equals(String.valueOf(j.number())))) {
                SystemCommandHelper.sendJobResumeCommand(num);
            } else {
                SystemCommandHelper.sendJobPauseCommand(num);
            }
            return true;
        }
        if (actionId.startsWith("jobs.item.cancel.")) {
            SystemCommandHelper.sendJobCancelCommand(actionId.substring("jobs.item.cancel.".length()));
            return true;
        }
        return false;
    }
}
