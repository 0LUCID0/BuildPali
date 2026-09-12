package dev.buildpali.gui.platform.fabric.v1_21_1.client.screen;

import dev.buildpali.gui.platform.fabric.v1_21_1.client.layout.GuiLayoutConstants;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.panel.DockablePanel;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.ui.UIImageButtonFactory;
import io.wispforest.owo.ui.component.Components;
import io.wispforest.owo.ui.container.Containers;
import io.wispforest.owo.ui.container.FlowLayout;
import io.wispforest.owo.ui.core.Component;
import io.wispforest.owo.ui.core.Insets;
import io.wispforest.owo.ui.core.Sizing;
import io.wispforest.owo.ui.core.Surface;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.ui.UiScale;
import net.minecraft.text.Text;

import static dev.buildpali.gui.platform.fabric.v1_21_1.client.owo.OwoCompat.w;

/**
 * 사이드바 UI 관리자 (Activity Sidebar & Dock Manager)
 * 좌/우 30px 액티비티 바 및 접이식 독을 관리한다.
 * 
 * 중요: 독 크기는 collapse 상태에 따라 동적으로 결정된다.
 * - 펼쳐짐: ACTIVITY_W + DOCK_W
 * - 접힘: COLLAPSED_ACTIVITY_W + 0
 */
public class BuildPaliActivitySidebar {

    private static final int LEFT_ACTIVITY_W = 26; // 26px 슬림 액티비티 레일
    private static final int RIGHT_ACTIVITY_W = 0; // Replaced by panel header dropdown
    private static final int COLLAPSED_ACTIVITY_W = 0;
    public static final int MIN_DOCK_WIDTH = 80;
    public static final int MAX_DOCK_WIDTH = 360;

    // 사용자가 선호하는(리사이즈로 지정한) 독 폭. 창이 다시 넓어지면 이 값으로 복원된다.
    private int currentLeftWidth = GuiLayoutConstants.LEFT_PANEL_WIDTH;
    private int currentRightWidth = GuiLayoutConstants.RIGHT_PANEL_WIDTH;

    // 반응형: 화면 폭에 맞춰 실제로 렌더링되는 독 폭. fitToScreenWidth()가 갱신한다.
    private int effectiveLeftWidth = GuiLayoutConstants.LEFT_PANEL_WIDTH;
    private int effectiveRightWidth = GuiLayoutConstants.RIGHT_PANEL_WIDTH;
    // 3D 뷰포트 최소 보장 비율 (어떤 해상도에서도 중앙 뷰포트 65% 이상 사수)
    private static final float MIN_CENTER_RATIO = 0.65f;
    private static final int MIN_CENTER_WIDTH = 120;
    private int lastScreenWidth = 0;

    private static final int C_TAB_BAR = 0xFF121212;
    private static final int C_BG_DARK = 0xFF161616;

    private final BuildPaliOwoMainScreen mainScreen;
    private FlowLayout leftActivityBar;
    private FlowLayout rightActivityBar;
    private FlowLayout leftDockContainer;
    private FlowLayout rightDockContainer;
    private boolean isLeftSidebarCollapsed = false;
    private boolean isRightSidebarCollapsed = false;
    private boolean isLeftDockCollapsed = false;
    private boolean isRightDockCollapsed = false;

    public BuildPaliActivitySidebar(BuildPaliOwoMainScreen mainScreen) {
        this.mainScreen = mainScreen;
    }

    public FlowLayout createLeftActivityBar() {
        int initialWidth = isLeftSidebarCollapsed ? COLLAPSED_ACTIVITY_W : LEFT_ACTIVITY_W;
        leftActivityBar = Containers.verticalFlow(Sizing.fixed(initialWidth), Sizing.fill());
        leftActivityBar.surface(dev.buildpali.gui.platform.fabric.v1_21_1.client.ui.EditorStyle.surface(dev.buildpali.gui.platform.fabric.v1_21_1.client.ui.EditorStyle.Token.ACTIVITY_BAR));
        rebuildLeftActivityBar();
        return leftActivityBar;
    }

