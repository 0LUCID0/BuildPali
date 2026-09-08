package dev.buildpali.gui.platform.fabric.v1_21_1.client.render.creative;

import dev.buildpali.gui.platform.fabric.v1_21_1.client.creative.EnhancedCreativeTabManager;
import net.minecraft.block.Block;
import net.minecraft.client.MinecraftClient;
import net.minecraft.item.ItemStack;
import net.minecraft.item.BlockItem;
import java.util.Base64;
import java.util.List;
import java.util.ArrayList;

/**
 * 향상된 기능 패널 관리 클래스
 *
 * 책임:
 * - 10가지 향상된 기능 패널 상태 관리 (열림/닫힘 및 내부 데이터)
 * - 패널 토글
 * - 패널 인터랙션 처리 (슬라이더 조절, 버튼 클릭 등)
 */
public class EnhancedFeaturePanelManager {

    private final boolean[] panelOpen = new boolean[10];

    // 그라데이션 빌더 상태
    private Block gradientStartBlock = null;
    private Block gradientEndBlock = null;

    /**
     * 패널 토글
     */
    public void togglePanel(int panelIndex) {
        if (panelIndex >= 0 && panelIndex < 10) {
            panelOpen[panelIndex] = !panelOpen[panelIndex];
            System.out.println("[BuildPali] Panel " + panelIndex + ": " +
                (panelOpen[panelIndex] ? "OPEN" : "CLOSED"));
        }
    }

    /**
     * 패널이 열려있는지 확인
     */
    public boolean isPanelOpen(int panelIndex) {
        return panelIndex >= 0 && panelIndex < 10 && panelOpen[panelIndex];
    }

    public Block getGradientStartBlock() {
        return gradientStartBlock;
    }

    public void setGradientStartBlock(Block block) {
        this.gradientStartBlock = block;
    }

    public Block getGradientEndBlock() {
        return gradientEndBlock;
    }

    public void setGradientEndBlock(Block block) {
        this.gradientEndBlock = block;
    }

    /**
     * 패널 인터랙션 처리
     */
    public boolean handleInteractions(double mouseX, double mouseY,
                                     int startX, int startY, int panelWidth) {
        // 닫기 버튼 처리 (최우선)
        if (handleCloseButtons(mouseX, mouseY, startX, startY, panelWidth)) {
            return true;
        }

        // 개별 패널 인터랙션 처리
        if (isPanelOpen(5)) { // Property Filter
            return handlePropertyFilterInteractions(mouseX, mouseY, startX, startY, panelWidth);
        }
        if (isPanelOpen(0)) { // Color Filter
            return handleColorFilterInteractions(mouseX, mouseY, startX, startY, panelWidth);
        }
        if (isPanelOpen(7)) { // Custom Collections
            return handleCustomCollectionsInteractions(mouseX, mouseY, startX, startY, panelWidth);
        }
        if (isPanelOpen(3)) { // Gradient Builder
            return handleGradientBuilderInteractions(mouseX, mouseY, startX, startY, panelWidth);
        }
        if (isPanelOpen(8)) { // Share Codec
            return handleShareCodecInteractions(mouseX, mouseY, startX, startY, panelWidth);
        }

        return false;
    }

    /**
     * 닫기 버튼 처리
     */
    private boolean handleCloseButtons(double mouseX, double mouseY,
                                      int startX, int startY, int panelWidth) {
        int panelX = startX + panelWidth / 4;
        int panelY = startY + 50;
        int width = panelWidth / 2;
        int closeX = panelX + width - 25;
        int closeY = panelY + 5;

        if (mouseX >= closeX && mouseX < closeX + 20 &&
            mouseY >= closeY && mouseY < closeY + 20) {

            // 열린 패널 찾아서 닫기
            for (int i = 0; i < 10; i++) {
                if (panelOpen[i]) {
                    panelOpen[i] = false;
                    return true;
                }
            }
        }

        return false;
    }

