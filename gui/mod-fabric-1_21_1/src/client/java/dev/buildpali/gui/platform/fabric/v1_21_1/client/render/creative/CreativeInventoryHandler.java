package dev.buildpali.gui.platform.fabric.v1_21_1.client.render.creative;

import dev.buildpali.gui.platform.fabric.v1_21_1.client.render.creative.CreativeCategoryManager.CreativeCategory;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.item.ItemStack;

import java.util.List;

/**
 * 크리에이티브 인벤토리 인터랙션 처리 클래스
 *
 * 책임:
 * - 카테고리 체크박스 클릭 처리
 * - 아이템 그리드 클릭 처리
 * - 검색 박스 클릭 처리
 * - 스크롤 처리
 * - 향상된 기능 버튼 클릭 처리
 */
public class CreativeInventoryHandler {

    private static final int SLOT_SIZE = 18;
    private static final int CHECKBOX_SIZE = 10;
    private static final int CATEGORIES_PER_ROW = 3;

    private final CreativeCategoryManager categoryManager;
    private final CreativeSearchManager searchManager;
    private final EnhancedFeaturePanelManager featurePanelManager;

    private int scrollOffset = 0;
    private int maxScroll = 0;

    public CreativeInventoryHandler(CreativeCategoryManager categoryManager,
                                   CreativeSearchManager searchManager,
                                   EnhancedFeaturePanelManager featurePanelManager) {
        this.categoryManager = categoryManager;
        this.searchManager = searchManager;
        this.featurePanelManager = featurePanelManager;
    }

    /**
     * 카테고리 클릭 처리
     */
    public boolean handleCategoryClick(double mouseX, double mouseY, int startX, int startY,
                                      int panelWidth, TextRenderer textRenderer) {
        // 향상된 기능 패널 인터랙션 처리
        if (featurePanelManager.handleInteractions(mouseX, mouseY, startX, startY, panelWidth)) {
            return true;
        }

        int categoryY = startY + 45; // 타이틀(15) + 버튼(30)

        // 향상된 기능 버튼 클릭 처리
        if (handleEnhancedFeatureButtonClick(mouseX, mouseY, startX, categoryY, panelWidth)) {
            return true;
        }

        // 카테고리 체크박스 클릭
        CreativeCategory[] categories = categoryManager.getCategories();
        int categorySpacing = (panelWidth - 10) / CATEGORIES_PER_ROW;

        for (int i = 0; i < categories.length; i++) {
            CreativeCategory category = categories[i];
            int col = i % CATEGORIES_PER_ROW;
            int row = i / CATEGORIES_PER_ROW;
            int catX = startX + 5 + (col * categorySpacing);
            int catY = categoryY + (row * 18);
            int labelWidth = textRenderer.getWidth(category.getLabel());

            if (mouseX >= catX && mouseX <= catX + CHECKBOX_SIZE + 6 + labelWidth &&
                mouseY >= catY && mouseY <= catY + CHECKBOX_SIZE + 4) {
                categoryManager.toggleCategory(category);
                scrollOffset = 0;
                return true;
            }
        }

        return false;
    }

    /**
     * 향상된 기능 버튼 클릭 처리
     */
    private boolean handleEnhancedFeatureButtonClick(double mouseX, double mouseY,
                                                     int startX, int categoryY, int panelWidth) {
        int buttonY = categoryY - 30;
        int buttonX = startX + panelWidth - 160;
        int buttonSize = 15;

        // 상단 줄 (기능 1-5)
        for (int i = 0; i < 5; i++) {
            if (mouseX >= buttonX + (i * 20) && mouseX < buttonX + (i * 20) + buttonSize &&
                mouseY >= buttonY && mouseY < buttonY + buttonSize) {
                featurePanelManager.togglePanel(i);
                return true;
            }
        }

        // 하단 줄 (기능 6-10)
        buttonY += 15;
        for (int i = 5; i < 10; i++) {
            if (mouseX >= buttonX + ((i - 5) * 20) && mouseX < buttonX + ((i - 5) * 20) + buttonSize &&
                mouseY >= buttonY && mouseY < buttonY + buttonSize) {
                featurePanelManager.togglePanel(i);
                return true;
            }
        }

        return false;
    }

    /**
     * 아이템 클릭 처리
     */
    public boolean handleItemClick(double mouseX, double mouseY, int startX, int startY, int button) {
        MinecraftClient client = MinecraftClient.getInstance();
        if (client.player == null) return false;

        int gridY = startY + 45 + 50 + 30; // 타이틀 + 버튼 + 카테고리 + 검색
        int slotsPerRow = 8;
        int maxRows = 6;

        List<ItemStack> items = searchManager.isSearching() ?
            searchManager.getSearchResults() :
            categoryManager.getFilteredItems();

        int startIndex = scrollOffset;
        int endIndex = Math.min(items.size(), startIndex + (slotsPerRow * maxRows));

        for (int idx = startIndex; idx < endIndex; idx++) {
            int relIdx = idx - startIndex;
            int row = relIdx / slotsPerRow;
            int col = relIdx % slotsPerRow;

            int itemSlotX = startX + (col * (SLOT_SIZE + 2));
            int itemSlotY = gridY + (row * (SLOT_SIZE + 2));

            if (mouseX >= itemSlotX && mouseX < itemSlotX + SLOT_SIZE &&
                mouseY >= itemSlotY && mouseY < itemSlotY + SLOT_SIZE) {

                ItemStack stack = items.get(idx).copy();

                if (button == 0) { // 좌클릭
                    client.player.getInventory().setStack(client.player.getInventory().selectedSlot, stack);
                } else if (button == 1) { // 우클릭
                    stack.setCount(1);
                    client.player.getInventory().setStack(client.player.getInventory().selectedSlot, stack);
                }

                return true;
            }
        }

        return false;
    }

    /**
     * 검색 박스 클릭 처리
     */
    public boolean handleSearchBoxClick(double mouseX, double mouseY, int startX, int categoryY, int panelWidth) {
        int searchY = categoryY + 50;
        int searchBoxX = startX + 5;
        int searchBoxWidth = panelWidth - 90;
        int searchBoxHeight = 18;

        if (mouseX >= searchBoxX && mouseX < searchBoxX + searchBoxWidth &&
            mouseY >= searchY && mouseY < searchY + searchBoxHeight) {
            searchManager.startSearching();
            return true;
        }

        return false;
    }

    /**
     * 검색 입력 처리
     */
    public void handleSearchInput(String character) {
        searchManager.addCharacter(character);
    }

    /**
     * Backspace 처리
     */
    public void handleBackspace() {
        searchManager.handleBackspace();
    }

    /**
     * 스크롤 처리
     */
    public void handleScroll(double scrollDelta) {
        List<ItemStack> items = searchManager.isSearching() ?
            searchManager.getSearchResults() :
            categoryManager.getFilteredItems();

        int slotsPerRow = 8;
        int maxRows = 6;
        int maxVisibleItems = slotsPerRow * maxRows;

        if (items.size() > maxVisibleItems) {
            maxScroll = items.size() - maxVisibleItems;
            scrollOffset -= (int) (scrollDelta * slotsPerRow);
            scrollOffset = Math.max(0, Math.min(maxScroll, scrollOffset));
        }
    }

    /**
     * 검색 초기화
     */
    public void clearSearch() {
        searchManager.clear();
        scrollOffset = 0;
    }

    /**
     * 현재 스크롤 오프셋 반환
     */
    public int getScrollOffset() {
        return scrollOffset;
    }
}

