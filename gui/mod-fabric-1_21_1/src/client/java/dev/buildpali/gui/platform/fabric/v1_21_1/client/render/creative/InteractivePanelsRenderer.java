package dev.buildpali.gui.platform.fabric.v1_21_1.client.render.creative;

import dev.buildpali.gui.platform.fabric.v1_21_1.client.creative.EnhancedCreativeTabManager;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.render.SlotRenderer;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.item.ItemStack;
import net.minecraft.text.Text;
import net.minecraft.block.Block;
import net.minecraft.item.BlockItem;

/**
 * Renders interactive creative panels: 3D Viewport, History Time-machine, Radial Menu.
 */
@Environment(EnvType.CLIENT)
public final class InteractivePanelsRenderer {
    private static final int[] STEP4_OFF_X = new int[8];
    private static final int[] STEP4_OFF_Y = new int[8];

    static {
        for (int i = 0; i < 8; i++) {
            double angle = Math.PI * 2 * i / 8.0 - Math.PI / 2.0;
            STEP4_OFF_X[i] = (int) Math.round(Math.cos(angle) * 40.0) - 9;
            STEP4_OFF_Y[i] = (int) Math.round(Math.sin(angle) * 40.0) - 9;
        }
    }

    private InteractivePanelsRenderer() {}

    public static void renderViewport3DPanel(DrawContext context, int startX, int startY,
                                            int panelWidth, TextRenderer textRenderer,
                                            EnhancedCreativeTabManager enhancedTab) {
        int panelX = startX + panelWidth / 4;
        int panelY = startY + 50;
        int width = panelWidth / 2;
        int height = 300;

        FeatureWidgetRenderer.renderPanelBackground(context, panelX, panelY, width, height, Text.translatable("gui.interactive.preview_3d").getString(), textRenderer);

        int currentY = panelY + 35;
        int contentX = panelX + 10;

        int viewportSize = 128;
        int viewportX = panelX + (width - viewportSize) / 2;
        int viewportY = currentY + 10;

        context.fill(viewportX, viewportY, viewportX + viewportSize, viewportY + viewportSize, 0xFF000000);

        MinecraftClient client = MinecraftClient.getInstance();
        if (client.player != null) {
            ItemStack handStack = client.player.getMainHandStack();
            if (!handStack.isEmpty() && handStack.getItem() instanceof BlockItem) {
                Block block = ((BlockItem)handStack.getItem()).getBlock();

                try {
                    enhancedTab.getViewport3D().render(context, block, viewportX, viewportY, viewportSize);
                } catch (Exception e) {
                    String blockName = block.getName().getString();
                    int textWidth = textRenderer.getWidth(blockName);
                    context.drawTextWithShadow(textRenderer, blockName,
                        viewportX + (viewportSize - textWidth) / 2,
                        viewportY + viewportSize / 2, 0xFFFFFFFF);
                }
            } else {
                context.drawTextWithShadow(textRenderer, Text.translatable("gui.interactive.hold_block").getString(),
                    viewportX + 15, viewportY + 60, 0xFF888888);
            }
        } else {
            context.drawTextWithShadow(textRenderer, Text.translatable("gui.interactive.model_3d").getString(),
                viewportX + 35, viewportY + 60, 0xFF888888);
        }

        currentY = viewportY + viewportSize + 15;

        context.drawTextWithShadow(textRenderer, Text.translatable("gui.interactive.drag_rotate").getString(), contentX, currentY, 0xFFAAAAAA);
        currentY += 12;
        context.drawTextWithShadow(textRenderer, Text.translatable("gui.interactive.scroll_zoom").getString(), contentX, currentY, 0xFFAAAAAA);
    }

