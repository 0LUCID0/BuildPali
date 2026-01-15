package dev.buildpali.core.platform.fabric.v1_21_1.util;

import java.util.concurrent.atomic.AtomicInteger;

/**
 * Global block update suppression controller.
 * Used by BuildPali to prevent physics updates during multi-tick block placements.
 */
public final class BlockUpdateSuppressor {

    private static final AtomicInteger suppressionCount = new AtomicInteger(0);

    private BlockUpdateSuppressor() {
        // Utility class
    }

    public static void startSuppression() {
        suppressionCount.incrementAndGet();
    }

    public static void endSuppression() {
        int count = suppressionCount.decrementAndGet();
        if (count < 0) {
            suppressionCount.set(0);
        }
    }

    public static boolean isSuppressionActive() {
        return suppressionCount.get() > 0;
    }

    public static void clearAllSuppressions() {
        suppressionCount.set(0);
    }
}

