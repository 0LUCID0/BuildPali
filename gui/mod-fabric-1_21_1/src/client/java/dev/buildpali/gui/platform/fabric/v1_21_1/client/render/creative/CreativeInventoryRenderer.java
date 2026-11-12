package dev.buildpali.gui.platform.fabric.v1_21_1.client.render.creative;

import dev.buildpali.gui.platform.fabric.v1_21_1.client.creative.EnhancedCreativeTabManager;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.render.SlotRenderer;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.GuiIconResources;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.ui.EditorFixedColors.Canvas;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.ui.EditorFixedColors.Semantic;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.ui.EditorStyle;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.ui.UIThemeManager;
import net.minecraft.text.Text;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.item.ItemStack;

import java.util.List;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.creative.CustomCollectionManager;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.creative.PalettePresetManager;
import net.minecraft.block.Block;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.util.GuiText;

/**
 * 크리에이티브 인벤토리 렌더링 전담 클래스
 *
 * 책임:
 * - 크리에이티브 아이템 그리드 렌더링
 * - 카테고리 체크박스 렌더링
 * - 검색 바 및 내장 보조 기능 버튼 렌더링
 * - 향상된 기능 버튼 및 오버레이 렌더링 위임
 * - 하단 상태 로그/요약 정보 표시
 */
@Environment(EnvType.CLIENT)
public class CreativeInventoryRenderer {

    private static final int SLOT_SIZE = 18;
    private static final int CHECKBOX_SIZE = 10;
    private static final int CATEGORIES_PER_ROW = 3;

    private final CreativeCategoryManager categoryManager;
    private final CreativeSearchManager searchManager;
    private final EnhancedFeaturePanelRenderer featurePanelRenderer;

    public CreativeInventoryRenderer(CreativeCategoryManager categoryManager,
                                     CreativeSearchManager searchManager,
                                     EnhancedFeaturePanelManager panelManager) {
        this.categoryManager = categoryManager;
        this.searchManager = searchManager;
        this.featurePanelRenderer = new EnhancedFeaturePanelRenderer(panelManager);
    }

    /**
     * 크리에이티브 인벤토리 렌더링
     */
    public void render(DrawContext context, int startX, int startY, int panelWidth,
                       TextRenderer textRenderer, int scrollOffset) {

        EnhancedCreativeTabManager enhancedTab = EnhancedCreativeTabManager.getInstance();
        if (!enhancedTab.isInitialized()) {
            enhancedTab.initialize();
        }

        // ========== 향상된 기능 패널 렌더링 (오버레이) ==========
        featurePanelRenderer.render(context, startX, startY, panelWidth, textRenderer);

        // 타이틀 렌더링
        renderTitle(context, startX, startY, textRenderer, enhancedTab);

        int categoryY = startY + 15;

        // 향상된 기능 버튼 렌더링
        renderEnhancedFeatureButtons(context, startX, categoryY, panelWidth, textRenderer, enhancedTab);

        categoryY += 30;

        // 카테고리 체크박스 렌더링
        renderCategoryCheckboxes(context, startX, categoryY, panelWidth, textRenderer);

        int searchY = categoryY + 50;

        // 검색 바 렌더링
        renderSearchBox(context, startX, searchY, panelWidth, textRenderer, enhancedTab);

        int gridY = searchY + 30;

        // 아이템 그리드 렌더링
        renderItemGrid(context, startX, gridY, panelWidth, textRenderer, scrollOffset, enhancedTab);
    }

    private void renderTitle(DrawContext context, int startX, int startY,
                           TextRenderer textRenderer, EnhancedCreativeTabManager enhancedTab) {
        var status = enhancedTab.getFeatureStatus();
        String title = GuiText.tr("gui.creative.inv.title", status.getActiveCount()).getString();
        context.drawTextWithShadow(textRenderer, title, startX, startY, EditorStyle.get(EditorStyle.Token.TEXT));
    }

