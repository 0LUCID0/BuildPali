package dev.buildpali.gui.platform.fabric.v1_21_1.client.render.creative;

import dev.buildpali.gui.platform.fabric.v1_21_1.client.creative.EnhancedCreativeTabManager;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.render.SlotRenderer;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.ui.UIThemeManager;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.item.ItemStack;

/**
 * 향상된 기능 오버레이 패널 렌더러
 *
 * 책임:
 * - 10가지 향상된 크리에이티브 기능 패널의 개별 렌더링
 * - 토글 버튼, 슬라이더, 체크박스 등 공통 UI 요소 렌더링
 */
@Environment(EnvType.CLIENT)
public class EnhancedFeaturePanelRenderer {

    private static final int SLOT_SIZE = 18;
    private static final int CHECKBOX_SIZE = 10;

    private final EnhancedFeaturePanelManager panelManager;

    public EnhancedFeaturePanelRenderer(EnhancedFeaturePanelManager panelManager) {
        this.panelManager = panelManager;
    }

    /**
     * 열려 있는 모든 패널 렌더링
     */
    public void render(DrawContext context, int startX, int startY, int panelWidth, TextRenderer textRenderer) {
        EnhancedCreativeTabManager enhancedTab = EnhancedCreativeTabManager.getInstance();

        if (panelManager.isPanelOpen(5)) { // Property Filter (기능 6)
            renderPropertyFilterPanel(context, startX, startY, panelWidth, textRenderer, enhancedTab);
        }
        if (panelManager.isPanelOpen(0)) { // Color Filter (기능 1)
            renderColorFilterPanel(context, startX, startY, panelWidth, textRenderer);
        }
        if (panelManager.isPanelOpen(7)) { // Custom Collections (기능 8)
            renderCustomCollectionsPanel(context, startX, startY, panelWidth, textRenderer);
        }
        if (panelManager.isPanelOpen(9)) { // Block State Inspector (기능 10)
            renderBlockStateInspectorPanel(context, startX, startY, panelWidth, textRenderer);
        }
        if (panelManager.isPanelOpen(3)) { // Gradient Builder (기능 4)
            renderGradientBuilderPanel(context, startX, startY, panelWidth, textRenderer);
        }
        if (panelManager.isPanelOpen(8)) { // Share Codec (기능 9)
            renderShareCodecPanel(context, startX, startY, panelWidth, textRenderer);
        }
        if (panelManager.isPanelOpen(1)) { // Palette Presets (기능 2)
            renderPalettePresetPanel(context, startX, startY, panelWidth, textRenderer);
        }
        if (panelManager.isPanelOpen(2)) { // 3D Viewport (기능 3)
            renderViewport3DPanel(context, startX, startY, panelWidth, textRenderer, enhancedTab);
        }
        if (panelManager.isPanelOpen(4)) { // History (기능 5)
            renderHistoryPanel(context, startX, startY, panelWidth, textRenderer, enhancedTab);
        }
        if (panelManager.isPanelOpen(6)) { // Radial Menu (기능 7)
            renderRadialMenuPanel(context, startX, startY, panelWidth, textRenderer);
        }
    }

