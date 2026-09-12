package dev.buildpali.core.logic.edit.pattern;

import dev.buildpali.api.edit.pattern.Pattern;
import dev.buildpali.api.edit.pattern.PatternContext;
import dev.buildpali.api.world.Block;
import dev.buildpali.api.world.BlockPos3i;

import java.util.Collections;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * A spatially-aware pattern that reads blocks from the player's active clipboard.
 *
 * <p>When a block is placed at world position {@code P} and the selection origin
 * is {@code O}, the pattern looks up the clipboard at relative offset
 * {@code P - O} and returns that block.  If the offset falls outside the
 * clipboard, it returns {@link #fallback} (default: air).</p>
 *
 * <p>This is equivalent to WorldEdit's {@code #clipboard} pattern.</p>
 *
 * <h3>Usage</h3>
 * <pre>
 * /bp edit set #clipboard          // fill selection with blocks from clipboard
 * /bp edit replace stone #clipboard // replace stone with clipboard pattern
 * </pre>
 *
 * <h3>Integration</h3>
 * Before running an edit operation with this pattern, call
 * {@link #bind(String, ClipboardAccessor, BlockPos3i)} to inject the clipboard
 * data for the acting player.  The bind-map is per-player so concurrent edits
 * are safe.
 *
 * @author BuildPali
 * @since 0.5.0
 */
public class ClipboardPattern implements Pattern {

    // -------------------------------------------------------------------------
    // Static per-player clipboard registry (injected by the platform layer)
    // -------------------------------------------------------------------------

    /** playerId → (relativePos → blockId) accessor + origin */
    private static final Map<String, BoundClipboard> BOUND = new ConcurrentHashMap<>();

    /**
     * Binds a clipboard for a player so that {@link ClipboardPattern} instances
     * can access it during pattern evaluation.
     *
     * @param playerId the player's UUID string
     * @param accessor function: relativeOffset → blockId (null = out of bounds)
     * @param origin   clipboard origin in world coordinates (selection pos1 or
     *                 the copy-origin stored in the clipboard)
     */
    public static void bind(String playerId,
                            ClipboardAccessor accessor,
                            BlockPos3i origin) {
        if (accessor == null) {
            BOUND.remove(playerId);
        } else {
            BOUND.put(playerId, new BoundClipboard(accessor, origin));
        }
    }

    /** Removes the binding for a player (called after the operation finishes). */
    public static void unbind(String playerId) {
        BOUND.remove(playerId);
    }

    // -------------------------------------------------------------------------
    // Instance state
    // -------------------------------------------------------------------------

    /** Block to use when the clipboard has no entry at the sampled offset. */
    private final Block fallback;
    /** WorldEdit's {@code #clipboard@[x,y,z]}: shifts where the clipboard is sampled. */
    private final BlockPos3i offset;

    /**
     * Creates a clipboard pattern.
     *
     * @param fallback block returned when the offset is outside the clipboard
     *                 (may be null, in which case {@code apply} returns null →
     *                  the caller should skip placing a block)
     */
    public ClipboardPattern(Block fallback) {
        this(fallback, null);
    }

    public ClipboardPattern(Block fallback, BlockPos3i offset) {
        this.fallback = fallback;
        this.offset = offset;
    }

    /** Creates a clipboard pattern that keeps the existing block when out-of-bounds. */
    public ClipboardPattern() {
        this(null); // null = keep existing
    }

    // -------------------------------------------------------------------------
    // Pattern contract
    // -------------------------------------------------------------------------

    @Override
    public String getId() {
        return "clipboard";
    }

    @Override
    public Block apply(PatternContext ctx, BlockPos3i pos, Block currentBlock) {
        // Resolve player from context
        String playerId = ctx != null && ctx.getPlayer() != null
            ? ctx.getPlayer().getUniqueId().toString()
            : null;
        BoundClipboard bc = playerId != null ? BOUND.get(playerId) : null;

        if (bc == null) {
            // No clipboard bound for this player — keep existing block
            return currentBlock;
        }

        // Compute relative offset from origin
        BlockPos3i rel = new BlockPos3i(
            pos.getX() - bc.origin.getX() + (offset == null ? 0 : offset.getX()),
            pos.getY() - bc.origin.getY() + (offset == null ? 0 : offset.getY()),
            pos.getZ() - bc.origin.getZ() + (offset == null ? 0 : offset.getZ())
        );

        Block full = bc.accessor.getFullBlockAt(rel);
        if (full != null) return full;
        String blockId = bc.accessor.getBlockAt(rel);
        if (blockId == null) {
            // Out of clipboard bounds
            return fallback != null ? fallback : currentBlock;
        }

        // Wrap the raw block-ID string in a lightweight Block implementation
        final String id = blockId;
        return new Block() {
            @Override public String getId() { return id; }
            @Override public Map<String, String> getProperties() { return Collections.emptyMap(); }
            @Override public Block withProperty(String n, String v) { return this; }
            @Override public String toString() { return id; }
        };
    }

    @Override
    public String toString() {
        return "#clipboard";
    }

    // -------------------------------------------------------------------------
    // Supporting types
    // -------------------------------------------------------------------------

    /**
     * Accessor for clipboard block data — takes a <em>relative</em> position
     * (offset from clipboard origin) and returns the block ID, or {@code null}
     * if the position is outside the clipboard.
     */
    @FunctionalInterface
    public interface ClipboardAccessor {
        /**
         * @param relativePos offset from clipboard origin
         * @return block ID string, or {@code null} if out-of-bounds
         */
        String getBlockAt(BlockPos3i relativePos);

        /** The clipboard's block there with its state, or null (then {@link #getBlockAt} is used). */
        default Block getFullBlockAt(BlockPos3i relativePos) {
            return null;
        }
    }

    private static final class BoundClipboard {
        final ClipboardAccessor accessor;
        final BlockPos3i origin;

        BoundClipboard(ClipboardAccessor accessor, BlockPos3i origin) {
            this.accessor = accessor;
            this.origin   = origin;
        }
    }
}



