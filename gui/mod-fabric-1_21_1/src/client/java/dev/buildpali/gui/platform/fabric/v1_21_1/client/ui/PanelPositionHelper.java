package dev.buildpali.gui.platform.fabric.v1_21_1.client.ui;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;

/**
 * 패널 렌더링 및 이벤트 위치 동기화 유틸리티
 * 모든 패널이 이동해도 렌더링과 클릭 이벤트가 정확하게 일치하도록 보장
 */
@Environment(EnvType.CLIENT)
public class PanelPositionHelper {

    /**
     * 패널 기준 상대 좌표를 절대 화면 좌표로 변환
     */
    public static int toAbsoluteX(int panelX, int relativeX) {
        return panelX + relativeX;
    }

    /**
     * 패널 기준 상대 좌표를 절대 화면 좌표로 변환
     */
    public static int toAbsoluteY(int panelY, int relativeY) {
        return panelY + relativeY;
    }

    /**
     * 절대 화면 좌표를 패널 기준 상대 좌표로 변환
     */
    public static int toRelativeX(int panelX, int absoluteX) {
        return absoluteX - panelX;
    }

    /**
     * 절대 화면 좌표를 패널 기준 상대 좌표로 변환
     */
    public static int toRelativeY(int panelY, int absoluteY) {
        return absoluteY - panelY;
    }

    /**
     * 마우스가 패널 영역 내에 있는지 확인
     */
    public static boolean isMouseInPanel(double mouseX, double mouseY,
                                        int panelX, int panelY,
                                        int panelWidth, int panelHeight) {
        return mouseX >= panelX && mouseX < panelX + panelWidth &&
               mouseY >= panelY && mouseY < panelY + panelHeight;
    }

    /**
     * 마우스가 사각형 영역 내에 있는지 확인
     */
    public static boolean isMouseInRect(double mouseX, double mouseY,
                                       int x, int y, int width, int height) {
        return mouseX >= x && mouseX < x + width &&
               mouseY >= y && mouseY < y + height;
    }

    /**
     * 패널 내 컨텐츠 영역 계산 (패딩 적용)
     */
    public static int[] getContentArea(int panelX, int panelY,
                                      int panelWidth, int panelHeight,
                                      int padding) {
        return new int[]{
            panelX + padding,
            panelY + padding,
            panelWidth - (padding * 2),
            panelHeight - (padding * 2)
        };
    }

    /**
     * 패널 내 컨텐츠 영역 계산 (개별 패딩)
     */
    public static int[] getContentArea(int panelX, int panelY,
                                      int panelWidth, int panelHeight,
                                      int paddingLeft, int paddingTop,
                                      int paddingRight, int paddingBottom) {
        return new int[]{
            panelX + paddingLeft,
            panelY + paddingTop,
            panelWidth - paddingLeft - paddingRight,
            panelHeight - paddingTop - paddingBottom
        };
    }

    /**
     * 중앙 정렬 X 좌표 계산
     */
    public static int centerX(int containerX, int containerWidth, int elementWidth) {
        return containerX + (containerWidth - elementWidth) / 2;
    }

    /**
     * 중앙 정렬 Y 좌표 계산
     */
    public static int centerY(int containerY, int containerHeight, int elementHeight) {
        return containerY + (containerHeight - elementHeight) / 2;
    }

    /**
     * 우측 정렬 X 좌표 계산
     */
    public static int alignRight(int containerX, int containerWidth, int elementWidth, int margin) {
        return containerX + containerWidth - elementWidth - margin;
    }

    /**
     * 하단 정렬 Y 좌표 계산
     */
    public static int alignBottom(int containerY, int containerHeight, int elementHeight, int margin) {
        return containerY + containerHeight - elementHeight - margin;
    }
}

