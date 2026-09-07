package dev.buildpali.gui.platform.fabric.v1_21_1.client.state;

import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.util.math.BlockPos;

import java.util.Collections;
import java.util.Map;
import java.util.concurrent.atomic.AtomicReference;

/**
 * Thread-safe store for the most recently received clipboard ghost-block map.
 *
 * <p>The server sends a {@code GhostPacketPayload} (relative block positions + raw state IDs)
 * whenever the player performs {@code /bp clip copy}.  The network receiver (in the core
 * client initialiser) calls {@link #setBlocks(Map)}.  The GUI renderer calls
 * {@link #getBlocks()} each frame to draw the live paste preview.</p>
 *
 * <p>Block positions are stored as offsets from the selection origin so that the
 * renderer can translate them to the paste-cursor position.</p>
 */
public final class ClipboardGhostStore {

    private static final AtomicReference<Map<BlockPos, Integer>> BLOCKS =
            new AtomicReference<>(Collections.emptyMap());

    private ClipboardGhostStore() {}

    /** Called from the network receiver thread when a ghost-block packet arrives. */
    public static void setBlocks(Map<BlockPos, Integer> blocks) {
        BLOCKS.set(blocks != null ? blocks : Collections.emptyMap());
    }

    /** Returns the current clipboard ghost-block map (never null; may be empty). */
    public static Map<BlockPos, Integer> getBlocks() {
        return BLOCKS.get();
    }

    /** Returns true if the store has at least one block entry. */
    public static boolean hasBlocks() {
        return !BLOCKS.get().isEmpty();
    }

    /**
     * Resolves a raw block-state ID to a {@link BlockState}.
     * Returns {@code null} if the ID is invalid (e.g. {@code 0} = air).
     */
    public static BlockState resolveState(int rawId) {
        BlockState state = Block.STATE_IDS.get(rawId);
        return (state == null || state.isAir()) ? null : state;
    }

    /** Clears the store (e.g. on disconnect or new session). */
    public static void clear() {
        BLOCKS.set(Collections.emptyMap());
    }
}
