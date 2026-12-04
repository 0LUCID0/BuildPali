package dev.buildpali.gui.platform.fabric.v1_21_1.client.ui;

/**
 * 빌드빨리 (BuildPali) 고정 시맨틱·도메인 색상 상수 저장소 (Immutable Semantic & Domain Colors).
 *
 * <h3>색상 책임 분리 원칙 (Color Responsibility Separation)</h3>
 * <ul>
 *   <li><b>변경 가능 테마 색상 ({@link EditorStyle})</b>:
 *       사용자가 설정 모달(테마/스타일 탭)이나 {@code BPStyle1} 프리셋({@code dark}, {@code cyber}, {@code minimal}, {@code light}) 및
 *       토큰 오버라이드를 통해 자유롭게 커스터마이징할 수 있는 UI 외관(창 배경, 패널 헤더, 섹션 표면, 테두리, 기본 텍스트, 기본 버튼, 액센트) 색상입니다.</li>
 *   <li><b>고정 시맨틱·도메인 색상 ({@link EditorFixedColors})</b>:
 *       테마 프리셋과 무관하게 <b>시각적 의미(성공/경고/위험/정보), AI/채널 식별자, 3D 좌표축(X/Y/Z) 및 비평 오버레이, 천체/하늘 물리 렌더링</b>의
 *       인지적 일관성을 보장하기 위해 고정된 불변(Immutable) 색상입니다.</li>
 * </ul>
 */
public final class EditorFixedColors {

    private EditorFixedColors() {}

    /**
     * 시맨틱 상태 및 피드백 색상 (성공, 경고, 위험/삭제, 정보, 아이콘 활성/비활성).
     */
    public static final class Semantic {
        private Semantic() {}

        public static final int SUCCESS = 0xFF059669;
        public static final int SUCCESS_HOVER = 0xFF10B981;
        public static final int SUCCESS_PRESSED = 0xFF047857;

        public static final int WARNING = 0xFFF59E0B;
        public static final int WARNING_TEXT = 0xFFFBBF24;
        public static final int WARNING_BG = 0xFF271F10;

        public static final int DANGER = 0xFFEF4444;
        public static final int DANGER_HOVER = 0xFFDC2626;
        public static final int DANGER_PRESSED = 0xFF991B1B;
        public static final int DANGER_TEXT = 0xFFFF7777;
        public static final int DANGER_BG = 0xFF381E1E;

        public static final int SUCCESS_BG = 0xFF1E261E;
        public static final int SUCCESS_BG_HOVER = 0xFF2A3A2A;
        public static final int SUCCESS_BG_PRESSED = 0xFF141A14;
        public static final int SUCCESS_TEXT_BRIGHT = 0xFF55FF55;

        public static final int INFO = 0xFF0284C7;
        public static final int INFO_HOVER = 0xFF0EA5E9;
        public static final int INFO_PRESSED = 0xFF0369A1;
        public static final int INFO_TEXT = 0xFF38BDF8;
        public static final int INFO_HEADING = 0xFF7FB0FF;

        public static final int MODULE_CORE = 0xFF3B82F6;
        public static final int MODULE_GUI = 0xFF06B6D4;
        public static final int MODULE_TERRAIN = 0xFF10B981;
        public static final int MODULE_3DIO = 0xFFF59E0B;
        public static final int MODULE_AI = 0xFFA855F7;

        public static final int GOLD_LABEL = 0xFFFFAA00;
        public static final int ICON_ACTIVE = 0xFFE5E7EB;
        public static final int ICON_DISABLED = 0xFF6B7280;
        public static final int ICON_WHITE = 0xFFFFFFFF;
        public static final int ICON_HOVER_TINT = 0xFFE0E0FF;
        public static final int ICON_IDLE_TINT = 0xFFCDD4E6;
        public static final int SYMBOL_IDLE_TINT = 0xFF90CAF9;
        public static final int FOCUS_INDICATOR_BAR = 0xFF93C5FD;
    }

    /**
     * 3D 월드 오버레이, 기즈모 축(X/Y/Z), AI 고스트 프리뷰, VLM 비평(Critique) 심각도 색상.
     */
    public static final class Overlay3D {
        private Overlay3D() {}

        public static final int AXIS_X_RED = 0xFFFF5555;
        public static final int AXIS_Y_GREEN = 0xFF55FF55;
        public static final int AXIS_Z_BLUE = 0xFF5555FF;

        public static final float CRITIQUE_LOW_R = 0.22f;
        public static final float CRITIQUE_LOW_G = 0.74f;
        public static final float CRITIQUE_LOW_B = 0.97f;

        public static final float CRITIQUE_MED_R = 0.96f;
        public static final float CRITIQUE_MED_G = 0.62f;
        public static final float CRITIQUE_MED_B = 0.04f;

