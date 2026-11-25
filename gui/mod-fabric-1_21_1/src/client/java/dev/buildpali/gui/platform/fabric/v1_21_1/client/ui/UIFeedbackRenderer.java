package dev.buildpali.gui.platform.fabric.v1_21_1.client.ui;

import dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.GuiIconResources;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.gui.DrawContext;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * UI 피드백 렌더링 모듈 (로딩, 진행, 알림)
 * Axiom 스타일의 세련된 피드백 시스템
 */
public class UIFeedbackRenderer {
    private static final Logger LOGGER = LoggerFactory.getLogger("buildpali-feedback");

    private static long spinnerStartTime = 0;
    private static long toastStartTime = 0;
    private static String currentToastMessage = "";
    private static String currentToastType = "info";
    private static boolean isSpinnerActive = false;

    /**
     * 로딩 스피너 렌더링 (Axiom 스타일)
     */
    public static void renderSpinner(DrawContext context, int x, int y, int size) {
        if (!isSpinnerActive) {
            spinnerStartTime = System.currentTimeMillis();
            isSpinnerActive = true;
        }

        long elapsed = System.currentTimeMillis() - spinnerStartTime;
        float rotation = (elapsed / 20f) % 360;

        int primaryColor = EditorStyle.get(EditorStyle.Token.ACCENT);
        int radius = size / 2;

        // Axis 의존성 없이 회전 각도로 세그먼트 렌더링
        drawCircleSegment(context, x + radius, y + radius, radius - 2, primaryColor, rotation, rotation + 90);
    }

    /**
     * 원 분할선 그리기 헬퍼
     */
    private static void drawCircleSegment(DrawContext context, int centerX, int centerY, int radius,
                                         int color, float startAngle, float endAngle) {
        int segments = 20;
        float angleStep = (endAngle - startAngle) / segments;

        for (int i = 0; i < segments; i++) {
            float angle1 = (float) Math.toRadians(startAngle + (angleStep * i));
            float angle2 = (float) Math.toRadians(startAngle + (angleStep * (i + 1)));

            int x1 = centerX + (int)(Math.cos(angle1) * radius);
            int y1 = centerY + (int)(Math.sin(angle1) * radius);
            int x2 = centerX + (int)(Math.cos(angle2) * radius);
            int y2 = centerY + (int)(Math.sin(angle2) * radius);

            // 선 그리기 (간단한 픽셀 방식)
            drawLine(context, x1, y1, x2, y2, color);
        }
    }

    /**
     * 두 점 사이의 선 그리기
     */
    private static void drawLine(DrawContext context, int x1, int y1, int x2, int y2, int color) {
        int dx = Math.abs(x2 - x1);
        int dy = Math.abs(y2 - y1);
        int sx = x1 < x2 ? 1 : -1;
        int sy = y1 < y2 ? 1 : -1;
        int err = dx - dy;

        int x = x1, y = y1;
        while (true) {
            context.fill(x, y, x + 1, y + 1, color);
            if (x == x2 && y == y2) break;

            int e2 = 2 * err;
            if (e2 > -dy) {
                err -= dy;
                x += sx;
            }
            if (e2 < dx) {
                err += dx;
                y += sy;
            }
        }
    }

    /**
     * 진행 바 렌더링 (Axiom 스타일)
     */
    public static void renderProgressBar(DrawContext context, int x, int y, int width, int height,
                                        float progress, String label) {
        int bgColor = EditorStyle.get(EditorStyle.Token.BUTTON);
        int progressColor = EditorStyle.get(EditorStyle.Token.ACCENT);
        int textColor = EditorStyle.get(EditorStyle.Token.TEXT);
        int borderColor = EditorStyle.get(EditorStyle.Token.BORDER);

        // 배경
        context.fill(x, y, x + width, y + height, bgColor);

        // 테두리
        context.fill(x - 1, y - 1, x + width + 1, y, borderColor);
        context.fill(x - 1, y + height, x + width + 1, y + height + 1, borderColor);
        context.fill(x - 1, y, x, y + height, borderColor);
        context.fill(x + width, y, x + width + 1, y + height, borderColor);

        // 진행 바
        int progressWidth = Math.max(1, (int) (width * Math.min(progress, 1.0f)));
        context.fill(x, y, x + progressWidth, y + height, progressColor);

        // 레이블 (선택)
        if (label != null && !label.isEmpty()) {
            String displayText = label + " " + String.format("%.0f%%", progress * 100);
            int textX = x + width + 8;
            int textY = y + (height - 8) / 2;
            context.drawTextWithShadow(null, displayText, textX, textY, textColor);
        }
    }

