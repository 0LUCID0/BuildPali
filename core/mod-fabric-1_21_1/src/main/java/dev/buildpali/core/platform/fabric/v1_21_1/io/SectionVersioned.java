package dev.buildpali.core.platform.fabric.v1_21_1.io;

import java.util.concurrent.atomic.AtomicLong;

/**
 * Exposes a monotonic per-section mutation version on {@code ChunkSection} so off-thread section builds can detect
 * concurrent world changes before swapping.
 */
public interface SectionVersioned {

    AtomicLong INITIAL_VERSIONS = new AtomicLong(1L);

    static long nextInitialVersion() {
        return INITIAL_VERSIONS.getAndIncrement();
    }

    long buildpali$getSectionVersion();

    void buildpali$bumpSectionVersion();

    /**
     * Checks whether a live section still matches the identity and mutation version captured when off-thread reads ran.
     */
    static boolean versionMatches(Object expectedRef, long expectedVersion, Object liveRef, long liveVersion) {
        if (expectedVersion < 0L) {
            return true;
        }
        return expectedRef == liveRef && expectedVersion == liveVersion;
    }
}
