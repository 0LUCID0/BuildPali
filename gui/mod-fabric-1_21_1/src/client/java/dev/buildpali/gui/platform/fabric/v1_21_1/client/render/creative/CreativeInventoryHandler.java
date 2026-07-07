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
 * - 아이템 그리드 클릭 처리 (마우스 좌/우/휠 클릭을 Minecraft 인벤토리에 매핑)
 * - 검색 박스 및 내장 보조 기능 단축 버튼 클릭 처리
 * - 마우스 휠 스크롤 처리 (행 단위 스크롤)
 * - 향상된 기능 버튼 클릭 및 패널 인터랙션 위임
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
     * 카테고리 및 상단 기능 버튼 클릭 처리
     */
    public boolean handleCategoryClick(double mouseX, double mouseY, int startX, int startY,
                                       int panelWidth, TextRenderer textRenderer) {
        // 1. 향상된 기능 패널 내부 인터랙션 처리 (최우선)
        if (featurePanelManager.handleInteractions(mouseX, mouseY, startX, startY, panelWidth)) {
            return true;
        }

        int categoryY = startY + 15;

        // 2. 향상된 기능 버튼 클릭 처리
        if (handleEnhancedFeatureButtonClick(mouseX, mouseY, startX, categoryY, panelWidth)) {
            return true;
        }

        categoryY += 30;

        // 3. 카테고리 체크박스 클릭 처리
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
                scrollOffset = 0; // 카테고리 변경 시 스크롤 리셋
                return true;
            }
        }

        // 4. 검색 바 및 단축 버튼 클릭 처리
        int searchY = categoryY + 50;
        int searchBoxX = startX + 5;
        int searchBoxWidth = panelWidth - 90;
        int searchBoxHeight = 18;

        if (mouseX >= searchBoxX && mouseX < searchBoxX + searchBoxWidth &&
            mouseY >= searchY && mouseY < searchY + searchBoxHeight) {
            searchManager.startSearching();
            return true;
        }

        // 그라데이션 빌더 단축 버튼 클릭 (기능 4)
        int gradientBtnX = searchBoxX + searchBoxWidth + 5;
        if (mouseX >= gradientBtnX && mouseX < gradientBtnX + 15 &&
            mouseY >= searchY + 5 && mouseY < searchY + 5 + 15) {
            featurePanelManager.togglePanel(3);
            return true;
        }

        // 공유 코덱 단축 버튼 클릭 (기능 9)
        int shareBtnX = gradientBtnX + 20;
        if (mouseX >= shareBtnX && mouseX < shareBtnX + 15 &&
            mouseY >= searchY + 5 && mouseY < searchY + 5 + 15) {
            featurePanelManager.togglePanel(8);
            return true;
        }

        return false;
    }

    /**
     * 상단 기능 버튼 10개 클릭 감지
     */
    private boolean handleEnhancedFeatureButtonClick(double mouseX, double mouseY,
                                                     int startX, int categoryY, int panelWidth) {
        int buttonY = categoryY;
        int buttonX = startX + panelWidth - 160;
        int buttonSize = 15;

        // 상단 줄: 5개 버튼 (기능 1-5 -> panelIndex 0-4)
        // 0: Color Filter, 1: Palette Presets, 2: 3D Viewport, 3: Gradient Builder, 4: History
        for (int i = 0; i < 5; i++) {
            if (mouseX >= buttonX + (i * 20) && mouseX < buttonX + (i * 20) + buttonSize &&
                mouseY >= buttonY && mouseY < buttonY + buttonSize) {
                featurePanelManager.togglePanel(i);
                return true;
            }
        }

        buttonY += 15;

        // 하단 줄: 5개 버튼 (기능 6-10 -> panelIndex 5-9)
        // 5: Property Filter, 6: Radial Menu, 7: Custom Collections, 8: Share Codec, 9: State Inspector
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
     * 아이템 그리드 클릭 처리
     */
    public boolean handleItemClick(double mouseX, double mouseY, int startX, int startY, int button) {
        int categoryY = startY + 15;
        int gridY = categoryY + 50 + 15; // 카테고리 영역 + 검색 바
        int slotsPerRow = 8;
        int maxRows = 6;

        if (mouseX < startX || mouseX >= startX + (slotsPerRow * (SLOT_SIZE + 2)) ||
            mouseY < gridY || mouseY >= gridY + (maxRows * (SLOT_SIZE + 2))) {
            return false;
        }

        int relativeX = (int)(mouseX - startX) / (SLOT_SIZE + 2);
        int relativeY = (int)(mouseY - gridY) / (SLOT_SIZE + 2);
        int gridIndex = relativeY * slotsPerRow + relativeX;
        int actualIndex = gridIndex + scrollOffset;

        List<ItemStack> items = searchManager.isSearching() ?
            searchManager.getSearchResults() :
            categoryManager.getFilteredItems();

        if (actualIndex >= items.size()) {
            return false;
        }

        MinecraftClient client = MinecraftClient.getInstance();
        if (client.player == null) return false;

        ItemStack clickedItem = items.get(actualIndex).copy();

        if (button == 0) {
            // 좌클릭: 최대 개수를 마우스 커서에 들기
            clickedItem.setCount(clickedItem.getMaxCount());
            client.player.currentScreenHandler.setCursorStack(clickedItem);
            return true;
        } else if (button == 1) {
            // 우클릭: 1개만 마우스 커서에 들기 (혹은 기존 커서와 동일하면 +1개)
            clickedItem.setCount(1);
            ItemStack cursorStack = client.player.currentScreenHandler.getCursorStack();
            if (cursorStack.isEmpty()) {
                client.player.currentScreenHandler.setCursorStack(clickedItem);
            } else if (ItemStack.areItemsAndComponentsEqual(cursorStack, clickedItem)) {
                if (cursorStack.getCount() < cursorStack.getMaxCount()) {
                    cursorStack.increment(1);
                }
            } else {
                client.player.currentScreenHandler.setCursorStack(clickedItem);
            }
            return true;
        } else if (button == 2) {
            // 휠클릭: 플레이어 인벤토리 빈 공간에 추가
            for (int i = 0; i < 36; i++) {
                ItemStack slot = client.player.getInventory().getStack(i);
                if (slot.isEmpty()) {
                    ItemStack toAdd = clickedItem.copy();
                    toAdd.setCount(toAdd.getMaxCount());
                    client.player.getInventory().setStack(i, toAdd);
                    return true;
                } else if (ItemStack.areItemsAndComponentsEqual(slot, clickedItem)) {
                    int spaceLeft = slot.getMaxCount() - slot.getCount();
                    if (spaceLeft > 0) {
                        int toAdd = Math.min(spaceLeft, clickedItem.getMaxCount());
                        slot.increment(toAdd);
                        return true;
                    }
                }
            }
            return false;
        }

        return false;
    }

    /**
     * 검색 박스 클릭 활성화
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
     * 검색 텍스트 입력 처리
     */
    public void handleSearchInput(String character) {
        searchManager.addCharacter(character);
        scrollOffset = 0; // 검색어 변경 시 스크롤 리셋
    }

    /**
     * Backspace 키 처리
     */
    public void handleBackspace() {
        searchManager.handleBackspace();
        scrollOffset = 0;
    }

    /**
     * 마우스 휠 스크롤 처리 (행 단위 스크롤)
     */
    public void handleScroll(double scrollDelta) {
        List<ItemStack> items = searchManager.isSearching() ?
            searchManager.getSearchResults() :
            categoryManager.getFilteredItems();

        int slotsPerRow = 8;
        int maxRows = 6;

        int totalRows = (items.size() + slotsPerRow - 1) / slotsPerRow;
        maxScroll = Math.max(0, (totalRows - maxRows) * slotsPerRow);

        int scrollAmount = scrollDelta > 0 ? -slotsPerRow : slotsPerRow;
        scrollOffset += scrollAmount;
        scrollOffset = Math.max(0, Math.min(scrollOffset, maxScroll));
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
