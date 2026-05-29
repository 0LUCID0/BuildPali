package dev.buildpali.gui.platform.fabric.v1_21_1.client.ui;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;

/**
 * GUI 색상 상수 (WCAG AA 대비율 기준 충족)
 * 하드코딩된 색상 값을 의미있는 이름으로 관리
 */
@Environment(EnvType.CLIENT)
public class GuiColors {
    // 배경 색상 (다크 모드 최적화)
    public static final int BACKGROUND_DARK = 0xE0000000;
    public static final int BACKGROUND_BORDER = 0xFF2A2A2A;           // 개선: 더 어두운 테두리
    public static final int BACKGROUND_CONTENT = 0xFF121212;          // 개선: 더 어두운 배경
    public static final int BACKGROUND_SEMI_TRANSPARENT = 0x80000000;

    // 패널 색상
    public static final int PANEL_BACKGROUND = 0xFF2D2D2D;            // 개선: 더 어두운 패널
    public static final int PANEL_CONTENT = 0xFF1F1F1F;               // 개선: 더 어두운 콘텐츠
    public static final int PANEL_BORDER = 0xFF4A4A4A;                // 개선: 더 밝은 테두리 (대비 향상)
    public static final int PANEL_HIGHLIGHT = 0xFF64B5F6;             // 개선: 더 밝은 강조색

    // 버튼 색상 (일관성 강화)
    public static final int BUTTON_BACKGROUND = 0xFF2D2D2D;
    public static final int BUTTON_PRIMARY = 0xFF3BAF4F;              // 개선: 더 밝은 그린
    public static final int BUTTON_DANGER = 0xFFFF6B6B;               // 개선: 더 밝은 레드 (대비 향상)
    public static final int BUTTON_WARNING = 0xFFFFD54F;              // 개선: 더 밝은 옐로우 (대비 향상)

    // 텍스트 색상 (WCAG AA 기준: 4.5:1 이상 대비율)
    public static final int TEXT_WHITE = 0xFFEBEBEB;                  // 개선: 순백색보다 약간 낮춤 (눈부심 감소)
    public static final int TEXT_PRIMARY = 0xFFE0E0E0;                // 개선: 메인 텍스트 (다크 배경에서 7:1 대비)
    public static final int TEXT_SECONDARY = 0xFFB0B0B0;              // 개선: 보조 텍스트
    public static final int TEXT_GRAY = 0xFF808080;                   // 개선: 비활성 텍스트
    public static final int TEXT_DARK_GRAY = 0xFF606060;              // 개선: 더 밝은 그레이
    public static final int TEXT_YELLOW = 0xFFFFD54F;                 // 개선: 더 밝은 옐로우
    public static final int TEXT_GREEN = 0xFF7FD857;                  // 개선: 더 밝은 그린
    public static final int TEXT_ORANGE = 0xFFFFB74D;                 // 개선: 더 밝은 오렌지

    // 슬롯 색상 (일관성 강화)
    public static final int SLOT_BACKGROUND = 0xFF3F3F3F;             // 개선: 더 밝은 슬롯
    public static final int SLOT_BORDER = 0xFF5A5A5A;                 // 개선: 더 밝은 테두리
    public static final int SLOT_HIGHLIGHT = 0xFFFFFFFF;              // 개선: 순백 강조
    public static final int SLOT_SELECTED = 0xFF4A90E2;               // 개선: 파란색 선택 상태

    // 스크롤 바 색상
    public static final int SCROLLBAR_BACKGROUND = 0x80262626;        // 개선: 더 가시적인 배경
    public static final int SCROLLBAR_HANDLE = 0xFFB0B0B0;            // 개선: 더 밝은 핸들

    // 상태 색상
    public static final int STATE_ACTIVE = 0xFF3BAF4F;                // 개선: 더 밝은 액티브
    public static final int STATE_INACTIVE = 0xFF3E3E3E;
    public static final int STATE_ERROR = 0xFFFF6B6B;                 // 개선: 더 밝은 에러색
    public static final int STATE_SUCCESS = 0xFF4CAF50;               // 개선: 더 밝은 성공색
    public static final int STATE_HOVER = 0xFF404040;                 // 추가: 호버 상태
    public static final int STATE_FOCUS = 0xFF64B5F6;                 // 추가: 포커스 상태

    // 투명도
    public static final int ALPHA_OPAQUE = 0xFF000000;
    public static final int ALPHA_SEMI = 0x80000000;
    public static final int ALPHA_LIGHT = 0x40000000;

    /**
     * ARGB 색상 생성
     */
    public static int argb(int alpha, int red, int green, int blue) {
        return (alpha << 24) | (red << 16) | (green << 8) | blue;
    }

    /**
     * RGB 색상 생성 (불투명)
     */
    public static int rgb(int red, int green, int blue) {
        return argb(255, red, green, blue);
    }

    /**
     * 색상에 알파값 적용
     */
    public static int withAlpha(int color, int alpha) {
        return (alpha << 24) | (color & 0x00FFFFFF);
    }

    /**
     * 색상 밝기 조정 (호버/활성 효과용)
     */
    public static int lighten(int color, float factor) {
        int r = Math.min(255, (int) ((color >> 16 & 0xFF) * (1 + factor)));
        int g = Math.min(255, (int) ((color >> 8 & 0xFF) * (1 + factor)));
        int b = Math.min(255, (int) ((color & 0xFF) * (1 + factor)));
        int a = (color >> 24) & 0xFF;
        return (a << 24) | (r << 16) | (g << 8) | b;
    }

    /**
     * 색상 어두운 조정 (비활성/누른 효과용)
     */
    public static int darken(int color, float factor) {
        int r = Math.max(0, (int) ((color >> 16 & 0xFF) * (1 - factor)));
        int g = Math.max(0, (int) ((color >> 8 & 0xFF) * (1 - factor)));
        int b = Math.max(0, (int) ((color & 0xFF) * (1 - factor)));
        int a = (color >> 24) & 0xFF;
        return (a << 24) | (r << 16) | (g << 8) | b;
    }

    /**
     * WCAG AA 대비율 확인 (4.5:1 이상)
     */
    public static boolean meetsContrastRatio(int foreground, int background) {
        float fgLuminance = calculateLuminance(foreground);
        float bgLuminance = calculateLuminance(background);

        float lighter = Math.max(fgLuminance, bgLuminance);
        float darker = Math.min(fgLuminance, bgLuminance);

        float contrastRatio = (lighter + 0.05f) / (darker + 0.05f);
        return contrastRatio >= 4.5f;
    }

    /**
     * 휘도 계산 (WCAG 기준)
     */
    private static float calculateLuminance(int color) {
        float r = ((color >> 16) & 0xFF) / 255f;
        float g = ((color >> 8) & 0xFF) / 255f;
        float b = (color & 0xFF) / 255f;

        r = (r <= 0.03928f) ? r / 12.92f : (float) Math.pow((r + 0.055f) / 1.055f, 2.4f);
        g = (g <= 0.03928f) ? g / 12.92f : (float) Math.pow((g + 0.055f) / 1.055f, 2.4f);
        b = (b <= 0.03928f) ? b / 12.92f : (float) Math.pow((b + 0.055f) / 1.055f, 2.4f);

        return 0.2126f * r + 0.7152f * g + 0.0722f * b;
    }
}

