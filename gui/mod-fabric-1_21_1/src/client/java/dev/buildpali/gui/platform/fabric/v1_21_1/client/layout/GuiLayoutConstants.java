package dev.buildpali.gui.platform.fabric.v1_21_1.client.layout;

/**
 * GUI 레이아웃 상수 정의
 * 책임: GUI 레이아웃 관련 상수 관리
 */
public final class GuiLayoutConstants {

    // 레이아웃 크기
    public static final int LEFT_PANEL_WIDTH = 205;
    public static final int RIGHT_PANEL_WIDTH = 200;
    public static final int TOOLBAR_HEIGHT = 33;  // 메뉴 끝(5 + 28)과 일치 - 간격 0
    public static final int TAB_BAR_HEIGHT = 20;  // 26 → 20 (얇게)

    // 슬롯 크기
    public static final int SLOT_SIZE = 18;
    public static final int SLOT_SPACING = 4;

    // 도킹 모드
    public static final int DOCK_LEFT = 0;
    public static final int DOCK_RIGHT = 1;
    public static final int DOCK_RIGHT_TOP = 5;
    public static final int DOCK_RIGHT_BOTTOM = 6;

    private GuiLayoutConstants() {
        throw new AssertionError("Utility class cannot be instantiated");
    }
}

