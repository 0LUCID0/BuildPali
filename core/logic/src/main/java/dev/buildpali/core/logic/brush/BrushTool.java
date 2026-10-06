package dev.buildpali.core.logic.brush;

import dev.buildpali.api.world.Block;
import dev.buildpali.api.world.BlockPos3i;

/**
 * Interface for brush tools that can be applied to the world.
 *
 * <p>A brush defines how blocks are modified when a player uses a brush tool.
 * Different brush implementations create different shapes or effects.</p>
 *
 * @author BuildPali
 */
public interface BrushTool {

    /**
     * Gets the unique identifier for this brush type.
     *
     * @return brush type ID (e.g., "sphere", "cylinder", "smooth")
     */
    String getBrushId();

    /**
     * Gets a human-readable name for this brush.
     *
     * @return display name
     */
    String getDisplayName();

    /**
     * Applies this brush at the target position.
     *
     * @param context the brush application context
     */
    void apply(BrushContext context);

    /**
     * Gets the estimated number of blocks this brush will affect.
     * Used for progress display and queue management.
     *
     * @return estimated block count
     */
    int getEstimatedBlockCount();

    /**
     * Gets the current brush size/radius.
     *
     * @return brush size
     */
    int getSize();

    /**
     * Sets the brush size/radius.
     *
     * @param size new size
     */
    void setSize(int size);

    /**
     * Gets the block pattern this brush uses.
     *
     * @return the block to place (can be null for erasers)
     */
    Block getMaterial();

    /**
     * Sets the block pattern this brush uses.
     *
     * @param block the block to place
     */
    void setMaterial(Block block);

    /**
     * Gets the brush mask (blocks that the brush can modify).
     *
     * @return mask pattern or null if no mask
     */
    default String getMask() {
        return null;
    }

    /**
     * Sets the brush mask.
     *
     * @param mask mask pattern
     */
    default void setMask(String mask) {
        // Default implementation does nothing
    }

    /**
     * Gets the brush range (how far the brush can reach).
     *
     * @return range in blocks
     */
    default int getRange() {
        return 240;
    }

    /**
     * Sets the brush range.
     *
     * @param range range in blocks
     */
    default void setRange(int range) {
        // Default implementation does nothing
    }

    /**
     * Creates a copy of this brush with the same settings.
     *
     * @return a new brush instance with identical configuration
     */
    BrushTool copy();

    /**
     * Context provided to brush operations.
     */
    interface BrushContext {
        /**
         * Gets the player ID who is using the brush.
         */
        String getPlayerId();

        /**
         * Gets the target block position (where the ray hit).
         */
        BlockPos3i getTargetPos();

        /**
         * Gets the face that was hit.
         */
        RayTraceResult.Direction getHitFace();

        /**
         * Gets whether this is a primary (left-click) or secondary (right-click) action.
         */
        boolean isPrimaryAction();

        /**
         * Queues a block change at the specified position.
         */
        void setBlock(BlockPos3i pos, Block block);

        /**
         * Queues a block change (using the brush's material).
         */
        void setBlock(BlockPos3i pos);

        /**
         * Gets the current block at a position (for reading world state).
         */
        Block getBlock(BlockPos3i pos);

        /**
         * Checks if a position is within the brush's operation bounds.
         */
        boolean isWithinBounds(BlockPos3i pos);

        /**
         * Sends a message to the player.
         */
        void sendMessage(String message);

        /**
         * Sends a message by lang key with its named values (name, value, ...). Platforms that translate override this;
         * the default sends the key itself.
         */
        default void sendKey(String key, Object... args) {
            sendMessage(key);
        }
    }
}

