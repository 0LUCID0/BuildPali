package dev.buildpali.gui.platform.fabric.v1_21_1.client.panel;

import dev.buildpali.gui.platform.fabric.v1_21_1.client.render.PanelContentRenderer;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.ui.ViewportRenderer;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.text.Text;

/**
 * 도킹 패널 콘텐츠 렌더러
 *
 * 책임:
 * - 패널 타입별 실제 콘텐츠 그리기 및 스크롤바 조율
 */
@Environment(EnvType.CLIENT)
public class DockablePanelContentRenderer {

    private final DockablePanel panel;
    private final PanelScrollManager scrollManager;

    public DockablePanelContentRenderer(DockablePanel panel, PanelScrollManager scrollManager) {
        this.panel = panel;
        this.scrollManager = scrollManager;
    }

    /**
     * 패널 Scissor 및 콘텐츠 렌더링
     */
    public void render(DrawContext context, int mouseX, int mouseY, TextRenderer textRenderer) {
        if (panel.panelType == DockablePanel.PanelType.PROPERTIES) {
            if (ItemPropertiesPanel.isVisible()) {
                ItemPropertiesPanel.render(context, textRenderer);
            } else {
                int contentX = panel.x + 15;
                int contentStartY = panel.y + 15;
                int viewportY = panel.y;
                int viewportHeight = panel.height;

                int scissorTop = Math.max(viewportY, dev.buildpali.gui.platform.fabric.v1_21_1.client.layout.GuiLayoutConstants.TOOLBAR_HEIGHT);
                int scissorBottom = viewportY + viewportHeight;

                context.enableScissor(panel.x, scissorTop, panel.x + panel.width, scissorBottom);
                try {
                    context.drawTextWithShadow(textRenderer, Text.translatable("gui.panel.content.item_properties").getString(), contentX, contentStartY, 0xFFFFFF);
                    context.drawTextWithShadow(textRenderer, "", contentX, contentStartY + 20, 0xFF888888);
                    context.drawTextWithShadow(textRenderer, Text.translatable("gui.panel.content.inspect_hint_1").getString(), contentX, contentStartY + 40, 0xFFFFFF);
                    context.drawTextWithShadow(textRenderer, Text.translatable("gui.panel.content.inspect_hint_2").getString(), contentX, contentStartY + 55, 0xFF888888);
                } finally {
                    context.disableScissor();
                }

                int maxScrollY = 0;
                int maxScrollX = 0;

                ViewportRenderer.renderVerticalScrollbar(context, panel.x, panel.y, panel.width, panel.height, 0, maxScrollY);
                ViewportRenderer.renderHorizontalScrollbar(context, panel.x, panel.y, panel.width, panel.height, 0, maxScrollX);
            }
        } else {
            int viewportY = panel.y;
            int viewportHeight = panel.height;

            int scissorTop = Math.max(viewportY, dev.buildpali.gui.platform.fabric.v1_21_1.client.layout.GuiLayoutConstants.TOOLBAR_HEIGHT);
            int scissorBottom = viewportY + viewportHeight;

            context.enableScissor(panel.x, scissorTop, panel.x + panel.width, scissorBottom);
            try {
                renderContent(context, mouseX, mouseY, textRenderer);
            } finally {
                context.disableScissor();
            }
        }
    }

    /**
     * 콘텐츠 타입 분기 및 렌더링
     */
    public void renderContent(DrawContext context, int mouseX, int mouseY, TextRenderer textRenderer) {
        if (panel.isCreativeBehavior()) {
            renderCreativeContent(context, textRenderer);
            return;
        }
        switch (panel.panelType) {
            case INVENTORY:
                renderInventoryContent(context, textRenderer);
                break;
            case CREATIVE:
                renderCreativeContent(context, textRenderer);
                break;
            case NBT_EDITOR:
                renderNBTEditorContent(context, textRenderer);
                break;
            case RECIPE_VIEWER:
                renderRecipeViewerContent(context, textRenderer);
                break;
            case ENTITY_MANAGER:
                renderEntityManagerContent(context, textRenderer);
                break;
            case MONITORING:
                PanelMonitoringRenderer.renderMonitoringContent(context, panel, scrollManager, textRenderer);
                break;
            case BLOCK_HISTORY:
            case BLOCK_STATE_INSPECTOR:
            case BLOCK_VIEWPORT_3D:
            case GRADIENT_BUILDER:
            case PALETTE_MANAGER:
            case COLOR_FILTER:
            case CUSTOM_COLLECTION:
            case PROPERTY_FILTER:
                PanelCreativeToolRenderer.renderCreativeToolContent(context, panel, scrollManager, textRenderer);
                break;
            case SHAPE:
            case SELECTION:
            case CLIPBOARD:
            case HISTORY:
            case TERRAIN:
            case IO:
            case AI:
            case SETTINGS:
            case OBJECT:
                PanelWorldEditorRenderer.renderWorldEditorContent(context, panel, mouseX, mouseY, textRenderer);
                break;
            default:
                break;
        }
    }

