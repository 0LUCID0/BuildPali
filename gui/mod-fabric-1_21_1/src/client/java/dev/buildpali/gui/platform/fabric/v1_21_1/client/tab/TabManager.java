package dev.buildpali.gui.platform.fabric.v1_21_1.client.tab;

import dev.buildpali.gui.platform.fabric.v1_21_1.client.panel.DockablePanel;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.ui.EditorStyle;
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
        /** 필수 모듈이 없어서 비활성화된 탭 */
        public boolean disabled = false;
        /** 비활성화된 경우 표시할 필수 모듈 이름 */
        public String requiredModule = null;

        public Tab(String name, DockablePanel panel, boolean canClose) {
            this.name = name;
            this.panel = panel;
            this.canClose = canClose;
        }

        /** 비활성 탭 생성 헬퍼 */
        public static Tab disabled(String name, DockablePanel panel, String requiredModule) {
            Tab t = new Tab(name, panel, true);
            t.disabled = true;
            t.requiredModule = requiredModule;
            return t;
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

        // ========== SCISSOR 적용: 탭 바 영역만 렌더링 ==========
        context.enableScissor(x, y, x + maxWidth, y + tabHeight);

        try {
            // 탭 바 배경 (포커싱된 경우 강조)
            int bgColor = isFocused ? EditorStyle.get(EditorStyle.Token.BUTTON) : EditorStyle.get(EditorStyle.Token.WINDOW_BG);
            context.fill(x, y, x + maxWidth, y + tabHeight, bgColor);

            // 탭 위 포커스 강조선 (포커싱된 경우)
            if (isFocused) {
                context.fill(x, y, x + maxWidth, y + 2, EditorStyle.get(EditorStyle.Token.ACCENT));
            }

            // 탭 아래 구분선
            int bottomLineColor = isFocused ? EditorStyle.get(EditorStyle.Token.ACCENT) : EditorStyle.get(EditorStyle.Token.BORDER);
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
                if (isActive && !tab.disabled) {
                    // 활성 탭: 테마 색상 + 하단 강조선
                    int activeBgColor = EditorStyle.get(EditorStyle.Token.SECTION_BG);
                    context.fill(tabX, tabY, tabX + tabWidth, tabY + tabHeight, activeBgColor);
                    // 하단 강조선 (주요 색상)
                    context.fill(tabX, tabY + tabHeight - 3, tabX + tabWidth, tabY + tabHeight - 1, EditorStyle.get(EditorStyle.Token.ACCENT));
                } else if (tab.disabled) {
                    // 비활성(모듈 미로드) 탭: 비활성 토큰 + 상단 경고선
                    int disabledBg = EditorStyle.get(EditorStyle.Token.BUTTON_DISABLED);
                    context.fill(tabX, tabY, tabX + tabWidth, tabY + tabHeight, disabledBg);
                    // 상단 빨간 줄
                    context.fill(tabX, tabY, tabX + tabWidth, tabY + 2, EditorStyle.semanticDangerText());
                } else if (isHovered) {
                    // 호버 탭: 약간 밝게
                    int hoverBgColor = EditorStyle.get(EditorStyle.Token.BUTTON_HOVERED);
                    context.fill(tabX, tabY, tabX + tabWidth, tabY + tabHeight, hoverBgColor);
                }

                // 탭 구분선 (우측)
                if (i < numTabs - 1) {
                    int dividerColor = EditorStyle.get(EditorStyle.Token.BORDER);
                    context.fill(tabX + tabWidth - 1, tabY + 4, tabX + tabWidth, tabY + tabHeight - 4, dividerColor);
                }

                // 탭 텍스트 (패딩 조정)
                String displayName = tab.disabled ? "" + tab.name : tab.name;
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

                int textColor;
                if (tab.disabled) {
                    textColor = EditorStyle.get(EditorStyle.Token.TEXT_MUTED);
                } else {
                    textColor = (isActive || isHovered)
                        ? EditorStyle.get(EditorStyle.Token.TEXT)
                        : EditorStyle.get(EditorStyle.Token.TEXT_MUTED);
                }
                context.drawTextWithShadow(textRenderer, displayName,
                    tabX + 8, tabY + 8, textColor);

                // 닫기 버튼 (닫을 수 있는 탭만)
                if (tab.canClose) {
                    int closeX = tabX + tabWidth - 18;
                    int closeY = tabY + 7;
                    int closeSize = 12;

                    boolean closeHovered = mouseX >= closeX && mouseX < closeX + closeSize &&
                                          mouseY >= closeY && mouseY < closeY + closeSize;

                    int dangerCol = EditorStyle.semanticDangerText();
                    if (closeHovered) {
                        context.fill(closeX - 3, closeY - 3, closeX + closeSize + 3, closeY + closeSize + 3,
                            EditorStyle.withAlpha(dangerCol, 0x55));
                    }

                    // X 표시 (간단한 디자인)
                    int closeColor = closeHovered ? dangerCol : EditorStyle.get(EditorStyle.Token.TEXT_MUTED);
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
        } finally {
            // ========== SCISSOR 해제 ==========
            context.disableScissor();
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

                // 비활성(모듈 미로드) 탭: 클릭 무시 (닫기만 허용)
                if (tab.disabled) {
                    // 닫기 버튼만 허용
                    if (tab.canClose) {
                        int closeX = tabX + tabWidth - 18;
                        int closeY = tabY + 7;
                        int closeSize = 12;
                        if (mouseX >= closeX && mouseX < closeX + closeSize &&
                            mouseY >= closeY && mouseY < closeY + closeSize) {
                            closeTab(i);
                            return true;
                        }
                    }
                    // 클릭은 소비하되 활성화 안 함 (아무 패널도 열지 않음)
                    return true;
                }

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
     * 탭 드래그 중 패널 위치만 업데이트
     * dockMode를 FLOATING으로 설정하여 render() 호출 시
     * 패널 위치가 고정된 좌표로 되돌아가지 않도록 합니다.
     */
    public void updateTabDrag(double mouseX, double mouseY, int targetDockMode) {
        if (draggedTabIndex == -1 || draggedTabIndex >= tabs.size()) return;

        DockablePanel panel = tabs.get(draggedTabIndex).panel;
        if (panel != null) {
            // 드래그 중: FLOATING 모드로 설정 (위치를 고정하기 위해)
            panel.dockMode = 2; // FLOATING = 2

            // 패널 위치를 마우스 위치에 따라 직접 제어
            panel.x = (int) mouseX - panel.width / 2;
            panel.y = (int) Math.max(40 + 26, mouseY - 15);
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
