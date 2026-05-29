package dev.buildpali.gui.platform.fabric.v1_21_1.client.render.creative;

import dev.buildpali.gui.platform.fabric.v1_21_1.client.creative.EnhancedCreativeTabManager;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.render.SlotRenderer;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.item.ItemStack;

import java.util.List;

/**
 * 크리에이티브 인벤토리 렌더링 전담 클래스
 *
 * 책임:
 * - 크리에이티브 아이템 그리드 렌더링
 * - 카테고리 체크박스 렌더링
 * - 검색 바 렌더링
 * - 향상된 기능 버튼 렌더링
 */
@Environment(EnvType.CLIENT)
public class CreativeInventoryRenderer {

    private static final int SLOT_SIZE = 18;
    private static final int CHECKBOX_SIZE = 10;
    private static final int CATEGORIES_PER_ROW = 3;

    private final CreativeCategoryManager categoryManager;
    private final CreativeSearchManager searchManager;

    public CreativeInventoryRenderer(CreativeCategoryManager categoryManager,
                                    CreativeSearchManager searchManager) {
        this.categoryManager = categoryManager;
        this.searchManager = searchManager;
    }

    /**
     * 크리에이티브 인벤토리 렌더링
     */
    public void render(DrawContext context, int startX, int startY, int panelWidth,
                      TextRenderer textRenderer, int scrollOffset) {

        // 향상된 크리에이티브 탭 매니저 초기화
        EnhancedCreativeTabManager enhancedTab = EnhancedCreativeTabManager.getInstance();
        if (!enhancedTab.isInitialized()) {
            enhancedTab.initialize();
        }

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
        renderSearchBox(context, startX, searchY, panelWidth, textRenderer);

        int gridY = searchY + 30;

        // 아이템 그리드 렌더링
        renderItemGrid(context, startX, gridY, panelWidth, textRenderer, scrollOffset);
    }

    private void renderTitle(DrawContext context, int startX, int startY,
                           TextRenderer textRenderer, EnhancedCreativeTabManager enhancedTab) {
        var status = enhancedTab.getFeatureStatus();
        String title = String.format("§l크리에이티브 §7(%d/10 기능)", status.getActiveCount());
        context.drawTextWithShadow(textRenderer, title, startX, startY, 0xFFFFFF);
    }

    private void renderEnhancedFeatureButtons(DrawContext context, int startX, int categoryY,
                                             int panelWidth, TextRenderer textRenderer,
                                             EnhancedCreativeTabManager enhancedTab) {
        int buttonY = categoryY;
        int buttonX = startX + panelWidth - 160;
        var status = enhancedTab.getFeatureStatus();

        // 상단 줄: 5개 버튼 (기능 1-5)
        context.drawTextWithShadow(textRenderer, "§6🎨", buttonX, buttonY,
            status.colorFilter ? 0xFFFFAA00 : 0xFF888888);
        context.drawTextWithShadow(textRenderer, "§e💾", buttonX + 20, buttonY,
            status.palettePresets ? 0xFFFFDD00 : 0xFF888888);
        context.drawTextWithShadow(textRenderer, "§d🔮", buttonX + 40, buttonY,
            status.viewport3D ? 0xFFDD00DD : 0xFF888888);
        context.drawTextWithShadow(textRenderer, "§e🌈", buttonX + 60, buttonY,
            status.gradientBuilder ? 0xFFFFAA00 : 0xFF888888);
        context.drawTextWithShadow(textRenderer, "§e⏱", buttonX + 80, buttonY,
            status.history ? 0xFFFFAA00 : 0xFF888888);

        buttonY += 15;

        // 하단 줄: 5개 버튼 (기능 6-10)
        context.drawTextWithShadow(textRenderer, "§a⚙", buttonX, buttonY,
            status.propertyFilter ? 0xFF00FF00 : 0xFF888888);
        context.drawTextWithShadow(textRenderer, "§c⭕", buttonX + 20, buttonY,
            status.radialMenu ? 0xFFFF0000 : 0xFF888888);
        context.drawTextWithShadow(textRenderer, "§b📁", buttonX + 40, buttonY,
            status.customCollections ? 0xFF00AAFF : 0xFF888888);
        context.drawTextWithShadow(textRenderer, "§9📤", buttonX + 60, buttonY,
            status.shareCodec ? 0xFF0088FF : 0xFF888888);
        context.drawTextWithShadow(textRenderer, "§d⚡", buttonX + 80, buttonY,
            status.stateInspector ? 0xFFFF00FF : 0xFF888888);
    }

