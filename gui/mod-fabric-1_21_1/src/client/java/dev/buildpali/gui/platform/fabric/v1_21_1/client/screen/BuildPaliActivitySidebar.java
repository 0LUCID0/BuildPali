package dev.buildpali.gui.platform.fabric.v1_21_1.client.screen;

import dev.buildpali.gui.platform.fabric.v1_21_1.client.layout.GuiLayoutConstants;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.panel.DockablePanel;
import io.wispforest.owo.ui.component.Components;
import io.wispforest.owo.ui.container.Containers;
import io.wispforest.owo.ui.container.FlowLayout;
import io.wispforest.owo.ui.core.Component;
import io.wispforest.owo.ui.core.Insets;
import io.wispforest.owo.ui.core.Sizing;
import io.wispforest.owo.ui.core.Surface;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;

import static dev.buildpali.gui.platform.fabric.v1_21_1.client.owo.OwoCompat.size;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.owo.OwoCompat.tooltip;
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

    private static final int ACTIVITY_W = 30;
    private static final int COLLAPSED_ACTIVITY_W = 0;
    private static final int LEFT_W = GuiLayoutConstants.LEFT_PANEL_WIDTH;
    private static final int RIGHT_W = GuiLayoutConstants.RIGHT_PANEL_WIDTH;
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
        int initialWidth = isLeftSidebarCollapsed ? COLLAPSED_ACTIVITY_W : ACTIVITY_W;
        leftActivityBar = Containers.verticalFlow(Sizing.fixed(initialWidth), Sizing.fill());
        leftActivityBar.surface(Surface.flat(C_TAB_BAR));
        rebuildLeftActivityBar();
        return leftActivityBar;
    }

    public FlowLayout createRightActivityBar() {
        int initialWidth = isRightSidebarCollapsed ? COLLAPSED_ACTIVITY_W : ACTIVITY_W;
        rightActivityBar = Containers.verticalFlow(Sizing.fixed(initialWidth), Sizing.fill());
        rightActivityBar.surface(Surface.flat(C_TAB_BAR));
        rebuildRightActivityBar();
        return rightActivityBar;
    }

    /**
     * 좌측 독 컨테이너 생성
     * 크기는 collapse 상태에 따라 동적으로 결정됨
     */
    public FlowLayout createLeftDockContainer() {
        // 초기값: collapse 상태에 따라 크기 결정
        int initialWidth = (isLeftSidebarCollapsed || isLeftDockCollapsed) ? 0 : LEFT_W;
        leftDockContainer = Containers.verticalFlow(Sizing.fixed(initialWidth), Sizing.fill());
        leftDockContainer.surface(Surface.flat(C_BG_DARK)).padding(Insets.of(0));
        return leftDockContainer;
    }

    /**
     * 우측 독 컨테이너 생성
     * 크기는 collapse 상태에 따라 동적으로 결정됨
     */
    public FlowLayout createRightDockContainer() {
        // 초기값: collapse 상태에 따라 크기 결정
        int initialWidth = (isRightSidebarCollapsed || isRightDockCollapsed) ? 0 : RIGHT_W;
        rightDockContainer = Containers.verticalFlow(Sizing.fixed(initialWidth), Sizing.fill());
        rightDockContainer.surface(Surface.flat(C_BG_DARK)).padding(Insets.of(0));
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
        int actW = isLeftSidebarCollapsed ? COLLAPSED_ACTIVITY_W : ACTIVITY_W;
        int dockW = (isLeftSidebarCollapsed || isLeftDockCollapsed) ? 0 : LEFT_W;
        return actW + dockW;
    }

    public int getRightReservedWidth() {
        int actW = isRightSidebarCollapsed ? COLLAPSED_ACTIVITY_W : ACTIVITY_W;
        int dockW = (isRightSidebarCollapsed || isRightDockCollapsed) ? 0 : RIGHT_W;
        return actW + dockW;
    }

    public int getLeftActivityWidth() {
        return isLeftSidebarCollapsed ? COLLAPSED_ACTIVITY_W : ACTIVITY_W;
    }

    public int getRightActivityWidth() {
        return isRightSidebarCollapsed ? COLLAPSED_ACTIVITY_W : ACTIVITY_W;
    }

    public int getLeftDockWidth() {
        return (isLeftSidebarCollapsed || isLeftDockCollapsed) ? 0 : LEFT_W;
    }

    public int getRightDockWidth() {
        return (isRightSidebarCollapsed || isRightDockCollapsed) ? 0 : RIGHT_W;
    }

    private void updateLeftDockSize() {
        if (leftDockContainer != null) {
            int newWidth = (isLeftSidebarCollapsed || isLeftDockCollapsed) ? 0 : LEFT_W;
            leftDockContainer.sizing(Sizing.fixed(newWidth), Sizing.fill());
        }
        if (leftActivityBar != null) {
            int newWidth = isLeftSidebarCollapsed ? COLLAPSED_ACTIVITY_W : ACTIVITY_W;
            leftActivityBar.sizing(Sizing.fixed(newWidth), Sizing.fill());
        }
    }

    private void updateRightDockSize() {
        if (rightDockContainer != null) {
            int newWidth = (isRightSidebarCollapsed || isRightDockCollapsed) ? 0 : RIGHT_W;
            rightDockContainer.sizing(Sizing.fixed(newWidth), Sizing.fill());
        }
        if (rightActivityBar != null) {
            int newWidth = isRightSidebarCollapsed ? COLLAPSED_ACTIVITY_W : ACTIVITY_W;
            rightActivityBar.sizing(Sizing.fixed(newWidth), Sizing.fill());
        }
    }

    private void rebuildLeftActivityBar() {
        if (leftActivityBar == null) return;
        leftActivityBar.clearChildren();
        leftActivityBar.padding(isLeftSidebarCollapsed ? Insets.of(2) : Insets.of(4, 3, 4, 3));
        leftActivityBar.gap(isLeftSidebarCollapsed ? 2 : 4);

        if (isLeftSidebarCollapsed) {
            return;
        }

        leftActivityBar.child(w(iconBtn(GuiIconResources.TOOLS, "편집 도구 (Operations)", b -> {
            if (mainScreen != null) mainScreen.activateLeftPanel(DockablePanel.PanelType.OPERATIONS);
        })));
        leftActivityBar.child(w(iconBtn(GuiIconResources.PALETTE, "도형/팔레트 (Shape)", b -> {
            if (mainScreen != null) mainScreen.activateLeftPanel(DockablePanel.PanelType.SHAPE);
        })));
        leftActivityBar.child(w(iconBtn(GuiIconResources.WORLD, "월드 편집 (Terrain)", b -> {
            if (mainScreen != null) mainScreen.activateLeftPanel(DockablePanel.PanelType.TERRAIN);
        })));
        leftActivityBar.child(w(iconBtn(GuiIconResources.SETTINGS, "설정 (Settings)", b -> {
            if (mainScreen != null) mainScreen.openSettingsModal();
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

        rightActivityBar.child(w(iconBtn(GuiIconResources.AI, "AI Copilot", b -> {
            if (mainScreen != null) mainScreen.activateRightPanel(DockablePanel.PanelType.AI);
        })));
        rightActivityBar.child(w(iconBtn(GuiIconResources.CLIPBOARD, "속성 (Properties)", b -> {
            if (mainScreen != null) mainScreen.activateRightPanel(DockablePanel.PanelType.PROPERTIES);
        })));
        rightActivityBar.child(w(iconBtn(GuiIconResources.HISTORY, "히스토리", b -> {
            if (mainScreen != null) mainScreen.activateRightPanel(DockablePanel.PanelType.HISTORY);
        })));
        rightActivityBar.child(w(iconBtn(GuiIconResources.HELP, "영역 정보 (Region Info)", b -> {
            if (mainScreen != null) mainScreen.activateRightPanel(DockablePanel.PanelType.REGION_INFO);
        })));
    }

    public FlowLayout getLeftDockContainer() { return leftDockContainer; }
    public FlowLayout getRightDockContainer() { return rightDockContainer; }

    private Component iconBtn(Identifier icon, String tipText, java.util.function.Consumer<io.wispforest.owo.ui.component.ButtonComponent> onPress) {
        var btn = Components.button(Text.empty(), onPress::accept);
        size(btn, Sizing.fixed(24), Sizing.fixed(24));
        btn.textShadow(false);
        btn.renderer(GuiIconResources.flatWithIcon(icon, 0xFF222224, 0xFF3A3A3C, 0xFF1A1A1A));
        tooltip(btn, Text.literal(tipText));
        return (Component)(Object) btn;
    }

}
