package dev.buildpali.gui.platform.fabric.v1_21_1.client.focus;

import dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.dock.PanelZone;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.lwjgl.glfw.GLFW;

import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Checks the focused editor zone, its change listener, and the shortcuts that move focus between zones.
 */
@DisplayName("FocusManager Global & Deep Focus Navigation Tests")
class FocusManagerTest {

    @Test
    @DisplayName("activeZone: 영역 전환 및 리스너 정상 트리거 검증")
    void testActiveZoneAndListener() {
        FocusManager manager = new FocusManager(PanelZone.VIEWPORT);
        assertEquals(PanelZone.VIEWPORT, manager.getActiveZone());
        assertTrue(manager.isViewportFocused());
        assertFalse(manager.isHeaderBarFocused());

        AtomicReference<PanelZone> lastChanged = new AtomicReference<>();
        manager.addZoneChangeListener(lastChanged::set);

        manager.setActiveZone(PanelZone.HEADER_BAR);
        assertEquals(PanelZone.HEADER_BAR, manager.getActiveZone());
        assertEquals(PanelZone.HEADER_BAR, lastChanged.get());
        assertTrue(manager.isHeaderBarFocused());

        manager.setActiveZone(PanelZone.LEFT_DOCK);
        assertTrue(manager.isLeftDockFocused());
        assertEquals(PanelZone.LEFT_DOCK, lastChanged.get());
    }

    @Test
    @DisplayName("handleFocusShortcut: F6 순환 및 Ctrl+0..3 단축키 라우팅 검증")
    void testFocusShortcuts() {
        FocusManager manager = new FocusManager(PanelZone.HEADER_BAR);

        // F6: 정방향 순환 (HEADER -> LEFT)
        boolean consumed = manager.handleFocusShortcut(GLFW.GLFW_KEY_F6, 0);
        assertTrue(consumed);
        assertEquals(PanelZone.LEFT_DOCK, manager.getActiveZone());

        // Shift + F6: 역방향 순환 (LEFT -> HEADER)
        consumed = manager.handleFocusShortcut(GLFW.GLFW_KEY_F6, GLFW.GLFW_MOD_SHIFT);
        assertTrue(consumed);
        assertEquals(PanelZone.HEADER_BAR, manager.getActiveZone());

        // Ctrl + 3: RIGHT_DOCK 직접 점프
        consumed = manager.handleFocusShortcut(GLFW.GLFW_KEY_3, GLFW.GLFW_MOD_CONTROL);
        assertTrue(consumed);
        assertEquals(PanelZone.RIGHT_DOCK, manager.getActiveZone());

        // Ctrl + 0: HEADER_BAR 직접 점프
        consumed = manager.handleFocusShortcut(GLFW.GLFW_KEY_0, GLFW.GLFW_MOD_CONTROL);
        assertTrue(consumed);
        assertEquals(PanelZone.HEADER_BAR, manager.getActiveZone());

        // 무관한 키는 false 반환
        assertFalse(manager.handleFocusShortcut(GLFW.GLFW_KEY_A, 0));
    }
}
