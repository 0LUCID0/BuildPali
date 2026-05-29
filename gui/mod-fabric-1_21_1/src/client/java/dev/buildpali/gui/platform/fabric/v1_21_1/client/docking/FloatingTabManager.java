package dev.buildpali.gui.platform.fabric.v1_21_1.client.docking;

import dev.buildpali.gui.platform.fabric.v1_21_1.client.panel.DockablePanel;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.tab.TabManager;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.ui.UIThemeManager;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.font.TextRenderer;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * 플로팅 탭 관리자 - 독립적인 탭 및 패널을 자유롭게 배치
 *
 * 기능:
 * - 패널을 자유로운 위치에 배치
 * - 마우스로 드래그하여 이동
 * - 모서리에서 드래그하여 리사이징
 * - 타이틀 바 클릭하여 제거
 * - Z-order 관리 (맨 앞으로 가져오기)
 */
@Environment(EnvType.CLIENT)
public class FloatingTabManager {
    private static final Logger LOGGER = LoggerFactory.getLogger("buildpali-floating-tab");

    private final TabManager tabManager;
    private final String panelId;

    // 위치 및 크기
    public int x;
    public int y;
    public int width;
    public int height;

    // 최소 크기
    private static final int MIN_WIDTH = 200;
    private static final int MIN_HEIGHT = 150;
    private static final int TITLE_BAR_HEIGHT = 25;
    private static final int RESIZE_EDGE = 5;

    // 드래그 상태
    private boolean isDragging = false;
    private double dragOffsetX = 0;
    private double dragOffsetY = 0;

    // 리사이징 상태
    private boolean isResizingRight = false;
    private boolean isResizingBottom = false;

    public FloatingTabManager(String panelId, TabManager tabManager, int x, int y, int width, int height) {
        this.panelId = panelId;
        this.tabManager = tabManager;
        this.x = x;
        this.y = y;
        this.width = Math.max(MIN_WIDTH, width);
        this.height = Math.max(MIN_HEIGHT, height);
    }

    /**
     * 패널 렌더링
     */
    public void render(DrawContext context, TextRenderer textRenderer, double mouseX, double mouseY, int screenWidth, int screenHeight) {
        // 화면 경계 내에 유지
        if (x + width > screenWidth) x = screenWidth - width;
        if (y + height > screenHeight) y = screenHeight - height;
        if (x < 0) x = 0;
        if (y < 0) y = 0;

        // 배경 렌더링
        int bgColor = UIThemeManager.getColor("surface");
        int borderColor = UIThemeManager.getColor("border");
        context.fill(x, y, x + width, y + height, bgColor);

        // 타이틀 바
        int titleBgColor = UIThemeManager.getColor("primary");
        boolean titleHovered = mouseX >= x && mouseX < x + width - 20 && mouseY >= y && mouseY < y + TITLE_BAR_HEIGHT;
        context.fill(x, y, x + width, y + TITLE_BAR_HEIGHT, titleHovered ? 0xFF4A90E2 : titleBgColor);

        // 타이틀 텍스트
        String title = panelId;
        int activeIndex = tabManager.getActiveTabIndex();
        if (activeIndex >= 0 && activeIndex < tabManager.getTabs().size()) {
            TabManager.Tab activeTab = tabManager.getTabs().get(activeIndex);
            title = activeTab.name;
        }
        context.drawTextWithShadow(textRenderer, title, x + 5, y + 8, 0xFFFFFFFF);

        // 닫기 버튼 (X)
        int closeX = x + width - 18;
        int closeY = y + 3;
        boolean closeHovered = mouseX >= closeX && mouseX < closeX + 16 && mouseY >= closeY && mouseY < closeY + 16;
        int closeColor = closeHovered ? 0xFFFF6B6B : 0xFF888888;
        context.drawCenteredTextWithShadow(textRenderer, "X", closeX + 8, closeY + 4, closeColor);

        // 탭 바 렌더링
        int tabsY = y + TITLE_BAR_HEIGHT;
        tabManager.renderTabs(context, x, tabsY, width, textRenderer, mouseX, mouseY);

        // 패널 콘텐츠 영역
        DockablePanel activePanel = tabManager.getActivePanel();
        if (activePanel != null) {
            // 플로팅 패널의 위치와 크기 설정
            activePanel.x = x;
            activePanel.y = y + TITLE_BAR_HEIGHT + 26; // 타이틀 바 + 탭 바 높이
            activePanel.width = width;
            activePanel.height = height - TITLE_BAR_HEIGHT - 26;
            activePanel.dockMode = 2; // FLOATING 모드

            // 패널 컨텐츠 렌더링
            activePanel.render(context, (int)mouseX, (int)mouseY, textRenderer,
                screenWidth, screenHeight, width, width, y);
        }

        // 테두리 렌더링
        context.fill(x - 1, y - 1, x + width + 1, y + 1, borderColor);           // 위
        context.fill(x - 1, y + height - 1, x + width + 1, y + height, borderColor); // 아래
        context.fill(x - 1, y, x + 1, y + height, borderColor);                  // 왼쪽
        context.fill(x + width - 1, y, x + width + 1, y + height, borderColor);  // 오른쪽

        // 리사이징 핸들 (모서리)
        renderResizeHandle(context, mouseX, mouseY);
    }

