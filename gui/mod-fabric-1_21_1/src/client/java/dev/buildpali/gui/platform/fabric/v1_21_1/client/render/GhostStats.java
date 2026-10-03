package dev.buildpali.gui.platform.fabric.v1_21_1.client.render;

/**
 * What the viewport's ghosts cost on the render thread: the CPU time each frame spends drawing them, for the harness's
 * ghost bench.
 */
public final class GhostStats {

    private static long texturedNanos;
    private static int texturedFrames;

    private GhostStats() {
    }

    static void textured(long nanos) {
        texturedNanos += nanos;
        texturedFrames++;
    }

    public static void reset() {
        texturedNanos = 0;
        texturedFrames = 0;
    }

    /** The ghosts' mean time a frame, in microseconds (0 if none drawn). */
    public static double texturedMicros() {
        return texturedFrames == 0 ? 0 : texturedNanos / 1000.0 / texturedFrames;
    }

    public static int frames() {
        return texturedFrames;
    }
}
