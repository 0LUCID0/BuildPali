package dev.buildpali.gui.common.math;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Checks RGB/HSV conversion both ways, round-trip stability, hex parsing and formatting, and clamping used by the
 * colour picker.
 */
@DisplayName("ColorMath Unit Tests")
class ColorMathTest {

    @Test
    @DisplayName("rgbToHsv: 순수 단색(Red, Green, Blue, White, Black) 변환 검증")
    void testPrimaryColorsRgbToHsv() {
        // Red
        float[] redHsv = ColorMath.rgbToHsv(255, 0, 0);
        assertEquals(0f, redHsv[0], 0.01f);
        assertEquals(1f, redHsv[1], 0.01f);
        assertEquals(1f, redHsv[2], 0.01f);

        // Green
        float[] greenHsv = ColorMath.rgbToHsv(0, 255, 0);
        assertEquals(120f, greenHsv[0], 0.01f);
        assertEquals(1f, greenHsv[1], 0.01f);
        assertEquals(1f, greenHsv[2], 0.01f);

        // Blue
        float[] blueHsv = ColorMath.rgbToHsv(0, 0, 255);
        assertEquals(240f, blueHsv[0], 0.01f);
        assertEquals(1f, blueHsv[1], 0.01f);
        assertEquals(1f, blueHsv[2], 0.01f);

        // White
        float[] whiteHsv = ColorMath.rgbToHsv(255, 255, 255);
        assertEquals(0f, whiteHsv[1], 0.01f);
        assertEquals(1f, whiteHsv[2], 0.01f);

        // Black
        float[] blackHsv = ColorMath.rgbToHsv(0, 0, 0);
        assertEquals(0f, blackHsv[1], 0.01f);
        assertEquals(0f, blackHsv[2], 0.01f);
    }

    @Test
    @DisplayName("hsvToRgb: HSV에서 RGB 변환 검증")
    void testHsvToRgb() {
        // Red (h=0, s=1, v=1)
        int redRgb = ColorMath.hsvToRgb(0f, 1f, 1f);
        assertEquals(0xFF0000, redRgb & 0xFFFFFF);

        // Green (h=120, s=1, v=1)
        int greenRgb = ColorMath.hsvToRgb(120f, 1f, 1f);
        assertEquals(0x00FF00, greenRgb & 0xFFFFFF);

        // Blue (h=240, s=1, v=1)
        int blueRgb = ColorMath.hsvToRgb(240f, 1f, 1f);
        assertEquals(0x0000FF, blueRgb & 0xFFFFFF);

        // Yellow (h=60, s=1, v=1)
        int yellowRgb = ColorMath.hsvToRgb(60f, 1f, 1f);
        assertEquals(0xFFFF00, yellowRgb & 0xFFFFFF);
    }

    @Test
    @DisplayName("Round-trip: RGB -> HSV -> RGB 왕복 일치성 검증")
    void testRoundTripConsistency() {
        int[] testColors = {
            0xFF0000, 0x00FF00, 0x0000FF, 0xFFFF00, 0x00FFFF, 0xFF00FF,
            0x808080, 0x3A82F6, 0x10B981, 0xF59E0B
        };

        for (int rgb : testColors) {
            int r = (rgb >> 16) & 0xFF;
            int g = (rgb >> 8) & 0xFF;
            int b = rgb & 0xFF;

            float[] hsv = ColorMath.rgbToHsv(r, g, b);
            int recon = ColorMath.hsvToRgb(hsv[0], hsv[1], hsv[2]);

            int reconR = (recon >> 16) & 0xFF;
            int reconG = (recon >> 8) & 0xFF;
            int reconB = recon & 0xFF;

            assertTrue(Math.abs(r - reconR) <= 1, "Red mismatch for " + Integer.toHexString(rgb));
            assertTrue(Math.abs(g - reconG) <= 1, "Green mismatch for " + Integer.toHexString(rgb));
            assertTrue(Math.abs(b - reconB) <= 1, "Blue mismatch for " + Integer.toHexString(rgb));
        }
    }

    @Test
    @DisplayName("formatHex & parseHex: 6자리 및 8자리 헥스코드 파싱과 포맷 검증")
    void testHexParsingAndFormatting() {
        assertEquals("#FFFFFFFF", ColorMath.formatHex(0xFFFFFFFF));
        assertEquals("#FF123456", ColorMath.formatHex(0xFF123456));
        assertEquals("#80ABCDEF", ColorMath.formatHex(0x80ABCDEF));

        // 6-digit hex
        assertEquals(0xFF112233, ColorMath.parseHex("#112233", 0));
        assertEquals(0xFFFFFFFF, ColorMath.parseHex("FFFFFF", 0));

        // 8-digit hex
        assertEquals(0x80112233, ColorMath.parseHex("#80112233", 0));

        // Invalid fallback
        assertEquals(0x1234, ColorMath.parseHex(null, 0x1234));
        assertEquals(0x1234, ColorMath.parseHex("", 0x1234));
        assertEquals(0x1234, ColorMath.parseHex("NOT_HEX", 0x1234));
    }

    @Test
    @DisplayName("clamp: 범위 제한 도우미 검증")
    void testClamp() {
        assertEquals(0f, ColorMath.clamp(-10f, 0f, 100f));
        assertEquals(100f, ColorMath.clamp(200f, 0f, 100f));
        assertEquals(50f, ColorMath.clamp(50f, 0f, 100f));

        assertEquals(0, ColorMath.clamp(-5, 0, 255));
        assertEquals(255, ColorMath.clamp(300, 0, 255));
        assertEquals(128, ColorMath.clamp(128, 0, 255));
    }
}
