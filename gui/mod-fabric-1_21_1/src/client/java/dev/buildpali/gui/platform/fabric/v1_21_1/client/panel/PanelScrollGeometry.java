package dev.buildpali.gui.platform.fabric.v1_21_1.client.panel;

import dev.buildpali.gui.platform.fabric.v1_21_1.client.ui.ViewportRenderer;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;

/**
 * Calculates scroll boundaries and viewport geometry for different panel types.
 */
@Environment(EnvType.CLIENT)
public final class PanelScrollGeometry {

    private PanelScrollGeometry() {}

    public static int getViewportWidth(DockablePanel panel) {
        return panel.width - ViewportRenderer.SCROLLBAR_WIDTH;
    }

    public static int getViewportHeight(DockablePanel panel) {
        return panel.height - ViewportRenderer.SCROLLBAR_HEIGHT;
    }

    public static int computeMaxScrollX(DockablePanel panel) {
        int viewportWidth = getViewportWidth(panel);
        DockablePanel.PanelType panelType = panel.isCreativeBehavior() ? DockablePanel.PanelType.CREATIVE : panel.panelType;
        switch (panelType) {
            case INVENTORY:
                return Math.max(0, DockablePanel.INVENTORY_CONTENT_WIDTH - viewportWidth);
            case CREATIVE:
                return Math.max(0, DockablePanel.CREATIVE_CONTENT_WIDTH - viewportWidth);
            case NBT_EDITOR:
                return Math.max(0, DockablePanel.NBT_EDITOR_CONTENT_WIDTH - viewportWidth);
            case RECIPE_VIEWER:
                return Math.max(0, DockablePanel.RECIPE_VIEWER_CONTENT_WIDTH - viewportWidth);
            case ENTITY_MANAGER:
                return Math.max(0, DockablePanel.ENTITY_MANAGER_CONTENT_WIDTH - viewportWidth);
            case MONITORING:
                return Math.max(0, DockablePanel.MONITORING_CONTENT_WIDTH - viewportWidth);
            default:
                return 0;
        }
    }

    public static int computeMaxScrollY(DockablePanel panel) {
        int viewportHeight = getViewportHeight(panel);
        DockablePanel.PanelType panelType = panel.isCreativeBehavior() ? DockablePanel.PanelType.CREATIVE : panel.panelType;
        switch (panelType) {
            case INVENTORY:
                return Math.max(0, DockablePanel.INVENTORY_CONTENT_HEIGHT - viewportHeight);
            case CREATIVE:
                return Math.max(0, DockablePanel.CREATIVE_CONTENT_HEIGHT - viewportHeight);
            case NBT_EDITOR:
                return Math.max(0, DockablePanel.NBT_EDITOR_CONTENT_HEIGHT - viewportHeight);
            case RECIPE_VIEWER:
                return Math.max(0, DockablePanel.RECIPE_VIEWER_CONTENT_HEIGHT - viewportHeight);
            case ENTITY_MANAGER:
                return Math.max(0, DockablePanel.ENTITY_MANAGER_CONTENT_HEIGHT - viewportHeight);
            case MONITORING:
                return Math.max(0, DockablePanel.MONITORING_CONTENT_HEIGHT - viewportHeight);
            case BLOCK_HISTORY:
            case BLOCK_STATE_INSPECTOR:
            case BLOCK_VIEWPORT_3D:
            case GRADIENT_BUILDER:
            case PALETTE_MANAGER:
            case COLOR_FILTER:
            case CUSTOM_COLLECTION:
            case PROPERTY_FILTER:
                return Math.max(0, DockablePanel.CREATIVE_TOOL_CONTENT_HEIGHT - viewportHeight);
            default:
                return 0;
        }
    }
}