    /**
     * 속성 필터 패널 렌더링 (기능 6)
     */
    public void renderPropertyFilterPanel(DrawContext context, int startX, int startY,
                                          int panelWidth, TextRenderer textRenderer,
                                          EnhancedCreativeTabManager enhancedTab) {
        int panelX = startX + panelWidth / 4;
        int panelY = startY + 50;
        int width = panelWidth / 2;
        int height = 300;

        // 반투명 배경
        context.fill(panelX, panelY, panelX + width, panelY + height, 0xE0000000);
        context.fill(panelX, panelY, panelX + width, panelY + height, 0xFF444444);
        context.fill(panelX + 2, panelY + 2, panelX + width - 2, panelY + height - 2, 0xFF1E1E1E);

        // 타이틀
        context.drawTextWithShadow(textRenderer, "§a⚙ 속성 필터", panelX + 10, panelY + 10, 0xFFFFFF);

        // 닫기 버튼
        int closeX = panelX + width - 25;
        int closeY = panelY + 5;
        context.fill(closeX, closeY, closeX + 20, closeY + 20, 0xFFFF0000);
        context.drawTextWithShadow(textRenderer, "X", closeX + 7, closeY + 6, 0xFFFFFF);

        int currentY = panelY + 35;
        int contentX = panelX + 10;
        int sliderWidth = width - 30;

        var settings = enhancedTab.getPropertyFilter().getSettings();

        // 밝기 필터
        context.drawTextWithShadow(textRenderer, "§e밝기 레벨:", contentX, currentY, 0xFFFFFF);
        currentY += 15;

        // 밝기 토글
        boolean lightToggle = settings.filterByLight;
        renderToggle(context, contentX, currentY, lightToggle);
        context.drawTextWithShadow(textRenderer, lightToggle ? "활성" : "비활성",
            contentX + 40, currentY + 2, lightToggle ? 0xFF00FF00 : 0xFF888888);
        currentY += 20;

        if (lightToggle) {
            // 최소 밝기 슬라이더
            context.drawTextWithShadow(textRenderer,
                String.format("최소: %d", settings.minLightLevel), contentX, currentY, 0xFFAAAAAA);
            currentY += 12;
            renderSlider(context, contentX, currentY, sliderWidth, settings.minLightLevel, 0, 15);
            currentY += 20;

            // 최대 밝기 슬라이더
            context.drawTextWithShadow(textRenderer,
                String.format("최대: %d", settings.maxLightLevel), contentX, currentY, 0xFFAAAAAA);
            currentY += 12;
            renderSlider(context, contentX, currentY, sliderWidth, settings.maxLightLevel, 0, 15);
            currentY += 20;
        }

        // 폭발 저항 필터
        context.drawTextWithShadow(textRenderer, "§e폭발 저항:", contentX, currentY, 0xFFFFFF);
        currentY += 15;

        boolean blastToggle = settings.filterByBlastResistance;
        renderToggle(context, contentX, currentY, blastToggle);
        context.drawTextWithShadow(textRenderer, blastToggle ? "활성" : "비활성",
            contentX + 40, currentY + 2, blastToggle ? 0xFF00FF00 : 0xFF888888);
        currentY += 20;

        if (blastToggle) {
            context.drawTextWithShadow(textRenderer,
                String.format("최소: %.1f", settings.minBlastResistance), contentX, currentY, 0xFFAAAAAA);
            currentY += 12;
            renderSlider(context, contentX, currentY, sliderWidth,
                (int)(settings.minBlastResistance * 10), 0, 1000);
            currentY += 20;
        }

        // 적용 버튼
        int buttonWidth = 100;
        int buttonHeight = 25;
        int buttonX = panelX + (width - buttonWidth) / 2;
        int buttonY = panelY + height - 35;

        context.fill(buttonX, buttonY, buttonX + buttonWidth, buttonY + buttonHeight, 0xFF2D7D46);
        context.drawTextWithShadow(textRenderer, "§l필터 적용",
            buttonX + 20, buttonY + 8, 0xFFFFFF);
    }