    public FlowLayout createRightActivityBar() {
        rightActivityBar = Containers.verticalFlow(Sizing.fixed(0), Sizing.fill());
        rightActivityBar.surface(Surface.BLANK);
        return rightActivityBar;
    }

    /**
     * 좌측 독 컨테이너 생성
     * 크기는 collapse 상태에 따라 동적으로 결정됨
     */
    public FlowLayout createLeftDockContainer() {
        int initialWidth = (isLeftSidebarCollapsed || isLeftDockCollapsed) ? 0 : effectiveLeftWidth;
        leftDockContainer = Containers.verticalFlow(Sizing.fixed(initialWidth), Sizing.fill());
        leftDockContainer.surface(dev.buildpali.gui.platform.fabric.v1_21_1.client.ui.EditorStyle.surface(dev.buildpali.gui.platform.fabric.v1_21_1.client.ui.EditorStyle.Token.WINDOW_BG)).padding(Insets.of(0));
        return leftDockContainer;
    }

    /**
     * 우측 독 컨테이너 생성
     * 크기는 collapse 상태에 따라 동적으로 결정됨
     */
    public FlowLayout createRightDockContainer() {
        // 초기값: collapse 상태에 따라 크기 결정
        int initialWidth = (isRightSidebarCollapsed || isRightDockCollapsed) ? 0 : effectiveRightWidth;
        rightDockContainer = Containers.verticalFlow(Sizing.fixed(initialWidth), Sizing.fill());
        rightDockContainer.surface(dev.buildpali.gui.platform.fabric.v1_21_1.client.ui.EditorStyle.surface(dev.buildpali.gui.platform.fabric.v1_21_1.client.ui.EditorStyle.Token.WINDOW_BG)).padding(Insets.of(0));
        return rightDockContainer;
    }

    public void toggleLeftDock() {
        if (isLeftSidebarCollapsed) return;
        isLeftDockCollapsed = !isLeftDockCollapsed;
        updateLeftDockSize();
        rebuildLeftActivityBar();
    }

    public void toggleRightDock() {
        if (isRightSidebarCollapsed) return;
        isRightDockCollapsed = !isRightDockCollapsed;
        updateRightDockSize();
        rebuildRightActivityBar();
    }

    public void toggleLeftSidebarCollapse() {
        isLeftSidebarCollapsed = !isLeftSidebarCollapsed;
        if (isLeftSidebarCollapsed) {
            isLeftDockCollapsed = true;
        } else {
            isLeftDockCollapsed = false;
        }
        updateLeftDockSize();
        rebuildLeftActivityBar();
    }

    public void toggleRightSidebarCollapse() {
        isRightSidebarCollapsed = !isRightSidebarCollapsed;
        if (isRightSidebarCollapsed) {
            isRightDockCollapsed = true;
        } else {
            isRightDockCollapsed = false;
        }
        updateRightDockSize();
        rebuildRightActivityBar();
    }

    public void setCollapsedState(boolean leftCollapsed, boolean rightCollapsed) {
        isLeftSidebarCollapsed = leftCollapsed;
        isRightSidebarCollapsed = rightCollapsed;
        isLeftDockCollapsed = isLeftSidebarCollapsed;
        isRightDockCollapsed = isRightSidebarCollapsed;
        updateLeftDockSize();
        updateRightDockSize();
        rebuildLeftActivityBar();
        rebuildRightActivityBar();
    }

    public boolean isLeftDockCollapsed() {
        return isLeftSidebarCollapsed || isLeftDockCollapsed;
    }

    public boolean isRightDockCollapsed() {
        return isRightSidebarCollapsed || isRightDockCollapsed;
    }

    public boolean isLeftSidebarCollapsed() {
        return isLeftSidebarCollapsed;
    }

    public boolean isRightSidebarCollapsed() {
        return isRightSidebarCollapsed;
    }

    public void ensureLeftDockVisible() {
        isLeftSidebarCollapsed = false;
        isLeftDockCollapsed = false;
        updateLeftDockSize();
        rebuildLeftActivityBar();
    }

    public void ensureRightDockVisible() {
        isRightSidebarCollapsed = false;
        isRightDockCollapsed = false;
        updateRightDockSize();
        rebuildRightActivityBar();
    }

