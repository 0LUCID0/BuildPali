package dev.buildpali.gui.platform.fabric.v1_21_1.client.dock;

import dev.buildpali.gui.platform.fabric.v1_21_1.client.layout.GuiLayoutConstants;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.panel.DockablePanel;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.dock.PanelZone;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.tab.TabManager;

import java.util.EnumSet;
import java.util.Set;

/**
 * 도크 영역(PanelZone) 판정, 패널 배치 정규화, 화면 좌표 기반 히트테스팅 및 영역 순환을 전담하는 관리자.
 */
public final class DockZoneManager {

    public static final Set<DockablePanel.PanelType> LEFT_CANONICAL_TYPES = EnumSet.of(
        DockablePanel.PanelType.CREATIVE,
        DockablePanel.PanelType.SHAPE,
        DockablePanel.PanelType.TERRAIN,
        DockablePanel.PanelType.OPERATIONS,
        DockablePanel.PanelType.BRUSH,
        DockablePanel.PanelType.GENERATE,
        DockablePanel.PanelType.SELECTION,
        DockablePanel.PanelType.MASK,
        DockablePanel.PanelType.PATTERN,
        DockablePanel.PanelType.IO,
        DockablePanel.PanelType.CLIPBOARD
    );

    public static final Set<DockablePanel.PanelType> RIGHT_CANONICAL_TYPES = EnumSet.of(
        DockablePanel.PanelType.AI,
        DockablePanel.PanelType.PROPERTIES,
        DockablePanel.PanelType.HISTORY,
        DockablePanel.PanelType.REGION_INFO,
        DockablePanel.PanelType.BIOME,
        DockablePanel.PanelType.INVENTORY,
        DockablePanel.PanelType.MONITORING,
        DockablePanel.PanelType.NBT_EDITOR,
        DockablePanel.PanelType.RECIPE_VIEWER,
        DockablePanel.PanelType.ENTITY_MANAGER
    );

    private static final PanelZone[] CYCLE_ORDER = {
        PanelZone.HEADER_BAR,
        PanelZone.LEFT_DOCK,
        PanelZone.VIEWPORT,
        PanelZone.RIGHT_DOCK
    };

    /**
     * 마우스 좌표와 예약 폭을 기준으로 해당 위치의 PanelZone을 판정합니다.
     */
    public static PanelZone resolveZoneAt(double mouseX, double mouseY, int screenWidth,
                                          int leftReservedWidth, int rightReservedWidth,
                                          int headerHeight, boolean isModalOpen) {
        if (isModalOpen) {
            return PanelZone.MODAL;
        }
        if (mouseY < headerHeight) {
            return PanelZone.HEADER_BAR;
        }
        if (dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.dock.DockLayoutState.get()
                .isFloatingHit(mouseX, mouseY, screenWidth, 0)) {
            return PanelZone.RIGHT_DOCK;
        }
        if (mouseX < leftReservedWidth) {
            return PanelZone.LEFT_DOCK;
        }
        if (mouseX >= screenWidth - rightReservedWidth) {
            return PanelZone.RIGHT_DOCK;
        }
        return PanelZone.VIEWPORT;
    }

    /**
     * 4대 주요 영역(HEADER_BAR, LEFT_DOCK, VIEWPORT, RIGHT_DOCK)을 정방향 또는 역방향으로 순환합니다.
     */
    public static PanelZone cycleZone(PanelZone current, boolean forward) {
        if (current == null) return PanelZone.HEADER_BAR;

        int currentIndex = -1;
        for (int i = 0; i < CYCLE_ORDER.length; i++) {
            if (CYCLE_ORDER[i] == current) {
                currentIndex = i;
                break;
            }
        }

        if (currentIndex == -1) {
            // MODAL 등 비표준 영역에서 순환 시 HEADER_BAR로 복귀
            return PanelZone.HEADER_BAR;
        }

        int nextIndex;
        if (forward) {
            nextIndex = (currentIndex + 1) % CYCLE_ORDER.length;
        } else {
            nextIndex = (currentIndex - 1 + CYCLE_ORDER.length) % CYCLE_ORDER.length;
        }
        return CYCLE_ORDER[nextIndex];
    }

    /**
     * 특정 패널 타입의 권장 도킹 모드(DOCK_LEFT, DOCK_RIGHT)를 반환합니다.
     */
    public static int preferredDockFor(DockablePanel.PanelType type) {
        if (type == null) return -1;
        if (LEFT_CANONICAL_TYPES.contains(type)) return GuiLayoutConstants.DOCK_LEFT;
        if (RIGHT_CANONICAL_TYPES.contains(type)) return GuiLayoutConstants.DOCK_RIGHT;
        return -1;
    }

    public static boolean isCanonicalLeft(DockablePanel.PanelType type) {
        return type != null && LEFT_CANONICAL_TYPES.contains(type);
    }

    public static boolean isCanonicalRight(DockablePanel.PanelType type) {
        return type != null && RIGHT_CANONICAL_TYPES.contains(type);
    }

    /**
     * 패널의 도킹 모드와 좌표/크기 사양을 재조정합니다.
     */
    public static void retargetPanelToDock(DockablePanel panel, int dockMode,
                                          int panelStartY, int panelH,
                                          int leftW, int rightW, int rightX) {
        if (panel == null) return;
        panel.dockMode = dockMode;
        panel.y = panelStartY;
        panel.height = panelH;

        if (dockMode == GuiLayoutConstants.DOCK_LEFT) {
            panel.x = 0;
            panel.width = leftW;
        } else if (dockMode == GuiLayoutConstants.DOCK_RIGHT) {
            panel.x = rightX;
            panel.width = rightW;
        }
    }

    /**
     * 좌/우 탭 매니저의 패널들이 정규 도크 모드에 맞게 배치되도록 강제 정렬합니다.
     */
    public static void enforceCanonicalDockAssignments(TabManager leftTabManager, TabManager rightTabManager,
                                                       int panelStartY, int panelH,
                                                       int leftW, int rightW, int rightX) {
        if (leftTabManager == null || rightTabManager == null) return;

        migrateTabsToPreferredDock(leftTabManager, rightTabManager, GuiLayoutConstants.DOCK_LEFT,
            panelStartY, panelH, leftW, rightW, rightX);
        migrateTabsToPreferredDock(rightTabManager, leftTabManager, GuiLayoutConstants.DOCK_RIGHT,
            panelStartY, panelH, leftW, rightW, rightX);
    }

    private static void migrateTabsToPreferredDock(TabManager source, TabManager target, int sourceDockMode,
                                                   int panelStartY, int panelH,
                                                   int leftW, int rightW, int rightX) {
        for (int i = source.getTabs().size() - 1; i >= 0; i--) {
            TabManager.Tab tab = source.getTabs().get(i);
            if (tab == null || tab.panel == null) continue;

            int preferredDock = preferredDockFor(tab.panel.panelType);
            if (preferredDock == sourceDockMode || preferredDock == -1) continue;

            TabManager.Tab moved = source.removeTab(i);
            if (moved == null || moved.panel == null) continue;

            retargetPanelToDock(moved.panel, preferredDock, panelStartY, panelH, leftW, rightW, rightX);
            target.addTab(moved);
        }
    }
}