    /**
     * 토스트 알림 렌더링 (Axiom 스타일)
     */
    public static void renderToast(DrawContext context, int x, int y, String message,
                                  String type, TextRenderer textRenderer) {
        int width = 200;
        int height = 40;

        int bgColor = EditorStyle.get(EditorStyle.Token.POPUP_BG);
        int borderColor = switch (type) {
            case "success" -> EditorStyle.semanticSuccessText();
            case "warning" -> EditorStyle.semanticWarningText();
            case "error" -> EditorStyle.semanticDangerText();
            default -> EditorStyle.get(EditorStyle.Token.ACCENT);
        };
        int textColor = EditorStyle.get(EditorStyle.Token.TEXT);
        int outlineColor = EditorStyle.get(EditorStyle.Token.BORDER);

        // 배경
        context.fill(x, y, x + width, y + height, bgColor);

        // 좌측 테두리 (타입별 색상)
        context.fill(x, y, x + 4, y + height, borderColor);

        // 상단/하단 테두리
        context.fill(x, y - 1, x + width, y, outlineColor);
        context.fill(x, y + height, x + width, y + height + 1, outlineColor);

        // 아이콘 (이미지)
        var icon = switch (type) {
            case "success" -> GuiIconResources.CHECK;
            case "warning" -> GuiIconResources.WARNING;
            case "error" -> GuiIconResources.CLOSE;
            default -> GuiIconResources.INFO;
        };
        GuiIconResources.draw(context, icon, x + 6, y + 12, borderColor);

        // 메시지
        context.drawTextWithShadow(textRenderer, message, x + 25, y + 16, textColor);
    }

    /**
     * 토스트 알림 생성 (ToastNotificationManager 위임)
     */
    public static void showToast(String message, String type) {
        toastStartTime = System.currentTimeMillis();
        currentToastMessage = message;
        currentToastType = type;
        ToastNotificationManager.getInstance().showToast(message, type);
    }

    /**
     * 토스트 알림이 보여야 하는지 확인
     */
    public static boolean shouldShowToast() {
        return ToastNotificationManager.getInstance().getActiveToastCount() > 0;
    }

    /**
     * 현재 토스트 메시지
     */
    public static String getCurrentToastMessage() {
        var snapshot = ToastNotificationManager.getInstance().getSnapshot();
        return snapshot.isEmpty() ? currentToastMessage : snapshot.get(snapshot.size() - 1).message();
    }

    /**
     * 현재 토스트 타입
     */
    public static String getCurrentToastType() {
        var snapshot = ToastNotificationManager.getInstance().getSnapshot();
        return snapshot.isEmpty() ? currentToastType : snapshot.get(snapshot.size() - 1).type().name().toLowerCase();
    }

    /**
     * 로딩 스피너 시작
     */
    public static void startSpinner() {
        spinnerStartTime = System.currentTimeMillis();
        isSpinnerActive = true;
    }

    /**
     * 로딩 스피너 중지
     */
    public static void stopSpinner() {
        isSpinnerActive = false;
    }

