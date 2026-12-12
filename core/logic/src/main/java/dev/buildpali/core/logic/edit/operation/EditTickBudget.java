package dev.buildpali.core.logic.edit.operation;

/**
 * Owns the default and the bounds of the server-thread time per tick that edits may use, so config, queue and GUI agree.
 *
 * <p>Every place that needs the edit tick budget without a configured value (config defaults, the queue's initial
 * value, fallbacks when no config is loaded, the GUI's reset) reads {@link #DEFAULT_MS}; every setter clamps with
 * {@link #clamp(int)}.
 */
public final class EditTickBudget {

    /** Budget used until a config says otherwise, in milliseconds. */
    public static final int DEFAULT_MS = 40;
    /** Smallest budget a config may set, in milliseconds. */
    public static final int MIN_MS = 5;
    /** Largest budget a config may set (90% of a 50 ms tick, leaving room for the server's own work), in milliseconds. */
    public static final int MAX_MS = 45;

    private EditTickBudget() {
    }

    /** The given budget kept within {@link #MIN_MS} and {@link #MAX_MS}. */
    public static int clamp(int ms) {
        return Math.max(MIN_MS, Math.min(MAX_MS, ms));
    }
}
