package dev.buildpali.gui.common.dock;

/**
 * 플랫폼 비종속 도크 영역 열거형 (Dock Zone).
 */
public enum DockZone {
    LEFT_DOCK,
    RIGHT_DOCK,
    HEADER_BAR,
    STATUS_BAR,
    VIEWPORT,
    FLOATING,
    MODAL;

    public boolean isDock() {
        return this == LEFT_DOCK || this == RIGHT_DOCK;
    }

    public boolean isOverlay() {
        return this == FLOATING || this == MODAL;
    }
}
