package dev.buildpali.gui.platform.fabric.v1_21_1.client.input;

/**
 * While the editor harness runs, the game takes only the input the harness sends: the real mouse (moving, pressing,
 * scrolling over the window), the real keyboard (keys, typed text) and the keyboard's state (a key held) are left out,
 * so someone using the computer during a run does not move its cursor, press its buttons or hold its keys.
 */
public final class InputGate {

    /** The harness is running (set once at its start). */
    public static volatile boolean harness;

    /** The window can be created before the harness registers its event handlers. */
    public static boolean harnessRequested() {
        return Boolean.getBoolean("buildpali.editorTest");
    }

    /** Even a synthetic click can close a screen. Keep lock state changes local throughout the run. */
    public static boolean blocksCursorChanges() {
        return harness;
    }

    /** Depth of the harness's own sends in progress (on the render thread). */
    private static int injecting;

    private InputGate() {}

    /** Runs {@code send} as the harness's input (let through while the real input is left out). */
    public static void inject(Runnable send) {
        injecting++;
        try {
            send.run();
        } finally {
            injecting--;
        }
    }

    /** Real events left out, harness events let through (for the harness's failure lines). */
    public static int blocked, passed;

    /** Whether a real input event is to be left out now. */
    public static boolean blocksReal() {
        boolean b = harness && injecting == 0;
        if (b) blocked++;
        else if (harness) passed++;
        return b;
    }
}
