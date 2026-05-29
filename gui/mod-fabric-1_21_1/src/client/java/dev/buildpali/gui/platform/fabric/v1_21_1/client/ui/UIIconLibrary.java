package dev.buildpali.gui.platform.fabric.v1_21_1.client.ui;

import net.minecraft.client.gui.DrawContext;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import java.util.HashMap;
import java.util.Map;

/**
 * UI 아이콘 라이브러리 - 일관된 아이콘 심볼 관리
 * Minecraft 호환 문자 아이콘 활용
 */
public class UIIconLibrary {
    private static final Logger LOGGER = LoggerFactory.getLogger("buildpali-icons");

    /**
     * 아이콘 카테고리
     */
    public enum IconType {
        // 상태
        CHECK("✓"),                    // 확인/선택
        CLOSE("✕"),                    // 닫기/삭제
        PLUS("+"),                     // 추가
        MINUS("−"),                    // 제거

        // 방향
        UP("▲"),                       // 위
        DOWN("▼"),                     // 아래
        LEFT("◄"),                     // 왼쪽
        RIGHT("►"),                    // 오른쪽

        // 상태
        WARNING("⚠"),                  // 경고
        INFO("ℹ"),                     // 정보
        ERROR("✕"),                    // 에러
        SUCCESS("✓"),                  // 성공

        // UI 요소
        MENU("☰"),                     // 메뉴
        SETTINGS("⚙"),                 // 설정
        SEARCH("⌕"),                   // 검색
        REFRESH("↻"),                  // 새로고침

        // 상호작용
        COLLAPSE("❰"),                 // 축소
        EXPAND("❱"),                   // 확대
        DRAG("⋮⋮"),                    // 드래그

        // 기타
        STAR("★"),                     // 별
        HEART("♥"),                    // 하트
        LOCK("🔒"),                    // 잠금
        UNLOCK("🔓");                  // 잠금해제

        private final String symbol;

        IconType(String symbol) {
            this.symbol = symbol;
        }

        public String getSymbol() {
            return symbol;
        }
    }

    // 커스텀 아이콘 맵
    private static final Map<String, String> customIcons = new HashMap<>();

    /**
     * 아이콘 그리기
     */
    public static void renderIcon(DrawContext context, IconType icon,
                                  int x, int y, int color,
                                  net.minecraft.client.font.TextRenderer textRenderer) {
        renderIcon(context, icon.getSymbol(), x, y, color, textRenderer);
    }

    /**
     * 커스텀 아이콘 그리기
     */
    public static void renderIcon(DrawContext context, String symbol,
                                  int x, int y, int color,
                                  net.minecraft.client.font.TextRenderer textRenderer) {
        context.drawText(textRenderer, net.minecraft.text.Text.literal(symbol),
                x, y, color, false);
    }

    /**
     * 커스텀 아이콘 등록
     */
    public static void registerCustomIcon(String name, String symbol) {
        customIcons.put(name, symbol);
        LOGGER.debug("Custom icon registered: {} = {}", name, symbol);
    }

    /**
     * 커스텀 아이콘 가져오기
     */
    public static String getCustomIcon(String name) {
        return customIcons.getOrDefault(name, "?");
    }

    /**
     * 아이콘 + 텍스트 렌더링 (조합)
     */
    public static void renderIconWithText(DrawContext context, IconType icon,
                                         String text, int x, int y,
                                         int iconColor, int textColor,
                                         net.minecraft.client.font.TextRenderer textRenderer) {
        // 아이콘 렌더링
        renderIcon(context, icon, x, y, iconColor, textRenderer);

        // 텍스트 렌더링 (아이콘 옆)
        int textX = x + 12; // 아이콘 너비 + 간격
        context.drawText(textRenderer, net.minecraft.text.Text.literal(text),
                textX, y, textColor, false);
    }

    /**
     * 상태별 아이콘 and 텍스트 렌더링
     */
    public static void renderStatusIcon(DrawContext context, String status,
                                       String message, int x, int y,
                                       net.minecraft.client.font.TextRenderer textRenderer) {
        IconType icon;
        int color;

        switch (status.toLowerCase()) {
            case "success" -> {
                icon = IconType.SUCCESS;
                color = UIThemeManager.getColor("success");
            }
            case "error", "danger" -> {
                icon = IconType.ERROR;
                color = UIThemeManager.getColor("danger");
            }
            case "warning" -> {
                icon = IconType.WARNING;
                color = UIThemeManager.getColor("warning");
            }
            case "info" -> {
                icon = IconType.INFO;
                color = UIThemeManager.getColor("info");
            }
            default -> {
                icon = IconType.INFO;
                color = UIThemeManager.getColor("text_secondary");
            }
        }

        renderIconWithText(context, icon, message, x, y, color,
                UIThemeManager.getColor("text_primary"), textRenderer);
    }

    /**
     * 인포팁: 작은 아이콘 + 텍스트 인라인
     */
    public static void renderInlineStatus(DrawContext context, IconType icon,
                                         String text, int x, int y,
                                         net.minecraft.client.font.TextRenderer textRenderer) {
        renderIconWithText(context, icon, text, x, y,
                UIThemeManager.getColor("primary"),
                UIThemeManager.getColor("text_primary"),
                textRenderer);
    }

    /**
     * 디버그: 모든 아이콘 출력
     */
    public static void debugPrintIcons() {
        LOGGER.info("=== Available Icons ===");
        for (IconType icon : IconType.values()) {
            LOGGER.info("{}: {}", icon.name(), icon.getSymbol());
        }
        LOGGER.info("=== Custom Icons ({}) ===", customIcons.size());
        customIcons.forEach((name, symbol) -> LOGGER.info("{}: {}", name, symbol));
    }
}