    /**
     * 색상 필터 패널 렌더링 (기능 1)
     */
    public void renderColorFilterPanel(DrawContext context, int startX, int startY,
                                       int panelWidth, TextRenderer textRenderer) {
        int panelX = startX + panelWidth / 4;
        int panelY = startY + 50;
        int width = panelWidth / 2;
        int height = 250;

        // 반투명 배경
        context.fill(panelX, panelY, panelX + width, panelY + height, 0xE0000000);
        context.fill(panelX, panelY, panelX + width, panelY + height, 0xFF444444);
        context.fill(panelX + 2, panelY + 2, panelX + width - 2, panelY + height - 2, 0xFF1E1E1E);

        // 타이틀
        context.drawTextWithShadow(textRenderer, "§6🎨 색상 필터", panelX + 10, panelY + 10, 0xFFFFFF);

        // 닫기 버튼
        int closeX = panelX + width - 25;
        int closeY = panelY + 5;
        context.fill(closeX, closeY, closeX + 20, closeY + 20, 0xFFFF0000);
        context.drawTextWithShadow(textRenderer, "X", closeX + 7, closeY + 6, 0xFFFFFF);

        int currentY = panelY + 35;
        int contentX = panelX + 10;

        // 색상 팔레트 (간단한 8색)
        int[] colors = {0xFFFF0000, 0xFFFF8800, 0xFFFFFF00, 0xFF00FF00, 0xFF00FFFF, 0xFF0088FF, 0xFF8800FF, 0xFFFF00FF};

        context.drawTextWithShadow(textRenderer, "§e색상 선택:", contentX, currentY, 0xFFFFFF);
        currentY += 15;

        for (int i = 0; i < 8; i++) {
            int row = i / 4;
            int col = i % 4;
            int colorX = contentX + (col * 50);
            int colorY = currentY + (row * 50);

            context.fill(colorX, colorY, colorX + 40, colorY + 40, colors[i]);
            context.fill(colorX + 1, colorY + 1, colorX + 39, colorY + 39, colors[i] | 0xFF000000);
        }

        currentY += 110;

        // 유사도 슬라이더
        context.drawTextWithShadow(textRenderer, "§e유사도:", contentX, currentY, 0xFFFFFF);
        currentY += 15;
        renderSlider(context, contentX, currentY, width - 30, 50, 0, 100);
        currentY += 20;

        context.drawTextWithShadow(textRenderer, "50%", contentX + (width - 30) / 2 - 10, currentY, 0xFFAAAAAA);
    }

    /**
     * 커스텀 컬렉션 패널 렌더링 (기능 8)
     */
    public void renderCustomCollectionsPanel(DrawContext context, int startX, int startY,
                                             int panelWidth, TextRenderer textRenderer) {
        int panelX = startX + panelWidth / 4;
        int panelY = startY + 50;
        int width = panelWidth / 2;
        int height = 300;

        // 반투명 배경
        context.fill(panelX, panelY, panelX + width, panelY + height, 0xE0000000);
        context.fill(panelX, panelY, panelX + width, panelY + height, 0xFF444444);
        context.fill(panelX + 2, panelY + 2, panelX + width - 2, panelY + height - 2, 0xFF1E1E1E);

        // 타이틀
        context.drawTextWithShadow(textRenderer, "§b📁 커스텀 컬렉션", panelX + 10, panelY + 10, 0xFFFFFF);

        // 닫기 버튼
        int closeX = panelX + width - 25;
        int closeY = panelY + 5;
        context.fill(closeX, closeY, closeX + 20, closeY + 20, 0xFFFF0000);
        context.drawTextWithShadow(textRenderer, "X", closeX + 7, closeY + 6, 0xFFFFFF);

        int currentY = panelY + 35;
        int contentX = panelX + 10;

        // 컬렉션 목록
        var collections = dev.buildpali.gui.platform.fabric.v1_21_1.client.creative.CustomCollectionManager.getAllCollections();

        context.drawTextWithShadow(textRenderer, "§e내 컬렉션:", contentX, currentY, 0xFFFFFF);
        currentY += 15;

        int index = 0;
        for (var collection : collections) {
            if (index >= 5) break;

            context.drawTextWithShadow(textRenderer,
                "§7📁 " + collection.name + " (" + collection.getBlocks().size() + "개)",
                contentX + 5, currentY, 0xFFFFFF);
            currentY += 15;
            index++;
        }

        if (collections.isEmpty()) {
            context.drawTextWithShadow(textRenderer, "§7컬렉션이 없습니다", contentX + 5, currentY, 0xFF888888);
        }

        currentY += 20;

        // 새 컬렉션 만들기 버튼
        int buttonWidth = 120;
        int buttonHeight = 25;
        int buttonX = panelX + (width - buttonWidth) / 2;
        int buttonY = panelY + height - 35;

        context.fill(buttonX, buttonY, buttonX + buttonWidth, buttonY + buttonHeight, 0xFF2D7D46);
        context.drawTextWithShadow(textRenderer, "§l+ 새 컬렉션",
            buttonX + 15, buttonY + 8, 0xFFFFFF);
    }

