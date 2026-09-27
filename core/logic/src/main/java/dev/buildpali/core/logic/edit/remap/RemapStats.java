package dev.buildpali.core.logic.edit.remap;

import java.util.Collections;
import java.util.HashSet;
import java.util.Set;

/**
 * Statistics from a remap operation.
 */
public final class RemapStats {
    int totalProcessed;
    int remappedCount;
    int skippedNoMatch;
    int skippedTargetNotFound;
    int skippedPropertyMismatch;
    int skippedExcluded;
    final Set<String> uniqueRemappings = new HashSet<>();
    final Set<String> failedTargets = new HashSet<>();

    public int getTotalProcessed() { return totalProcessed; }
    public int getRemappedCount() { return remappedCount; }
    public int getSkippedNoMatch() { return skippedNoMatch; }
    public int getSkippedTargetNotFound() { return skippedTargetNotFound; }
    public int getSkippedPropertyMismatch() { return skippedPropertyMismatch; }
    public int getSkippedExcluded() { return skippedExcluded; }
    public Set<String> getUniqueRemappings() { return Collections.unmodifiableSet(uniqueRemappings); }
    public Set<String> getFailedTargets() { return Collections.unmodifiableSet(failedTargets); }

    void recordSuccess(String from, String to) {
        totalProcessed++;
        remappedCount++;
        uniqueRemappings.add(from + " → " + to);
    }

    void recordSkip(SkipReason reason, String targetId) {
        totalProcessed++;
        switch (reason) {
            case NO_MATCH: skippedNoMatch++; break;
            case TARGET_NOT_FOUND:
                skippedTargetNotFound++;
                if (targetId != null) failedTargets.add(targetId);
                break;
            case PROPERTY_MISMATCH: skippedPropertyMismatch++; break;
            case EXCLUDED: skippedExcluded++; break;
        }
    }

    @Override
    public String toString() {
        return String.format(
            "RemapStats[total=%d, remapped=%d, noMatch=%d, notFound=%d, propMismatch=%d, excluded=%d]",
            totalProcessed, remappedCount, skippedNoMatch, skippedTargetNotFound,
            skippedPropertyMismatch, skippedExcluded
        );
    }
}