    /**
     * 리사이징 핸들 렌더링
     */
    private void renderResizeHandle(DrawContext context, double mouseX, double mouseY) {
        int handleColor = UIThemeManager.getColor("border");
        int hoverColor = UIThemeManager.getColor("primary");

        // 오른쪽 아래 리사이징 핸들
        int handleX = x + width - RESIZE_EDGE;
        int handleY = y + height - RESIZE_EDGE;
        boolean resizeHovered = mouseX >= handleX && mouseX < x + width && mouseY >= handleY && mouseY < y + height;

        context.fill(handleX, handleY, x + width, y + height, resizeHovered ? hoverColor : handleColor);
    }

    /**
     * 마우스 클릭 처리
     */
    public boolean mouseClicked(double mouseX, double mouseY) {
        // 닫기 버튼 클릭
        int closeX = x + width - 18;
        int closeY = y + 3;
        if (mouseX >= closeX && mouseX < closeX + 16 && mouseY >= closeY && mouseY < closeY + 16) {
            LOGGER.info("Closing floating panel: {}", panelId);
            return false; // 제거하도록 신호
        }

        // 타이틀 바 드래그 시작
        if (mouseX >= x && mouseX < x + width && mouseY >= y && mouseY < y + TITLE_BAR_HEIGHT) {
            isDragging = true;
            dragOffsetX = mouseX - x;
            dragOffsetY = mouseY - y;
            LOGGER.info("Started dragging floating panel: {}", panelId);
            return true;
        }

        // 리사이징 시작
        int handleX = x + width - RESIZE_EDGE;
        int handleY = y + height - RESIZE_EDGE;
        if (mouseX >= handleX && mouseX < x + width && mouseY >= handleY && mouseY < y + height) {
            isResizingRight = true;
            isResizingBottom = true;
            LOGGER.info("Started resizing floating panel: {}", panelId);
            return true;
        }

        // 패널 콘텐츠 영역 클릭 - DockablePanel에서 처리
        DockablePanel activePanel = tabManager.getActivePanel();
        if (activePanel != null && mouseX >= x && mouseX < x + width &&
            mouseY >= y + TITLE_BAR_HEIGHT && mouseY < y + height) {

            // 탭 클릭 확인
            if (mouseY >= y + TITLE_BAR_HEIGHT && mouseY < y + TITLE_BAR_HEIGHT + 26) {
                tabManager.handleTabClick(mouseX, mouseY, x, y + TITLE_BAR_HEIGHT, width);
                return true;
            }

            // 패널 내용 클릭 확인 (인벤토리 슬롯 등)
            return true; // 패널 내부에서 처리
        }

        return false;
    }

    /**
     * 마우스 드래그 처리
     */
    public void mouseDragged(double mouseX, double mouseY) {
        if (isDragging) {
            x = (int)(mouseX - dragOffsetX);
            y = (int)(mouseY - dragOffsetY);
        }

        if (isResizingRight || isResizingBottom) {
            if (isResizingRight) {
                width = Math.max(MIN_WIDTH, (int)(mouseX - x));
            }
            if (isResizingBottom) {
                height = Math.max(MIN_HEIGHT, (int)(mouseY - y));
            }
        }
    }

    /**
     * 마우스 버튼 놓기
     */
    public void mouseReleased() {
        isDragging = false;
        isResizingRight = false;
        isResizingBottom = false;
    }

    /**
     * 마우스 오버 확인
     */
    public boolean isMouseOver(double mouseX, double mouseY) {
        return mouseX >= x && mouseX < x + width && mouseY >= y && mouseY < y + height;
    }

    /**
     * 클릭된 슬롯 가져오기
     */
    public int getClickedSlot(double mouseX, double mouseY) {
        DockablePanel activePanel = tabManager.getActivePanel();
        if (activePanel != null) {
            return activePanel.getClickedSlot(mouseX, mouseY);
        }
        return -1;
    }

    /**
     * 패널 ID 가져오기
     */
    public String getPanelId() {
        return panelId;
    }

    /**
     * 탭 매니저 가져오기
     */
    public TabManager getTabManager() {
        return tabManager;
    }

    /**
     * 활성 탭의 패널 가져오기
     */
    public DockablePanel getActivePanel() {
        return tabManager.getActivePanel();
    }
}

