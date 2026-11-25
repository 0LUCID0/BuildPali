package dev.buildpali.gui.platform.fabric.v1_21_1.client.ui;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.gui.DrawContext;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.GuiIconResources;

/**
 * 브라우저 탭 스타일 Viewport 렌더링 헬퍼
 * 모든 패널에서 일관된 스크롤바와 Viewport를 제공
 */
@Environment(EnvType.CLIENT)
public class ViewportRenderer {

    // 고정 크기 상수
    public static final int TITLE_HEIGHT = 30;      // 타이틀 영역 높이
    public static final int SCROLLBAR_WIDTH = 8;    // 세로 스크롤바 너비 (더 얇게)
    public static final int SCROLLBAR_HEIGHT = 8;   // 가로 스크롤바 높이 (더 얇게)

    /**
     * Viewport 정보를 담는 클래스
     */
    public static class Viewport {
        public final int x;
        public final int y;
        public final int width;
        public final int height;
        public final int contentX;  // 스크롤 적용된 컨텐츠 시작 X
        public final int contentY;  // 스크롤 적용된 컨텐츠 시작 Y

        public Viewport(int panelX, int panelY, int panelWidth, int panelHeight,
                       int scrollOffsetX, int scrollOffsetY) {
            this.x = panelX;
            this.y = panelY + TITLE_HEIGHT;
            this.width = panelWidth - SCROLLBAR_WIDTH;
            this.height = panelHeight - TITLE_HEIGHT - SCROLLBAR_HEIGHT;
            this.contentX = x - scrollOffsetX;
            this.contentY = y - scrollOffsetY;
        }
    }

    /**
     * 브라우저 탭 스타일 타이틀 바 렌더링
     */
    public static void renderTitleBar(DrawContext context, TextRenderer textRenderer,
                                      int panelX, int panelY, int panelWidth,
                                      String title, boolean showCloseButton) {
        // 타이틀 바 배경
        context.fill(panelX, panelY, panelX + panelWidth, panelY + TITLE_HEIGHT,
                    EditorStyle.get(EditorStyle.Token.SECTION_BG));

        // 타이틀 바 하단 구분선
        context.fill(panelX, panelY + TITLE_HEIGHT - 1, panelX + panelWidth, panelY + TITLE_HEIGHT,
                    EditorStyle.get(EditorStyle.Token.BORDER));

        // 타이틀 텍스트
        context.drawTextWithShadow(textRenderer, title, panelX + 10, panelY + 10,
                                  EditorStyle.get(EditorStyle.Token.TEXT));

        // 닫기 버튼
        if (showCloseButton) {
            int closeX = PanelPositionHelper.alignRight(panelX, panelWidth, 20, 5);
            int closeY = panelY + 5;

            int dangerBg = EditorStyle.semanticDangerText();
            // 닫기 버튼 배경
            context.fill(closeX, closeY, closeX + 20, closeY + 20, dangerBg);

            // X 아이콘
            GuiIconResources.drawCentered(
                    context, GuiIconResources.CLOSE,
                    closeX, closeY, 20, 20, EditorStyle.contrastTextOn(dangerBg));
        }
    }

    /**
     * 닫기 버튼 클릭 확인
     */
    public static boolean isCloseButtonClicked(double mouseX, double mouseY,
                                               int panelX, int panelY, int panelWidth) {
        int closeX = PanelPositionHelper.alignRight(panelX, panelWidth, 20, 5);
        int closeY = panelY + 5;

        return mouseX >= closeX && mouseX < closeX + 20 &&
               mouseY >= closeY && mouseY < closeY + 20;
    }

    /**
     * Viewport 시작 (Scissor 활성화)
     */
    public static Viewport beginViewport(DrawContext context, int panelX, int panelY,
                                         int panelWidth, int panelHeight,
                                         int scrollOffsetX, int scrollOffsetY) {
        Viewport viewport = new Viewport(panelX, panelY, panelWidth, panelHeight, scrollOffsetX, scrollOffsetY);
        context.enableScissor(viewport.x, viewport.y, viewport.x + viewport.width, viewport.y + viewport.height);
        return viewport;
    }