    /**
     * 속성 필터 패널 인터랙션 처리
     */
    private boolean handlePropertyFilterInteractions(double mouseX, double mouseY,
                                                     int startX, int startY, int panelWidth) {
        int panelX = startX + panelWidth / 4;
        int panelY = startY + 50;
        int width = panelWidth / 2;
        int contentX = panelX + 10;
        int sliderWidth = width - 30;

        final EnhancedCreativeTabManager enhancedTab = EnhancedCreativeTabManager.getInstance();
        var settings = enhancedTab.getPropertyFilter().getSettings();

        int currentY = panelY + 35;

        // 밝기 필터 토글
        currentY += 15;
        if (isMouseOverToggle(mouseX, mouseY, contentX, currentY)) {
            settings.filterByLight = !settings.filterByLight;
            enhancedTab.getPropertyFilter().markDirty();
            return true;
        }
        currentY += 20;

        if (settings.filterByLight) {
            // 최소 밝기 슬라이더
            currentY += 12;
            Integer newMin = handleSliderClick(mouseX, mouseY, contentX, currentY, sliderWidth, settings.minLightLevel, 0, 15);
            if (newMin != null) {
                settings.minLightLevel = newMin;
                enhancedTab.getPropertyFilter().markDirty();
                return true;
            }
            currentY += 20;

            // 최대 밝기 슬라이더
            currentY += 12;
            Integer newMax = handleSliderClick(mouseX, mouseY, contentX, currentY, sliderWidth, settings.maxLightLevel, 0, 15);
            if (newMax != null) {
                settings.maxLightLevel = newMax;
                enhancedTab.getPropertyFilter().markDirty();
                return true;
            }
            currentY += 20;
        }

        // 폭발 저항 필터 토글
        currentY += 15;
        if (isMouseOverToggle(mouseX, mouseY, contentX, currentY)) {
            settings.filterByBlastResistance = !settings.filterByBlastResistance;
            enhancedTab.getPropertyFilter().markDirty();
            return true;
        }
        currentY += 20;

        if (settings.filterByBlastResistance) {
            currentY += 12;
            Integer newBlast = handleSliderClick(mouseX, mouseY, contentX, currentY, sliderWidth,
                (int)(settings.minBlastResistance * 10), 0, 1000);
            if (newBlast != null) {
                settings.minBlastResistance = newBlast / 10.0f;
                enhancedTab.getPropertyFilter().markDirty();
                return true;
            }
        }

        return false;
    }

    /**
     * 색상 필터 패널 인터랙션 처리
     */
    private boolean handleColorFilterInteractions(double mouseX, double mouseY,
                                                  int startX, int startY, int panelWidth) {
        int panelX = startX + panelWidth / 4;
        int panelY = startY + 50;
        int contentX = panelX + 10;
        int currentY = panelY + 35 + 15;

        // 색상 팔레트 클릭 처리
        for (int i = 0; i < 8; i++) {
            int row = i / 4;
            int col = i % 4;
            int colorX = contentX + (col * 50);
            int colorY = currentY + (row * 50);

            if (mouseX >= colorX && mouseX < colorX + 40 &&
                mouseY >= colorY && mouseY < colorY + 40) {
                String[] colorNames = {"Red", "Orange", "Yellow", "Green", "Cyan", "Blue", "Purple", "Pink"};
                int[] colors = {0xFFFF0000, 0xFFFF8800, 0xFFFFFF00, 0xFF00FF00, 0xFF00FFFF, 0xFF0088FF, 0xFF8800FF, 0xFFFF00FF};

                System.out.println("[BuildPali] Selected color: " + colorNames[i] + " (RGB: " + Integer.toHexString(colors[i]) + ")");

                int r = (colors[i] >> 16) & 0xFF;
                int g = (colors[i] >> 8) & 0xFF;
                int b = colors[i] & 0xFF;

                System.out.println("[BuildPali] Apply color filter: R=" + r + ", G=" + g + ", B=" + b);

                try {
                    var filteredBlocks = dev.buildpali.gui.platform.fabric.v1_21_1.client.creative.ColorFilterSystem
                        .getSortedBlocksByColor(r, g, b, null);

                    System.out.println("[BuildPali] Found similar color blocks: " + filteredBlocks.size());

                    for (int j = 0; j < Math.min(10, filteredBlocks.size()); j++) {
                        var block = filteredBlocks.get(j);
                        var colorData = dev.buildpali.gui.platform.fabric.v1_21_1.client.creative.ColorFilterSystem.getBlockColor(block);
                        var targetData = new dev.buildpali.gui.platform.fabric.v1_21_1.client.creative.ColorFilterSystem.BlockColorData(r, g, b, null);
                        double similarity = targetData.getSimilarity(colorData);

                        System.out.println("[BuildPali]   " + (j+1) + ". " +
                            block.getName().getString() +
                            " (similarity: " + String.format("%.1f%%", similarity * 100) + ")");
                    }
                } catch (Exception e) {
                    System.err.println("[BuildPali] Color filter error: " + e.getMessage());
                }

                return true;
            }
        }

        return false;
    }

