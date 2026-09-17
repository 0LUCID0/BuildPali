package dev.buildpali.gui.platform.fabric.v1_21_1.client.screen;

/**
 * 에디터 주요 패널 영역 (Panel Zone)
 * 활성 상태(Active State) 추적 및 단축키 라우팅을 위한 단위입니다.
 */
public enum PanelZone {
    VIEWPORT("3D 뷰포트"),
    LEFT_DOCK("좌측 빠른 도구"),
    RIGHT_DOCK("우측 패널"),
    HEADER_BAR("상단 메뉴바"),
    MODAL("모달 대화상자");

    public final String displayName;

    PanelZone(String displayName) {
        this.displayName = displayName;
    }
}
