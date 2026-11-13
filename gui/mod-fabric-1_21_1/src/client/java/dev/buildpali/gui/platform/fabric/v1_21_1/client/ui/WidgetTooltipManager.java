package dev.buildpali.gui.platform.fabric.v1_21_1.client.ui;

import net.minecraft.text.Text;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.font.TextRenderer;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import java.util.HashMap;
import java.util.Map;
import java.util.regex.Pattern;

/**
 * 위젯 툴팁 관리자 - 마우스 오버 시 도움말 표시
 * Axiom 스타일의 일관된 툴팁 구현
 */
public class WidgetTooltipManager {
    private static final Logger LOGGER = LoggerFactory.getLogger("buildpali-tooltip");

    private static final int TOOLTIP_DELAY_MS = 500;      // 0.5초 후 표시
    private static final int TOOLTIP_WIDTH_MAX = 200;     // 최대 너비
    private static final int TOOLTIP_PADDING = 6;         // 내부 패딩
    private static final int SCREEN_MARGIN = 4;
    private static final int SAFE_TOP = 32;

    /**
     * 툴팁 항목
     */
    public static class TooltipInfo {
        public final String text;
        public final TooltipType type;
        public final int width;
        public final String[] lines;

        public TooltipInfo(String text) {
            this(text, TooltipType.DEFAULT, TOOLTIP_WIDTH_MAX);
        }

        public TooltipInfo(String text, TooltipType type) {
            this(text, type, TOOLTIP_WIDTH_MAX);
        }

        private static final Pattern NEWLINE_PATTERN = Pattern.compile("\n");

        public TooltipInfo(String text, TooltipType type, int width) {
            this.text = text;
            this.type = type;
            this.width = Math.min(width, TOOLTIP_WIDTH_MAX);
            this.lines = (text != null && !text.isEmpty()) ? NEWLINE_PATTERN.split(text) : new String[0];
        }
    }

    /**
     * 툴팁 타입 (색상 구분)
     */
    public enum TooltipType {
        DEFAULT("gui.tooltip.type.default"),
        INFO("gui.tooltip.type.info"),
        WARNING("gui.tooltip.type.warning"),
        ERROR("gui.tooltip.type.error"),
        SUCCESS("gui.tooltip.type.success"),
        SPECIAL("gui.tooltip.type.special");

        private final String labelKey;
        TooltipType(String labelKey) { this.labelKey = labelKey; }

        public String getLabel() { return Text.translatable(labelKey).getString(); }

        public int getBorderColor() {
            return switch (this) {
                case INFO -> UIThemeManager.getColor("info");
                case WARNING -> UIThemeManager.getColor("warning");
                case ERROR -> UIThemeManager.getColor("danger");
                case SUCCESS -> UIThemeManager.getColor("success");
                case SPECIAL -> 0xFFFFAA00;
                default -> UIThemeManager.getColor("border");
            };
        }
    }

    // 등록된 툴팁들
    private static final Map<String, TooltipInfo> registeredTooltips = new HashMap<>();

    // 활성 툴팁
    private static String activeTooltipId = null;
    private static long hoverStartTime = 0;
    private static int lastMouseX = 0;
    private static int lastMouseY = 0;

    // 플로팅(즉시 표시) 툴팁
    private static String floatingTooltipText = null;
    private static String floatingHotkeyHint = null;
    private static int floatingTooltipX = 0;
    private static int floatingTooltipY = 0;
    private static boolean floatingTooltipVisible = false;

    /**
     * 툴팁 등록
     */
    public static void registerTooltip(String widgetId, String text) {
        registerTooltip(widgetId, new TooltipInfo(text));
    }

    /**
     * 확장 툴팁 등록
     */
    public static void registerTooltip(String widgetId, TooltipInfo tooltip) {
        registeredTooltips.put(widgetId, tooltip);
        LOGGER.debug("Tooltip registered: {} -> {}", widgetId, tooltip.text);
    }

    /**
     * 툴팁 제거
     */
    public static void unregisterTooltip(String widgetId) {
        registeredTooltips.remove(widgetId);
        if (activeTooltipId != null && activeTooltipId.equals(widgetId)) {
            activeTooltipId = null;
        }
    }