    private void renderCategoryCheckboxes(DrawContext context, int startX, int categoryY,
                                         int panelWidth, TextRenderer textRenderer) {
        var categories = categoryManager.getCategories();
        var enabledMap = categoryManager.getEnabledMap();
        int categorySpacing = (panelWidth - 10) / CATEGORIES_PER_ROW;

        for (int i = 0; i < categories.length; i++) {
            var category = categories[i];
            int col = i % CATEGORIES_PER_ROW;
            int row = i / CATEGORIES_PER_ROW;
            int catX = startX + 5 + (col * categorySpacing);
            int catY = categoryY + (row * 18);

            boolean checked = Boolean.TRUE.equals(enabledMap.get(category));
            renderCheckbox(context, catX, catY, checked);
            context.drawTextWithShadow(textRenderer, category.getLabel(),
                catX + CHECKBOX_SIZE + 6, catY, checked ? 0xFFFFFF : 0xFF888888);
        }
    }

    private void renderCheckbox(DrawContext context, int x, int y, boolean checked) {
        context.fill(x, y, x + CHECKBOX_SIZE, y + CHECKBOX_SIZE, 0xFF3E3E3E);
        context.fill(x + 1, y + 1, x + CHECKBOX_SIZE - 1, y + CHECKBOX_SIZE - 1, 0xFF1C1C1C);

        if (checked) {
            context.fill(x + 2, y + 2, x + CHECKBOX_SIZE - 2, y + CHECKBOX_SIZE - 2, 0xFF00FF00);
        }
    }

    private void renderSearchBox(DrawContext context, int startX, int searchY,
                                int panelWidth, TextRenderer textRenderer) {
        int searchBoxX = startX + 5;
        int searchBoxWidth = panelWidth - 90;
        int searchBoxHeight = 18;

        // 검색 박스 배경
        context.fill(searchBoxX, searchY, searchBoxX + searchBoxWidth, searchY + searchBoxHeight, 0xFF3E3E3E);
        context.fill(searchBoxX + 1, searchY + 1, searchBoxX + searchBoxWidth - 1,
            searchY + searchBoxHeight - 1, 0xFF1C1C1C);

        // 검색 텍스트 또는 플레이스홀더
        String displayText = searchManager.isSearching() ?
            searchManager.getSearchQuery() + "_" : "§7검색...";
        context.drawTextWithShadow(textRenderer, displayText,
            searchBoxX + 5, searchY + 5, 0xFFFFFF);
    }

    private void renderItemGrid(DrawContext context, int startX, int gridY,
                               int panelWidth, TextRenderer textRenderer, int scrollOffset) {
        MinecraftClient client = MinecraftClient.getInstance();
        if (client.player == null) return;

        List<ItemStack> items = searchManager.isSearching() ?
            searchManager.getSearchResults() :
            categoryManager.getFilteredItems();

        int slotsPerRow = 8;
        int maxRows = 6;
        int gridHeight = maxRows * (SLOT_SIZE + 2);

        // 스크롤 적용
        int startIndex = scrollOffset;
        int endIndex = Math.min(items.size(), startIndex + (slotsPerRow * maxRows));

        if (!items.isEmpty()) {
            for (int idx = startIndex; idx < endIndex; idx++) {
                int relIdx = idx - startIndex;
                int row = relIdx / slotsPerRow;
                int col = relIdx % slotsPerRow;

                int itemSlotX = startX + (col * (SLOT_SIZE + 2));
                int itemSlotY = gridY + (row * (SLOT_SIZE + 2));

                ItemStack stack = items.get(idx);
                SlotRenderer.renderItemSlot(context, itemSlotX, itemSlotY, stack, textRenderer);
            }
        } else {
            // 빈 슬롯 표시
            for (int row = 0; row < maxRows; row++) {
                for (int col = 0; col < slotsPerRow; col++) {
                    int itemSlotX = startX + (col * (SLOT_SIZE + 2));
                    int itemSlotY = gridY + (row * (SLOT_SIZE + 2));
                    SlotRenderer.renderEmptySlot(context, itemSlotX, itemSlotY);
                }
            }
        }
    }
}

