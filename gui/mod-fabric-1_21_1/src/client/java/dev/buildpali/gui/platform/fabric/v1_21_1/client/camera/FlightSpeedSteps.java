package dev.buildpali.gui.platform.fabric.v1_21_1.client.camera;

import java.util.Locale;

/**
 * The values one mouse-wheel notch moves the editor camera's flight speed between.
 *
 * <p>Multiplying by a factor (the old {@code x1.2}) never lands on round values: 0.9 went to 1.08, shown as
 * {@code 1.1}, so 1.0 could not be reached again. Stepping along this list always passes 1.0 and shows exactly the
 * value in use. A speed between two steps (set by a command or another mod) moves to the next step in the scroll
 * direction.</p>
 */
public final class FlightSpeedSteps {

    static final float[] STEPS = {
        0.05f, 0.1f, 0.2f, 0.3f, 0.4f, 0.5f, 0.6f, 0.7f, 0.8f, 0.9f,
        1.0f, 1.2f, 1.4f, 1.6f, 1.8f, 2.0f, 2.5f, 3.0f, 3.5f, 4.0f,
        5.0f, 6.0f, 7.0f, 8.0f, 10.0f, 12.0f, 14.0f, 16.0f, 18.0f, 20.0f
    };

    /** Speeds this close count as equal (float noise from earlier multiplying or syncing). */
    private static final float EPS = 1e-3f;

    private FlightSpeedSteps() {}

    /** The next step above ({@code up}) or below {@code current}; the end step when already at or past it. */
    public static float next(float current, boolean up) {
        if (up) {
            for (float s : STEPS) if (s > current + EPS) return s;
            return STEPS[STEPS.length - 1];
        }
        for (int i = STEPS.length - 1; i >= 0; i--) if (STEPS[i] < current - EPS) return STEPS[i];
        return STEPS[0];
    }

    /** {@code 0.05}, {@code 0.9}, {@code 1}, {@code 2.5}: the value without trailing zeros. */
    public static String format(float speed) {
        String s = String.format(Locale.ROOT, "%.2f", speed);
        s = s.replaceAll("0+$", "");
        return s.endsWith(".") ? s.substring(0, s.length() - 1) : s;
    }
}
