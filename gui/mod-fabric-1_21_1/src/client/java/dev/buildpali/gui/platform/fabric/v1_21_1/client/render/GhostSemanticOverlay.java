package dev.buildpali.gui.platform.fabric.v1_21_1.client.render;

import net.minecraft.util.math.BlockPos;

import java.util.concurrent.atomic.AtomicLong;
import java.util.function.Predicate;

/**
 * Coordinates semantic ghost states that depend on external protection or permission systems
 * (for example Common Protection API claims). Kept decoupled so protection listeners can attach
 * without modifying the 3D ghost renderers.
 */
public final class GhostSemanticOverlay {

    private static volatile Predicate<BlockPos> protectedSkipPredicate;
    private static final AtomicLong REVISION = new AtomicLong(1L);

    private GhostSemanticOverlay() {}

    /** Registers (or clears with {@code null}) a world-space predicate for blocks skipped by land protection. */
    public static void setProtectedSkipPredicate(Predicate<BlockPos> predicate) {
        protectedSkipPredicate = predicate;
        REVISION.incrementAndGet();
    }

    public static boolean hasProtectedSkipPredicate() {
        return protectedSkipPredicate != null;
    }

    public static boolean isProtectedSkipped(BlockPos worldPos) {
        Predicate<BlockPos> p = protectedSkipPredicate;
        return p != null && worldPos != null && p.test(worldPos);
    }

    public static long revision() {
        return REVISION.get();
    }
}