    /**
     * 마우스 호버 이벤트 처리
     */
    public static void onMouseHover(String widgetId, int mouseX, int mouseY) {
        if (widgetId == null) {
            // 호버 중단
            if (System.currentTimeMillis() - hoverStartTime < TOOLTIP_DELAY_MS) {
                activeTooltipId = null;
            }
            return;
        }

        if (!widgetId.equals(activeTooltipId)) {
            // 새로운 위젯으로 호버
            activeTooltipId = widgetId;
            hoverStartTime = System.currentTimeMillis();
        }

        lastMouseX = mouseX;
        lastMouseY = mouseY;
    }

    /**
     * 호버 중단
     */
    public static void onMouseLeave() {
        activeTooltipId = null;
    }

    /**
     * 툴팁 렌더링
     */
    public static void renderTooltip(DrawContext context, TextRenderer textRenderer) {
        if (activeTooltipId == null) return;

        TooltipInfo tooltip = registeredTooltips.get(activeTooltipId);
        if (tooltip == null) return;

        // 지연 시간 확인
        long elapsed = System.currentTimeMillis() - hoverStartTime;
        if (elapsed < TOOLTIP_DELAY_MS) return;

        renderTooltipBox(context, tooltip, lastMouseX, lastMouseY, textRenderer);
    }

    /**
     * 지연 없이 즉시 표시되는 단일 툴팁 렌더링
     */
    public static void renderImmediateTooltip(DrawContext context, TextRenderer textRenderer,
                                              String title, String hotkeyHint,
                                              int anchorX, int anchorY,
                                              int screenWidth, int screenHeight) {
        if (textRenderer == null || title == null || title.isBlank()) {
            return;
        }
        String displayText = title;
        if (hotkeyHint != null && !hotkeyHint.isBlank()) {
            displayText += " (" + hotkeyHint + ")";
        }
        TooltipInfo tooltip = new TooltipInfo(displayText, TooltipType.DEFAULT, TOOLTIP_WIDTH_MAX);
        renderTooltipBox(context, tooltip, anchorX, anchorY, screenWidth, screenHeight, textRenderer);
    }

    /**
     * 프레임 단위 플로팅 툴팁 설정
     */
    public static void setFloatingTooltip(String title, String hotkeyHint, int mouseX, int mouseY) {
        floatingTooltipText = title;
        floatingHotkeyHint = hotkeyHint;
        floatingTooltipX = mouseX + 12;
        floatingTooltipY = mouseY + 12;
        floatingTooltipVisible = true;
    }

    public static void clearFloatingTooltip() {
        floatingTooltipVisible = false;
        floatingTooltipText = null;
        floatingHotkeyHint = null;
    }

    /**
     * 메인 스크린 최상단 레이어용 플로팅 툴팁 렌더링
     */
    public static void renderFloatingTooltip(DrawContext context, TextRenderer textRenderer, int screenWidth, int screenHeight) {
        if (!floatingTooltipVisible || floatingTooltipText == null || floatingTooltipText.isEmpty() || textRenderer == null) {
            return;
        }

        renderImmediateTooltip(
                context,
                textRenderer,
                floatingTooltipText,
                floatingHotkeyHint,
                floatingTooltipX,
                floatingTooltipY,
                screenWidth,
                screenHeight
        );

        // 프레임 종료 시 리셋
        clearFloatingTooltip();
    }

    /**
     * 툴팁 박스 렌더링
     */
    private static void renderTooltipBox(DrawContext context, TooltipInfo tooltip,
                                        int mouseX, int mouseY,
                                        TextRenderer textRenderer) {
        int screenWidth = MinecraftClient.getInstance() != null
                ? MinecraftClient.getInstance().getWindow().getScaledWidth() : 320;
        int screenHeight = MinecraftClient.getInstance() != null
                ? MinecraftClient.getInstance().getWindow().getScaledHeight() : 240;
        renderTooltipBox(context, tooltip, mouseX, mouseY, screenWidth, screenHeight, textRenderer);
    }

