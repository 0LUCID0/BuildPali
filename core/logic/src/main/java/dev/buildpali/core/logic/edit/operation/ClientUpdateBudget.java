package dev.buildpali.core.logic.edit.operation;

/**
 * Single source of truth for per-tick client chunk/byte update caps and packet size estimation during large edits.
 */
public final class ClientUpdateBudget {

    /** Default ceiling: vanilla's own highest client chunk batch rate. */
    public static final int DEFAULT_CHUNKS_PER_TICK = 64;
    /** Rate never gone below while a client reports a slower one (the former fixed default). */
    public static final int FLOOR_CHUNKS_PER_TICK = 16;
    public static final int MIN_CHUNKS_PER_TICK = 1;
    public static final int MAX_CHUNKS_PER_TICK = 256;

    public static final int DEFAULT_BYTES_PER_TICK = 1_048_576;
    public static final int MIN_BYTES_PER_TICK = 16_384;
    public static final int MAX_BYTES_PER_TICK = 16_777_216;

    public static final int DEFAULT_LIGHT_WAIT_TICKS = 6;
    /**
     * A whole-chunk packet as sent (compressed): the benchmark's edits measured 5-15.5 KB, the most for mixed blocks. The
     * default byte cap holds exactly {@link #DEFAULT_CHUNKS_PER_TICK} of them, so it does not lower the chunk cap.
     */
    public static final long FULL_CHUNK_PACKET_BYTES = 16_384L;

    private ClientUpdateBudget() {}

    public static int clampChunks(int chunksPerTick) {
        if (chunksPerTick < MIN_CHUNKS_PER_TICK) return MIN_CHUNKS_PER_TICK;
        if (chunksPerTick > MAX_CHUNKS_PER_TICK) return MAX_CHUNKS_PER_TICK;
        return chunksPerTick;
    }

    public static int clampBytes(int bytesPerTick) {
        if (bytesPerTick < MIN_BYTES_PER_TICK) return MIN_BYTES_PER_TICK;
        if (bytesPerTick > MAX_BYTES_PER_TICK) return MAX_BYTES_PER_TICK;
        return bytesPerTick;
    }

    /**
     * Chunks to send this tick: the slowest watching client's reported batch rate (rounded up), kept between
     * {@link #FLOOR_CHUNKS_PER_TICK} and the configured ceiling. A NaN rate means no watching client was ever asked
     * for one (a chunk loader that bypasses vanilla batching sends without flow control itself), so the ceiling applies.
     */
    public static int effectiveChunks(int configuredMax, float slowestClientRate) {
        int max = clampChunks(configuredMax);
        int floor = Math.min(FLOOR_CHUNKS_PER_TICK, max);
        if (Float.isNaN(slowestClientRate)) return max;
        return Math.max(floor, Math.min(max, (int) Math.ceil(slowestClientRate)));
    }

    /** Byte cap scaled by the same share of the configured ceiling as {@link #effectiveChunks}. */
    public static int effectiveBytes(int configuredBytes, int configuredMaxChunks, int effectiveChunks) {
        long scaled = (long) clampBytes(configuredBytes) * effectiveChunks / clampChunks(configuredMaxChunks);
        return clampBytes((int) Math.min(Integer.MAX_VALUE, scaled));
    }

    /**
     * Estimates wire bytes (before compression) for one section delta or single-block packet.
     */
    public static long estimateSectionBytes(int changedCells, boolean fullSection) {
        if (!fullSection && changedCells <= 0) {
            return 0L;
        }
        if (!fullSection && changedCells == 1) {
            return 12L;
        }
        long entries = fullSection ? 4096L : changedCells;
        return 12L + entries * 3L;
    }
}
