package dev.buildpali.core.logic.edit.operation;

import dev.buildpali.api.world.Block;
import dev.buildpali.core.logic.pos.PackedPos;

import java.util.Objects;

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
     * Prepares bulk write data (such as off-thread mixed-pattern section containers) on a background worker before
     * {@link #writeBulkPrepared} runs. Must not mutate world state. Returns {@code null} when nothing was prepared.
     */
    default Object prepareBulk(long[] positions, int[] ids, Block[] palette, int from, int to) {
        return null;
    }

    /**
     * Writes {@code palette[ids[i]]} using optional {@code prepared} data built by {@link #prepareBulk}.
     */
    default int writeBulkPrepared(long[] positions, int[] ids, Block[] palette, int from, int to,
                                  ChangeSink changes, Object prepared) {
        return writeBulk(positions, ids, palette, from, to, changes);
    }

    /**
     * Fills an axis-aligned single-block box ({@code [minX..maxX] x [minY..maxY] x [minZ..maxZ]}), sending every
     * changed cell to {@code changes} (null: no history). Returns {@code -1} when not supported so callers can fall back
     * to packed arrays via {@link #writeBulk}.
     */
    default int fillBoxBulk(int minX, int minY, int minZ, int maxX, int maxY, int maxZ, Block block, ChangeSink changes) {
        return -1;
    }

    /**
     * Replaces every block matching {@code fromBlockId} inside the axis-aligned box with {@code toBlock} in a single
     * pass over each chunk section, sending changed cells to {@code changes}. Returns {@code -1} when unsupported so
     * callers fall back to the streaming path.
     */
    default int replaceBoxBulk(int minX, int minY, int minZ, int maxX, int maxY, int maxZ,
                               String fromBlockId, Block toBlock, ChangeSink changes) {
        return -1;
    }

    /**
     * Optimistically reverts one 16x16x16 section from {@code after*} back to {@code before*} when the live section
     * still matches {@code after*} and has no block entities or protection restrictions, falling back to per-cell
     * restoration of matching cells otherwise. Returns {@code false} if unsupported or disabled.
     */
    default boolean revertSection(int sectionX, int sectionY, int sectionZ,
                                  Block[] beforePalette, short[] beforeIndicesOrNull,
                                  Block[] afterPalette, short[] afterIndicesOrNull) {
        return false;
    }

    /**
     * Optimistically re-applies one 16x16x16 section from {@code before*} to {@code after*} when the live section
     * still matches {@code before*} and has no block entities or protection restrictions, falling back to per-cell
     * writes otherwise. Returns {@code false} if unsupported or disabled.
     */
    default boolean applySection(int sectionX, int sectionY, int sectionZ,
                                 Block[] beforePalette, short[] beforeIndicesOrNull,
                                 Block[] afterPalette, short[] afterIndicesOrNull) {
        return false;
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

    /** Exact block state equality including id, properties, and block-entity data key. */
    static boolean sameBlock(Block a, Block b) {
        if (a == b) return true;
        if (a == null || b == null) return false;
        return Objects.equals(a.getId(), b.getId())
            && Objects.equals(a.getProperties(), b.getProperties())
            && Objects.equals(a.getDataKey(), b.getDataKey());
    }

    /** Where a bulk write says what it changed. */
    interface ChangeSink {
        void changed(long packedPos, Block before, Block after);

        /**
         * Whether the cells of the box that already hold the block written there are wanted too ({@link #kept}): only
         * when another player's undo or redo could come to them, so that an edit nobody else reaches pays for none.
         */
        default boolean wantsKept(int x0, int y0, int z0, int x1, int y1, int z1) {
            return false;
        }

        /** The cell held {@code block}, as the world has it, before it was written there again. */
        default void kept(long packedPos, Block block) {
        }

        /** {@link #kept} for every cell of a box, its corners included. */
        default void keptBox(int x0, int y0, int z0, int x1, int y1, int z1, Block block) {
        }

        /**
         * Records a whole-section transition to {@code afterUniform}. Default expands changed cells to
         * {@link #changed(long, Block, Block)} so simple sinks keep working unchanged.
         */
        default void sectionChanged(int sectionX, int sectionY, int sectionZ,
                                    Block[] beforePalette, short[] beforeIndicesOrNull,
                                    Block afterUniform, int changedCount) {
            if (beforePalette == null || beforePalette.length == 0) return;
            int bx = sectionX << 4, by = sectionY << 4, bz = sectionZ << 4;
            if (beforeIndicesOrNull == null) {
                Block before = beforePalette[0];
                if (sameBlock(before, afterUniform)) return;
                for (int ly = 0; ly < 16; ly++) {
                    for (int lz = 0; lz < 16; lz++) {
                        for (int lx = 0; lx < 16; lx++) {
                            changed(PackedPos.pack(bx + lx, by + ly, bz + lz), before, afterUniform);
                        }
                    }
                }
                return;
            }
            int idx = 0;
            for (int ly = 0; ly < 16; ly++) {
                for (int lz = 0; lz < 16; lz++) {
                    for (int lx = 0; lx < 16; lx++) {
                        Block before = beforePalette[beforeIndicesOrNull[idx++] & 0xFFFF];
                        if (!sameBlock(before, afterUniform)) {
                            changed(PackedPos.pack(bx + lx, by + ly, bz + lz), before, afterUniform);
                        }
                    }
                }
            }
        }

        /**
         * Records a whole-section transition between mixed before and after snapshots. Default expands changed cells
         * to {@link #changed(long, Block, Block)}.
         */
        default void sectionChangedMixed(int sectionX, int sectionY, int sectionZ,
                                         Block[] beforePalette, short[] beforeIndicesOrNull,
                                         Block[] afterPalette, short[] afterIndicesOrNull,
                                         int changedCount) {
            if (beforePalette == null || beforePalette.length == 0
                    || afterPalette == null || afterPalette.length == 0) {
                return;
            }
            int bx = sectionX << 4, by = sectionY << 4, bz = sectionZ << 4;
            int idx = 0;
            for (int ly = 0; ly < 16; ly++) {
                for (int lz = 0; lz < 16; lz++) {
                    for (int lx = 0; lx < 16; lx++) {
                        Block before = beforeIndicesOrNull == null ? beforePalette[0]
                            : beforePalette[beforeIndicesOrNull[idx] & 0xFFFF];
                        Block after = afterIndicesOrNull == null ? afterPalette[0]
                            : afterPalette[afterIndicesOrNull[idx] & 0xFFFF];
                        idx++;
                        if (!sameBlock(before, after)) {
                            changed(PackedPos.pack(bx + lx, by + ly, bz + lz), before, after);
                        }
                    }
                }
            }
        }
    }
}
