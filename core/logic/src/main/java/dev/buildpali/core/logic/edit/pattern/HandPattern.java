package dev.buildpali.core.logic.edit.pattern;

import dev.buildpali.api.edit.pattern.Pattern;
import dev.buildpali.api.edit.pattern.PatternContext;
import dev.buildpali.api.world.Block;
import dev.buildpali.core.logic.edit.paint.PaintPhysics;
import dev.buildpali.api.world.BlockPos3i;

import java.util.Collections;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * A pattern that uses the block currently held in the player's main hand.
 *
 * <p>Equivalent to WorldEdit's {@code #hand} pattern.  Before running an edit
 * that uses this pattern, the platform layer must call
 * {@link #bind(String, String)} to register the player's held block ID.
 * The bound block is looked up via the player stored in {@link PatternContext}.</p>
 *
 * <h3>Command usage</h3>
 * <pre>
 * /bp edit set #hand        // fill selection with the block in your hand
 * /bp edit replace stone #hand
 * </pre>
 *
 * @author BuildPali
 * @since 0.5.0
 */
public class HandPattern implements Pattern {

    private static final Map<String, String> HAND_BLOCKS = new ConcurrentHashMap<>();

    /**
     * Binds the block ID for a player's main-hand item.
     * Called by the Fabric event handler whenever an edit command is dispatched.
     *
     * @param playerId  UUID string
     * @param blockId   e.g. {@code "minecraft:stone"}, or {@code null} to clear
     */
    public static void bind(String playerId, String blockId) {
        if (blockId == null) {
            HAND_BLOCKS.remove(playerId);
        } else {
            HAND_BLOCKS.put(playerId, blockId);
        }
    }

    /** Returns the currently registered hand-block ID for a player, or {@code null}. */
    public static String getHandBlock(String playerId) {
        return HAND_BLOCKS.get(playerId);
    }

    // -------------------------------------------------------------------------

    @Override
    public String getId() { return "hand"; }

    @Override
    public Block apply(PatternContext ctx, BlockPos3i pos, Block currentBlock) {
        String playerId = ctx != null && ctx.getPlayer() != null
            ? ctx.getPlayer().getUniqueId().toString()
            : null;
        String blockId  = playerId != null ? HAND_BLOCKS.get(playerId) : null;

        if (blockId == null || blockId.isEmpty()) {
            // No hand block registered — keep existing
            return currentBlock;
        }

        final String id = blockId;
        final Map<String, String> state = PaintPhysics.keepsPersistent(id)
            ? Collections.singletonMap("persistent", "true") : Collections.<String, String>emptyMap();
        return new Block() {
            @Override public String getId() { return id; }
            @Override public Map<String, String> getProperties() { return state; }
            @Override public Block withProperty(String n, String v) { return this; }
            @Override public String toString() { return id; }
        };
    }

    @Override
    public String toString() { return "#hand"; }
}


