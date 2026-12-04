package dev.buildpali.gui.common;

import dev.buildpali.gui.common.layout.ResponsiveLayoutMath;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Checks that responsive widths and fill percentages scale sensibly between small and large screen resolutions.
 */
class ResponsiveLayoutMathTest {

    @Test
    @DisplayName("소형 화면 (<= 480px)에서 화면의 최대 90%까지 안전하게 확장되어야 한다")
    void testSmallScreenResolution() {
        int w = ResponsiveLayoutMath.resolveResponsiveWidth(400, 0.40, 200, 500);
        assertEquals(360, w); // 400 * 0.90 = 360
    }

    @Test
    @DisplayName("대형 화면 (> 800px)에서 기본 비율과 max 제약이 올바르게 적용되어야 한다")
    void testLargeScreenResolution() {
        int w = ResponsiveLayoutMath.resolveResponsiveWidth(1920, 0.20, 200, 350);
        assertEquals(350, w); // 1920 * 0.20 = 384 -> capped at max 350
    }

    @Test
    @DisplayName("잔여 백분율(fillRemainingPercent) 계산이 min/max 범위를 준수해야 한다")
    void testFillRemainingPercent() {
        int p = ResponsiveLayoutMath.fillRemainingPercent(300, 60, 40, 90);
        // (300 - 60) / 300 = 0.80 -> 80%
        assertEquals(80, p);

        int clampedMin = ResponsiveLayoutMath.fillRemainingPercent(100, 90, 30, 80);
        assertEquals(30, clampedMin);
    }

    @Test
    @DisplayName("다중 열 백분율(fillColumnsPercent) 계산 시 갭이 정확히 차감되어야 한다")
    void testFillColumnsPercent() {
        int p = ResponsiveLayoutMath.fillColumnsPercent(200, 2, 10);
        // available = 200 - 10 = 190. per column = 95. percent = 95 / 200 = 47%
        assertEquals(47, p);
    }
}
