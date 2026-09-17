package dev.buildpali.gui.common;

import dev.buildpali.gui.common.dock.DockLayoutModel;
import dev.buildpali.gui.common.dock.DockZone;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class DockLayoutModelTest {

    @Test
    @DisplayName("DockLayoutModel 너비 변경 시 최소/최대 안전 클램핑이 적용되어야 한다")
    void testClamping() {
        DockLayoutModel model = new DockLayoutModel();
        model.setLeftWidth(50); // below min 160
        assertEquals(160, model.getLeftWidth());

        model.setRightWidth(1000); // above max 600
        assertEquals(600, model.getRightWidth());
    }

    @Test
    @DisplayName("DockZone 열거형 판정이 올바르게 분류되어야 한다")
    void testDockZones() {
        assertTrue(DockZone.LEFT_DOCK.isDock());
        assertTrue(DockZone.RIGHT_DOCK.isDock());
        assertFalse(DockZone.VIEWPORT.isDock());

        assertTrue(DockZone.FLOATING.isOverlay());
        assertTrue(DockZone.MODAL.isOverlay());
        assertFalse(DockZone.HEADER_BAR.isOverlay());
    }

    @Test
    @DisplayName("커스텀 프로퍼티 저장 및 조회가 정상 동작해야 한다")
    void testProperties() {
        DockLayoutModel model = new DockLayoutModel();
        model.setProperty("theme", "cyber");
        assertEquals("cyber", model.getProperty("theme", "dark"));
        assertEquals("default", model.getProperty("unknown", "default"));
    }
}
