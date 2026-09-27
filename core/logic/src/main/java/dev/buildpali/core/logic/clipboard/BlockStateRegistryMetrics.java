package dev.buildpali.core.logic.clipboard;

import it.unimi.dsi.fastutil.ints.Int2ObjectMap;
import it.unimi.dsi.fastutil.objects.Object2IntMap;

/**
 * Calculates estimated memory usage and diagnostics for BlockStateRegistry collections.
 */
public final class BlockStateRegistryMetrics {

    private BlockStateRegistryMetrics() {}

    /**
     * Estimates memory usage of registry fastutil maps in bytes.
     */
    public static long estimateMemoryUsage(Object2IntMap<?> stateToId, Int2ObjectMap<?> idToState) {
        // Object overhead
        long overhead = 48;
        // Object2IntOpenHashMap: ~56 bytes + 4 bytes per entry (int value) + object refs
        long forwardMap = 56 + (long) stateToId.size() * 40;
        // Int2ObjectOpenHashMap: ~56 bytes + 4 bytes per key + object refs
        long reverseMap = 56 + (long) idToState.size() * 40;

        return overhead + forwardMap + reverseMap;
    }
}