    private void renderNBTEditorPanel(DrawContext context, int contentX, int contentStartY, TextRenderer textRenderer) {
        context.drawTextWithShadow(textRenderer, Text.translatable("gui.panel.content.nbt_editor").getString(), contentX, contentStartY, 0xFFFFFF);
        context.drawTextWithShadow(textRenderer, Text.translatable("gui.panel.content.coming_soon").getString(), contentX, contentStartY + 20, 0xFFAAAAAA);
    }

    private void renderRecipeViewerPanel(DrawContext context, int contentX, int contentStartY, TextRenderer textRenderer) {
        context.drawTextWithShadow(textRenderer, Text.translatable("gui.panel.content.recipe_viewer").getString(), contentX, contentStartY, 0xFFFFFF);
        context.drawTextWithShadow(textRenderer, Text.translatable("gui.panel.content.coming_soon").getString(), contentX, contentStartY + 20, 0xFFAAAAAA);
    }

    private void renderEntityManagerPanel(DrawContext context, int contentX, int contentStartY, TextRenderer textRenderer) {
        context.drawTextWithShadow(textRenderer, Text.translatable("gui.panel.content.entity_manager").getString(), contentX, contentStartY, 0xFFFFFF);
        context.drawTextWithShadow(textRenderer, Text.translatable("gui.panel.content.coming_soon").getString(), contentX, contentStartY + 20, 0xFFAAAAAA);
    }

    private void renderInventoryContent(DrawContext context, TextRenderer textRenderer) {
        int viewportY = panel.y;
        int viewportWidth = panel.width - ViewportRenderer.SCROLLBAR_WIDTH;
        int viewportHeight = panel.height - ViewportRenderer.SCROLLBAR_HEIGHT;

        int contentY = panel.getSmartContentY(viewportY, DockablePanel.INVENTORY_CONTENT_HEIGHT, scrollManager.inventoryScrollY);
        int contentX = panel.x - scrollManager.inventoryScrollX;

        PanelContentRenderer.renderInventoryContent(context, contentX + 15, contentY + 5, textRenderer);

        int inventoryStartX = contentX + 25;
        int hotbarCenterX = inventoryStartX + (4 * 20) + 9;
        int mannequinX = hotbarCenterX - 5;
        int offhandSlotX = mannequinX - 63;
        int offhandSlotY = contentY + 55;
        PanelContentRenderer.renderHandSwapButton(context, offhandSlotX, offhandSlotY);

        int maxScrollY = Math.max(0, DockablePanel.INVENTORY_CONTENT_HEIGHT - viewportHeight);
        int maxScrollX = Math.max(0, DockablePanel.INVENTORY_CONTENT_WIDTH - viewportWidth);

        ViewportRenderer.renderVerticalScrollbar(context, panel.x, panel.y, panel.width, panel.height, scrollManager.inventoryScrollY, maxScrollY);
        ViewportRenderer.renderHorizontalScrollbar(context, panel.x, panel.y, panel.width, panel.height, scrollManager.inventoryScrollX, maxScrollX);
    }

    private void renderCreativeContent(DrawContext context, TextRenderer textRenderer) {
        int viewportY = panel.y;
        int viewportWidth = panel.width - ViewportRenderer.SCROLLBAR_WIDTH;
        int viewportHeight = panel.height - ViewportRenderer.SCROLLBAR_HEIGHT;

        int contentY = panel.getSmartContentY(viewportY, DockablePanel.CREATIVE_CONTENT_HEIGHT, scrollManager.creativeScrollY);
        int contentX = panel.x - scrollManager.creativeScrollX;

        PanelContentRenderer.renderCreativeInventory(context, contentX + 5, contentY + 5,
                                                    viewportWidth - 10, textRenderer);

        int maxScrollY = Math.max(0, DockablePanel.CREATIVE_CONTENT_HEIGHT - viewportHeight);
        int maxScrollX = Math.max(0, DockablePanel.CREATIVE_CONTENT_WIDTH - viewportWidth);

        ViewportRenderer.renderVerticalScrollbar(context, panel.x, panel.y, panel.width, panel.height, scrollManager.creativeScrollY, maxScrollY);
        ViewportRenderer.renderHorizontalScrollbar(context, panel.x, panel.y, panel.width, panel.height, scrollManager.creativeScrollX, maxScrollX);
    }

