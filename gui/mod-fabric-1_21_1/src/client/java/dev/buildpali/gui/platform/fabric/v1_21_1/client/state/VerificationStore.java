package dev.buildpali.gui.platform.fabric.v1_21_1.client.state;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.render.VerificationRenderer;

import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.util.math.BlockPos;

import java.util.Collections;
import java.util.Map;
import java.util.concurrent.atomic.AtomicReference;

/**
 * Thread-safe store for the schematic verification data received from the server.
 *
 * <p>When the player runs {@code /bp schematic verify start <file>}, the server sends
 * a {@code VerifyPayload} containing:</p>
 * <ul>
 *   <li>{@code anchor} — world-space origin position of the schematic</li>
 *   <li>{@code blocks} — map of (relative offset → raw MC block-state ID)</li>
 * </ul>
 *
 * @author BuildPali
 * @since 0.7.0
 */
public final class VerificationStore {

    // ── Immutable snapshot of the current verification session ───────────────

    private record Session(BlockPos anchor, Map<BlockPos, Integer> blocks) {}

    private static final AtomicReference<Session> CURRENT = new AtomicReference<>(null);

    private VerificationStore() {}

    // ─────────────────────────────────────────────────────────────────────────
    // API — called from the network receiver
    // ─────────────────────────────────────────────────────────────────────────

    /**
     * Activates verification mode with the given schematic data.
     * Called from the S2C {@code VerifyPayload} receiver.
     *
     * @param anchor world-space origin
     * @param blocks relative positions → raw MC block-state IDs
     */
    public static void setVerification(BlockPos anchor, Map<BlockPos, Integer> blocks) {
        if (anchor == null || blocks == null || blocks.isEmpty()) {
            CURRENT.set(null);
        } else {
            CURRENT.set(new Session(anchor, Collections.unmodifiableMap(blocks)));
        }
        // Reset renderer's cache so it re-computes on next frame
        VerificationRenderer.invalidateCache();
    }

    /**
     * Clears the verification store (called when the server sends {@code clear=true}).
     */
    public static void clear() {
        CURRENT.set(null);
        VerificationRenderer.invalidateCache();
    }

    /** Returns {@code true} if a verification session is active. */
    public static boolean isActive() {
        return CURRENT.get() != null;
    }

    /** Returns the world-space anchor position, or {@code null} if not active. */
    public static BlockPos getAnchor() {
        Session s = CURRENT.get();
        return s != null ? s.anchor() : null;
    }

    /** Returns the expected block map, or an empty map if not active. */
    public static Map<BlockPos, Integer> getBlocks() {
        Session s = CURRENT.get();
        return s != null ? s.blocks() : Collections.emptyMap();
    }

    // ─────────────────────────────────────────────────────────────────────────
    // Utility — block comparison
    // ─────────────────────────────────────────────────────────────────────────

    /**
     * Result categories for a single block comparison.
     */
    public enum MatchResult {
        /** Expected block and actual block are the same type. */
        CORRECT,
        /** Expected block is non-air but actual position is air or different type. */
        WRONG,
        /** Expected block is non-air but actual position is air (no block placed yet). */
        MISSING
    }

    /**
     * Compares the expected block (raw state ID) against the given {@code actualState}.
     *
     * <p>Comparison is by <em>block type</em> only (ignores facing, waterlogged, etc.)
     * so rotated blocks don't show as wrong.</p>
     *
     * @param expectedRawId raw MC block-state ID from the schematic
     * @param actualState   the block state currently in the world
     * @return classification of the match
     */
    public static MatchResult compare(int expectedRawId, BlockState actualState) {
        BlockState expected = Block.STATE_IDS.get(expectedRawId);
        Block expectedBlock = (expected != null) ? expected.getBlock() : Blocks.AIR;
        Block actualBlock   = actualState.getBlock();

        if (expectedBlock == Blocks.AIR) return MatchResult.CORRECT; // air = nothing to place
        if (actualBlock   == Blocks.AIR) return MatchResult.MISSING;
        if (actualBlock   == expectedBlock) return MatchResult.CORRECT;
        return MatchResult.WRONG;
    }
}



