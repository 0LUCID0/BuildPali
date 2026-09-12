package dev.buildpali.core.logic.expression;

/**
 * WorldEdit's //timeout for BuildPali: how long an expression-driven edit (generate, deform,
 * the script brush) may keep evaluating before it stops. The platform opens a budget around a
 * player's edit on the thread that runs it; the loops call {@link #check()}.
 */
public final class ExpressionBudget {

    /** The budget ran out; nothing of the edit is written. */
    public static final class TimeoutException extends RuntimeException {
        public final long millis;

        public TimeoutException(long millis) {
            super("the expression took longer than " + millis + " ms");
            this.millis = millis;
        }
    }

    /** {deadline in nanos, the budget in millis} for this thread, or null (no limit). */
    private static final ThreadLocal<long[]> DEADLINE = new ThreadLocal<long[]>();

    private ExpressionBudget() {}

    /** Starts a budget of {@code millis} on this thread (0 or less: no limit). */
    public static void begin(long millis) {
        if (millis <= 0) DEADLINE.remove();
        else DEADLINE.set(new long[]{System.nanoTime() + millis * 1_000_000L, millis});
    }

    public static void end() {
        DEADLINE.remove();
    }

    /** @throws TimeoutException once this thread's budget has run out */
    public static void check() {
        long[] d = DEADLINE.get();
        if (d != null && System.nanoTime() > d[0]) throw new TimeoutException(d[1]);
    }
}
