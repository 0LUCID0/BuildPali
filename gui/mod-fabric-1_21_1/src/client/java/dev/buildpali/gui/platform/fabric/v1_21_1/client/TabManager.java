package dev.buildpali.gui.platform.fabric.v1_21_1.client;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.font.TextRenderer;

import java.util.ArrayList;
import java.util.List;

/**
 * 탭 매니저 - 브라우저 스타일 탭 UI 컨테이너
 *
 * 역할:
 * - 탭 UI 렌더링 및 레이아웃
 * - 탭 추가/제거/전환
 * - 탭 드래그 & 도킹
 * - 탭 리사이징
 * - 포커싱 상태 관리
 *
 * 제외된 역할 (DockablePanel 또는 별도 핸들러로 분리):
 * - 패널 내부 콘텐츠 렌더링
 * - 비즈니스 로직 (인벤토리, 크리에이티브 등)
 * - 이벤트 처리 (클릭, 드래그 등 - 패널에 위임)
 */
@Environment(EnvType.CLIENT)
public class TabManager {
    private final List<Tab> tabs = new ArrayList<>();
    private int activeTabIndex = 0;
    private int hoveredTabIndex = -1;
    private int draggedTabIndex = -1;
    private double dragStartX = 0;
    private boolean isFocused = false; // 포커싱 상태 (시각적 강조용)

    /**
     * 탭 - 패널을 감싸는 UI 컨테이너
     */
    public static class Tab {
        public String name;
        public DockablePanel panel; // 탭에 부착된 패널
        public boolean canClose;

        public Tab(String name, DockablePanel panel, boolean canClose) {
            this.name = name;
            this.panel = panel;
            this.canClose = canClose;
        }
    }

    public TabManager() {
    }

    // ========== 포커싱 관리 ==========

    /**
     * 탭 매니저 포커스 설정 (시각적 강조)
     */
    public void setFocused(boolean focused) {
        this.isFocused = focused;
    }

    /**
     * 탭 매니저 포커스 상태 확인
     */
    public boolean isFocused() {
        return isFocused;
    }

    public void addTab(String name, DockablePanel panel, boolean canClose) {
        tabs.add(new Tab(name, panel, canClose));
    }

    public List<Tab> getTabs() {
        return tabs;
    }

    public void setActiveTab(int index) {
        if (index >= 0 && index < tabs.size()) {
            activeTabIndex = index;
        }
    }

    public DockablePanel getActivePanel() {
        if (activeTabIndex >= 0 && activeTabIndex < tabs.size()) {
            return tabs.get(activeTabIndex).panel;
        }
        return null;
    }

    public int getActiveTabIndex() {
        return activeTabIndex;
    }

