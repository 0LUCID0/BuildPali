package dev.buildpali.gui.platform.fabric.v1_21_1.client.ui;

import net.minecraft.text.Text;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import java.util.HashMap;
import java.util.Map;

/**
 * 빌드빨리 (BuildPali) UI 테마 및 색상 브리지 모듈.
 *
 * <p>변경 가능한 UI 외관 토큰은 {@link EditorStyle}로, 고정 시맨틱 상태 토큰은 {@link EditorFixedColors.Semantic}으로
 * 위임하여 레거시 키 조회와 실시간 테마 편집기({@code BPStyle1}) 간 일관성을 유지합니다.</p>
 */
public class UIThemeManager {
    private static final Logger LOGGER = LoggerFactory.getLogger("buildpali-theme");

    public enum Theme { DARK, LIGHT }

    private static Theme currentTheme = Theme.DARK;

    // 색상 팔레트 (Dark Mode)
    private static final Map<String, Integer> DARK_COLORS = new HashMap<>();
    private static final Map<String, Integer> LIGHT_COLORS = new HashMap<>();

    static {
        // Dark Mode 색상
        DARK_COLORS.put("primary", 0xFF2E7D32);           // BuildPali Green
        DARK_COLORS.put("primary_hover", 0xFF27632A);      // Green 10% darker
        DARK_COLORS.put("primary_pressed", 0xFF1B4D1F);    // Green 20% darker
        DARK_COLORS.put("secondary", 0xFF1976D2);          // Dark Blue
        DARK_COLORS.put("secondary_hover", 0xFF1565C0);
        DARK_COLORS.put("accent", 0xFFF57C00);             // Orange
        DARK_COLORS.put("danger", 0xFFF44336);             // Red
        DARK_COLORS.put("warning", 0xFFFFC107);            // Yellow
        DARK_COLORS.put("success", 0xFF4CAF50);            // Green
        DARK_COLORS.put("info", 0xFF2196F3);               // Blue

        DARK_COLORS.put("background", 0xFF1E1E1E);         // Main background
        DARK_COLORS.put("surface", 0xFF2D2D2D);            // Card/Panel background
        DARK_COLORS.put("surface_variant", 0xFF3F3F3F);    // Slightly lighter surface
        DARK_COLORS.put("border", 0xFF3F3F3F);             // Border color
        DARK_COLORS.put("disabled", 0xFF424242);           // Disabled state

        DARK_COLORS.put("text_primary", 0xFFE0E0E0);       // Main text
        DARK_COLORS.put("text_secondary", 0xFFBDBdBD);     // Secondary text
        DARK_COLORS.put("text_tertiary", 0xFF9E9E9E);      // Tertiary text
        DARK_COLORS.put("text_disabled", 0xFF757575);      // Disabled text

        // Light Mode 색상
        LIGHT_COLORS.put("primary", 0xFF1B5E20);           // Darker Green
        LIGHT_COLORS.put("primary_hover", 0xFF155A1B);
        LIGHT_COLORS.put("primary_pressed", 0xFF0D3814);
        LIGHT_COLORS.put("secondary", 0xFF0D47A1);         // Darker Blue
        LIGHT_COLORS.put("secondary_hover", 0xFF0A3D91);
        LIGHT_COLORS.put("accent", 0xFFE65100);            // Darker Orange
        LIGHT_COLORS.put("danger", 0xFFC62828);            // Darker Red
        LIGHT_COLORS.put("warning", 0xFFF57F17);           // Darker Yellow
        LIGHT_COLORS.put("success", 0xFF388E3C);           // Darker Green
        LIGHT_COLORS.put("info", 0xFF1565C0);              // Darker Blue

        // 라이트 모드 배경: 눈부심 감소를 위해 더 톤 다운
        LIGHT_COLORS.put("background", 0xFFF2EEE9);        // 따뜻한 라이트 베이지
        LIGHT_COLORS.put("surface", 0xFFF6F2EE);           // 패널/카드 배경
        LIGHT_COLORS.put("surface_variant", 0xFFEDE7E2);   // 살짝 어두운 표면
        LIGHT_COLORS.put("border", 0xFFD9D1C9);            // 따뜻한 회색 테두리
        LIGHT_COLORS.put("disabled", 0xFFE6E0DA);          // 비활성화 상태

        LIGHT_COLORS.put("text_primary", 0xFF2B2520);      // 따뜻한 검은색
        LIGHT_COLORS.put("text_secondary", 0xFF5C5552);    // 따뜻한 회색
        LIGHT_COLORS.put("text_tertiary", 0xFF8B8580);     // 더 밝은 회색
        LIGHT_COLORS.put("text_disabled", 0xFFC4BDB8);     // 비활성화 텍스트
    }

