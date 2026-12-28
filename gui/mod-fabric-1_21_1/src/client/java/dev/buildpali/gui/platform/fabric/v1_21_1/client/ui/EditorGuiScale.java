package dev.buildpali.gui.platform.fabric.v1_21_1.client.ui;

import dev.buildpali.gui.platform.fabric.v1_21_1.client.imgui.ImGuiLayoutState;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.BuildPaliEditorScreen;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.EditorState;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.util.Window;

/**
 * The GUI scale the editor lays out at, independent of Minecraft's integer GUI scale.
 *
 * <p>When the modern TrueType font (bundled SUIT or user TTF/OTF) is active, the editor supports
 * fractional scales in {@code 0.25x} increments ({@code 1.00x .. 4.00x}) passed directly to
 * {@link Window#setScaleFactor(double)}, with {@link UserFontManager} rasterizing glyphs at the
 * matching fractional {@code oversample}. Auto keeps controls the size desktop tools use (an 18 unit button is
 * 27 pixels at {@code 1.5x}) and gives what a bigger window has over to the viewport, see {@link #autoFractional}.</p>
 *
 * <p>When the legacy vanilla bitmap font is selected ({@code editorModernFont == false}), scales
 * fall back to integers (and even integers for CJK/unicode bitmap glyphs) so vanilla bitmap strokes
 * never blur or drop pixels.</p>
 */
public final class EditorGuiScale {

    public static final int MIN_W = 640, MIN_H = 360;
    public static final int DESKTOP_W = 960, DESKTOP_H = 540;
    public static final int FLOOR_W = 320, FLOOR_H = 240;
    /** The workspace auto aims for on a big screen: both docks open and most of the width left for the viewport. */
    public static final int ROOMY_W = 1280, ROOMY_H = 720;
    /** The scale auto does not go below while the window still holds {@link #MIN_W} x {@link #MIN_H}: text stays readable. */
    public static final double READABLE_SCALE = 1.5;

    public static final double STEP = 0.05;
    public static final double MIN_SCALE = 1.0;
    public static final double AUTO_MIN_SCALE = 1.0;
    public static final double MAX_SCALE = 4.0;

    private EditorGuiScale() {}

    /** Snaps a positive scale to {@code 0.05} increments within {@code [1.0, 4.0]}; {@code <= 0} means Auto ({@code 0.0}). */
    public static double quantize(double value) {
        if (value <= 0.0 || !Double.isFinite(value)) return 0.0;
        double clamped = Math.max(MIN_SCALE, Math.min(MAX_SCALE, value));
        return Math.round(clamped / STEP) * STEP;
    }

    /** Formats a scale factor cleanly for UI labels (e.g. {@code 0.75x}, {@code 1.25x}, {@code 1.5x}, {@code 2x}). */
    public static String formatScale(double scale) {
        double q = quantize(scale);
        if (q <= 0.0) return "Auto";
        if (Math.abs(q - Math.rint(q)) < 1e-6) return ((int) Math.rint(q)) + "x";
        if (Math.abs(q * 10.0 - Math.rint(q * 10.0)) < 1e-6) return String.format(java.util.Locale.ROOT, "%.1fx", q);
        return String.format(java.util.Locale.ROOT, "%.2fx", q);
    }

    /** The scale for this window: the user's setting (clamped to what the window allows), or auto (0). */
    public static double forWindow(Window window, boolean forceUnicodeFont) {
        EditorState st = EditorState.get();
        double setting = st != null ? st.editorGuiScale : 0.0;
        boolean modernFont = st == null || st.editorModernFont;
        return resolve(setting, window.getFramebufferWidth(), window.getFramebufferHeight(),
                modernFont, needsUnicodeGlyphs(forceUnicodeFont));
    }

    /**
     * Pure scale resolver for a framebuffer of {@code fbW}x{@code fbH}.
     * Separated from {@link Window} so unit tests can verify every resolution/font combination deterministically.
     */
    public static double resolve(double setting, int fbW, int fbH, boolean modernFont, boolean unicode) {
        int safeW = Math.max(FLOOR_W, fbW);
        int safeH = Math.max(FLOOR_H, fbH);
        double max = maxAllowed(safeW, safeH, modernFont, unicode);

        if (setting > 0.0) {
            if (!modernFont) {
                int req = Math.max(1, (int) Math.round(setting));
                int intMax = Math.max(1, (int) Math.floor(max));
                int clamped = Math.min(intMax, req);
                if (unicode && clamped > 1 && clamped % 2 == 1) {
                    clamped = Math.max(2, clamped - 1);
                }
                return clamped;
            }
            return Math.min(max, quantize(setting));
        }

        if (!modernFont) {
            return auto((int) Math.floor(max), safeW, safeH, unicode);
        }
        return autoFractional(max, safeW, safeH);
    }