    /**
     * 커스텀 컬렉션 패널 인터랙션 처리
     */
    private boolean handleCustomCollectionsInteractions(double mouseX, double mouseY,
                                                        int startX, int startY, int panelWidth) {
        int panelX = startX + panelWidth / 4;
        int panelY = startY + 50;
        int width = panelWidth / 2;
        int height = 300;

        int buttonWidth = 120;
        int buttonHeight = 25;
        int buttonX = panelX + (width - buttonWidth) / 2;
        int buttonY = panelY + height - 35;

        if (mouseX >= buttonX && mouseX < buttonX + buttonWidth &&
            mouseY >= buttonY && mouseY < buttonY + buttonHeight) {
            String collectionName = "Collection_" + System.currentTimeMillis();
            dev.buildpali.gui.platform.fabric.v1_21_1.client.creative.CustomCollectionManager
                .createCollection(collectionName, "New Collection", "#808080");
            System.out.println("[BuildPali] Created collection: " + collectionName);
            return true;
        }

        return false;
    }

    /**
     * 그라데이션 빌더 패널 인터랙션 처리
     */
    private boolean handleGradientBuilderInteractions(double mouseX, double mouseY,
                                                      int startX, int startY, int panelWidth) {
        int panelX = startX + panelWidth / 4;
        int panelY = startY + 50;
        int width = panelWidth / 2;
        int contentX = panelX + 10;
        int currentY = panelY + 35 + 15;

        // 시작 블록 슬롯 클릭
        if (mouseX >= contentX && mouseX < contentX + 18 &&
            mouseY >= currentY && mouseY < currentY + 18) {
            MinecraftClient client = MinecraftClient.getInstance();
            if (client.player != null) {
                ItemStack handStack = client.player.getMainHandStack();
                if (!handStack.isEmpty() && handStack.getItem() instanceof BlockItem) {
                    Block block = ((BlockItem)handStack.getItem()).getBlock();
                    gradientStartBlock = block;
                    System.out.println("[BuildPali] Set start block: " + block.getName().getString());
                } else {
                    System.out.println("[BuildPali] Please hold a block item in main hand!");
                }
            }
            return true;
        }

        currentY += 40;

        // 끝 블록 슬롯 클릭
        if (mouseX >= contentX && mouseX < contentX + 18 &&
            mouseY >= currentY && mouseY < currentY + 18) {
            MinecraftClient client = MinecraftClient.getInstance();
            if (client.player != null) {
                ItemStack handStack = client.player.getMainHandStack();
                if (!handStack.isEmpty() && handStack.getItem() instanceof BlockItem) {
                    Block block = ((BlockItem)handStack.getItem()).getBlock();
                    gradientEndBlock = block;
                    System.out.println("[BuildPali] Set end block: " + block.getName().getString());
                } else {
                    System.out.println("[BuildPali] Please hold a block item in main hand!");
                }
            }
            return true;
        }

        currentY += 30;

        // 생성 버튼
        int buttonWidth = 100;
        int buttonHeight = 25;
        int buttonX = panelX + (width - buttonWidth) / 2;

        if (mouseX >= buttonX && mouseX < buttonX + buttonWidth &&
            mouseY >= currentY && mouseY < currentY + buttonHeight) {

            if (gradientStartBlock == null || gradientEndBlock == null) {
                System.out.println("[BuildPali] Please set both start and end blocks!");
                return true;
            }

            System.out.println("[BuildPali] Starting gradient generation...");
            System.out.println("[BuildPali] Start: " + gradientStartBlock.getName().getString());
            System.out.println("[BuildPali] End: " + gradientEndBlock.getName().getString());

            try {
                dev.buildpali.gui.platform.fabric.v1_21_1.client.creative.GradientBuilder.GradientResult result =
                    dev.buildpali.gui.platform.fabric.v1_21_1.client.creative.GradientBuilder.buildGradient(
                        gradientStartBlock, gradientEndBlock, 9, null);

                System.out.println("[BuildPali] Gradient generation complete! Block count: " + result.blocks.size());

                MinecraftClient client = MinecraftClient.getInstance();
                if (client.player != null) {
                    for (int i = 0; i < Math.min(9, result.blocks.size()); i++) {
                        Block block = result.blocks.get(i);
                        ItemStack stack = new ItemStack(block);
                        stack.setCount(64);
                        client.player.getInventory().setStack(i, stack);
                        System.out.println("[BuildPali]   Slot " + i + ": " + block.getName().getString());
                    }
                    System.out.println("[BuildPali] Gradient blocks placed in hotbar!");
                }
            } catch (Exception e) {
                System.err.println("[BuildPali] Gradient generation failed: " + e.getMessage());
                e.printStackTrace();
            }

            return true;
        }

        return false;
    }