    private void renderEnhancedFeatureButtons(DrawContext context, int startX, int categoryY,
                                             int panelWidth, TextRenderer textRenderer,
                                             EnhancedCreativeTabManager enhancedTab) {
        int buttonY = categoryY;
        int buttonX = startX + panelWidth - 160;
        var status = enhancedTab.getFeatureStatus();
        int muted = EditorStyle.get(EditorStyle.Token.TEXT_MUTED);

        // 상단 줄: 5개 버튼 (기능 1-5)
        GuiIconResources.draw(context, GuiIconResources.PALETTE, buttonX, buttonY,
            status.colorFilter ? Canvas.GAUGE_AMBER : muted);
        GuiIconResources.draw(context, GuiIconResources.MATERIAL, buttonX + 20, buttonY,
            status.palettePresets ? Canvas.GAUGE_YELLOW : muted);
        GuiIconResources.draw(context, GuiIconResources.CUBE, buttonX + 40, buttonY,
            status.viewport3D ? Canvas.GAUGE_PURPLE : muted);
        GuiIconResources.draw(context, GuiIconResources.BRUSH, buttonX + 60, buttonY,
            status.gradientBuilder ? Canvas.GAUGE_AMBER : muted);
        GuiIconResources.draw(context, GuiIconResources.HISTORY, buttonX + 80, buttonY,
            status.history ? Canvas.GAUGE_AMBER : muted);

        buttonY += 15;

        // 하단 줄: 5개 버튼 (기능 6-10)
        GuiIconResources.draw(context, GuiIconResources.SETTINGS, buttonX, buttonY,
            status.propertyFilter ? Canvas.GAUGE_GREEN : muted);
        GuiIconResources.draw(context, GuiIconResources.TOOLS, buttonX + 20, buttonY,
            status.radialMenu ? Semantic.DANGER : muted);
        GuiIconResources.draw(context, GuiIconResources.FOLDER, buttonX + 40, buttonY,
            status.customCollections ? Canvas.GAUGE_CYAN : muted);
        GuiIconResources.draw(context, GuiIconResources.CLIPBOARD, buttonX + 60, buttonY,
            status.shareCodec ? Canvas.GAUGE_BLUE : muted);
        GuiIconResources.draw(context, GuiIconResources.INFO, buttonX + 80, buttonY,
            status.stateInspector ? Canvas.GAUGE_PURPLE : muted);
    }

    private void renderCategoryCheckboxes(DrawContext context, int startX, int categoryY,
                                         int panelWidth, TextRenderer textRenderer) {
        var categories = categoryManager.getCategories();
        var enabledMap = categoryManager.getEnabledMap();
        int categorySpacing = (panelWidth - 10) / CATEGORIES_PER_ROW;
        int textCol = EditorStyle.get(EditorStyle.Token.TEXT);
        int mutedCol = EditorStyle.get(EditorStyle.Token.TEXT_MUTED);

        for (int i = 0; i < categories.length; i++) {
            var category = categories[i];
            int col = i % CATEGORIES_PER_ROW;
            int row = i / CATEGORIES_PER_ROW;
            int catX = startX + 5 + (col * categorySpacing);
            int catY = categoryY + (row * 18);

            boolean checked = Boolean.TRUE.equals(enabledMap.get(category));
            renderCheckbox(context, catX, catY, checked);
            context.drawTextWithShadow(textRenderer, category.getLabel(),
                catX + CHECKBOX_SIZE + 6, catY + 1, checked ? textCol : mutedCol);
        }
    }

    private void renderCheckbox(DrawContext context, int x, int y, boolean checked) {
        int borderColor = EditorStyle.get(EditorStyle.Token.BORDER);
        int fillColor = checked ? Semantic.SUCCESS : EditorStyle.get(EditorStyle.Token.BUTTON);
        context.fill(x, y, x + CHECKBOX_SIZE, y + CHECKBOX_SIZE, borderColor);
        context.fill(x + 1, y + 1, x + CHECKBOX_SIZE - 1, y + CHECKBOX_SIZE - 1, fillColor);

        if (checked) {
            context.fill(x + 3, y + 5, x + 5, y + 7, Semantic.ICON_WHITE);
            context.fill(x + 5, y + 7, x + 9, y + 3, Semantic.ICON_WHITE);
        }
    }

    private void renderSearchBox(DrawContext context, int startX, int searchY,
                                int panelWidth, TextRenderer textRenderer, EnhancedCreativeTabManager enhancedTab) {
        int searchBoxX = startX + 5;
        int searchBoxWidth = panelWidth - 90;
        int searchBoxHeight = 18;

        int searchBoxBg = UIThemeManager.getColor("surface");
        int searchBoxBorder = UIThemeManager.getColor("primary");
        context.fill(searchBoxX, searchY, searchBoxX + searchBoxWidth, searchY + searchBoxHeight, searchBoxBg);
        context.fill(searchBoxX, searchY, searchBoxX + searchBoxWidth, searchY + 1, searchBoxBorder);

        String displayText = searchManager.isSearching() && !searchManager.getSearchQuery().isEmpty() ?
            searchManager.getSearchQuery() : Text.translatable("gui.creative.inv.search_placeholder").getString();
        int textColor = searchManager.isSearching() && !searchManager.getSearchQuery().isEmpty() ?
            UIThemeManager.getColor("text_primary") : UIThemeManager.getColor("text_tertiary");
        context.drawTextWithShadow(textRenderer, displayText,
            searchBoxX + 5, searchY + 5, textColor);

        var status = enhancedTab.getFeatureStatus();
        int muted = EditorStyle.get(EditorStyle.Token.TEXT_MUTED);

        // 그라데이션 빌더 단축 버튼
        int gradientBtnX = searchBoxX + searchBoxWidth + 5;
        GuiIconResources.draw(context, GuiIconResources.BRUSH, gradientBtnX, searchY + 1,
            status.gradientBuilder ? Canvas.GAUGE_AMBER : muted);

        // 공유 코덱 단축 버튼
        int shareBtnX = gradientBtnX + 20;
        GuiIconResources.draw(context, GuiIconResources.CLIPBOARD, shareBtnX, searchY + 1,
            status.shareCodec ? Canvas.GAUGE_BLUE : muted);
    }