    /**
     * Viewport 종료 (Scissor 비활성화)
     */
    public static void endViewport(DrawContext context) {
        context.disableScissor();
    }

    /**
     * 세로 스크롤바 렌더링 (스크롤이 필요할 때만)
     */
    public static void renderVerticalScrollbar(DrawContext context, int panelX, int panelY,
                                               int panelWidth, int panelHeight,
                                               int scrollOffsetY, int maxScrollOffsetY) {
        // 스크롤이 필요 없으면 렌더링하지 않음
        if (maxScrollOffsetY <= 0) return;

        int viewportY = panelY; // 타이틀바 제거됨
        int viewportHeight = panelHeight - SCROLLBAR_HEIGHT;

        int scrollBarX = panelX + panelWidth - SCROLLBAR_WIDTH;
        int scrollBarY = viewportY;
        int scrollBarHeight = viewportHeight;

        // 배경
        context.fill(scrollBarX, scrollBarY,
                    scrollBarX + SCROLLBAR_WIDTH, scrollBarY + scrollBarHeight,
                    EditorStyle.get(EditorStyle.Token.WINDOW_BG));

        // 핸들
        float handleRatio = (float) viewportHeight / (viewportHeight + maxScrollOffsetY);
        int handleHeight = Math.max(20, (int)(scrollBarHeight * handleRatio));
        float scrollRatio = (float) scrollOffsetY / maxScrollOffsetY;
        int handleY = scrollBarY + (int)((scrollBarHeight - handleHeight) * scrollRatio);

        // 핸들
        context.fill(scrollBarX + 1, handleY + 1,
                    scrollBarX + SCROLLBAR_WIDTH - 1, handleY + handleHeight - 1,
                    EditorStyle.tone(EditorStyle.Token.BORDER, EditorStyle.Token.TEXT_MUTED, 0.35f));
    }

    /**
     * 가로 스크롤바 렌더링 (스크롤이 필요할 때만)
     */
    public static void renderHorizontalScrollbar(DrawContext context, int panelX, int panelY,
                                                 int panelWidth, int panelHeight,
                                                 int scrollOffsetX, int maxScrollOffsetX) {
        // 스크롤이 필요 없으면 렌더링하지 않음
        if (maxScrollOffsetX <= 0) return;

        int viewportWidth = panelWidth - SCROLLBAR_WIDTH;

        int scrollBarX = panelX;
        int scrollBarY = panelY + panelHeight - SCROLLBAR_HEIGHT;
        int scrollBarWidth = viewportWidth;

        // 배경
        context.fill(scrollBarX, scrollBarY,
                    scrollBarX + scrollBarWidth, scrollBarY + SCROLLBAR_HEIGHT,
                    EditorStyle.get(EditorStyle.Token.WINDOW_BG));

        // 핸들
        float handleRatio = (float) viewportWidth / (viewportWidth + maxScrollOffsetX);
        int handleWidth = Math.max(20, (int)(scrollBarWidth * handleRatio));
        float scrollRatio = (float) scrollOffsetX / maxScrollOffsetX;
        int handleX = scrollBarX + (int)((scrollBarWidth - handleWidth) * scrollRatio);

        // 핸들
        context.fill(handleX + 1, scrollBarY + 1,
                    handleX + handleWidth - 1, scrollBarY + SCROLLBAR_HEIGHT - 1,
                    EditorStyle.tone(EditorStyle.Token.BORDER, EditorStyle.Token.TEXT_MUTED, 0.35f));
    }

    // ========== 스크롤바 상호작용 ==========

