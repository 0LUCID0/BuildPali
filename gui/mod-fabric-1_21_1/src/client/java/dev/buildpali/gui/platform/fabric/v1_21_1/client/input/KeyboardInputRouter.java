package dev.buildpali.gui.platform.fabric.v1_21_1.client.input;

import dev.buildpali.gui.platform.fabric.v1_21_1.client.panel.DockablePanel;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.panel.ItemPropertiesPanel;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.render.PanelContentRenderer;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.EditorState;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.GuiStateManager;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.TabStateManager;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.tab.TabManager;
import dev.buildpali.gui.integration.GuiEditorPackets;
import org.lwjgl.glfw.GLFW;

/**
 * Handles keyboard and character typing input routing.
 */
public final class KeyboardInputRouter {
    private final GuiStateManager stateManager;
    private final TabStateManager tabStateManager;
    private final InventoryDragSplitHandler dragSplitHandler;
    private final InventoryKeyboardHandler keyboardHandler;

    public KeyboardInputRouter(GuiStateManager stateManager, TabStateManager tabStateManager,
                               InventoryDragSplitHandler dragSplitHandler, InventoryKeyboardHandler keyboardHandler) {
        this.stateManager = stateManager;
        this.tabStateManager = tabStateManager;
        this.dragSplitHandler = dragSplitHandler;
        this.keyboardHandler = keyboardHandler;
    }

    public boolean handleKeyPress(int keyCode, int scanCode, int modifiers) {
        if (PanelContentRenderer.isCreativeSearchActive()) {
            if (keyCode == GLFW.GLFW_KEY_BACKSPACE) {
                PanelContentRenderer.handleCreativeSearchInput("\b");
                return true;
            } else if (keyCode == GLFW.GLFW_KEY_ESCAPE) {
                PanelContentRenderer.clearCreativeSearch();
                return true;
            } else if (keyCode == GLFW.GLFW_KEY_ENTER || keyCode == GLFW.GLFW_KEY_KP_ENTER) {
                return true;
            }
            if (keyCode >= 32 && keyCode <= 255) {
                return true;
            }
        }

        if (keyCode == GLFW.GLFW_KEY_ESCAPE) {
            if (stateManager.dragStartSlotForSplit != -1) {
                dragSplitHandler.cancelDragSplit();
                return true;
            }

            EditorState state = EditorState.get();
            if (state.shapePreviewActive || !"".equals(state.activeTool)) {
                if (state.strokePaintActive) {
                    state.strokePaintActive = false;
                    GuiEditorPackets.strokeEnd();
                }
                state.deactivateActiveTool();
                return true;
            }
        }

        if (ItemPropertiesPanel.handleKeyPress(keyCode, scanCode)) {
            return true;
        }

        DockablePanel focusedEditorPanel = getFocusedWorldEditorPanel();
        if (focusedEditorPanel != null && focusedEditorPanel.handleWorldEditorKeyPress(keyCode, scanCode, modifiers)) {
            return true;
        }

        return keyboardHandler.handleInventoryKeyPress(keyCode, scanCode, modifiers);
    }

    public boolean handleCharType(char chr, int modifiers) {
        if (PanelContentRenderer.isCreativeSearchActive()) {
            PanelContentRenderer.handleCreativeSearchInput(String.valueOf(chr));
            return true;
        }

        if (ItemPropertiesPanel.handleCharTyped(chr, modifiers)) {
            return true;
        }

        DockablePanel focusedEditorPanel = getFocusedWorldEditorPanel();
        if (focusedEditorPanel != null && focusedEditorPanel.handleWorldEditorCharTyped(chr)) {
            return true;
        }
        return false;
    }

    private DockablePanel getFocusedWorldEditorPanel() {
        if (tabStateManager == null) return null;
        String[] order = {"left", "right"};
        for (String key : order) {
            TabManager manager = tabStateManager.getTabManager(key);
            if (manager == null || !manager.isFocused()) continue;
            DockablePanel panel = manager.getActivePanel();
            if (panel != null && panel.isWorldEditorPanel()) {
                return panel;
            }
        }
        return null;
    }
}