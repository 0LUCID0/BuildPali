package dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.activity;

import dev.buildpali.gui.platform.fabric.v1_21_1.client.layout.GuiLayoutConstants;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

@DisplayName("ActivitySidebarLayoutCalculator Responsive Mode A/B Tests")
class ActivitySidebarLayoutCalculatorTest {

    @Test
    @DisplayName("좁은 창(HD 2x = 640px)에서는 좌측 독을 자동 숨김해 Mode A(단일 우측 독 + 넓은 뷰포트)로 전환된다")
    void switchesToCompactModeABelowBreakpoint() {
        var r = ActivitySidebarLayoutCalculator.fitToScreenWidth(
                640,
                GuiLayoutConstants.LEFT_PANEL_WIDTH,
                GuiLayoutConstants.RIGHT_PANEL_WIDTH,
                false, false, false, false,
                true
        );

        assertTrue(ActivitySidebarLayoutCalculator.isCompactViewport(640));
        assertTrue(r.leftDockHidden(), "640px에서는 기본 Mode A 전환으로 leftDock이 숨겨져야 한다");
        assertFalse(r.rightDockHidden(), "우측 독은 열려 있어야 한다");
        assertEquals(0, r.effectiveLeftWidth());
        assertEquals(GuiLayoutConstants.RIGHT_PANEL_WIDTH, r.effectiveRightWidth());
        assertFalse(r.leftBarHidden(), "좌측 툴 레일은 남아 있어 툴 전환이 가능해야 한다");
    }

    @Test
    @DisplayName("넓은 창(FHD 2x = 960px 및 854px)에서는 좌우 독이 모두 대칭 130px 기본으로 열리는 Mode B를 유지한다")
    void keepsDualDockModeBOnWideScreens() {
        for (int width : new int[]{720, 854, 960, 1280}) {
            var r = ActivitySidebarLayoutCalculator.fitToScreenWidth(
                    width,
                    GuiLayoutConstants.LEFT_PANEL_WIDTH,
                    GuiLayoutConstants.RIGHT_PANEL_WIDTH,
                    false, false, false, false,
                    true
            );
            assertFalse(ActivitySidebarLayoutCalculator.isCompactViewport(width));
            assertFalse(r.leftDockHidden(), width + "px에서는 좌측 독이 열려야 한다");
            assertFalse(r.rightDockHidden(), width + "px에서는 우측 독이 열려야 한다");
            assertEquals(130, r.effectiveLeftWidth());
            assertEquals(130, r.effectiveRightWidth());
        }
    }

    @Test
    @DisplayName("640px에서 사용자가 좌측 독을 명시적으로 열면(preferRight=false) 우측만 양보한다")
    void respectsExplicitLeftPreferenceOnCompactScreen() {
        var r = ActivitySidebarLayoutCalculator.fitToScreenWidth(
                640,
                GuiLayoutConstants.LEFT_PANEL_WIDTH,
                GuiLayoutConstants.RIGHT_PANEL_WIDTH,
                false, false, false, false,
                false
        );

        assertFalse(r.leftDockHidden());
        assertTrue(r.rightDockHidden());
        assertEquals(130, r.effectiveLeftWidth());
        assertEquals(0, r.effectiveRightWidth());
    }

    @Test
    @DisplayName("427px(스케일2)에서는 40% 최소 뷰포트 보장을 위해 한쪽 독만 유지된다")
    void preservesMinimumCenterShareOn427px() {
        var r = ActivitySidebarLayoutCalculator.fitToScreenWidth(
                427,
                GuiLayoutConstants.LEFT_PANEL_WIDTH,
                GuiLayoutConstants.RIGHT_PANEL_WIDTH,
                false, false, false, false,
                true
        );

        assertTrue(r.leftDockHidden());
        assertFalse(r.rightDockHidden());
        int center = 427 - 26 - 26 - r.effectiveRightWidth();
        assertTrue(center >= Math.round(427 * ActivitySidebarLayoutCalculator.MIN_CENTER_SHARE));
    }
}