    /**
     * 세로 스크롤바 클릭 처리
     * @return 새로운 스크롤 오프셋 (변경 없으면 -1)
     */
    public static int handleVerticalScrollbarClick(double mouseX, double mouseY,
                                                   int panelX, int panelY, int panelWidth, int panelHeight,
                                                   int currentScrollY, int maxScrollY) {
        if (maxScrollY <= 0) return -1;

        int viewportY = panelY; // 타이틀바 제거됨
        int viewportHeight = panelHeight - SCROLLBAR_HEIGHT;

        int scrollBarX = panelX + panelWidth - SCROLLBAR_WIDTH;
        int scrollBarY = viewportY;
        int scrollBarHeight = viewportHeight;

        // 스크롤바 영역 체크
        if (mouseX < scrollBarX || mouseX >= scrollBarX + SCROLLBAR_WIDTH ||
            mouseY < scrollBarY || mouseY >= scrollBarY + scrollBarHeight) {
            return -1;
        }

        // 클릭 위치를 스크롤 오프셋으로 변환
        float clickRatio = (float)(mouseY - scrollBarY) / scrollBarHeight;
        int newScrollY = (int)(maxScrollY * clickRatio);
        return Math.max(0, Math.min(maxScrollY, newScrollY));
    }

    /**
     * 가로 스크롤바 클릭 처리
     * @return 새로운 스크롤 오프셋 (변경 없으면 -1)
     */
    public static int handleHorizontalScrollbarClick(double mouseX, double mouseY,
                                                     int panelX, int panelY, int panelWidth, int panelHeight,
                                                     int currentScrollX, int maxScrollX) {
        if (maxScrollX <= 0) return -1;

        int viewportWidth = panelWidth - SCROLLBAR_WIDTH;
        int scrollBarX = panelX;
        int scrollBarY = panelY + panelHeight - SCROLLBAR_HEIGHT;
        int scrollBarWidth = viewportWidth;

        // 스크롤바 영역 체크
        if (mouseX < scrollBarX || mouseX >= scrollBarX + scrollBarWidth ||
            mouseY < scrollBarY || mouseY >= scrollBarY + SCROLLBAR_HEIGHT) {
            return -1;
        }

        // 클릭 위치를 스크롤 오프셋으로 변환
        float clickRatio = (float)(mouseX - scrollBarX) / scrollBarWidth;
        int newScrollX = (int)(maxScrollX * clickRatio);
        return Math.max(0, Math.min(maxScrollX, newScrollX));
    }

    /**
     * 세로 스크롤바 드래그 처리
     * @return 새로운 스크롤 오프셋
     */
    public static int handleVerticalScrollbarDrag(double mouseY,
                                                  int panelY, int panelHeight,
                                                  int maxScrollY, int dragStartY, int dragStartScrollY) {
        if (maxScrollY <= 0) return dragStartScrollY;

        int viewportY = panelY; // 타이틀바 제거됨
        int viewportHeight = panelHeight - SCROLLBAR_HEIGHT;

        // 마우스 이동 거리
        int deltaY = (int)(mouseY - dragStartY);

        // 핸들 크기 계산
        float handleRatio = (float) viewportHeight / (viewportHeight + maxScrollY);
        int scrollBarHeight = viewportHeight;

        // 드래그 거리를 스크롤 오프셋으로 변환
        float scrollPerPixel = (float) maxScrollY / (scrollBarHeight * (1 - handleRatio));
        int newScrollY = dragStartScrollY + (int)(deltaY * scrollPerPixel);

        return Math.max(0, Math.min(maxScrollY, newScrollY));
    }

    /**
     * 가로 스크롤바 드래그 처리
     * @return 새로운 스크롤 오프셋
     */
    public static int handleHorizontalScrollbarDrag(double mouseX,
                                                    int panelWidth,
                                                    int maxScrollX, int dragStartX, int dragStartScrollX) {
        if (maxScrollX <= 0) return dragStartScrollX;

        int viewportWidth = panelWidth - SCROLLBAR_WIDTH;

        // 마우스 이동 거리
        int deltaX = (int)(mouseX - dragStartX);

        // 핸들 크기 계산
        float handleRatio = (float) viewportWidth / (viewportWidth + maxScrollX);
        int scrollBarWidth = viewportWidth;

        // 드래그 거리를 스크롤 오프셋으로 변환
        float scrollPerPixel = (float) maxScrollX / (scrollBarWidth * (1 - handleRatio));
        int newScrollX = dragStartScrollX + (int)(deltaX * scrollPerPixel);

        return Math.max(0, Math.min(maxScrollX, newScrollX));
    }
}
