package dev.buildpali.gui.platform.fabric.v1_21_1.client.layout;

/**
 * GUI 레이아웃 상수 정의
 * 책임: GUI 레이아웃 관련 상수 관리
 */
public final class GuiLayoutConstants {

    // 레이아웃 크기 (물리 300px 기준 슬림 컴팩트 규격)
    public static final int LEFT_PANEL_WIDTH = 124;   // 124 독 + 26 액티비티 레일 = 150 가상단위 (물리 300px)
    public static final int RIGHT_PANEL_WIDTH = 190;  // 190 가상단위 (현대적 LLM 대화창 및 인스펙터 가독성 최적화)
    public static final int TOOLBAR_HEIGHT = 33;  // 메뉴 끝(5 + 28)과 일치 - 간격 0
    public static final int TAB_BAR_HEIGHT = 20;  // 26 → 20 (얇게)

    // 슬롯 크기
    public static final int SLOT_SIZE = 18;
    public static final int SLOT_SPACING = 4;

    // 도킹 모드
    public static final int DOCK_LEFT = 0;
    public static final int DOCK_RIGHT = 1;

    private GuiLayoutConstants() {
        throw new AssertionError("Utility class cannot be instantiated");
    }
}
