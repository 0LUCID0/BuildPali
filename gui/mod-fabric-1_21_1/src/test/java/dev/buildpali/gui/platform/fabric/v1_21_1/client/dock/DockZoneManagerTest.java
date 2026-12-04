package dev.buildpali.gui.platform.fabric.v1_21_1.client.dock;

import dev.buildpali.gui.platform.fabric.v1_21_1.client.layout.GuiLayoutConstants;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.panel.DockablePanel;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.dock.PanelZone;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Checks which dock zone a screen point falls in, cycling between zones in both directions, and the default panel
 * placement.
 */
@DisplayName("DockZoneManager Zone Resolution & Navigation Tests")
class DockZoneManagerTest {

    @Test
    @DisplayName("resolveZoneAt: 모달 및 화면 좌표별 정확한 PanelZone 판정 검증")
    void testResolveZoneAt() {
        int screenWidth = 800;
        int reservedLeft = 176;
        int reservedRight = 176;
        int headerHeight = 26;

        // 1. 모달이 열려 있을 때는 화면 어디를 찍어도 MODAL
        assertEquals(PanelZone.MODAL, DockZoneManager.resolveZoneAt(100, 10, screenWidth, reservedLeft, reservedRight, headerHeight, true));
        assertEquals(PanelZone.MODAL, DockZoneManager.resolveZoneAt(400, 200, screenWidth, reservedLeft, reservedRight, headerHeight, true));

        // 2. 상단 헤더바 영역
        assertEquals(PanelZone.HEADER_BAR, DockZoneManager.resolveZoneAt(50, 10, screenWidth, reservedLeft, reservedRight, headerHeight, false));
        assertEquals(PanelZone.HEADER_BAR, DockZoneManager.resolveZoneAt(400, 25, screenWidth, reservedLeft, reservedRight, headerHeight, false));

        // 3. 좌측 독 영역
        assertEquals(PanelZone.LEFT_DOCK, DockZoneManager.resolveZoneAt(50, 100, screenWidth, reservedLeft, reservedRight, headerHeight, false));
        assertEquals(PanelZone.LEFT_DOCK, DockZoneManager.resolveZoneAt(175, 200, screenWidth, reservedLeft, reservedRight, headerHeight, false));

        // 4. 우측 독 영역 (screenWidth 800 - reservedRight 176 = 624)
        assertEquals(PanelZone.RIGHT_DOCK, DockZoneManager.resolveZoneAt(624, 100, screenWidth, reservedLeft, reservedRight, headerHeight, false));
        assertEquals(PanelZone.RIGHT_DOCK, DockZoneManager.resolveZoneAt(750, 200, screenWidth, reservedLeft, reservedRight, headerHeight, false));

        // 5. 중앙 3D 뷰포트 영역
        assertEquals(PanelZone.VIEWPORT, DockZoneManager.resolveZoneAt(176, 100, screenWidth, reservedLeft, reservedRight, headerHeight, false));
        assertEquals(PanelZone.VIEWPORT, DockZoneManager.resolveZoneAt(400, 200, screenWidth, reservedLeft, reservedRight, headerHeight, false));
        assertEquals(PanelZone.VIEWPORT, DockZoneManager.resolveZoneAt(623, 200, screenWidth, reservedLeft, reservedRight, headerHeight, false));
    }

    @Test
    @DisplayName("cycleZone: 4대 주요 영역 양방향(정방향 및 역방향) 완전 순환 검증")
    void testCycleZoneBiDirectional() {
        // 정방향 (F6): HEADER_BAR -> LEFT_DOCK -> VIEWPORT -> RIGHT_DOCK -> HEADER_BAR
        PanelZone z1 = DockZoneManager.cycleZone(PanelZone.HEADER_BAR, true);
        assertEquals(PanelZone.LEFT_DOCK, z1);

        PanelZone z2 = DockZoneManager.cycleZone(z1, true);
        assertEquals(PanelZone.VIEWPORT, z2);

        PanelZone z3 = DockZoneManager.cycleZone(z2, true);
        assertEquals(PanelZone.RIGHT_DOCK, z3);

        PanelZone z4 = DockZoneManager.cycleZone(z3, true);
        assertEquals(PanelZone.HEADER_BAR, z4);

        // 역방향 (Shift+F6): HEADER_BAR -> RIGHT_DOCK -> VIEWPORT -> LEFT_DOCK -> HEADER_BAR
        PanelZone r1 = DockZoneManager.cycleZone(PanelZone.HEADER_BAR, false);
        assertEquals(PanelZone.RIGHT_DOCK, r1);

        PanelZone r2 = DockZoneManager.cycleZone(r1, false);
        assertEquals(PanelZone.VIEWPORT, r2);

        PanelZone r3 = DockZoneManager.cycleZone(r2, false);
        assertEquals(PanelZone.LEFT_DOCK, r3);

        PanelZone r4 = DockZoneManager.cycleZone(r3, false);
        assertEquals(PanelZone.HEADER_BAR, r4);

        // 비정형 영역 (MODAL / null) 복귀 검증
        assertEquals(PanelZone.HEADER_BAR, DockZoneManager.cycleZone(PanelZone.MODAL, true));
        assertEquals(PanelZone.HEADER_BAR, DockZoneManager.cycleZone(null, true));
    }

    @Test
    @DisplayName("canonicalDock: 패널 타입별 정규 도킹 모드 및 권장 위치 검증")
    void testCanonicalDockAssignments() {
        // 좌측 도구 패널들
        assertTrue(DockZoneManager.isCanonicalLeft(DockablePanel.PanelType.BRUSH));
        assertTrue(DockZoneManager.isCanonicalLeft(DockablePanel.PanelType.SELECTION));
        assertTrue(DockZoneManager.isCanonicalLeft(DockablePanel.PanelType.TERRAIN));
        assertTrue(DockZoneManager.isCanonicalLeft(DockablePanel.PanelType.OPERATIONS));
        assertEquals(GuiLayoutConstants.DOCK_LEFT, DockZoneManager.preferredDockFor(DockablePanel.PanelType.BRUSH));

        // 우측 정보/인스펙터 패널들
        assertTrue(DockZoneManager.isCanonicalRight(DockablePanel.PanelType.AI));
        assertTrue(DockZoneManager.isCanonicalRight(DockablePanel.PanelType.PROPERTIES));
        assertTrue(DockZoneManager.isCanonicalRight(DockablePanel.PanelType.HISTORY));
        assertTrue(DockZoneManager.isCanonicalRight(DockablePanel.PanelType.REGION_INFO));
        assertEquals(GuiLayoutConstants.DOCK_RIGHT, DockZoneManager.preferredDockFor(DockablePanel.PanelType.AI));
        assertEquals(GuiLayoutConstants.DOCK_RIGHT, DockZoneManager.preferredDockFor(DockablePanel.PanelType.PROPERTIES));

        // 교차 검증 (좌측 패널은 우측 패널이 아님)
        assertFalse(DockZoneManager.isCanonicalRight(DockablePanel.PanelType.BRUSH));
        assertFalse(DockZoneManager.isCanonicalLeft(DockablePanel.PanelType.AI));
    }
}