    /**
     * 공유 코덱 패널 인터랙션 처리
     */
    private boolean handleShareCodecInteractions(double mouseX, double mouseY,
                                                 int startX, int startY, int panelWidth) {
        int panelX = startX + panelWidth / 4;
        int panelY = startY + 50;
        int width = panelWidth / 2;
        int currentY = panelY + 35 + 15 + 50;

        int buttonWidth = 80;
        int buttonHeight = 25;
        int buttonX = panelX + (width - buttonWidth) / 2;

        if (mouseX >= buttonX && mouseX < buttonX + buttonWidth &&
            mouseY >= currentY && mouseY < currentY + buttonHeight) {
            System.out.println("[BuildPali] Clipboard copy button clicked");

            MinecraftClient client = MinecraftClient.getInstance();
            if (client.player != null) {
                List<String> blockIds = new ArrayList<>();
                for (int i = 0; i < 9; i++) {
                    ItemStack stack = client.player.getInventory().getStack(i);
                    if (!stack.isEmpty() && stack.getItem() instanceof BlockItem) {
                        Block block = ((BlockItem)stack.getItem()).getBlock();
                        String id = net.minecraft.registry.Registries.BLOCK.getId(block).toString();
                        blockIds.add(id);
                    }
                }

                String paletteCode = String.join(",", blockIds);
                String base64 = Base64.getEncoder().encodeToString(paletteCode.getBytes());

                client.keyboard.setClipboard(base64);

                System.out.println("[BuildPali] Palette code copied to clipboard: " + base64.substring(0, Math.min(50, base64.length())) + "...");
                System.out.println("[BuildPali] Block count: " + blockIds.size());
            }

            return true;
        }

        return false;
    }

    private boolean isMouseOverToggle(double mouseX, double mouseY, int x, int y) {
        return mouseX >= x && mouseX < x + 30 && mouseY >= y && mouseY < y + 14;
    }

    private Integer handleSliderClick(double mouseX, double mouseY, int x, int y,
                                     int width, int currentValue, int min, int max) {
        if (mouseY >= y - 3 && mouseY < y + 7 && mouseX >= x && mouseX < x + width) {
            double ratio = (mouseX - x) / width;
            ratio = Math.max(0.0, Math.min(1.0, ratio));
            int newValue = min + (int)(ratio * (max - min));
            return newValue;
        }
        return null;
    }
}