    /**
     * 탭 바 렌더링 (상단)
     */
    public void renderTabs(DrawContext context, int x, int y, int maxWidth, TextRenderer textRenderer, double mouseX, double mouseY) {
        if (tabs.isEmpty()) return;

        int tabHeight = 26;
        hoveredTabIndex = -1;

        // 동적 탭 너비 계산 (균등 분배)
        int numTabs = tabs.size();
        int tabWidth = maxWidth / Math.max(1, numTabs);

        // 탭 바 배경 (포커싱된 경우 강조)
        int bgColor = isFocused ? 0xFF252525 : 0xFF1E1E1E;
        context.fill(x, y, x + maxWidth, y + tabHeight, bgColor);

        // 탭 위 포커스 강조선 (포커싱된 경우)
        if (isFocused) {
            context.fill(x, y, x + maxWidth, y + 2, 0xFF4A9EFF);
        }

        // 탭 아래 구분선
        int bottomLineColor = isFocused ? 0xFF4A9EFF : 0xFF3E3E3E;
        context.fill(x, y + tabHeight - 1, x + maxWidth, y + tabHeight, bottomLineColor);

        for (int i = 0; i < numTabs; i++) {
            Tab tab = tabs.get(i);
            int tabX = x + (i * tabWidth);
            int tabY = y;

            boolean isActive = i == activeTabIndex;
            boolean isHovered = mouseX >= tabX && mouseX < tabX + tabWidth &&
                              mouseY >= tabY && mouseY < tabY + tabHeight;

            if (isHovered) {
                hoveredTabIndex = i;
            }

            // 탭 배경
            if (isActive) {
                // 활성 탭: 밝은 배경 + 하단 강조선
                context.fill(tabX, tabY, tabX + tabWidth, tabY + tabHeight, 0xFF2E2E2E);
                // 하단 강조선 (밝은 파란색)
                context.fill(tabX, tabY + tabHeight - 3, tabX + tabWidth, tabY + tabHeight - 1, 0xFF4A9EFF);
            } else if (isHovered) {
                // 호버 탭: 약간 밝게
                context.fill(tabX, tabY, tabX + tabWidth, tabY + tabHeight, 0xFF252525);
            }

            // 탭 구분선 (우측)
            if (i < numTabs - 1) {
                context.fill(tabX + tabWidth - 1, tabY + 4, tabX + tabWidth, tabY + tabHeight - 4, 0xFF333333);
            }

            // 탭 텍스트 (패딩 조정)
            String displayName = tab.name;
            int textWidth = textRenderer.getWidth(displayName);
            int maxTextWidth = tabWidth - 35; // 닫기 버튼 여백

            if (textWidth > maxTextWidth) {
                // 텍스트가 너무 길면 자르기
                while (textWidth > maxTextWidth && displayName.length() > 3) {
                    displayName = displayName.substring(0, displayName.length() - 1);
                    textWidth = textRenderer.getWidth(displayName + "...");
                }
                displayName += "...";
            }

            int textColor = isActive ? 0xFFFFFFFF : (isHovered ? 0xFFDDDDDD : 0xFFAAAAAA);
            context.drawTextWithShadow(textRenderer, displayName,
                tabX + 8, tabY + 8, textColor);

            // 닫기 버튼 (닫을 수 있는 탭만)
            if (tab.canClose) {
                int closeX = tabX + tabWidth - 18;
                int closeY = tabY + 7;
                int closeSize = 12;

                boolean closeHovered = mouseX >= closeX && mouseX < closeX + closeSize &&
                                      mouseY >= closeY && mouseY < closeY + closeSize;

                if (closeHovered) {
                    context.fill(closeX - 3, closeY - 3, closeX + closeSize + 3, closeY + closeSize + 3, 0x55FF4444);
                }

                // X 표시 (간단한 디자인)
                int closeColor = closeHovered ? 0xFFFF6666 : 0xFF888888;
                // 대각선 1 (\)
                context.fill(closeX + 2, closeY + 2, closeX + 3, closeY + 3, closeColor);
                context.fill(closeX + 3, closeY + 3, closeX + 4, closeY + 4, closeColor);
                context.fill(closeX + 4, closeY + 4, closeX + 5, closeY + 5, closeColor);
                context.fill(closeX + 5, closeY + 5, closeX + 6, closeY + 6, closeColor);
                context.fill(closeX + 6, closeY + 6, closeX + 7, closeY + 7, closeColor);
                context.fill(closeX + 7, closeY + 7, closeX + 8, closeY + 8, closeColor);

                // 대각선 2 (/)
                context.fill(closeX + 8, closeY + 2, closeX + 9, closeY + 3, closeColor);
                context.fill(closeX + 7, closeY + 3, closeX + 8, closeY + 4, closeColor);
                context.fill(closeX + 6, closeY + 4, closeX + 7, closeY + 5, closeColor);
                context.fill(closeX + 5, closeY + 5, closeX + 6, closeY + 6, closeColor);
                context.fill(closeX + 4, closeY + 6, closeX + 5, closeY + 7, closeColor);
                context.fill(closeX + 3, closeY + 7, closeX + 4, closeY + 8, closeColor);
            }
        }
    }

