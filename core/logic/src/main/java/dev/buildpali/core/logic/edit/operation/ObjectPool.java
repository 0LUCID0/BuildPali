package dev.buildpali.core.logic.edit.operation;
import java.util.Arrays;


import dev.buildpali.api.world.BlockPos3i;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * Object pool for frequently created objects to reduce GC pressure.
 * Thread-safe with bounded size.
 */
public class ObjectPool {

    private static final int MAX_POOL_SIZE = 100000;

    // Pool for position arrays
    private static final Deque<long[]> positionArrayPool = new ArrayDeque<>();
    private static final AtomicInteger positionArrayPoolSize = new AtomicInteger(0);
    private static final int POSITION_ARRAY_SIZE = 1024;

    // Pool for int arrays (for block IDs)
    private static final Deque<int[]> intArrayPool = new ArrayDeque<>();
    private static final AtomicInteger intArrayPoolSize = new AtomicInteger(0);
    private static final int INT_ARRAY_SIZE = 1024;

    // Statistics
    private static final AtomicInteger poolHits = new AtomicInteger(0);
    private static final AtomicInteger poolMisses = new AtomicInteger(0);

    /**
     * Get or create a position array.
     */
    public static long[] getPositionArray() {
        synchronized (positionArrayPool) {
            if (!positionArrayPool.isEmpty()) {
                positionArrayPoolSize.decrementAndGet();
                poolHits.incrementAndGet();
                return positionArrayPool.pop();
            }
        }
        poolMisses.incrementAndGet();
        return new long[POSITION_ARRAY_SIZE];
    }

    /**
     * Return a position array to the pool.
     */
    public static void returnPositionArray(long[] array) {
        if (array == null || array.length != POSITION_ARRAY_SIZE) return;

        synchronized (positionArrayPool) {
            if (positionArrayPoolSize.get() < MAX_POOL_SIZE) {
                // Clear the array before returning
                Arrays.fill(array, 0);
                positionArrayPool.push(array);
                positionArrayPoolSize.incrementAndGet();
            }
        }
    }

    /**
     * Get or create an int array.
     */
    public static int[] getIntArray() {
        synchronized (intArrayPool) {
            if (!intArrayPool.isEmpty()) {
                intArrayPoolSize.decrementAndGet();
                poolHits.incrementAndGet();
                return intArrayPool.pop();
            }
        }
        poolMisses.incrementAndGet();
        return new int[INT_ARRAY_SIZE];
    }

    /**
     * Return an int array to the pool.
     */
    public static void returnIntArray(int[] array) {
        if (array == null || array.length != INT_ARRAY_SIZE) return;

        synchronized (intArrayPool) {
            if (intArrayPoolSize.get() < MAX_POOL_SIZE) {
                Arrays.fill(array, 0);
                intArrayPool.push(array);
                intArrayPoolSize.incrementAndGet();
            }
        }
    }

    /**
     * Pack a BlockPos3i into a long for compact storage.
     * Uses 21 bits for X, 22 bits for Y, 21 bits for Z.
     * Supports coordinates from -1048576 to 1048575 (X/Z) and 0 to 4194303 (Y).
     */
    public static long packPosition(int x, int y, int z) {
        return ((long) (x & 0x1FFFFF) << 43) | ((long) (y & 0x3FFFFF) << 21) | (z & 0x1FFFFF);
    }

    /**
     * Unpack X coordinate from packed position.
     */
    public static int unpackX(long packed) {
        int x = (int) (packed >> 43) & 0x1FFFFF;
        // Sign extend if negative
        if ((x & 0x100000) != 0) {
            x |= 0xFFE00000;
        }
        return x;
    }

    /**
     * Unpack Y coordinate from packed position.
     */
    public static int unpackY(long packed) {
        return (int) (packed >> 21) & 0x3FFFFF;
    }

    /**
     * Unpack Z coordinate from packed position.
     */
    public static int unpackZ(long packed) {
        int z = (int) packed & 0x1FFFFF;
        // Sign extend if negative
        if ((z & 0x100000) != 0) {
            z |= 0xFFE00000;
        }
        return z;
    }

    /**
     * Convert packed position to BlockPos3i.
     */
    public static BlockPos3i unpackToBlockPos(long packed) {
        return BlockPos3i.of(unpackX(packed), unpackY(packed), unpackZ(packed));
    }

    /**
     * Clear all pools (for memory pressure situations).
     */
    public static void clearPools() {
        synchronized (positionArrayPool) {
            positionArrayPool.clear();
            positionArrayPoolSize.set(0);
        }
        synchronized (intArrayPool) {
            intArrayPool.clear();
            intArrayPoolSize.set(0);
        }
    }

    /**
     * Get pool statistics.
     */
    public static PoolStats getStats() {
        return new PoolStats(
            positionArrayPoolSize.get(),
            intArrayPoolSize.get(),
            poolHits.get(),
            poolMisses.get()
        );
    }

    /**
     * Reset statistics counters.
     */
    public static void resetStats() {
        poolHits.set(0);
        poolMisses.set(0);
    }

    public static class PoolStats {
        public final int positionArraysPooled;
        public final int intArraysPooled;
        public final int hits;
        public final int misses;

        public PoolStats(int positionArraysPooled, int intArraysPooled, int hits, int misses) {
            this.positionArraysPooled = positionArraysPooled;
            this.intArraysPooled = intArraysPooled;
            this.hits = hits;
            this.misses = misses;
        }

        public double getHitRate() {
            int total = hits + misses;
            return total > 0 ? (double) hits / total : 0;
        }

        @Override
        public String toString() {
            return String.format("PoolStats[posArrays=%d, intArrays=%d, hits=%d, misses=%d, hitRate=%.2f%%]",
                positionArraysPooled, intArraysPooled, hits, misses, getHitRate() * 100);
        }
    }
}