    /**
     * 독이 차지하는 실제 픽셀 폭
     * (액티비티 바 + 독 패널)
     */
    public int getLeftReservedWidth() {
        int actW = isLeftSidebarCollapsed ? COLLAPSED_ACTIVITY_W : LEFT_ACTIVITY_W;
        int dockW = (isLeftSidebarCollapsed || isLeftDockCollapsed) ? 0 : effectiveLeftWidth;
        return actW + dockW;
    }

    public int getRightReservedWidth() {
        return (isRightSidebarCollapsed || isRightDockCollapsed) ? 0 : effectiveRightWidth;
    }

    public int getLeftActivityWidth() {
        return isLeftSidebarCollapsed ? COLLAPSED_ACTIVITY_W : LEFT_ACTIVITY_W;
    }

    public int getRightActivityWidth() {
        return 0;
    }

    public int getLeftDockWidth() {
        return (isLeftSidebarCollapsed || isLeftDockCollapsed) ? 0 : effectiveLeftWidth;
    }

    public int getRightDockWidth() {
        return (isRightSidebarCollapsed || isRightDockCollapsed) ? 0 : effectiveRightWidth;
    }

    public void setLeftDockWidth(int width) {
        this.currentLeftWidth = Math.max(MIN_DOCK_WIDTH, Math.min(MAX_DOCK_WIDTH, width));
        this.effectiveLeftWidth = this.currentLeftWidth;
        if (lastScreenWidth > 0) fitToScreenWidth(lastScreenWidth);
        else updateLeftDockSize();
    }

    public void setRightDockWidth(int width) {
        this.currentRightWidth = Math.max(MIN_DOCK_WIDTH, Math.min(MAX_DOCK_WIDTH, width));
        this.effectiveRightWidth = this.currentRightWidth;
        if (lastScreenWidth > 0) fitToScreenWidth(lastScreenWidth);
        else updateRightDockSize();
    }

    /**
     * 화면 폭에 맞춰 좌/우 독 폭을 반응형으로 축소한다.
     * 사용자 선호폭(currentLeft/RightWidth)은 보존하므로 창이 넓어지면 원래 폭으로 복원된다.
     * 두 독이 함께 화면을 넘칠 경우 선호폭 비율대로 축소하고, 그래도 부족하면 독을 숨긴다.
     */
    public void fitToScreenWidth(int screenWidth) {
        this.lastScreenWidth = screenWidth;

        float uiScale = UiScale.effective();
        boolean leftOn  = !(isLeftSidebarCollapsed || isLeftDockCollapsed);
        boolean rightOn = !(isRightSidebarCollapsed || isRightDockCollapsed);
        int leftAct  = isLeftSidebarCollapsed  ? COLLAPSED_ACTIVITY_W : LEFT_ACTIVITY_W;
        int rightAct = 0;

        // 초소형 화면 (가상 너비 460 미만)인 경우 기본 접힘 처리하여 100% 뷰포트 확보
        if (screenWidth < 460 && !isLeftSidebarCollapsed && !isRightSidebarCollapsed) {
            this.isLeftSidebarCollapsed = true;
            this.isLeftDockCollapsed = true;
            this.isRightSidebarCollapsed = true;
            this.isRightDockCollapsed = true;
            leftOn = false;
            rightOn = false;
            leftAct = COLLAPSED_ACTIVITY_W;
        }

        // 반응형 상한선: 단일 패널이 화면 폭의 18%를 넘지 못하도록 캡(Cap) 적용
        int maxPanelCap = Math.max(80, (int) Math.floor(screenWidth * 0.18f));
        int prefLeftDock = Math.min(currentLeftWidth, Math.max(60, maxPanelCap - leftAct));
        int prefRightDock = Math.min(currentRightWidth, maxPanelCap);

        // 사용자 UI 배율(Axiom globalScale 대응)을 선호폭에 곱해 에디터 크롬을 스케일링한다.
        int prefLeft  = leftOn  ? Math.round(prefLeftDock  * uiScale) : 0;
        int prefRight = rightOn ? Math.round(prefRightDock * uiScale) : 0;
        int minCenter = Math.max(MIN_CENTER_WIDTH, Math.round(screenWidth * MIN_CENTER_RATIO * uiScale));

        int budget = screenWidth - leftAct - rightAct - minCenter;
        int effLeft = prefLeft;
        int effRight = prefRight;
        int total = prefLeft + prefRight;
        if (total > budget && total > 0) {
            if (budget <= 0) {
                effLeft = 0;
                effRight = 0;
            } else {
                double scale = (double) budget / total;
                effLeft  = (int) Math.floor(prefLeft  * scale);
                effRight = (int) Math.floor(prefRight * scale);
            }
        }
        this.effectiveLeftWidth = Math.max(0, effLeft);
        this.effectiveRightWidth = Math.max(0, effRight);
        updateLeftDockSize();
        updateRightDockSize();
    }

