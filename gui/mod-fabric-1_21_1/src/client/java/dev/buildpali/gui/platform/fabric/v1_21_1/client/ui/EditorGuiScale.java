package dev.buildpali.gui.platform.fabric.v1_21_1.client.ui;

import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.EditorState;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.util.Window;

/**
 * The GUI scale the editor lays out at, apart from the game's (as Axiom has its own). With the game's scale a big
 * one on a small window (854x480 at 2, 1280x720 at 3, 1920x1080 at 4) the editor had 427x240 or 480x270 to lay out
 * in: two docks left the 3D viewport a sliver, and panels and modals ran over. Auto takes the largest whole scale
 * that leaves the editor at least {@link #MIN_W}x{@link #MIN_H}, so every window gives it the same proportions; the
 * settings can fix a scale instead. Whole scales only: Minecraft's font blurs at fractional ones.
 * <p>
 * It holds while the editor screen is open (MinecraftClientGuiScaleMixin swaps it in where the game sets its
 * scale); closing the editor gives the game its own back.
 */
public final class EditorGuiScale {

    public static final int MIN_W = 640, MIN_H = 360;

    private EditorGuiScale() {}

    /** The scale for this window: the setting (clamped to what the window allows), or auto (0). */
    public static int forWindow(Window window, boolean forceUnicodeFont) {
        int setting = EditorState.get().editorGuiScale;
        if (setting > 0) return window.calculateScaleFactor(setting, forceUnicodeFont);
        int max = window.calculateScaleFactor(0, forceUnicodeFont);   // the game's own auto: the largest that fits 320x240
        for (int s = max; s > 1; s--) {
            if (window.getFramebufferWidth() / s >= MIN_W && window.getFramebufferHeight() / s >= MIN_H) return s;
        }
        return 1;
    }

    /** Lays the screen out again at the scale that applies now (after the setting changed, or the editor opened/closed). */
    public static void apply() {
        MinecraftClient mc = MinecraftClient.getInstance();
        mc.send(mc::onResolutionChanged);   // not in the middle of a screen's init or a click: next on the client's queue
    }
}
