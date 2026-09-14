package dev.buildpali.gui.platform.fabric.v1_21_1.client.render;

import dev.buildpali.gui.platform.fabric.v1_21_1.client.render.creative.*;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.render.inventory.PlayerInventoryRenderer;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.gui.DrawContext;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.GuiStateManager;

/**
 * 패널 콘텐츠 렌더러 - 퍼사드 패턴
 *
 * 단일 책임 원칙(SRP)을 준수하여 리팩토링됨:
 * - 이 클래스는 단순히 호출을 각 전문 클래스에 위임하는 역할만 수행
 * - 실제 렌더링과 로직은 각 책임별 클래스에서 처리
 *
 * 책임 분리:
 * - CreativeInventoryRenderer: 크리에이티브 렌더링
 * - CreativeInventoryHandler: 크리에이티브 인터랙션
 * - PlayerInventoryRenderer: 플레이어 인벤토리 렌더링
 * - CreativeCategoryManager: 카테고리 관리
 * - CreativeSearchManager: 검색 관리
 * - EnhancedFeaturePanelManager: 향상된 기능 패널 관리
 */
@Environment(EnvType.CLIENT)
public class PanelContentRenderer {

    // 크리에이티브 관련 컴포넌트
    private static final CreativeCategoryManager categoryManager = new CreativeCategoryManager();
    private static final CreativeSearchManager searchManager = new CreativeSearchManager(categoryManager);
    private static final EnhancedFeaturePanelManager featurePanelManager = new EnhancedFeaturePanelManager();

    private static final CreativeInventoryRenderer creativeRenderer =
        new CreativeInventoryRenderer(categoryManager, searchManager, featurePanelManager);

    private static final CreativeInventoryHandler creativeHandler =
        new CreativeInventoryHandler(categoryManager, searchManager, featurePanelManager);

    // 플레이어 인벤토리 렌더러
    private static final PlayerInventoryRenderer playerInventoryRenderer = new PlayerInventoryRenderer();

    /**
     * GuiStateManager 설정 (렌더링 전에 호출)
     */
    public static void setStateManager(GuiStateManager stateManager) {
        playerInventoryRenderer.setStateManager(stateManager);
    }

    // ========== 크리에이티브 인벤토리 ==========

    /**
     * 크리에이티브 인벤토리 렌더링
     */
    public static void renderCreativeInventory(DrawContext context, int startX, int startY,
                                              int panelWidth, TextRenderer textRenderer) {
        creativeRenderer.render(context, startX, startY, panelWidth, textRenderer,
            creativeHandler.getScrollOffset());
    }

    /**
     * 크리에이티브 카테고리 클릭 처리
     */
    public static boolean handleCreativeCategoryClick(double mouseX, double mouseY, int startX,
                                                     int startY, int panelWidth, TextRenderer textRenderer) {
        return creativeHandler.handleCategoryClick(mouseX, mouseY, startX, startY, panelWidth, textRenderer);
    }

    /**
     * 크리에이티브 아이템 클릭 처리
     */
    public static boolean handleCreativeItemClick(double mouseX, double mouseY, int startX,
                                                 int startY, int button) {
        return creativeHandler.handleItemClick(mouseX, mouseY, startX, startY, button);
    }

    /**
     * 크리에이티브 스크롤 처리
     */
    public static void handleCreativeScroll(double scrollDelta, int startX, int startY,
                                           int panelWidth, int panelHeight) {
        creativeHandler.handleScroll(scrollDelta);
    }

    /**
     * 검색 박스 클릭 처리
     */
    public static boolean handleCreativeSearchBoxClick(double mouseX, double mouseY, int startX,
                                                      int categoryY, int panelWidth) {
        return creativeHandler.handleSearchBoxClick(mouseX, mouseY, startX, categoryY, panelWidth);
    }

    /**
     * 검색 입력 처리
     */
    public static void handleCreativeSearchInput(String character) {
        if (character.equals("\b")) {
            creativeHandler.handleBackspace();
        } else if (character.length() == 1 && Character.isLetterOrDigit(character.charAt(0))) {
            creativeHandler.handleSearchInput(character.toLowerCase());
        }
    }

    /**
     * 검색 초기화
     */
    public static void clearCreativeSearch() {
        creativeHandler.clearSearch();
    }

    // ========== 플레이어 인벤토리 ==========

    /**
     * 플레이어 인벤토리 렌더링
     */
    public static void renderInventoryContent(DrawContext context, int startX, int startY,
                                             TextRenderer textRenderer) {
        playerInventoryRenderer.render(context, startX, startY, textRenderer);
    }

    /**
     * 손 교체 버튼 렌더링
     */
    public static void renderHandSwapButton(DrawContext context, int offhandSlotX, int offhandSlotY) {
        playerInventoryRenderer.renderHandSwapButton(context, offhandSlotX, offhandSlotY);
    }

    /**
     * 손 교체 버튼 클릭 처리
     */
    public static boolean handleHandSwapButtonClick(double mouseX, double mouseY,
                                                   int offhandSlotX, int offhandSlotY) {
        return playerInventoryRenderer.handleHandSwapButtonClick(mouseX, mouseY,
            offhandSlotX, offhandSlotY);
    }

    // ========== 향상된 기능 패널 오픈 상태 조회 API ==========

    public static boolean isColorFilterPanelOpen() {
        return featurePanelManager.isPanelOpen(0);
    }

    public static boolean isPropertyFilterPanelOpen() {
        return featurePanelManager.isPanelOpen(5);
    }

    public static boolean isCustomCollectionsPanelOpen() {
        return featurePanelManager.isPanelOpen(7);
    }

    public static boolean isBlockStateInspectorPanelOpen() {
        return featurePanelManager.isPanelOpen(9);
    }

    public static boolean isGradientBuilderPanelOpen() {
        return featurePanelManager.isPanelOpen(3);
    }

    public static boolean isShareCodecPanelOpen() {
        return featurePanelManager.isPanelOpen(8);
    }

    // ========== owo-lib 연동 API ==========

    /**
     * owo-lib 검색바에서 검색어를 설정한다.
     */
    public static void setSearchQuery(String query) {
        if (query == null || query.isEmpty()) {
            creativeHandler.clearSearch();
        } else {
            searchManager.setSearchQuery(query);
        }
    }

    /**
     * owo-lib 카테고리 버튼 클릭 시 해당 카테고리 활성화 토글.
     */
    public static void toggleCategory(String categoryLabel) {
        for (CreativeCategoryManager.CreativeCategory cat : categoryManager.getCategories()) {
            if (cat.getLabel().equals(categoryLabel)) {
                categoryManager.toggleCategory(cat);
                return;
            }
        }
    }

    /**
     * 모든 카테고리를 한번에 켜거나 끈다.
     */
    public static void setAllCategories(boolean enabled) {
        for (CreativeCategoryManager.CreativeCategory cat : categoryManager.getCategories()) {
            categoryManager.getEnabledMap().put(cat, enabled);
        }
        categoryManager.clearCache();
    }

    /**
     * 현재 검색어를 반환한다.
     */
    public static String getCurrentSearchQuery() {
        return searchManager.getSearchQuery();
    }

    public static boolean isCreativeSearchActive() {
        return searchManager.isSearching();
    }
}