    // 폰트 크기 정의
    public static class FontSize {
        public static final int CAPTION = 12;
        public static final int BODY_SMALL = 13;
        public static final int BODY = 14;
        public static final int BODY_LARGE = 16;
        public static final int HEADING_SMALL = 16;
        public static final int HEADING = 18;
        public static final int HEADING_LARGE = 20;
    }

    // 간격 정의 (8px 기반)
    public static class Spacing {
        public static final int XS = 4;
        public static final int SM = 8;
        public static final int MD = 16;
        public static final int LG = 24;
        public static final int XL = 32;
        public static final int XXL = 48;
    }

    // 모서리 반경 정의
    public static class BorderRadius {
        public static final int NONE = 0;
        public static final int SMALL = 4;
        public static final int MEDIUM = 8;
        public static final int LARGE = 16;
        public static final int FULL = 999;
    }

    // 높이 정의
    public static class Height {
        public static final int BUTTON_SMALL = 32;
        public static final int BUTTON = 40;
        public static final int BUTTON_LARGE = 48;
        public static final int MENU_BAR = 44;
        public static final int TAB_BAR = 40;
        public static final int TOOLBAR = 48;
    }

    /**
     * 현재 테마에 맞는 색상 가져오기.
     * 변경 가능한 외관 토큰은 {@link EditorStyle}에서 실시간 조회하며,
     * 고정 시맨틱 토큰은 {@link EditorFixedColors.Semantic}에서 반환합니다.
     */
    public static int getColor(String colorName) {
        if (colorName != null) {
            switch (colorName) {
                case "background" -> { return EditorStyle.get(EditorStyle.Token.WINDOW_BG); }
                case "surface" -> { return EditorStyle.get(EditorStyle.Token.SECTION_BG); }
                case "surface_variant" -> { return EditorStyle.get(EditorStyle.Token.BUTTON); }
                case "border" -> { return EditorStyle.get(EditorStyle.Token.BORDER); }
                case "disabled" -> { return EditorStyle.get(EditorStyle.Token.BUTTON_DISABLED); }
                case "text_primary" -> { return EditorStyle.get(EditorStyle.Token.TEXT); }
                case "text_secondary", "text_tertiary", "text_disabled" -> { return EditorStyle.get(EditorStyle.Token.TEXT_MUTED); }
                case "primary", "accent" -> { return EditorStyle.get(EditorStyle.Token.ACCENT); }
                case "primary_hover", "secondary_hover" -> {
                    return EditorStyle.tone(EditorStyle.Token.ACCENT, EditorStyle.Token.TEXT, 0.15f);
                }
                case "primary_pressed" -> {
                    return EditorStyle.tone(EditorStyle.Token.ACCENT, EditorStyle.Token.WINDOW_BG, 0.25f);
                }
                case "secondary" -> { return EditorStyle.get(EditorStyle.Token.CHIP_ARMED); }
                case "danger" -> { return EditorFixedColors.Semantic.DANGER; }
                case "warning" -> { return EditorFixedColors.Semantic.WARNING; }
                case "success" -> { return EditorFixedColors.Semantic.SUCCESS; }
                case "info" -> { return EditorFixedColors.Semantic.INFO; }
                default -> {}
            }
        }
        Map<String, Integer> colors = currentTheme == Theme.DARK ? DARK_COLORS : LIGHT_COLORS;
        Integer color = colors.get(colorName);
        if (color == null) {
            LOGGER.warn("Color '{}' not found, using white as fallback", colorName);
            return EditorFixedColors.Semantic.ICON_WHITE;
        }
        return color;
    }

    /**
     * 테마 설정
     */
    public static void setTheme(Theme theme) {
        currentTheme = theme;
        EditorStyle.setPreset(theme == Theme.LIGHT ? EditorStyle.LIGHT : EditorStyle.DARK);
        LOGGER.debug("Theme changed to: {}", theme);
    }

    /**
     * 현재 테마 가져오기
     */
    public static Theme getTheme() {
        return EditorStyle.isLightTheme() ? Theme.LIGHT : Theme.DARK;
    }

    /**
     * 테마 토글
     */
    public static void toggleTheme() {
        currentTheme = EditorStyle.isLightTheme() ? Theme.DARK : Theme.LIGHT;
        EditorStyle.setPreset(currentTheme == Theme.LIGHT ? EditorStyle.LIGHT : EditorStyle.DARK);
        LOGGER.debug("Theme toggled to: {}", currentTheme);
    }

    /**
     * 알파 값과 함께 색상 가져오기
     */
    public static int getColorWithAlpha(String colorName, float alpha) {
        int color = getColor(colorName);
        int a = (int)(alpha * 255) & 0xFF;
        int r = (color >> 16) & 0xFF;
        int g = (color >> 8) & 0xFF;
        int b = color & 0xFF;
        return (a << 24) | (r << 16) | (g << 8) | b;
    }

