package dev.buildpali.core.logic.protection;

import java.util.concurrent.atomic.AtomicLong;

/**
 * Stateful per-edit guard wrapping a {@link LandProtectionChecker} and counting skipped protected blocks.
 */
public final class LandProtectionGuard {

    public static final LandProtectionGuard ALLOW_ALL = new LandProtectionGuard(LandProtectionChecker.ALLOW_ALL);

    private final LandProtectionChecker checker;
    private final AtomicLong skipped = new AtomicLong(0L);

    public LandProtectionGuard(LandProtectionChecker checker) {
        this.checker = checker != null ? checker : LandProtectionChecker.ALLOW_ALL;
    }

    public boolean isActive() {
        return checker.isActive();
    }

    public boolean mayProtectBox(int minX, int minY, int minZ, int maxX, int maxY, int maxZ) {
        return checker.isActive() && checker.mayProtectBox(minX, minY, minZ, maxX, maxY, maxZ);
    }

    public boolean canModifyAndCount(int x, int y, int z) {
        if (!checker.isActive()) {
            return true;
        }
        if (checker.canModify(x, y, z)) {
            return true;
        }
        skipped.incrementAndGet();
        return false;
    }

    public long skippedCount() {
        return skipped.get();
    }
}