    /**
     * BlockState 인스펙터 패널 렌더링 (기능 10)
     */
    public void renderBlockStateInspectorPanel(DrawContext context, int startX, int startY,
                                               int panelWidth, TextRenderer textRenderer) {
        int panelX = startX + panelWidth / 4;
        int panelY = startY + 50;
        int width = panelWidth / 2;
        int height = 200;

        // 반투명 배경
        context.fill(panelX, panelY, panelX + width, panelY + height, 0xE0000000);
        context.fill(panelX, panelY, panelX + width, panelY + height, 0xFF444444);
        context.fill(panelX + 2, panelY + 2, panelX + width - 2, panelY + height - 2, 0xFF1E1E1E);

        // 타이틀
        context.drawTextWithShadow(textRenderer, "§d⚡ BlockState 에디터", panelX + 10, panelY + 10, 0xFFFFFF);

        // 닫기 버튼
        int closeX = panelX + width - 25;
        int closeY = panelY + 5;
        context.fill(closeX, closeY, closeX + 20, closeY + 20, 0xFFFF0000);
        context.drawTextWithShadow(textRenderer, "X", closeX + 7, closeY + 6, 0xFFFFFF);

        int currentY = panelY + 35;
        int contentX = panelX + 10;

        context.drawTextWithShadow(textRenderer, "§e사용 방법:", contentX, currentY, 0xFFFFFF);
        currentY += 15;

        context.drawTextWithShadow(textRenderer, "§71. 블록을 선택하세요", contentX + 5, currentY, 0xFFAAAAAA);
        currentY += 15;

        context.drawTextWithShadow(textRenderer, "§72. Ctrl+클릭으로 속성 편집", contentX + 5, currentY, 0xFFAAAAAA);
        currentY += 15;

        context.drawTextWithShadow(textRenderer, "§73. 방향, 상태 등을 변경", contentX + 5, currentY, 0xFFAAAAAA);
    }

    /**
     * 그라데이션 빌더 패널 렌더링 (기능 4)
     */
    public void renderGradientBuilderPanel(DrawContext context, int startX, int startY,
                                           int panelWidth, TextRenderer textRenderer) {
        int panelX = startX + panelWidth / 4;
        int panelY = startY + 50;
        int width = panelWidth / 2;
        int height = 200;

        // 반투명 배경
        context.fill(panelX, panelY, panelX + width, panelY + height, 0xE0000000);
        context.fill(panelX, panelY, panelX + width, panelY + height, 0xFF444444);
        context.fill(panelX + 2, panelY + 2, panelX + width - 2, panelY + height - 2, 0xFF1E1E1E);

        // 타이틀
        context.drawTextWithShadow(textRenderer, "§e🌈 그라데이션 빌더", panelX + 10, panelY + 10, 0xFFFFFF);

        // 닫기 버튼
        int closeX = panelX + width - 25;
        int closeY = panelY + 5;
        context.fill(closeX, closeY, closeX + 20, closeY + 20, 0xFFFF0000);
        context.drawTextWithShadow(textRenderer, "X", closeX + 7, closeY + 6, 0xFFFFFF);

        int currentY = panelY + 35;
        int contentX = panelX + 10;

        context.drawTextWithShadow(textRenderer, "§e시작 블록:", contentX, currentY, 0xFFFFFF);
        currentY += 15;

        var startBlock = panelManager.getGradientStartBlock();
        if (startBlock != null) {
            ItemStack stack = new ItemStack(startBlock);
            SlotRenderer.renderItemSlot(context, contentX, currentY, stack, textRenderer);
        } else {
            SlotRenderer.renderEmptySlot(context, contentX, currentY);
        }
        currentY += 25;

        context.drawTextWithShadow(textRenderer, "§e끝 블록:", contentX, currentY, 0xFFFFFF);
        currentY += 15;

        var endBlock = panelManager.getGradientEndBlock();
        if (endBlock != null) {
            ItemStack stack = new ItemStack(endBlock);
            SlotRenderer.renderItemSlot(context, contentX, currentY, stack, textRenderer);
        } else {
            SlotRenderer.renderEmptySlot(context, contentX, currentY);
        }
        currentY += 30;

        // 생성 버튼
        int buttonWidth = 100;
        int buttonHeight = 25;
        int buttonX = panelX + (width - buttonWidth) / 2;

        context.fill(buttonX, currentY, buttonX + buttonWidth, currentY + buttonHeight, 0xFF2D7D46);
        context.drawTextWithShadow(textRenderer, "§l그라데이션 생성",
            buttonX + 5, currentY + 8, 0xFFFFFF);
    }