    public static void renderHistoryPanel(DrawContext context, int startX, int startY,
                                         int panelWidth, TextRenderer textRenderer,
                                         EnhancedCreativeTabManager enhancedTab) {
        int panelX = startX + panelWidth / 4;
        int panelY = startY + 50;
        int width = panelWidth / 2;
        int height = 300;

        FeatureWidgetRenderer.renderPanelBackground(context, panelX, panelY, width, height, Text.translatable("gui.interactive.timemachine").getString(), textRenderer);

        int currentY = panelY + 35;
        int contentX = panelX + 10;

        var recentBlocks = enhancedTab.getHistoryManager().getRecentBlocks(10);

        context.drawTextWithShadow(textRenderer, Text.translatable("gui.interactive.recent_blocks").getString(), contentX, currentY, 0xFFFFFF);
        currentY += 15;

        if (!recentBlocks.isEmpty()) {
            int slotX = contentX;
            for (int i = 0; i < Math.min(8, recentBlocks.size()); i++) {
                ItemStack stack = new ItemStack(recentBlocks.get(i));
                SlotRenderer.renderItemSlot(context, slotX, currentY, stack, textRenderer);
                slotX += 20;
            }
            currentY += 25;
        } else {
            context.drawTextWithShadow(textRenderer, Text.translatable("gui.interactive.empty_history").getString(),
                contentX + 5, currentY, 0xFF888888);
            currentY += 15;
        }

        currentY += 10;

        context.drawTextWithShadow(textRenderer, Text.translatable("gui.interactive.hotbar_snapshot").getString(), contentX, currentY, 0xFFFFFF);
        currentY += 15;

        int snapshotCount = enhancedTab.getHistoryManager().getHotbarSnapshotCount();
        context.drawTextWithShadow(textRenderer,
            Text.translatable("gui.interactive.saved_snapshots", String.valueOf(snapshotCount)).getString(),
            contentX + 5, currentY, 0xFFAAAAAA);
        currentY += 20;

        int buttonWidth = 80;
        int buttonHeight = 25;
        int undoX = panelX + 20;
        int redoX = panelX + width - 100;
        int buttonY = panelY + height - 35;

        context.fill(undoX, buttonY, undoX + buttonWidth, buttonY + buttonHeight, 0xFF3E3E3E);
        context.drawTextWithShadow(textRenderer, Text.translatable("gui.interactive.undo").getString(),
            undoX + 5, buttonY + 8, 0xFFFFFF);

        context.fill(redoX, buttonY, redoX + buttonWidth, buttonY + buttonHeight, 0xFF3E3E3E);
        context.drawTextWithShadow(textRenderer, Text.translatable("gui.interactive.redo").getString(),
            redoX + 10, buttonY + 8, 0xFFFFFF);
    }

    public static void renderRadialMenuPanel(DrawContext context, int startX, int startY,
                                            int panelWidth, TextRenderer textRenderer) {
        int panelX = startX + panelWidth / 4;
        int panelY = startY + 50;
        int width = panelWidth / 2;
        int height = 250;

        FeatureWidgetRenderer.renderPanelBackground(context, panelX, panelY, width, height, Text.translatable("gui.interactive.radial_menu").getString(), textRenderer);

        int currentY = panelY + 35;
        int contentX = panelX + 10;

        context.drawTextWithShadow(textRenderer, Text.translatable("gui.interactive.radial_usage").getString(), contentX, currentY, 0xFFFFFF);
        currentY += 15;

        context.drawTextWithShadow(textRenderer, Text.translatable("gui.interactive.radial_step1").getString(), contentX + 5, currentY, 0xFFAAAAAA);
        currentY += 15;

        context.drawTextWithShadow(textRenderer, Text.translatable("gui.interactive.radial_step2").getString(), contentX + 5, currentY, 0xFFAAAAAA);
        currentY += 15;

        context.drawTextWithShadow(textRenderer, Text.translatable("gui.interactive.radial_step3").getString(), contentX + 5, currentY, 0xFFAAAAAA);
        currentY += 15;

        context.drawTextWithShadow(textRenderer, Text.translatable("gui.interactive.radial_step4").getString(), contentX + 5, currentY, 0xFF888888);
        currentY += 25;

        int centerX = panelX + width / 2;
        int centerY = currentY + 40;
        int radius = 40;

        context.fill(centerX - 8, centerY - 8, centerX + 8, centerY + 8, 0xFF3E3E3E);

        for (int i = 0; i < 8; i++) {
            SlotRenderer.renderEmptySlot(context, centerX + STEP4_OFF_X[i], centerY + STEP4_OFF_Y[i]);
        }

        context.drawTextWithShadow(textRenderer, Text.translatable("gui.interactive.preview_tag").getString(),
            centerX - 25, centerY + radius + 20, 0xFF888888);
    }
}