    public void updateLeftDockSize() {
        if (leftDockContainer != null) {
            int newWidth = (isLeftSidebarCollapsed || isLeftDockCollapsed) ? 0 : effectiveLeftWidth;
            leftDockContainer.sizing(Sizing.fixed(newWidth), Sizing.fill());
        }
        if (leftActivityBar != null) {
            int newWidth = isLeftSidebarCollapsed ? COLLAPSED_ACTIVITY_W : LEFT_ACTIVITY_W;
            leftActivityBar.sizing(Sizing.fixed(newWidth), Sizing.fill());
        }
    }

    public void updateRightDockSize() {
        if (rightDockContainer != null) {
            int newWidth = (isRightSidebarCollapsed || isRightDockCollapsed) ? 0 : effectiveRightWidth;
            rightDockContainer.sizing(Sizing.fixed(newWidth), Sizing.fill());
        }
        if (rightActivityBar != null) {
            rightActivityBar.sizing(Sizing.fixed(0), Sizing.fill());
        }
    }

    private void rebuildLeftActivityBar() {
        if (leftActivityBar == null) return;
        leftActivityBar.clearChildren();
        leftActivityBar.padding(isLeftSidebarCollapsed ? Insets.of(2) : Insets.of(4, 1, 4, 1));
        leftActivityBar.gap(isLeftSidebarCollapsed ? 2 : 4);

        if (isLeftSidebarCollapsed) {
            return;
        }

        leftActivityBar.child(w(UIImageButtonFactory.create(GuiIconResources.TOOLS, 24, Text.translatable("gui.activity.tools").getString(), b -> {
            if (mainScreen != null) mainScreen.selectLeftToolMenu(mainScreen.getLeftToolMenu());
        })));
    }

    private void rebuildRightActivityBar() {
        if (rightActivityBar == null) return;
        rightActivityBar.clearChildren();
        rightActivityBar.padding(isRightSidebarCollapsed ? Insets.of(2) : Insets.of(4, 3, 4, 3));
        rightActivityBar.gap(isRightSidebarCollapsed ? 2 : 4);

        if (isRightSidebarCollapsed) {
            return;
        }

        rightActivityBar.child(w(UIImageButtonFactory.create(GuiIconResources.AI, 24, "AI Copilot", b -> {
            if (mainScreen != null) mainScreen.activateRightPanel(DockablePanel.PanelType.AI);
        })));
        rightActivityBar.child(w(UIImageButtonFactory.create(GuiIconResources.CLIPBOARD, 24, Text.translatable("gui.activity.properties").getString(), b -> {
            if (mainScreen != null) mainScreen.activateRightPanel(DockablePanel.PanelType.PROPERTIES);
        })));
        rightActivityBar.child(w(UIImageButtonFactory.create(GuiIconResources.HISTORY, 24, Text.translatable("gui.activity.history").getString(), b -> {
            if (mainScreen != null) mainScreen.activateRightPanel(DockablePanel.PanelType.HISTORY);
        })));
        rightActivityBar.child(w(UIImageButtonFactory.create(GuiIconResources.HELP, 24, Text.translatable("gui.activity.region_info").getString(), b -> {
            if (mainScreen != null) mainScreen.activateRightPanel(DockablePanel.PanelType.REGION_INFO);
        })));
    }

    public FlowLayout getLeftDockContainer() { return leftDockContainer; }
    public FlowLayout getRightDockContainer() { return rightDockContainer; }

}
