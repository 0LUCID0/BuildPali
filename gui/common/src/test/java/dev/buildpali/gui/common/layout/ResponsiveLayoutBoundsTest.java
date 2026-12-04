package dev.buildpali.gui.common.layout;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Checks that responsive widths and fill, column and weighted percentages stay inside the screen at every size.
 */
@DisplayName("Responsive layout bounds: widths and fill percents never overflow")
class ResponsiveLayoutBoundsTest {

    @Test
    @DisplayName("resolveResponsiveWidth: 소형 화면(<=480px)에서 안전 여백(24px) 및 90% 비율 보장")
    void testResolveResponsiveWidthSmallScreens() {
        int minW = 240;
        int maxW = 580;
        double defaultRatio = 0.55;

        // 320px (Minecraft GUI Scale 4 기본 최소 너비)
        int w320 = ResponsiveLayoutMath.resolveResponsiveWidth(320, defaultRatio, minW, maxW);
        assertTrue(w320 <= 320 - 24, "320px 창에서 최소 24px 여백(좌우 12px)을 보장해야 함");
        assertTrue(w320 >= minW, "최소 너비(240px) 이상이어야 함");
        assertEquals(288, w320); // 320 * 0.90 = 288

        // 200px (초소형 윈도우/극단적 고배율)
        int w200 = ResponsiveLayoutMath.resolveResponsiveWidth(200, defaultRatio, minW, maxW);
        assertTrue(w200 <= 200 - 24, "200px 창에서도 여백 보장");
        assertEquals(176, w200); // safeMax = 176

        // 480px (소형 화면 상한)
        int w480 = ResponsiveLayoutMath.resolveResponsiveWidth(480, defaultRatio, minW, maxW);
        assertTrue(w480 <= 480 - 24);
        assertEquals(432, w480); // 480 * 0.90 = 432
    }

    @Test
    @DisplayName("resolveResponsiveWidth: 중형/대형 화면에서 부드러운 보간 및 maxW 캡 적용")
    void testResolveResponsiveWidthMediumAndLargeScreens() {
        int minW = 240;
        int maxW = 580;
        double defaultRatio = 0.55;

        // 640px (중형 화면)
        int w640 = ResponsiveLayoutMath.resolveResponsiveWidth(640, defaultRatio, minW, maxW);
        assertTrue(w640 <= 640 - 24);
        assertTrue(w640 > 432 && w640 < 580, "480px와 800px 사이에서 부드럽게 스케일링되어야 함");

        // 800px (대형 화면 기준점: defaultRatio 55% 적용)
        int w800 = ResponsiveLayoutMath.resolveResponsiveWidth(800, defaultRatio, minW, maxW);
        assertEquals(440, w800); // 800 * 0.55 = 440

        // 1920px (FHD 울트라와이드: maxW 580px 캡)
        int w1920 = ResponsiveLayoutMath.resolveResponsiveWidth(1920, defaultRatio, minW, maxW);
        assertEquals(580, w1920, "1920px 해상도에서는 580px로 캡되어 Spotlight 스타일 비례 유지");

        // 3840px (4K 해상도: maxW 580px 캡)
        int w3840 = ResponsiveLayoutMath.resolveResponsiveWidth(3840, defaultRatio, minW, maxW);
        assertEquals(580, w3840);
    }

    @Test
    @DisplayName("fillRemainingPercent: 고정 요소가 포함된 행에서 잔여 너비 백분율 안전 산출")
    void testFillRemainingPercent() {
        // innerW = 220px, fixed = 108px (icon + 2 buttons + 3 gaps)
        int pSmall = ResponsiveLayoutMath.fillRemainingPercent(220, 108, 45, 80);
        assertEquals(50, pSmall); // (220 - 108) / 220 = 50.9% -> 50%
        int actualW = (int) Math.round(220 * (pSmall / 100.0)) + 108;
        assertTrue(actualW <= 220, "실제 차지 너비가 컨테이너를 절대 초과하지 않아야 함");

        // innerW = 444px (중형)
        int pMed = ResponsiveLayoutMath.fillRemainingPercent(444, 108, 45, 80);
        assertEquals(75, pMed); // (444 - 108) / 444 = 75.6% -> 75%
        assertTrue((int) Math.round(444 * (pMed / 100.0)) + 108 <= 444);

        // innerW = 560px (대형)
        int pLarge = ResponsiveLayoutMath.fillRemainingPercent(560, 108, 45, 80);
        assertEquals(80, pLarge); // (560 - 108) / 560 = 80.7% -> clamped to max 80%
        assertTrue((int) Math.round(560 * (pLarge / 100.0)) + 108 <= 560);
    }

    @Test
    @DisplayName("fillColumnsPercent: 균등 N분할 버튼 행에서 갭(gap) 포함 100% 이하 엄격 보장")
    void testFillColumnsPercent() {
        // 4분할 버튼 행 (gap: 4px * 3 = 12px)
        int innerW = 220;
        int p4 = ResponsiveLayoutMath.fillColumnsPercent(innerW, 4, 4);
        assertEquals(23, p4);
        int total4 = 4 * (int) Math.round(innerW * (p4 / 100.0)) + 12;
        assertTrue(total4 <= innerW, "4개 버튼 + 3개 갭의 총합이 컨테이너 폭을 초과하지 않아야 함");

        // 2분할 버튼 행 (gap: 6px * 1 = 6px)
        int p2 = ResponsiveLayoutMath.fillColumnsPercent(innerW, 2, 6);
        assertEquals(48, p2);
        int total2 = 2 * (int) Math.round(innerW * (p2 / 100.0)) + 6;
        assertTrue(total2 <= innerW, "2개 버튼 + 1개 갭의 총합이 컨테이너 폭을 초과하지 않아야 함");
    }

    @Test
    @DisplayName("fillWeightedPercent: 가중치(40:60) 분할 행에서 갭 포함 오버플로우 방지")
    void testFillWeightedPercent() {
        int innerW = 340;
        int gapPx = 8;
        int pCancel = ResponsiveLayoutMath.fillWeightedPercent(innerW, 0.40, gapPx);
        int pExecute = ResponsiveLayoutMath.fillWeightedPercent(innerW, 0.60, gapPx);

        int wCancel = (int) Math.round(innerW * (pCancel / 100.0));
        int wExecute = (int) Math.round(innerW * (pExecute / 100.0));
        int total = wCancel + wExecute + gapPx;

        assertTrue(total <= innerW, "가중치 분할 버튼들의 총합이 컨테이너 폭을 초과하지 않아야 함");
    }
}