    /**
     * 탭 클릭 처리
     */
    public boolean handleTabClick(double mouseX, double mouseY, int x, int y, int maxWidth) {
        if (tabs.isEmpty()) return false;

        int tabHeight = 26;
        int numTabs = tabs.size();
        int tabWidth = maxWidth / Math.max(1, numTabs);

        for (int i = 0; i < numTabs; i++) {
            Tab tab = tabs.get(i);
            int tabX = x + (i * tabWidth);
            int tabY = y;

            if (mouseX >= tabX && mouseX < tabX + tabWidth &&
                mouseY >= tabY && mouseY < tabY + tabHeight) {

                // 닫기 버튼 클릭 확인
                if (tab.canClose) {
                    int closeX = tabX + tabWidth - 18;
                    int closeY = tabY + 7;
                    int closeSize = 12;

                    if (mouseX >= closeX && mouseX < closeX + closeSize &&
                        mouseY >= closeY && mouseY < closeY + closeSize) {
                        // 탭 닫기
                        closeTab(i);
                        return true;
                    }
                }

                // 탭 활성화
                setActiveTab(i);
                return true;
            }
        }

        return false;
    }

    public void closeTab(int index) {
        if (index >= 0 && index < tabs.size()) {
            Tab tab = tabs.get(index);
            if (!tab.canClose) return;

            tabs.remove(index);

            // 활성 탭 인덱스 조정
            if (activeTabIndex >= tabs.size()) {
                activeTabIndex = Math.max(0, tabs.size() - 1);
            }
        }
    }

    public Tab removeTab(int index) {
        if (index >= 0 && index < tabs.size()) {
            Tab removed = tabs.remove(index);
            if (activeTabIndex >= tabs.size()) {
                activeTabIndex = Math.max(0, tabs.size() - 1);
            }
            return removed;
        }
        return null;
    }

    public void addTab(Tab tab) {
        if (tab != null) {
            tabs.add(tab);
        }
    }

    public int getHoveredTabIndex() {
        return hoveredTabIndex;
    }

    public boolean isMouseOverTab(double mouseX, double mouseY) {
        if (tabs.isEmpty()) return false;
        // 탭 바 영역 확인은 외부에서 처리
        return hoveredTabIndex != -1;
    }

    public int getClickedTab(double mouseX, double mouseY) {
        return hoveredTabIndex;
    }

    public void selectTab(int index) {
        setActiveTab(index);
    }

    /**
     * 탭 드래그 시작
     */
    public boolean startTabDrag(double mouseX, double mouseY, int tabBarX, int tabBarY, int maxWidth) {
        if (tabs.isEmpty()) return false;

        int tabHeight = 26;
        int numTabs = tabs.size();
        int tabWidth = maxWidth / Math.max(1, numTabs);

        // 탭 영역 확인
        if (mouseY < tabBarY || mouseY >= tabBarY + tabHeight) {
            return false;
        }

        for (int i = 0; i < numTabs; i++) {
            int tabX = tabBarX + (i * tabWidth);
            if (mouseX >= tabX && mouseX < tabX + tabWidth) {
                draggedTabIndex = i;
                dragStartX = mouseX;
                setActiveTab(i);
                return true;
            }
        }
        return false;
    }

    /**
     * 탭 드래그 중
     */
    public void updateTabDrag(double mouseX, double mouseY, int targetDockMode) {
        if (draggedTabIndex == -1 || draggedTabIndex >= tabs.size()) return;

        DockablePanel panel = tabs.get(draggedTabIndex).panel;
        if (panel != null) {
            // 드래그로 도킹 모드 변경
            panel.dockMode = targetDockMode;
        }
    }

    /**
     * 탭 드래그 종료
     */
    public void endTabDrag() {
        draggedTabIndex = -1;
    }

    public int getDraggedTabIndex() {
        return draggedTabIndex;
    }
}
