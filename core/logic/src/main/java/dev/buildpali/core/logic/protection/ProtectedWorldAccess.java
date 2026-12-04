package dev.buildpali.core.logic.protection;

/**
 * Optional mixin interface implemented by {@link dev.buildpali.api.io.WorldAccess} wrappers that enforce
 * per-block land protection clipping while keeping skipped blocks out of undo history.
 */
public interface ProtectedWorldAccess {

    boolean isProtectionActive();

    boolean canWriteBlock(int x, int y, int z);

    long getProtectionSkippedCount();
}