    /**
     * 호버 효과를 위한 밝기 조정 색상
     */
    public static int getLightenColor(int color, float factor) {
        int r = Math.min(255, (int)((color >> 16 & 0xFF) * (1 + factor)));
        int g = Math.min(255, (int)((color >> 8 & 0xFF) * (1 + factor)));
        int b = Math.min(255, (int)((color & 0xFF) * (1 + factor)));
        int a = (color >> 24) & 0xFF;
        return (a << 24) | (r << 16) | (g << 8) | b;
    }

    /**
     * 어둡게 조정된 색상
     */
    public static int getDarkenColor(int color, float factor) {
        int r = Math.max(0, (int)((color >> 16 & 0xFF) * (1 - factor)));
        int g = Math.max(0, (int)((color >> 8 & 0xFF) * (1 - factor)));
        int b = Math.max(0, (int)((color & 0xFF) * (1 - factor)));
        int a = (color >> 24) & 0xFF;
        return (a << 24) | (r << 16) | (g << 8) | b;
    }

    /**
     * 애니메이션 지속 시간 (ms)
     */
    public static class Animation {
        public static final int FADE_FAST = 100;           // 빠른 페이드
        public static final int TRANSITION = 200;          // 기본 전환
        public static final int INTERACTION = 150;         // 상호작용
        public static final int RIPPLE = 300;              // 리플 효과
        public static final int SLIDE = 250;               // 슬라이드
    }

    /**
     * 모든 색상 인쇄 (디버그용)
     */
    public static void debugPrintColors() {
        LOGGER.info("=== {} Mode Colors ===", currentTheme);
        Map<String, Integer> colors = currentTheme == Theme.DARK ? DARK_COLORS : LIGHT_COLORS;
        colors.forEach((name, color) -> {
            LOGGER.info("{}: #{}", name, String.format("%08X", color));
        });
    }

    /**
     * 테마 설정 저장
     */
    public static void saveThemePreference() {
        // LocalStorage에 저장 (게임의 설정 폴더 사용)
        String themeString = currentTheme == Theme.DARK ? "DARK" : "LIGHT";
        try {
            // 나중에 실제 저장소로 구현 (예: config file)
            LOGGER.debug("Theme preference saved: {}", themeString);
        } catch (Exception e) {
            LOGGER.error("Failed to save theme preference", e);
        }
    }

    /**
     * 테마 설정 로드
     */
    public static void loadThemePreference() {
        try {
            // 나중에 실제 저장소에서 로드 (예: config file)
            // 기본값: Dark
            currentTheme = Theme.DARK;
            LOGGER.debug("Theme preference loaded: {}", currentTheme);
        } catch (Exception e) {
            LOGGER.error("Failed to load theme preference", e);
            currentTheme = Theme.DARK; // 기본값으로 폴백
        }
    }

    /**
     * 현재 테마가 다크 모드인지 확인
     */
    public static boolean isDarkMode() {
        return !EditorStyle.isLightTheme();
    }

    /**
     * 현재 테마가 라이트 모드인지 확인
     */
    public static boolean isLightMode() {
        return EditorStyle.isLightTheme();
    }

    /**
     * 테마 이름 가져오기 (UI 표시용)
     */
    public static String getThemeName() {
        return currentTheme == Theme.DARK ? Text.translatable("gui.theme.dark").getString() : Text.translatable("gui.theme.light").getString();
    }

    /**
     * 테마 토글 아이콘
     */
    public static String getThemeToggleIcon() {
        return currentTheme == Theme.DARK ? "" : "*";
    }

    /**
     * 테마 전환 후 UI 업데이트 콜백 인터페이스
     */
    public interface ThemeChangeListener {
        void onThemeChanged(Theme newTheme);
    }

    private static ThemeChangeListener themeChangeListener;

    /**
     * 테마 변경 리스너 등록
     */
    public static void setThemeChangeListener(ThemeChangeListener listener) {
        themeChangeListener = listener;
    }

    /**
     * 테마 변경 알림
     */
    private static void notifyThemeChange() {
        if (themeChangeListener != null) {
            themeChangeListener.onThemeChanged(currentTheme);
        }
    }

    /**
     * 테마 설정 (리스너 알림 포함)
     */
    public static void setThemeWithNotification(Theme theme) {
        currentTheme = theme;
        EditorStyle.setPreset(theme == Theme.LIGHT ? EditorStyle.LIGHT : EditorStyle.DARK);
        saveThemePreference();
        notifyThemeChange();
        LOGGER.debug("Theme changed to: {} (notified)", theme);
    }

    /**
     * 테마 토글 (리스너 알림 포함)
     */
    public static void toggleThemeWithNotification() {
        currentTheme = EditorStyle.isLightTheme() ? Theme.DARK : Theme.LIGHT;
        EditorStyle.setPreset(currentTheme == Theme.LIGHT ? EditorStyle.LIGHT : EditorStyle.DARK);
        saveThemePreference();
        notifyThemeChange();
        LOGGER.debug("Theme toggled to: {} (notified)", currentTheme);
    }
}
