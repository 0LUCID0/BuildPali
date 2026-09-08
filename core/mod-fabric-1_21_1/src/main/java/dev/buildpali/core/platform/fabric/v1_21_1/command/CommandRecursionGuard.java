package dev.buildpali.core.platform.fabric.v1_21_1.command;

/**
 * Thread-local recursion guard to prevent infinite command/alias/macro execution loops.
 */
public final class CommandRecursionGuard {
    private CommandRecursionGuard() {}

    public static final int MAX_DEPTH = 5;
    private static final ThreadLocal<Integer> DEPTH = ThreadLocal.withInitial(() -> 0);

    /**
     * Checks if current execution is within depth limit and increments counter.
     * @return true if execution can proceed, false if recursion limit exceeded.
     */
    public static boolean checkAndPush() {
        int current = DEPTH.get();
        if (current >= MAX_DEPTH) {
            return false;
        }
        DEPTH.set(current + 1);
        return true;
    }

    /**
     * Decrements the recursion counter, cleaning up ThreadLocal on bottom.
     */
    public static void pop() {
        int current = DEPTH.get();
        if (current <= 1) {
            DEPTH.remove();
        } else {
            DEPTH.set(current - 1);
        }
    }

    /**
     * Returns current recursion depth.
     */
    public static int getDepth() {
        return DEPTH.get();
    }
}