    /**
     * 공유 코덱 패널 렌더링 (기능 9)
     */
    public void renderShareCodecPanel(DrawContext context, int startX, int startY,
                                      int panelWidth, TextRenderer textRenderer) {
        int panelX = startX + panelWidth / 4;
        int panelY = startY + 50;
        int width = panelWidth / 2;
        int height = 200;

        // 반투명 배경
        context.fill(panelX, panelY, panelX + width, panelY + height, 0xE0000000);
        context.fill(panelX, panelY, panelX + width, panelY + height, 0xFF444444);
        context.fill(panelX + 2, panelY + 2, panelX + width - 2, panelY + height - 2, 0xFF1E1E1E);

        // 타이틀
        context.drawTextWithShadow(textRenderer, "§9📤 팔레트 공유", panelX + 10, panelY + 10, 0xFFFFFF);

        // 닫기 버튼
        int closeX = panelX + width - 25;
        int closeY = panelY + 5;
        context.fill(closeX, closeY, closeX + 20, closeY + 20, 0xFFFF0000);
        context.drawTextWithShadow(textRenderer, "X", closeX + 7, closeY + 6, 0xFFFFFF);

        int currentY = panelY + 35;
        int contentX = panelX + 10;

        context.drawTextWithShadow(textRenderer, "§e코드 내보내기:", contentX, currentY, 0xFFFFFF);
        currentY += 15;

        // 코드 박스
        int boxWidth = width - 30;
        context.fill(contentX, currentY, contentX + boxWidth, currentY + 40, 0xFF3E3E3E);
        context.fill(contentX + 1, currentY + 1, contentX + boxWidth - 1, currentY + 39, 0xFF1C1C1C);
        context.drawTextWithShadow(textRenderer, "§7[코드가 여기 표시됩니다]",
            contentX + 10, currentY + 15, 0xFF888888);

        currentY += 50;

        // 복사 버튼
        int buttonWidth = 80;
        int buttonHeight = 25;
        int buttonX = panelX + (width - buttonWidth) / 2;

        context.fill(buttonX, currentY, buttonX + buttonWidth, currentY + buttonHeight, 0xFF2D7D46);
        context.drawTextWithShadow(textRenderer, "§l클립보드 복사",
            buttonX + 5, currentY + 8, 0xFFFFFF);
    }