    private static void renderTooltipBox(DrawContext context, TooltipInfo tooltip,
                                         int mouseX, int mouseY,
                                         int screenWidth, int screenHeight,
                                         TextRenderer textRenderer) {
        // 텍스트 표시를 위한 계산
        String[] lines = tooltip.lines;
        int textWidth = 0;
        for (String line : lines) {
            textWidth = Math.max(textWidth, textRenderer.getWidth(line));
        }

        int tooltipWidth = Math.min(tooltip.width, textWidth + TOOLTIP_PADDING * 2);
        int textHeight = textRenderer.fontHeight;
        int tooltipHeight = lines.length * textHeight + TOOLTIP_PADDING * 2;

        // 기본 위치: 마우스 위쪽
        int tooltipX = mouseX + 10;
        int tooltipY = mouseY - tooltipHeight - 10;

        // 상단바 영역/화면 위 이탈 시 마우스 아래쪽으로 이동
        if (tooltipY < SAFE_TOP) {
            tooltipY = mouseY + 12;
        }

        // 화면 경계 보정
        if (tooltipX + tooltipWidth > screenWidth - SCREEN_MARGIN) {
            tooltipX = screenWidth - tooltipWidth - SCREEN_MARGIN;
        }
        if (tooltipX < SCREEN_MARGIN) {
            tooltipX = SCREEN_MARGIN;
        }
        if (tooltipY + tooltipHeight > screenHeight - SCREEN_MARGIN) {
            tooltipY = screenHeight - tooltipHeight - SCREEN_MARGIN;
        }
        if (tooltipY < SAFE_TOP) {
            tooltipY = SAFE_TOP;
        }

        // 색상 준비
        int bgColor = UIThemeManager.getColor("surface");
        int borderColor = tooltip.type.getBorderColor();
        int textColor = UIThemeManager.getColor("text_primary");

        // 배경 렌더링
        context.fill(tooltipX, tooltipY, tooltipX + tooltipWidth, tooltipY + tooltipHeight, bgColor);

        // 테두리 렌더링 (상단 2px, 좌/우/하단 1px)
        context.fill(tooltipX - 1, tooltipY - 2, tooltipX + tooltipWidth + 1, tooltipY - 1, borderColor);
        context.fill(tooltipX - 1, tooltipY - 1, tooltipX + tooltipWidth + 1, tooltipY, borderColor);
        context.fill(tooltipX - 1, tooltipY, tooltipX, tooltipY + tooltipHeight, borderColor);
        context.fill(tooltipX + tooltipWidth, tooltipY, tooltipX + tooltipWidth + 1, tooltipY + tooltipHeight, borderColor);
        context.fill(tooltipX - 1, tooltipY + tooltipHeight, tooltipX + tooltipWidth + 1, tooltipY + tooltipHeight + 1, borderColor);

        // 텍스트 렌더링
        int textX = tooltipX + TOOLTIP_PADDING;
        int textY = tooltipY + TOOLTIP_PADDING;

        for (String line : lines) {
            context.drawText(textRenderer, Text.literal(line),
                    textX, textY, textColor, false);
            textY += textHeight;
        }
    }

    /**
     * 마우스 위치 기반 자동 호버 감지 및 렌더링
     * (@param widgetId: 호버 중인 위젯 ID, null이면 호버 해제)
     */
    public static void updateAndRender(DrawContext context, String hoveredWidgetId,
                                      int mouseX, int mouseY,
                                      TextRenderer textRenderer) {
        onMouseHover(hoveredWidgetId, mouseX, mouseY);
        renderTooltip(context, textRenderer);
    }

    /**
     * 활성 툴팁 ID 확인
     */
    public static String getActiveTooltipId() {
        return activeTooltipId;
    }

    /**
     * 모든 등록된 툴팁 조회
     */
    public static Map<String, TooltipInfo> getRegisteredTooltips() {
        return new HashMap<>(registeredTooltips);
    }

    /**
     * 디버그: 모든 툴팁 출력
     */
    public static void debugPrintTooltips() {
        LOGGER.info("=== Registered Tooltips ({}) ===", registeredTooltips.size());
        registeredTooltips.forEach((id, info) ->
            LOGGER.info("[{}] <{}> {}", id, info.type.getLabel(), info.text)
        );
        LOGGER.info("Active tooltip: {}", activeTooltipId != null ? activeTooltipId : "None");
    }
}