    /**
     * 호버 효과가 있는 버튼 렌더링 (강화된 버전)
     */
    public static void renderHoverButton(DrawContext context, int x, int y, int width, int height,
                                        String text, boolean isHovered, boolean isPressed,
                                        TextRenderer textRenderer) {
        int bgColor;
        int shadowAlpha = 0;

        if (isPressed) {
            bgColor = EditorStyle.tone(EditorStyle.Token.ACCENT, EditorStyle.Token.WINDOW_BG, 0.25f);
            shadowAlpha = 10;
        } else if (isHovered) {
            bgColor = EditorStyle.tone(EditorStyle.Token.ACCENT, EditorStyle.Token.TEXT, 0.15f);
            shadowAlpha = 30;
        } else {
            bgColor = EditorStyle.get(EditorStyle.Token.ACCENT);
            shadowAlpha = 15;
        }

        int textColor = EditorStyle.contrastTextOn(bgColor);

        // 그림자 (호버시만 강화)
        if (isHovered) {
            int shadowColor = EditorStyle.withAlpha(EditorStyle.get(EditorStyle.Token.WINDOW_BG), 0x4D);
            context.fill(x + 2, y + height + 1, x + width + 2, y + height + 3, shadowColor);
        }

        // 배경
        context.fill(x, y, x + width, y + height, bgColor);

        // 모서리 강조 (4px 라운드 효과)
        if (isHovered) {
            int highlightColor = EditorStyle.blend(bgColor, EditorStyle.get(EditorStyle.Token.TEXT), 0.12f);
            context.fill(x, y, x + 1, y + 1, highlightColor);
            context.fill(x + width - 1, y, x + width, y + 1, highlightColor);
        }

        // 텍스트
        int textX = x + (width - textRenderer.getWidth(text)) / 2;
        int textY = y + (height - 8) / 2;
        context.drawTextWithShadow(textRenderer, text, textX, textY, textColor);
    }

    /**
     * 펄스 효과 (Axiom 스타일)
     */
    public static void renderPulseEffect(DrawContext context, int x, int y, int size, int color) {
        long elapsed = System.currentTimeMillis() % 1000; // 1초 주기
        float progress = elapsed / 1000f;

        // 펄스 크기 계산
        int pulseSize = (int) (size * (0.5f + (progress * 0.5f)));
        int alpha = (int) (255 * (1 - progress));

        int pulseColor = EditorStyle.withAlpha(EditorStyle.get(EditorStyle.Token.ACCENT), Math.max(0, Math.min(255, alpha / 2)));

        // 원형 펄스
        drawFilledCircle(context, x, y, pulseSize, pulseColor);
    }

    /**
     * 채워진 원 그리기
     */
    private static void drawFilledCircle(DrawContext context, int centerX, int centerY, int radius, int color) {
        int r = radius;
        int x = 0;
        int y = r;
        int d = 3 - 2 * r;

        while (x <= y) {
            // 8개 점 그리기
            drawCirclePoints(context, centerX, centerY, x, y, color);

            if (d < 0) {
                d = d + 4 * x + 6;
            } else {
                d = d + 4 * (x - y) + 10;
                y--;
            }
            x++;
        }
    }

    private static void drawCirclePoints(DrawContext context, int centerX, int centerY, int x, int y, int color) {
        context.fill(centerX + x, centerY + y, centerX + x + 1, centerY + y + 1, color);
        context.fill(centerX - x, centerY + y, centerX - x + 1, centerY + y + 1, color);
        context.fill(centerX + x, centerY - y, centerX + x + 1, centerY - y + 1, color);
        context.fill(centerX - x, centerY - y, centerX - x + 1, centerY - y + 1, color);
        context.fill(centerX + y, centerY + x, centerX + y + 1, centerY + x + 1, color);
        context.fill(centerX - y, centerY + x, centerX - y + 1, centerY + x + 1, color);
        context.fill(centerX + y, centerY - x, centerX + y + 1, centerY - x + 1, color);
        context.fill(centerX - y, centerY - x, centerX - y + 1, centerY - x + 1, color);
    }

    /**
     * 로딩 표시 활성화 상태
     */
    public static boolean isLoading() {
        return isSpinnerActive;
    }

    /**
     * 로딩 표시 비활성화
     */
    public static void hideSpinner() {
        isSpinnerActive = false;
    }
}