    /**
     * 팔레트 프리셋 패널 렌더링 (기능 2)
     */
    public void renderPalettePresetPanel(DrawContext context, int startX, int startY,
                                         int panelWidth, TextRenderer textRenderer) {
        int panelX = startX + panelWidth / 4;
        int panelY = startY + 50;
        int width = panelWidth / 2;
        int height = 300;

        // 반투명 배경
        context.fill(panelX, panelY, panelX + width, panelY + height, 0xE0000000);
        context.fill(panelX, panelY, panelX + width, panelY + height, 0xFF444444);
        context.fill(panelX + 2, panelY + 2, panelX + width - 2, panelY + height - 2, 0xFF1E1E1E);

        // 타이틀
        context.drawTextWithShadow(textRenderer, "§6💾 팔레트 프리셋", panelX + 10, panelY + 10, 0xFFFFFF);

        // 닫기 버튼
        int closeX = panelX + width - 25;
        int closeY = panelY + 5;
        context.fill(closeX, closeY, closeX + 20, closeY + 20, 0xFFFF0000);
        context.drawTextWithShadow(textRenderer, "X", closeX + 7, closeY + 6, 0xFFFFFF);

        int currentY = panelY + 35;
        int contentX = panelX + 10;

        // 프리셋 목록
        var presets = dev.buildpali.gui.platform.fabric.v1_21_1.client.creative.PalettePresetManager.getAllPresets();

        context.drawTextWithShadow(textRenderer, "§e저장된 프리셋:", contentX, currentY, 0xFFFFFF);
        currentY += 15;

        int index = 0;
        for (var preset : presets) {
            if (index >= 5) break;

            context.drawTextWithShadow(textRenderer,
                "§7💾 " + preset.name + " (" + preset.blockIds.size() + "개)",
                contentX + 5, currentY, 0xFFFFFF);
            currentY += 15;
            index++;
        }

        if (presets.isEmpty()) {
            context.drawTextWithShadow(textRenderer, "§7프리셋이 없습니다", contentX + 5, currentY, 0xFF888888);
        }

        currentY += 20;

        // 현재 핫바 저장 버튼
        int buttonWidth = 140;
        int buttonHeight = 25;
        int buttonX = panelX + (width - buttonWidth) / 2;
        int buttonY = panelY + height - 35;

        context.fill(buttonX, buttonY, buttonX + buttonWidth, buttonY + buttonHeight, 0xFF2D7D46);
        context.drawTextWithShadow(textRenderer, "§l현재 핫바 저장",
            buttonX + 20, buttonY + 8, 0xFFFFFF);
    }

    /**
     * 3D 뷰포트 패널 렌더링 (기능 3)
     */
    public void renderViewport3DPanel(DrawContext context, int startX, int startY,
                                      int panelWidth, TextRenderer textRenderer,
                                      EnhancedCreativeTabManager enhancedTab) {
        int panelX = startX + panelWidth / 4;
        int panelY = startY + 50;
        int width = panelWidth / 2;
        int height = 300;

        // 반투명 배경
        context.fill(panelX, panelY, panelX + width, panelY + height, 0xE0000000);
        context.fill(panelX, panelY, panelX + width, panelY + height, 0xFF444444);
        context.fill(panelX + 2, panelY + 2, panelX + width - 2, panelY + height - 2, 0xFF1E1E1E);

        // 타이틀
        context.drawTextWithShadow(textRenderer, "§d🔮 3D 미리보기", panelX + 10, panelY + 10, 0xFFFFFF);

        // 닫기 버튼
        int closeX = panelX + width - 25;
        int closeY = panelY + 5;
        context.fill(closeX, closeY, closeX + 20, closeY + 20, 0xFFFF0000);
        context.drawTextWithShadow(textRenderer, "X", closeX + 7, closeY + 6, 0xFFFFFF);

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

        // 컨트롤 안내
        context.drawTextWithShadow(textRenderer, "§e마우스 드래그: 회전", contentX, currentY, 0xFFAAAAAA);
        currentY += 12;
        context.drawTextWithShadow(textRenderer, "§e스크롤: 줌", contentX, currentY, 0xFFAAAAAA);
    }

