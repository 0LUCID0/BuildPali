package dev.buildpali.gui.platform.fabric.v1_21_1.client.render.creative;

import dev.buildpali.gui.platform.fabric.v1_21_1.client.creative.EnhancedCreativeTabManager;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.render.SlotRenderer;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.item.ItemStack;

/**
 * Renders interactive creative panels: 3D Viewport, History Time-machine, Radial Menu.
 */
@Environment(EnvType.CLIENT)
public final class InteractivePanelsRenderer {
    private InteractivePanelsRenderer() {}

    public static void renderViewport3DPanel(DrawContext context, int startX, int startY,
                                            int panelWidth, TextRenderer textRenderer,
                                            EnhancedCreativeTabManager enhancedTab) {
        int panelX = startX + panelWidth / 4;
        int panelY = startY + 50;
        int width = panelWidth / 2;
        int height = 300;

        FeatureWidgetRenderer.renderPanelBackground(context, panelX, panelY, width, height, "§d3D 미리보기", textRenderer);

        int currentY = panelY + 35;
        int contentX = panelX + 10;

        int viewportSize = 128;
        int viewportX = panelX + (width - viewportSize) / 2;
        int viewportY = currentY + 10;

        context.fill(viewportX, viewportY, viewportX + viewportSize, viewportY + viewportSize, 0xFF000000);

        MinecraftClient client = MinecraftClient.getInstance();
        if (client.player != null) {
            ItemStack handStack = client.player.getMainHandStack();
            if (!handStack.isEmpty() && handStack.getItem() instanceof net.minecraft.item.BlockItem) {
                net.minecraft.block.Block block = ((net.minecraft.item.BlockItem)handStack.getItem()).getBlock();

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
                context.drawTextWithShadow(textRenderer, "§7블록을 손에 들어보세요",
                    viewportX + 15, viewportY + 60, 0xFF888888);
            }
        } else {
            context.drawTextWithShadow(textRenderer, "§7[3D 모델]",
                viewportX + 35, viewportY + 60, 0xFF888888);
        }

        currentY = viewportY + viewportSize + 15;

        context.drawTextWithShadow(textRenderer, "§e마우스 드래그: 회전", contentX, currentY, 0xFFAAAAAA);
        currentY += 12;
        context.drawTextWithShadow(textRenderer, "§e스크롤: 줌", contentX, currentY, 0xFFAAAAAA);
    }

    public static void renderHistoryPanel(DrawContext context, int startX, int startY,
                                         int panelWidth, TextRenderer textRenderer,
                                         EnhancedCreativeTabManager enhancedTab) {
        int panelX = startX + panelWidth / 4;
        int panelY = startY + 50;
        int width = panelWidth / 2;
        int height = 300;

        FeatureWidgetRenderer.renderPanelBackground(context, panelX, panelY, width, height, "§e⏱ 히스토리 타임머신", textRenderer);

        int currentY = panelY + 35;
        int contentX = panelX + 10;

        var recentBlocks = enhancedTab.getHistoryManager().getRecentBlocks(10);

        context.drawTextWithShadow(textRenderer, "§e최근 사용한 블록:", contentX, currentY, 0xFFFFFF);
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
            context.drawTextWithShadow(textRenderer, "§7히스토리가 비어있습니다",
                contentX + 5, currentY, 0xFF888888);
            currentY += 15;
        }

        currentY += 10;

        context.drawTextWithShadow(textRenderer, "§e핫바 스냅샷:", contentX, currentY, 0xFFFFFF);
        currentY += 15;

        int snapshotCount = enhancedTab.getHistoryManager().getHotbarSnapshotCount();
        context.drawTextWithShadow(textRenderer,
            "§7저장된 스냅샷: " + snapshotCount + "개",
            contentX + 5, currentY, 0xFFAAAAAA);
        currentY += 20;

        int buttonWidth = 80;
        int buttonHeight = 25;
        int undoX = panelX + 20;
        int redoX = panelX + width - 100;
        int buttonY = panelY + height - 35;

        context.fill(undoX, buttonY, undoX + buttonWidth, buttonY + buttonHeight, 0xFF3E3E3E);
        context.drawTextWithShadow(textRenderer, "§l◀ 실행취소",
            undoX + 5, buttonY + 8, 0xFFFFFF);

        context.fill(redoX, buttonY, redoX + buttonWidth, buttonY + buttonHeight, 0xFF3E3E3E);
        context.drawTextWithShadow(textRenderer, "§l재실행 ▶",
            redoX + 10, buttonY + 8, 0xFFFFFF);
    }

    public static void renderRadialMenuPanel(DrawContext context, int startX, int startY,
                                            int panelWidth, TextRenderer textRenderer) {
        int panelX = startX + panelWidth / 4;
        int panelY = startY + 50;
        int width = panelWidth / 2;
        int height = 250;

        FeatureWidgetRenderer.renderPanelBackground(context, panelX, panelY, width, height, "§c⭕ 방사형 메뉴", textRenderer);

        int currentY = panelY + 35;
        int contentX = panelX + 10;

        context.drawTextWithShadow(textRenderer, "§e사용 방법:", contentX, currentY, 0xFFFFFF);
        currentY += 15;

        context.drawTextWithShadow(textRenderer, "§71. 블록을 우클릭 홀드", contentX + 5, currentY, 0xFFAAAAAA);
        currentY += 15;

        context.drawTextWithShadow(textRenderer, "§72. 원형 메뉴가 나타남", contentX + 5, currentY, 0xFFAAAAAA);
        currentY += 15;

        context.drawTextWithShadow(textRenderer, "§73. 파생 블록 선택", contentX + 5, currentY, 0xFFAAAAAA);
        currentY += 15;

        context.drawTextWithShadow(textRenderer, "§7   (계단, 반블록, 담장 등)", contentX + 5, currentY, 0xFF888888);
        currentY += 25;

        int centerX = panelX + width / 2;
        int centerY = currentY + 40;
        int radius = 40;

        context.fill(centerX - 8, centerY - 8, centerX + 8, centerY + 8, 0xFF3E3E3E);

        for (int i = 0; i < 8; i++) {
            double angle = Math.PI * 2 * i / 8 - Math.PI / 2;
            int itemX = centerX + (int)(Math.cos(angle) * radius) - 9;
            int itemY = centerY + (int)(Math.sin(angle) * radius) - 9;

            SlotRenderer.renderEmptySlot(context, itemX, itemY);
        }

        context.drawTextWithShadow(textRenderer, "§7[미리보기]",
            centerX - 25, centerY + radius + 20, 0xFF888888);
    }
}