        public static final float CRITIQUE_HIGH_R = 0.94f;
        public static final float CRITIQUE_HIGH_G = 0.27f;
        public static final float CRITIQUE_HIGH_B = 0.27f;
    }

    /**
     * 월드 시간 다이얼({@link TimeDialRenderer})의 물리적 하늘·태양·달·날씨 아이콘 시뮬레이션 고정 색상.
     */
    public static final class Sky {
        private Sky() {}

        public static final int RING_NIGHT_RGB = 0x0E1433;
        public static final int RING_DAY_RGB = 0x6FA8FF;
        public static final int RING_DUSK_RGB = 0xFF8A3D;
        public static final int RING_INNER_DISC = 0xFF16161C;
        public static final int RING_TICK_MARK = 0x88FFFFFF;
        public static final int MARK_HOVER_GLOW = 0x66FFFFFF;
        public static final int HORIZON_LINE = 0xFFFFE0B0;
        public static final int HANDLE_OUTER = 0xFF101014;
        public static final int HANDLE_RING = 0xFFFFFFFF;

        public static final int WEATHER_SUN_GOLD = 0xFFFFD84A;
        public static final int WEATHER_RAIN_BLUE = 0xFF6FA8FF;
        public static final int WEATHER_CLOUD_LIGHT = 0xFFC8CCD6;
        public static final int WEATHER_CLOUD_DARK = 0xFF7A7F8C;
        public static final int WEATHER_CLOCK_RING = 0xFFE8ECF5;
        public static final int WEATHER_DIM_OVERLAY = 0x55000000;
    }

    /**
     * 60fps 인터랙티브 캔버스·게이지·미니 다이어그램(Voxel Stage, Wireframe, Scrubber, Vector, HUD) 전용 시맨틱 색상.
     */
    public static final class Canvas {
        private Canvas() {}

        public static final int STAGE_DARK_BG = 0xFF0E1118;
        public static final int STAGE_DARK_BORDER = 0xFF242B3B;
        public static final int TRACK_BG = 0xFF1E2434;
        public static final int TRACK_BORDER = 0xFF334155;

        public static final int GAUGE_CYAN = 0xFF38BDF8;
        public static final int GAUGE_BLUE = 0xFF60A5FA;
        public static final int GAUGE_INDIGO = 0xFF818CF8;
        public static final int GAUGE_INDIGO_BG = 0xFF4338CA;
        public static final int GAUGE_GREEN = 0xFF4ADE80;
        public static final int GAUGE_GREEN_LIGHT = 0xFF86EFAC;
        public static final int GAUGE_GREEN_BG = 0xFF1E3A2F;
        public static final int GAUGE_YELLOW = 0xFFFACC15;
        public static final int GAUGE_AMBER = 0xFFFBBF24;
        public static final int GAUGE_PURPLE = 0xFFA855F7;
        public static final int GAUGE_ROSE = 0xFFFB7185;
        public static final int GAUGE_RED = 0xFFF87171;
        public static final int GAUGE_PINK = 0xFFF472B6;

        public static final int HUD_BACKDROP = 0xAA000000;
        public static final int HUD_TOAST_OK_BG = 0xFF1E3A1E;
        public static final int HUD_TOAST_OK_BORDER = 0xFF1A6B1A;
        public static final int HUD_TOAST_OK_TEXT = 0xFF88FF88;
        public static final int HUD_TOAST_ERR_BG = 0xFF3A1E1E;
        public static final int HUD_TOAST_ERR_BORDER = 0xFF8B0000;
        public static final int HUD_TOAST_ERR_TEXT = 0xFFFF8888;
    }

    /**
     * 3D 고스트 및 미리보기 고정 의미 색상 (§7). 테마와 무관하게 일정한 의미를 전달합니다.
     */
    public static final class Ghost {
        private Ghost() {}

        public static final int REMOVE_FILL = 0x59EF4444;
        public static final int REMOVE_PATTERN = 0xE0FF4D4D;
        public static final int SKIP_FILL = 0x66808896;
        public static final int SKIP_PATTERN = 0xE0CBD5E1;
        public static final int OVERWRITE_OUTLINE = 0xCCFBBF24;

        public static final int VERIFY_WRONG = 0xF2EF4444;
        public static final int VERIFY_MISSING = 0xD9F59E0B;
        public static final int VERIFY_CORRECT = 0x8022C55E;

        public static final int SCULPT_ADD = 0xB322C55E;
        public static final int SCULPT_REMOVE = 0xB3EF4444;

        public static float a(int argb) { return ((argb >>> 24) & 0xFF) / 255f; }
        public static float r(int argb) { return ((argb >>> 16) & 0xFF) / 255f; }
        public static float g(int argb) { return ((argb >>> 8) & 0xFF) / 255f; }
        public static float b(int argb) { return (argb & 0xFF) / 255f; }
    }
}
