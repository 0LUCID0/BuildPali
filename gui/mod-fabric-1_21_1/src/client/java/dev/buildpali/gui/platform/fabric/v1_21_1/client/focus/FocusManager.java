package dev.buildpali.gui.platform.fabric.v1_21_1.client.focus;

import dev.buildpali.gui.platform.fabric.v1_21_1.client.dock.DockZoneManager;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.dock.PanelZone;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.util.BuildPaliKeybindingManager;
import org.lwjgl.glfw.GLFW;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

/**
 * 전역 에디터 포커스 관리자 (Focus Manager).
 * <p>상단 메뉴바(HEADER_BAR), 좌측 독(LEFT_DOCK), 중앙 3D 뷰포트(VIEWPORT), 우측 패널(RIGHT_DOCK) 및 모달의
 * 활성 포커스 상태를 관리하고 키보드 순환(F6/Shift+F6) 및 직접 단축키(Ctrl+0~3)를 라우팅합니다.</p>
 */
public class FocusManager {

    private PanelZone activeZone = PanelZone.VIEWPORT;
    private final List<Consumer<PanelZone>> zoneChangeListeners = new ArrayList<>();

    public FocusManager() {}

    public FocusManager(PanelZone initialZone) {
        if (initialZone != null) {
            this.activeZone = initialZone;
        }
    }

    public PanelZone getActiveZone() {
        return activeZone;
    }

    public void setActiveZone(PanelZone zone) {
        if (zone == null || this.activeZone == zone) return;
        this.activeZone = zone;
        notifyZoneChanged(zone);
    }

    public void addZoneChangeListener(Consumer<PanelZone> listener) {
        if (listener != null && !zoneChangeListeners.contains(listener)) {
            zoneChangeListeners.add(listener);
        }
    }

    public void removeZoneChangeListener(Consumer<PanelZone> listener) {
        zoneChangeListeners.remove(listener);
    }

    private void notifyZoneChanged(PanelZone zone) {
        for (Consumer<PanelZone> listener : zoneChangeListeners) {
            try {
                listener.accept(zone);
            } catch (Exception ignored) {}
        }
    }

    /**
     * 4대 주요 영역을 순환합니다.
     * @param forward true이면 정방향(HEADER -> LEFT -> VIEWPORT -> RIGHT), false이면 역방향
     */
    public PanelZone cycleZone(boolean forward) {
        PanelZone next = DockZoneManager.cycleZone(activeZone, forward);
        setActiveZone(next);
        return next;
    }

    /**
     * 단축키 입력에 따른 포커스 전환을 처리합니다.
     * @return 포커스 단축키로 소비되었으면 true, 아니면 false
     */
    public boolean handleFocusShortcut(int keyCode, int modifiers) {
        BuildPaliKeybindingManager km = BuildPaliKeybindingManager.get();
        if (km.matches("focus_next_zone", keyCode, modifiers)) {
            cycleZone(true);
            return true;
        }
        if (km.matches("focus_prev_zone", keyCode, modifiers)) {
            cycleZone(false);
            return true;
        }
        if (km.matches("focus_zone_0", keyCode, modifiers)) {
            setActiveZone(PanelZone.HEADER_BAR);
            return true;
        }
        if (km.matches("focus_zone_1", keyCode, modifiers)) {
            setActiveZone(PanelZone.LEFT_DOCK);
            return true;
        }
        if (km.matches("focus_zone_2", keyCode, modifiers)) {
            setActiveZone(PanelZone.VIEWPORT);
            return true;
        }
        if (km.matches("focus_zone_3", keyCode, modifiers)) {
            setActiveZone(PanelZone.RIGHT_DOCK);
            return true;
        }
        return false;
    }

    public boolean isZoneFocused(PanelZone zone) {
        return this.activeZone == zone;
    }

    public boolean isHeaderBarFocused() {
        return this.activeZone == PanelZone.HEADER_BAR;
    }

    public boolean isLeftDockFocused() {
        return this.activeZone == PanelZone.LEFT_DOCK;
    }

    public boolean isViewportFocused() {
        return this.activeZone == PanelZone.VIEWPORT;
    }

    public boolean isRightDockFocused() {
        return this.activeZone == PanelZone.RIGHT_DOCK;
    }

    public boolean isModalFocused() {
        return this.activeZone == PanelZone.MODAL;
    }
}

