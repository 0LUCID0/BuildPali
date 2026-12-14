package dev.buildpali.core.logic.edit.operation;

import dev.buildpali.api.world.Block;

/**
 * A world that takes blocks by the run instead of one call per block: FastAsyncWorldEdit's way, the blocks going
 * straight into their chunk sections (the platform's world access with fast edits on). A batch of an edit, and an undo
 * or redo, hand their blocks over this way; the per-block {@code getBlock}/{@code setBlock} pair — a block object read,
 * a state looked up, a history entry made of three objects — was most of an edit's time.
 */
public interface BulkBlockWriter {

    /** Whether writes go by the run now (fast edits on for this edit's player). */
    boolean writesInBulk();

    /**
     * Writes {@code palette[ids[i]]} at {@code positions[i]} (PackedPos) for {@code i} in {@code [from, to)}. Each block
     * that changed goes to {@code changes} with what was there before (null: no one keeps them). On the server thread the
     * blocks are in the world when this returns; off it they are queued, and {@code WorldAccess.flush()} waits for them.
     *
     * @return how many of the blocks were handled (written, or already so)
     */
    int writeBulk(long[] positions, int[] ids, Block[] palette, int from, int to, ChangeSink changes);

    /**
     * Fills an axis-aligned single-block box ({@code [minX..maxX] x [minY..maxY] x [minZ..maxZ]}), sending every
     * changed cell to {@code changes} (null: no history). Returns {@code -1} when not supported so callers can fall back
     * to packed arrays via {@link #writeBulk}.
     */
    default int fillBoxBulk(int minX, int minY, int minZ, int maxX, int maxY, int maxZ, Block block, ChangeSink changes) {
        return -1;
    }

    /**
     * Whether the chunks covered by {@code [minX..maxX] x [minZ..maxZ]} are loaded, triggering background loads for
     * missing ones.
     */
    default boolean chunksLoadedBox(int minX, int minZ, int maxX, int maxZ) {
        return true;
    }

    /**
     * Whether the chunks of {@code positions[from, to)} are loaded, so writing there won't load them first. One that
     * isn't is asked for (loaded, or generated, in the background) and false comes back until it is; one that can't be
     * had counts as loaded (the write loads it). Asked as a batch starts, it loads the batch's chunks ahead. Any thread.
     */
    default boolean chunksLoaded(long[] positions, int from, int to) {
        return true;
    }

    /** Where a bulk write says what it changed. */
    interface ChangeSink {
        void changed(long packedPos, Block before, Block after);
    }
}
