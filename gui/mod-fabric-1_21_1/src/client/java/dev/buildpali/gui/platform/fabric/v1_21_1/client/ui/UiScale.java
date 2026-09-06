package dev.buildpali.gui.platform.fabric.v1_21_1.client.ui;

/**
 * 🔎 Axiom 스타일 UI 스케일 팩터 (UiScale)
 *
 * <p>Axiom의 {@code getUiScale() = globalScale × contentScale} 공식을 owo 환경에 이식한 것.</p>
 * <ul>
 *   <li><b>contentScale</b> (OS DPI): Axiom은 ImGui가 raw 프레임버퍼에 그리므로 직접 곱해야 하지만,
 *       owo/Minecraft는 프레임워크가 이미 <b>GUI Scale</b>로 좌표를 스케일링한다.
 *       즉 {@code Screen.width/height}가 이미 contentScale이 반영된 논리 픽셀이므로 여기서 다시 곱하지 않는다.</li>
 *   <li><b>userScale</b> (globalScale): 사용자가 조절하는 추가 배율. 패널/헤더 폭 등 에디터 크롬 크기를 조정한다.</li>
 * </ul>
 *
 * <p>세션 범위의 정적 홀더. (영구 저장은 후속 과제)</p>
 */
public final class UiScale {

    public static final float MIN = 0.5f;
    public static final float MAX = 2.0f;
    public static final float DEFAULT = 1.0f;

    private static float userScale = DEFAULT;

    private UiScale() {}

    /** 사용자 배율(0.5~2.0). Axiom의 globalScale에 대응. */
    public static float user() {
        return userScale;
    }

    public static void setUser(float value) {
        userScale = Math.max(MIN, Math.min(MAX, value));
    }

    /**
     * 유효 배율. 현재는 userScale과 동일하다.
     * (contentScale은 Minecraft GUI Scale이 이미 처리하므로 곱하지 않는다.)
     */
    public static float effective() {
        return userScale;
    }

    /** 주어진 기준 픽셀 값에 유효 배율을 적용해 반올림한 값. */
    public static int scale(int basePixels) {
        return Math.round(basePixels * effective());
    }
}
