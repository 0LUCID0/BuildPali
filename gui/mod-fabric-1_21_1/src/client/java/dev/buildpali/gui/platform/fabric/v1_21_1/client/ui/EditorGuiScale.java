package dev.buildpali.gui.platform.fabric.v1_21_1.client.ui;

import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.EditorState;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.util.Window;

/**
 * The GUI scale the editor lays out at, apart from the game's (as Axiom has its own). With the game's scale a big
 * one on a small window (854x480 at 2, 1280x720 at 3, 1920x1080 at 4) the editor had 427x240 or 480x270 to lay out
 * in: two docks left the 3D viewport a sliver, and panels and modals ran over. Auto takes the largest whole scale
 * that leaves the editor at least {@link #MIN_W}x{@link #MIN_H}, so every window gives it the same proportions; the
 * settings can fix a scale instead. Whole scales only: Minecraft's font blurs at fractional ones. And never 1 in a
 * language written with the unicode font (Korean, Japanese, Chinese): its glyphs are 16px drawn at 8, so at scale 1
 * they lose half their strokes and can't be read (the vanilla game keeps even scales for that font too). Auto also
 * takes only even scales there: at 3 the 16px glyphs are stretched 1.5 times and their strokes come out 1 or 2 pixels
 * (bench.text_lab: 78 runs of 1, 122 of 2 at scale 3; all 2 at scale 4). A scale fixed in the settings is kept as set.
 * <p>
 * It holds while the editor screen is open (MinecraftClientGuiScaleMixin swaps it in where the game sets its
 * scale); closing the editor gives the game its own back.
 */
public final class EditorGuiScale {

    public static final int MIN_W = 640, MIN_H = 360;
    public static final int DESKTOP_W = 960, DESKTOP_H = 540;

    private EditorGuiScale() {}

    /** The scale for this window: the setting (clamped to what the window allows), or auto (0). */
    public static int forWindow(Window window, boolean forceUnicodeFont) {
        int setting = EditorState.get().editorGuiScale;
        if (setting > 0) return window.calculateScaleFactor(setting, forceUnicodeFont);
        int max = window.calculateScaleFactor(0, forceUnicodeFont);   // the game's own auto: the largest that fits 320x240
        return auto(max, window.getFramebufferWidth(), window.getFramebufferHeight(), needsUnicodeGlyphs(forceUnicodeFont));
    }

    /**
     * Auto's pick for a framebuffer of {@code fbW}x{@code fbH} with the game's largest scale {@code max}:
     * on 1080p+ desktops keeps at least {@link #DESKTOP_W}x{@link #DESKTOP_H} logical space so panels don't look chunky,
     * and keeps at least scale 2 on smaller windows (when allowed by {@code max}) so TTF/Unicode strokes stay crisp.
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
        String lang = MinecraftClient.getInstance().getLanguageManager().getLanguage();
        return lang != null && (lang.startsWith("ko_") || lang.startsWith("ja_") || lang.startsWith("zh_") || lang.equals("lzh"));
    }

    /** Lays the screen out again at the scale that applies now (after the setting changed, or the editor opened/closed). */
    public static void apply() {
        MinecraftClient mc = MinecraftClient.getInstance();
        mc.send(mc::onResolutionChanged);   // not in the middle of a screen's init or a click: next on the client's queue
    }
}
