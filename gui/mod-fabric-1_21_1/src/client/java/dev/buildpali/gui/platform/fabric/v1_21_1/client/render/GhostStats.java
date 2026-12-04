package dev.buildpali.gui.platform.fabric.v1_21_1.client.render;

/**
 * What the viewport's ghosts cost on the render thread: the CPU time each frame spends drawing them, for the harness's
 * ghost bench.
 */
public final class GhostStats {

    private static long texturedNanos;
    private static int texturedFrames;

    private static volatile boolean simplifiedActive;
    private static volatile int simplifiedBlocks;
    private static volatile int simplifiedThreshold;
    private static boolean frameSawSimplified;
    private static int frameMaxBlocks;
    private static int frameThreshold;

    private GhostStats() {
    }

    static void textured(long nanos) {
        texturedNanos += nanos;
        texturedFrames++;
    }

    static void beginFrame() {
        frameSawSimplified = false;
        frameMaxBlocks = 0;
        frameThreshold = 0;
    }

    static void markSimplified(int blocks, int threshold) {
        frameSawSimplified = true;
        if (blocks >= frameMaxBlocks) {
            frameMaxBlocks = blocks;
            frameThreshold = threshold;
        }
    }

    static void endFrame() {
        simplifiedActive = frameSawSimplified;
        simplifiedBlocks = frameMaxBlocks;
        simplifiedThreshold = frameThreshold;
    }

    public static boolean isSimplifiedActive() {
        return simplifiedActive;
    }

    public static int simplifiedBlocks() {
        return simplifiedBlocks;
    }

    public static int simplifiedThreshold() {
        return simplifiedThreshold;
    }

    public static void reset() {
        texturedNanos = 0;
        texturedFrames = 0;
        simplifiedActive = false;
        simplifiedBlocks = 0;
        simplifiedThreshold = 0;
    }

    /** The ghosts' mean time a frame, in microseconds (0 if none drawn). */
    public static double texturedMicros() {
        return texturedFrames == 0 ? 0 : texturedNanos / 1000.0 / texturedFrames;
    }

    public static int frames() {
        return texturedFrames;
    }
}