    private void renderItemGrid(DrawContext context, int startX, int gridY,
                               int panelWidth, TextRenderer textRenderer, int scrollOffset,
                               EnhancedCreativeTabManager enhancedTab) {
        MinecraftClient client = MinecraftClient.getInstance();
        if (client.player == null) return;

        List<ItemStack> items = searchManager.isSearching() ?
            searchManager.getSearchResults() :
            categoryManager.getFilteredItems();

        int slotsPerRow = 8;
        int maxRows = 6;
        int gridHeight = maxRows * (SLOT_SIZE + 2);
        int totalItems = items.size();
        int maxItems = slotsPerRow * maxRows;

        int maxScroll = Math.max(0, (totalItems - maxItems + slotsPerRow - 1) / slotsPerRow * slotsPerRow);

        // 스크롤 적용
        int startIndex = scrollOffset;
        int endIndex = Math.min(items.size(), startIndex + maxItems);
        int textCol = EditorStyle.get(EditorStyle.Token.TEXT);
        int mutedCol = EditorStyle.get(EditorStyle.Token.TEXT_MUTED);

        context.drawTextWithShadow(textRenderer, Text.translatable("gui.creative.inv.items_title").getString(), startX, gridY, textCol);
        int gridContentY = gridY + 15;

        for (int index = 0; index < maxItems; index++) {
            int actualIndex = index + startIndex;
            int itemSlotX = startX + ((index % slotsPerRow) * (SLOT_SIZE + 2));
            int itemSlotY = gridContentY + ((index / slotsPerRow) * (SLOT_SIZE + 2));

            if (actualIndex < items.size()) {
                SlotRenderer.renderItemSlot(context, itemSlotX, itemSlotY, items.get(actualIndex), textRenderer);
            } else {
                SlotRenderer.renderEmptySlot(context, itemSlotX, itemSlotY);
            }
        }

        // 스크롤 가이드 표시
        int searchBoxWidth = panelWidth - 90;
        if (maxScroll > 0) {
            GuiIconResources.draw(context, GuiIconResources.EXPAND, startX + searchBoxWidth - 15, gridContentY + gridHeight + 2, mutedCol);
        }
        if (scrollOffset > 0) {
            GuiIconResources.draw(context, GuiIconResources.CONTRACT, startX + searchBoxWidth - 15, gridContentY - 17, mutedCol);
        }

        // ========== 향상된 기능 표시 영역 ==========
        int enhancedY = gridContentY + gridHeight + 20;
        var status = enhancedTab.getFeatureStatus();

        // 히스토리 정보
        java.util.List<Block> history = enhancedTab.getHistoryManager().getRecentBlocks(5);
        if (!history.isEmpty()) {
            context.drawTextWithShadow(textRenderer, Text.translatable("gui.creative.inv.recent_used").getString(), startX, enhancedY, textCol);
            int histX = startX + 5;
            for (int i = 0; i < Math.min(5, history.size()); i++) {
                ItemStack stack = new ItemStack(history.get(i));
                int slotX = histX + (i * 20);
                SlotRenderer.renderItemSlot(context, slotX, enhancedY + 10, stack, textRenderer);
            }
            enhancedY += 35;
        }

        // 팔레트 프리셋 정보
        var presets = PalettePresetManager.getAllPresets();
        if (!presets.isEmpty()) {
            context.drawTextWithShadow(textRenderer,
                GuiText.tr("gui.creative.inv.presets_count", presets.size()).getString(), startX, enhancedY, textCol);
            enhancedY += 12;
        }

        // 커스텀 컬렉션 정보
        var collections = CustomCollectionManager.getAllCollections();
        if (!collections.isEmpty()) {
            context.drawTextWithShadow(textRenderer,
                GuiText.tr("gui.creative.inv.collections_count", collections.size()).getString(), startX, enhancedY, textCol);
            enhancedY += 12;
        }

        // 3D 뷰포트 상태
        if (status.viewport3D) {
            context.drawTextWithShadow(textRenderer,
                Text.translatable("gui.creative.inv.preview_active").getString(), startX, enhancedY, textCol);
            enhancedY += 12;
        }

        // 방사형 메뉴 상태
        if (status.radialMenu) {
            context.drawTextWithShadow(textRenderer,
                Text.translatable("gui.creative.inv.radial_hint").getString(), startX, enhancedY, mutedCol);
            enhancedY += 12;
        }

        // 필터 활성 여부
        if (enhancedTab.getPropertyFilter().getSettings().hasActiveFilters()) {
            context.drawTextWithShadow(textRenderer,
                Text.translatable("gui.creative.inv.filter_active").getString(), startX, enhancedY, Semantic.DANGER);
            enhancedY += 12;
        }

        // NBT 인스펙터 상태
        if (status.stateInspector) {
            context.drawTextWithShadow(textRenderer,
                Text.translatable("gui.creative.inv.nbt_hint").getString(), startX, enhancedY, mutedCol);
        }
    }
}
