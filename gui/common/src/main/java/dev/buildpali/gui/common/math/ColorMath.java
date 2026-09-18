package dev.buildpali.gui.common.math;

/**
 * 순수 수학 기반 색상 변환 유틸리티 (ColorMath)
 * AWT나 마인크래프트 렌더러에 비의존적인 순수 Java RGB <-> HSV 및 Hex 변환기.
 */
public final class ColorMath {

    private ColorMath() {}

    /**
     * RGB (0~255) 값을 HSV (h: 0..360, s: 0..1, v: 0..1)로 변환한다.
     */
    public static float[] rgbToHsv(int r, int g, int b) {
        float rf = clamp(r, 0, 255) / 255f;
        float gf = clamp(g, 0, 255) / 255f;
        float bf = clamp(b, 0, 255) / 255f;

        float max = Math.max(rf, Math.max(gf, bf));
        float min = Math.min(rf, Math.min(gf, bf));
        float delta = max - min;

        float h = 0f;
        if (delta > 0.00001f) {
            if (max == rf) {
                h = (gf - bf) / delta + (gf < bf ? 6f : 0f);
            } else if (max == gf) {
                h = (bf - rf) / delta + 2f;
            } else {
                h = (rf - gf) / delta + 4f;
            }
            h /= 6f;
        }

        float s = (max <= 0.00001f) ? 0f : (delta / max);
        float v = max;

        return new float[]{h * 360f, s, v};
    }

    /**
     * HSV (h: 0..360, s: 0..1, v: 0..1) 값을 RGB 팩트 정수(0x00RRGGBB)로 변환한다.
     */
    public static int hsvToRgb(float h, float s, float v) {
        h = (h % 360f + 360f) % 360f;
        s = Math.max(0f, Math.min(1f, s));
        v = Math.max(0f, Math.min(1f, v));

        float c = v * s;
        float x = c * (1f - Math.abs((h / 60f) % 2f - 1f));
        float m = v - c;

        float r = 0f, g = 0f, b = 0f;
        if (h < 60f) {
            r = c; g = x; b = 0f;
        } else if (h < 120f) {
            r = x; g = c; b = 0f;
        } else if (h < 180f) {
            r = 0f; g = c; b = x;
        } else if (h < 240f) {
            r = 0f; g = x; b = c;
        } else if (h < 300f) {
            r = x; g = 0f; b = c;
        } else {
            r = c; g = 0f; b = x;
        }

        int ri = Math.round((r + m) * 255f);
        int gi = Math.round((g + m) * 255f);
        int bi = Math.round((b + m) * 255f);

        return (ri << 16) | (gi << 8) | bi;
    }

    /**
     * 32비트 ARGB를 8자리 또는 6자리 Hex 문자열로 포맷한다.
     */
    public static String formatHex(int argb) {
        return String.format("#%02X%06X", (argb >> 24) & 0xFF, argb & 0x00FFFFFF);
    }

    /**
     * Hex 문자열("#RRGGBB" 또는 "#AARRGGBB")을 32비트 ARGB 정수로 파싱한다.
     * 파싱 실패 시 fallbackArgb 반환.
     */
    public static int parseHex(String hex, int fallbackArgb) {
        if (hex == null) return fallbackArgb;
        String clean = hex.trim().replace("#", "");
        try {
            if (clean.length() == 6) {
                int rgb = Integer.parseInt(clean, 16);
                return 0xFF000000 | rgb;
            } else if (clean.length() == 8) {
                return (int) Long.parseLong(clean, 16);
            }
        } catch (NumberFormatException ignored) {}
        return fallbackArgb;
    }

    public static float clamp(float val, float min, float max) {
        return Math.max(min, Math.min(max, val));
    }

    public static int clamp(int val, int min, int max) {
        return Math.max(min, Math.min(max, val));
    }
}