    /**
     * 히스토리 타임머신 패널 렌더링 (기능 5)
     */
    public void renderHistoryPanel(DrawContext context, int startX, int startY,
                                   int panelWidth, TextRenderer textRenderer,
                                   EnhancedCreativeTabManager enhancedTab) {
        int panelX = startX + panelWidth / 4;
        int panelY = startY + 50;
        int width = panelWidth / 2;
        int height = 300;

        // 반투명 배경
        context.fill(panelX, panelY, panelX + width, panelY + height, 0xE0000000);
        context.fill(panelX, panelY, panelX + width, panelY + height, 0xFF444444);
        context.fill(panelX + 2, panelY + 2, panelX + width - 2, panelY + height - 2, 0xFF1E1E1E);

        // 타이틀
        context.drawTextWithShadow(textRenderer, "§e⏱ 히스토리 타임머신", panelX + 10, panelY + 10, 0xFFFFFF);

        // 닫기 버튼
        int closeX = panelX + width - 25;
        int closeY = panelY + 5;
        context.fill(closeX, closeY, closeX + 20, closeY + 20, 0xFFFF0000);
        context.drawTextWithShadow(textRenderer, "X", closeX + 7, closeY + 6, 0xFFFFFF);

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

        // 실행취소/재실행 버튼
        int buttonWidth = 80;
        int buttonHeight = 25;
        int undoX = panelX + 20;
        int redoX = panelX + width - 100;
        int buttonY = panelY + height - 35;

        // Undo 버튼
        context.fill(undoX, buttonY, undoX + buttonWidth, buttonY + buttonHeight, 0xFF3E3E3E);
        context.drawTextWithShadow(textRenderer, "§l◀ 실행취소",
            undoX + 5, buttonY + 8, 0xFFFFFF);

        // Redo 버튼
        context.fill(redoX, buttonY, redoX + buttonWidth, buttonY + buttonHeight, 0xFF3E3E3E);
        context.drawTextWithShadow(textRenderer, "§l재실행 ▶",
            redoX + 10, buttonY + 8, 0xFFFFFF);
    }

    /**
     * 방사형 메뉴 패널 렌더링 (기능 7)
     */
    public void renderRadialMenuPanel(DrawContext context, int startX, int startY,
                                      int panelWidth, TextRenderer textRenderer) {
        int panelX = startX + panelWidth / 4;
        int panelY = startY + 50;
        int width = panelWidth / 2;
        int height = 250;

        // 반투명 배경
        context.fill(panelX, panelY, panelX + width, panelY + height, 0xE0000000);
        context.fill(panelX, panelY, panelX + width, panelY + height, 0xFF444444);
        context.fill(panelX + 2, panelY + 2, panelX + width - 2, panelY + height - 2, 0xFF1E1E1E);

        // 타이틀
        context.drawTextWithShadow(textRenderer, "§c⭕ 방사형 메뉴", panelX + 10, panelY + 10, 0xFFFFFF);

        // 닫기 버튼
        int closeX = panelX + width - 25;
        int closeY = panelY + 5;
        context.fill(closeX, closeY, closeX + 20, closeY + 20, 0xFFFF0000);
        context.drawTextWithShadow(textRenderer, "X", closeX + 7, closeY + 6, 0xFFFFFF);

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

    /**
     * 토글 버튼 렌더링
     */
    private void renderToggle(DrawContext context, int x, int y, boolean enabled) {
        int bgColor = enabled ? 0xFF2D7D46 : 0xFF3E3E3E;
        context.fill(x, y, x + 30, y + 14, bgColor);
        context.fill(x + 1, y + 1, x + 29, y + 13, 0xFF1C1C1C);

        if (enabled) {
            context.fill(x + 16, y + 3, x + 27, y + 11, 0xFF00FF00);
        } else {
            context.fill(x + 3, y + 3, x + 14, y + 11, 0xFF888888);
        }
    }

    /**
     * 슬라이더 렌더링
     */
    private void renderSlider(DrawContext context, int x, int y, int width, int value, int min, int max) {
        context.fill(x, y, x + width, y + 4, 0xFF3E3E3E);

        int range = max - min;
        int normalizedValue = value - min;
        int handleX = x + (range > 0 ? (width * normalizedValue / range) : 0);

        context.fill(x, y, handleX, y + 4, 0xFF4A9EFF);
        context.fill(handleX - 3, y - 3, handleX + 3, y + 7, 0xFFFFFFFF);
    }
}
