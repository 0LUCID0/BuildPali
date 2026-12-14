package dev.buildpali.core.logic.edit.operation;

/**
 * Single source of truth for per-tick client chunk/byte update caps and packet size estimation during large edits.
 */
public final class ClientUpdateBudget {

    public static final int DEFAULT_CHUNKS_PER_TICK = 16;
    public static final int MIN_CHUNKS_PER_TICK = 1;
    public static final int MAX_CHUNKS_PER_TICK = 256;

    public static final int DEFAULT_BYTES_PER_TICK = 262_144;
    public static final int MIN_BYTES_PER_TICK = 16_384;
    public static final int MAX_BYTES_PER_TICK = 16_777_216;

    public static final int DEFAULT_LIGHT_WAIT_TICKS = 6;
    public static final long FULL_CHUNK_PACKET_BYTES = 18_432L;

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
