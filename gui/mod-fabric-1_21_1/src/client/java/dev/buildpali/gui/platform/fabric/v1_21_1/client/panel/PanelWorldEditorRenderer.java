package dev.buildpali.gui.platform.fabric.v1_21_1.client.panel;

import dev.buildpali.gui.platform.fabric.v1_21_1.client.util.ModuleAvailabilityRegistry;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.ui.ViewportRenderer;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.gui.DrawContext;

/**
 * Handles routing and rendering for World Editor tool panels and unavailable module lock-screens.
 */
@Environment(EnvType.CLIENT)
public final class PanelWorldEditorRenderer {
    private PanelWorldEditorRenderer() {}

    public static void renderWorldEditorContent(DrawContext context, DockablePanel panel,
                                               int mouseX, int mouseY, TextRenderer textRenderer) {
        if (!ModuleAvailabilityRegistry.isPanelAvailable(panel.panelType)) {
            renderModuleUnavailable(context, panel, textRenderer);
            return;
        }

        if (panel.skipWorldEditorContent) {
            WorldEditorPanelState state = panel.getOrCreateWorldEditorState();
            int contentH = panel.getWorldEditorContentHeight();
            int viewportH = panel.height - ViewportRenderer.SCROLLBAR_HEIGHT;
            int maxScrollY = Math.max(0, contentH - viewportH);
            ViewportRenderer.renderVerticalScrollbar(context, panel.x, panel.y, panel.width, panel.height, state.scrollY, maxScrollY);
            return;
        }

        WorldEditorPanelState state = panel.getOrCreateWorldEditorState();
        int contentH = panel.getWorldEditorContentHeight();
        int viewportH = panel.height - ViewportRenderer.SCROLLBAR_HEIGHT;
        int maxScrollY = Math.max(0, contentH - viewportH);

        int startY = panel.y;

        switch (panel.panelType) {
            case SHAPE:
                WorldEditorPanelRenderer.renderShape(context, textRenderer, panel.x, startY, panel.width, panel.height, mouseX, mouseY, state);
                break;
            case SELECTION:
                WorldEditorPanelRenderer.renderSelection(context, textRenderer, panel.x, startY, panel.width, panel.height, mouseX, mouseY, state);
                break;
            case CLIPBOARD:
                WorldEditorPanelRenderer.renderClipboard(context, textRenderer, panel.x, startY, panel.width, panel.height, mouseX, mouseY, state);
                break;
            case HISTORY:
                WorldEditorPanelRenderer.renderHistory(context, textRenderer, panel.x, startY, panel.width, panel.height, mouseX, mouseY, state);
                break;
            case TERRAIN:
                WorldEditorPanelRenderer.renderTerrain(context, textRenderer, panel.x, startY, panel.width, panel.height, mouseX, mouseY, state);
                break;
            case IO:
                WorldEditorPanelRenderer.renderIo(context, textRenderer, panel.x, startY, panel.width, panel.height, mouseX, mouseY, state);
                break;
            case AI:
                WorldEditorPanelRenderer.renderAi(context, textRenderer, panel.x, startY, panel.width, panel.height, mouseX, mouseY, state);
                break;
            case SETTINGS:
                WorldEditorPanelRenderer.renderSettings(context, textRenderer, panel.x, startY, panel.width, panel.height, mouseX, mouseY, state);
                break;
            case OBJECT:
                WorldEditorPanelRenderer.renderObject(context, textRenderer, panel.x, startY, panel.width, panel.height, mouseX, mouseY, state);
                break;
            default:
                break;
        }

        ViewportRenderer.renderVerticalScrollbar(context, panel.x, panel.y, panel.width, panel.height, state.scrollY, maxScrollY);
    }

    public static void renderModuleUnavailable(DrawContext context, DockablePanel panel, TextRenderer textRenderer) {
        String requiredMod = ModuleAvailabilityRegistry.getRequiredModuleName(panel.panelType);
        int cx = panel.x + panel.width / 2;
        int cy = panel.y + panel.height / 2;

        context.fill(panel.x, panel.y, panel.x + panel.width, panel.y + panel.height, 0xCC111111);

        String icon = "";
        int iconW = textRenderer.getWidth(icon) * 2;
        context.drawTextWithShadow(textRenderer, icon, cx - iconW / 2, cy - 28, 0xFFAAAAAA);

        String modLine = requiredMod != null ? requiredMod : net.minecraft.text.Text.translatable("gui.module.unknown").getString();
        int modW = textRenderer.getWidth(modLine);
        context.drawTextWithShadow(textRenderer, "§c" + modLine, cx - modW / 2, cy - 6, 0xFFFFFFFF);

        String desc1 = net.minecraft.text.Text.translatable("gui.module.required_desc1").getString();
        String desc2 = net.minecraft.text.Text.translatable("gui.module.required_desc2").getString();
        int d1w = textRenderer.getWidth(desc1);
        int d2w = textRenderer.getWidth(desc2);
        context.drawTextWithShadow(textRenderer, "§7" + desc1, cx - d1w / 2, cy + 10, 0xFFAAAAAA);
        context.drawTextWithShadow(textRenderer, "§8" + desc2, cx - d2w / 2, cy + 22, 0xFF777777);

        String panelName = "§8[" + panel.panelType.getDisplayName() + "]";
        context.drawTextWithShadow(textRenderer, panelName, panel.x + 8, panel.y + 8, 0xFF555555);
    }
}