    /** Largest scale that still leaves at least {@link #FLOOR_W}x{@link #FLOOR_H} logical pixels. */
    public static double maxAllowed(int fbW, int fbH, boolean modernFont, boolean unicode) {
        double rawMax = Math.min(fbW / (double) FLOOR_W, fbH / (double) FLOOR_H);
        if (!modernFont) {
            int intMax = Math.max(1, Math.min((int) MAX_SCALE, (int) Math.floor(rawMax)));
            if (unicode && intMax > 1 && intMax % 2 == 1) {
                intMax--;
            }
            return Math.max(1, intMax);
        }
        double q = Math.floor(rawMax / STEP) * STEP;
        return Math.max(MIN_SCALE, Math.min(MAX_SCALE, q));
    }

    /**
     * Auto's pick. A big screen gets the scale nearest to a {@link #ROOMY_W} x {@link #ROOMY_H} workspace, in half steps,
     * and never less than {@link #READABLE_SCALE} (1080p 1.5x, 1440p 2x, 4K 3x). A small window gets less only when it
     * would otherwise hold less than {@link #MIN_W} x {@link #MIN_H}, or have room for one dock only where it could have
     * two (854x480 1.15x).
     */
    public static double autoFractional(double max, int fbW, int fbH) {
        double roomy = Math.min(fbW / (double) ROOMY_W, fbH / (double) ROOMY_H);
        double want = Math.max(READABLE_SCALE, Math.rint(roomy * 2.0) / 2.0);
        int leastW = fbW >= ImGuiLayoutState.SINGLE_DOCK_THRESHOLD_W ? ImGuiLayoutState.SINGLE_DOCK_THRESHOLD_W : MIN_W;
        double holds = Math.floor(Math.min(fbW / (double) leastW, fbH / (double) MIN_H) / STEP + 1e-6) * STEP;
        return Math.max(AUTO_MIN_SCALE, Math.min(Math.min(want, holds), max));
    }

    /**
     * Legacy integer auto pick (used when {@code editorModernFont == false} so vanilla bitmap glyphs stay crisp).
     */
    public static int auto(int max, int fbW, int fbH, boolean unicode) {
        int least = Math.min(max, 2);
        int minW = (fbW >= 1920 && fbH >= 1080) ? DESKTOP_W : MIN_W;
        int minH = (fbW >= 1920 && fbH >= 1080) ? DESKTOP_H : MIN_H;
        for (int s = max; s > least; s--) {
            if (unicode && s % 2 == 1) continue;
            if (fbW / s >= minW && fbH / s >= minH) return s;
        }
        return least;
    }

    /** Whether text is drawn with the unicode font: forced, or a language written in it. */
    static boolean needsUnicodeGlyphs(boolean forceUnicodeFont) {
        if (forceUnicodeFont) return true;
        MinecraftClient mc = MinecraftClient.getInstance();
        if (mc == null || mc.getLanguageManager() == null) return false;
        String lang = mc.getLanguageManager().getLanguage();
        return lang != null && (lang.startsWith("ko_") || lang.startsWith("ja_") || lang.startsWith("zh_") || lang.equals("lzh"));
    }

    /**
     * Applies {@link #forWindow} directly to {@link Window#setScaleFactor(double)} without calling
     * {@code mc.onResolutionChanged()}, avoiding main framebuffer teardown and 1-frame scale flicker.
     */
    public static double applyEditorScaleNow(MinecraftClient mc) {
        if (mc == null || mc.getWindow() == null) return MIN_SCALE;
        Window win = mc.getWindow();
        double target = forWindow(win, false);
        if (Math.abs(win.getScaleFactor() - target) > 1e-4) {
            win.setScaleFactor(target);
        }
        return target;
    }

    /** Restores Minecraft's configured GUI scale immediately without rebuilding the main framebuffer. */
    public static void restoreGameScaleNow(MinecraftClient mc) {
        if (mc == null || mc.getWindow() == null || mc.options == null) return;
        Window win = mc.getWindow();
        double gameScale = win.calculateScaleFactor(mc.options.getGuiScale().getValue(), mc.forcesUnicodeFont());
        if (Math.abs(win.getScaleFactor() - gameScale) > 1e-4) {
            win.setScaleFactor(gameScale);
        }
    }

    private static void applyNow() {
        MinecraftClient mc = MinecraftClient.getInstance();
        if (mc == null || mc.getWindow() == null) return;
        Window win = mc.getWindow();
        if (mc.currentScreen instanceof BuildPaliEditorScreen) {
            applyEditorScaleNow(mc);
        } else {
            restoreGameScaleNow(mc);
        }
        if (mc.currentScreen != null) {
            mc.currentScreen.resize(mc, win.getScaledWidth(), win.getScaledHeight());
        }
    }

    /** Lays the screen out again at the scale that applies now (after the setting changed, or the editor opened/closed). */
    public static void apply() {
        MinecraftClient mc = MinecraftClient.getInstance();
        if (mc == null) return;
        if (mc.isOnThread()) {
            applyNow();
        } else {
            mc.execute(EditorGuiScale::applyNow);
        }
    }
}
