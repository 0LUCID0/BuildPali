package dev.buildpali.api.history;

import java.util.concurrent.atomic.AtomicLong;

/**
 * Hands out the edit ID a change set keeps from the start of its job, so results and undo can name one edit.
 *
 * <p>IDs are unique within a run and, because they start with the run's start time, across runs too.
 */
public final class EditIds {

    private static final String RUN = Long.toString(System.currentTimeMillis(), 36);
    private static final AtomicLong NEXT = new AtomicLong();

    private EditIds() {}

    /** A new edit ID, such as {@code e-mabc12-7}. */
    public static String next() {
        return "e-" + RUN + "-" + Long.toString(NEXT.incrementAndGet(), 36);
    }
}
