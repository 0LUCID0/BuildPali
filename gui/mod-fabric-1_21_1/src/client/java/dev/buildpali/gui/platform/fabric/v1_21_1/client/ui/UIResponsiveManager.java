package dev.buildpali.gui.platform.fabric.v1_21_1.client.ui;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * UI 반응형 디자인 및 접근성 관리 모듈
 * Axiom 스타일의 반응형 레이아웃 및 접근성 구현
 */
public class UIResponsiveManager {
    private static final Logger LOGGER = LoggerFactory.getLogger("buildpali-responsive");

    /**
     * 화면 크기 범주
     */
    public enum ScreenSize {
        SMALL,      // < 800px
        MEDIUM,     // 800-1200px
        LARGE       // > 1200px
    }

    /**
     * 폰트 크기 레벨
     */
    public enum FontScale {
        SMALL,      // 0.8x
        NORMAL,     // 1.0x
        LARGE,      // 1.2x
        EXTRA_LARGE // 1.5x
    }

    private static ScreenSize currentScreenSize = ScreenSize.MEDIUM;
    private static FontScale currentFontScale = FontScale.NORMAL;
    private static int lastScreenWidth = 0;
    private static int lastScreenHeight = 0;

    /**
     * 화면 크기 업데이트
     */
    public static void updateScreenSize(int width, int height) {
        lastScreenWidth = width;
        lastScreenHeight = height;

        ScreenSize newSize;
        if (width < 800) {
            newSize = ScreenSize.SMALL;
        } else if (width < 1200) {
            newSize = ScreenSize.MEDIUM;
        } else {
            newSize = ScreenSize.LARGE;
        }

        if (newSize != currentScreenSize) {
            currentScreenSize = newSize;
            LOGGER.info("Screen size changed to: {} ({}x{})", newSize, width, height);
        }
    }

    /**
     * 현재 화면 크기 가져오기
     */
    public static ScreenSize getScreenSize() {
        return currentScreenSize;
    }

    /**
     * 작은 화면인지 확인
     */
    public static boolean isSmallScreen() {
        return currentScreenSize == ScreenSize.SMALL;
    }

    /**
     * 중간 화면인지 확인
     */
    public static boolean isMediumScreen() {
        return currentScreenSize == ScreenSize.MEDIUM;
    }

    /**
     * 큰 화면인지 확인
     */
    public static boolean isLargeScreen() {
        return currentScreenSize == ScreenSize.LARGE;
    }

    /**
     * 폰트 크기 설정
     */
    public static void setFontScale(FontScale scale) {
        currentFontScale = scale;
        LOGGER.info("Font scale changed to: {}", scale);
    }

    /**
     * 현재 폰트 스케일 가져오기
     */
    public static FontScale getFontScale() {
        return currentFontScale;
    }

    /**
     * 폰트 스케일 값 (배수)
     */
    public static float getFontScaleValue() {
        return switch (currentFontScale) {
            case SMALL -> 0.8f;
            case NORMAL -> 1.0f;
            case LARGE -> 1.2f;
            case EXTRA_LARGE -> 1.5f;
        };
    }

    /**
     * 스케일 적용된 폰트 크기
     */
    public static int getScaledFontSize(int baseFontSize) {
        return (int) (baseFontSize * getFontScaleValue());
    }

    /**
     * 반응형 패널 너비 (동적)
     */
    public static int getResponsivePanelWidth(int baseWidth) {
        return switch (currentScreenSize) {
            case SMALL -> Math.max(baseWidth / 2, 150);    // 50% 축소, 최소 150px
            case MEDIUM -> baseWidth;
            case LARGE -> (int) (baseWidth * 1.25);        // 25% 확대
        };
    }

    /**
     * 반응형 여백 (동적)
     */
    public static int getResponsiveSpacing(int baseSpacing) {
        return switch (currentScreenSize) {
            case SMALL -> baseSpacing / 2;
            case MEDIUM -> baseSpacing;
            case LARGE -> (int) (baseSpacing * 1.5);
        };
    }