    private void renderNBTEditorContent(DrawContext context, TextRenderer textRenderer) {
        int viewportY = panel.y;
        int viewportWidth = panel.width - ViewportRenderer.SCROLLBAR_WIDTH;
        int viewportHeight = panel.height - ViewportRenderer.SCROLLBAR_HEIGHT;

        int contentY = panel.getSmartContentY(viewportY, DockablePanel.NBT_EDITOR_CONTENT_HEIGHT, scrollManager.nbtEditorScrollY);
        int contentX = panel.x - scrollManager.nbtEditorScrollX;

        renderNBTEditorPanel(context, contentX + 5, contentY + 5, textRenderer);

        int maxScrollY = Math.max(0, DockablePanel.NBT_EDITOR_CONTENT_HEIGHT - viewportHeight);
        int maxScrollX = Math.max(0, DockablePanel.NBT_EDITOR_CONTENT_WIDTH - viewportWidth);

        ViewportRenderer.renderVerticalScrollbar(context, panel.x, panel.y, panel.width, panel.height, scrollManager.nbtEditorScrollY, maxScrollY);
        ViewportRenderer.renderHorizontalScrollbar(context, panel.x, panel.y, panel.width, panel.height, scrollManager.nbtEditorScrollX, maxScrollX);
    }

    private void renderRecipeViewerContent(DrawContext context, TextRenderer textRenderer) {
        int viewportY = panel.y;
        int viewportWidth = panel.width - ViewportRenderer.SCROLLBAR_WIDTH;
        int viewportHeight = panel.height - ViewportRenderer.SCROLLBAR_HEIGHT;

        int contentY = panel.getSmartContentY(viewportY, DockablePanel.RECIPE_VIEWER_CONTENT_HEIGHT, scrollManager.recipeViewerScrollY);
        int contentX = panel.x - scrollManager.recipeViewerScrollX;

        renderRecipeViewerPanel(context, contentX + 5, contentY + 5, textRenderer);

        int maxScrollY = Math.max(0, DockablePanel.RECIPE_VIEWER_CONTENT_HEIGHT - viewportHeight);
        int maxScrollX = Math.max(0, DockablePanel.RECIPE_VIEWER_CONTENT_WIDTH - viewportWidth);

        ViewportRenderer.renderVerticalScrollbar(context, panel.x, panel.y, panel.width, panel.height, scrollManager.recipeViewerScrollY, maxScrollY);
        ViewportRenderer.renderHorizontalScrollbar(context, panel.x, panel.y, panel.width, panel.height, scrollManager.recipeViewerScrollX, maxScrollX);
    }

    private void renderEntityManagerContent(DrawContext context, TextRenderer textRenderer) {
        int viewportY = panel.y;
        int viewportWidth = panel.width - ViewportRenderer.SCROLLBAR_WIDTH;
        int viewportHeight = panel.height - ViewportRenderer.SCROLLBAR_HEIGHT;

        int contentY = panel.getSmartContentY(viewportY, DockablePanel.ENTITY_MANAGER_CONTENT_HEIGHT, scrollManager.entityManagerScrollY);
        int contentX = panel.x - scrollManager.entityManagerScrollX;

        renderEntityManagerPanel(context, contentX + 5, contentY + 5, textRenderer);

        int maxScrollY = Math.max(0, DockablePanel.ENTITY_MANAGER_CONTENT_HEIGHT - viewportHeight);
        int maxScrollX = Math.max(0, DockablePanel.ENTITY_MANAGER_CONTENT_WIDTH - viewportWidth);

        ViewportRenderer.renderVerticalScrollbar(context, panel.x, panel.y, panel.width, panel.height, scrollManager.entityManagerScrollY, maxScrollY);
        ViewportRenderer.renderHorizontalScrollbar(context, panel.x, panel.y, panel.width, panel.height, scrollManager.entityManagerScrollX, maxScrollX);
    }
}