    /**
     * 반응형 패딩 (컨테이너 내부 여백)
     */
    public static int getResponsivePadding(int basePadding) {
        return switch (currentScreenSize) {
            case SMALL -> Math.max(basePadding / 2, 4);
            case MEDIUM -> basePadding;
            case LARGE -> (int) (basePadding * 1.5);
        };
    }

    /**
     * 반응형 마진 (컨테이너 간 여백)
     */
    public static int getResponsiveMargin(int baseMargin) {
        return switch (currentScreenSize) {
            case SMALL -> Math.max(baseMargin / 2, 4);
            case MEDIUM -> baseMargin;
            case LARGE -> (int) (baseMargin * 1.5);
        };
    }

    /**
     * 반응형 버튼 높이
     */
    public static int getResponsiveButtonHeight() {
        return switch (currentScreenSize) {
            case SMALL -> 32;
            case MEDIUM -> 40;
            case LARGE -> 48;
        };
    }

    /**
     * 반응형 텍스트 입력 높이
     */
    public static int getResponsiveInputHeight() {
        return switch (currentScreenSize) {
            case SMALL -> 24;
            case MEDIUM -> 28;
            case LARGE -> 32;
        };
    }

    /**
     * 접근성: 최소 터치 대상 크기 (44x44px)
     */
    public static int getMinimumTouchTarget() {
        return 44;
    }

    /**
     * 접근성: 최소 대비율 확인 (WCAG AA: 4.5:1 일반 텍스트)
     */
    public static boolean checkContrastRatio(int foreground, int background) {
        // 간단한 휘도 계산
        float fgLuminance = calculateLuminance(foreground);
        float bgLuminance = calculateLuminance(background);

        float lighter = Math.max(fgLuminance, bgLuminance);
        float darker = Math.min(fgLuminance, bgLuminance);

        float contrastRatio = (lighter + 0.05f) / (darker + 0.05f);

        boolean meetsWCAG_AA = contrastRatio >= 4.5f;
        if (!meetsWCAG_AA) {
            LOGGER.warn("Contrast ratio {} does not meet WCAG AA (4.5:1)", contrastRatio);
        }

        return meetsWCAG_AA;
    }

    /**
     * 휘도 계산 (WCAG 기준)
     */
    private static float calculateLuminance(int color) {
        float r = ((color >> 16) & 0xFF) / 255f;
        float g = ((color >> 8) & 0xFF) / 255f;
        float b = (color & 0xFF) / 255f;

        // sRGB to linear RGB
        r = (r <= 0.03928f) ? r / 12.92f : (float) Math.pow((r + 0.055f) / 1.055f, 2.4f);
        g = (g <= 0.03928f) ? g / 12.92f : (float) Math.pow((g + 0.055f) / 1.055f, 2.4f);
        b = (b <= 0.03928f) ? b / 12.92f : (float) Math.pow((b + 0.055f) / 1.055f, 2.4f);

        // WCAG 휘도 공식
        return 0.2126f * r + 0.7152f * g + 0.0722f * b;
    }

    /**
     * 키보드 네비게이션: 포커스 가능 요소 인덱스
     */
    private static int focusedElementIndex = -1;
    private static int totalFocusableElements = 0;

    /**
     * 포커스 가능한 요소 수 설정
     */
    public static void setFocusableElementCount(int count) {
        totalFocusableElements = count;
    }

    /**
     * 다음 요소로 포커스 이동 (Tab)
     */
    public static int moveFocusNext() {
        if (totalFocusableElements == 0) return -1;
        focusedElementIndex = (focusedElementIndex + 1) % totalFocusableElements;
        LOGGER.debug("Focus moved to element: {}", focusedElementIndex);
        return focusedElementIndex;
    }

    /**
     * 이전 요소로 포커스 이동 (Shift+Tab)
     */
    public static int moveFocusPrevious() {
        if (totalFocusableElements == 0) return -1;
        focusedElementIndex = (focusedElementIndex - 1 + totalFocusableElements) % totalFocusableElements;
        LOGGER.debug("Focus moved to element: {}", focusedElementIndex);
        return focusedElementIndex;
    }

    /**
     * 특정 요소로 포커스 설정
     */
    public static void setFocusedElement(int index) {
        if (index >= 0 && index < totalFocusableElements) {
            focusedElementIndex = index;
            LOGGER.debug("Focus set to element: {}", index);
        }
    }

    /**
     * 현재 포커스된 요소 인덱스
     */
    public static int getFocusedElementIndex() {
        return focusedElementIndex;
    }

    /**
     * 포커스 초기화
     */
    public static void resetFocus() {
        focusedElementIndex = -1;
    }

    /**
     * 요소가 포커스되어 있는지 확인
     */
    public static boolean isElementFocused(int elementIndex) {
        return focusedElementIndex == elementIndex;
    }

    /**
     * 포커스 링 색상 (접근성)
     */
    public static int getFocusRingColor() {
        return UIThemeManager.getColor("primary");
    }

    /**
     * 포커스 링 두께
     */
    public static int getFocusRingThickness() {
        return 2;
    }

    /**
     * 포커스 링 오프셋
     */
    public static int getFocusRingOffset() {
        return 2;
    }

    /**
     * 단축키 매핑
     */
    public static class Shortcuts {
        public static final int TAB = 258;           // Tab 키
        public static final int SHIFT_TAB = 259;     // Shift+Tab
        public static final int ENTER = 257;         // Enter
        public static final int ESCAPE = 256;        // Escape
        public static final int SPACE = 32;          // Space
        public static final int CTRL_S = 83;         // Ctrl+S (저장)
        public static final int CTRL_O = 79;         // Ctrl+O (열기)
        public static final int CTRL_W = 87;         // Ctrl+W (닫기)
        public static final int CTRL_T = 84;         // Ctrl+T (테마 전환)
    }

    /**
     * 단축키 활성화 여부
     */
    private static boolean shortcutsEnabled = true;

    /**
     * 단축키 활성화/비활성화
     */
    public static void setShortcutsEnabled(boolean enabled) {
        shortcutsEnabled = enabled;
        LOGGER.info("Shortcuts {}", enabled ? "enabled" : "disabled");
    }

    /**
     * 단축키가 활성화되어 있는지 확인
     */
    public static boolean areShortcutsEnabled() {
        return shortcutsEnabled;
    }

    /**
     * ARIA 레이블 (접근성)
     */
    public static String getAriaLabel(String componentType) {
        return switch (componentType) {
            case "menu" -> net.minecraft.text.Text.translatable("gui.aria.menu").getString();
            case "button" -> net.minecraft.text.Text.translatable("gui.aria.button").getString();
            case "panel" -> net.minecraft.text.Text.translatable("gui.aria.panel").getString();
            case "tab" -> net.minecraft.text.Text.translatable("gui.aria.tab").getString();
            case "close" -> net.minecraft.text.Text.translatable("gui.aria.close_button").getString();
            default -> componentType;
        };
    }

    /**
     * 스크린 리더용 텍스트
     */
    public static String getScreenReaderText(String elementId, String state) {
        return String.format("%s, %s", elementId, state);
    }

    /**
     * 디버그 정보
     */
    public static void debugPrintInfo() {
        LOGGER.info("=== Responsive & Accessibility Info ===");
        LOGGER.info("Screen Size: {} ({}x{})", currentScreenSize, lastScreenWidth, lastScreenHeight);
        LOGGER.info("Font Scale: {} ({}x)", currentFontScale, getFontScaleValue());
        LOGGER.info("Focused Element: {}/{}", focusedElementIndex, totalFocusableElements);
        LOGGER.info("Shortcuts: {}", shortcutsEnabled ? "Enabled" : "Disabled");
    }

    /**
     * 레이아웃 자동 조정 필요 여부
     */
    public static boolean shouldAdjustLayout(int currentWidth) {
        int threshold = 50; // 50px 이상 변경 시
        return Math.abs(currentWidth - lastScreenWidth) > threshold;
    }

    /**
     * 모바일 모드 여부 (터치 우선)
     */
    public static boolean isMobileMode() {
        return currentScreenSize == ScreenSize.SMALL;
    }

    /**
     * 데스크톱 모드 여부 (마우스 우선)
     */
    public static boolean isDesktopMode() {
        return currentScreenSize == ScreenSize.LARGE;
    }
}

