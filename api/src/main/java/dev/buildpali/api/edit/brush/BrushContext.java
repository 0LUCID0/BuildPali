package dev.buildpali.api.edit.brush;

import java.util.Map;

import dev.buildpali.api.identity.Player;
import dev.buildpali.api.io.WorldAccess;
import dev.buildpali.api.world.BlockPos3i;
import dev.buildpali.api.world.Vector3f;          // FIX: world 패키지 Vector3f
import dev.buildpali.api.edit.pattern.Pattern;
import dev.buildpali.api.edit.mask.Mask;
import dev.buildpali.api.region.Region;
import dev.buildpali.api.concurrency.Scheduler;

/**
 * Provides all contextual information required for executing a Brush.
 * A BrushContext is immutable and represents a single execution frame.
 *
 * It exposes the invoking player, the world being edited, the target block
 * or raycast point, any active pattern/mask, the affected region, optional
 * brush parameters, and the execution scheduler.
 *
 * Brush implementations receive this context and should not modify it.
 */
public interface BrushContext {

    /**
     * Returns the player who invoked the brush.
     *
     * @return player instance
     */
    Player getPlayer();

    /**
     * Returns the world being modified during brush execution.
     *
     * @return world access interface
     */
    WorldAccess getWorld();

    /**
     * Returns the primary targeted block position.
     * This value is always block-aligned.
     *
     * @return block position of the target
     */
    BlockPos3i getTargetBlock();

    /**
     * Returns the exact floating-point hit location for this brush.
     * May be used for shapes derived from precise hit points.
     *
     * @return floating-point hit location
     */
    Vector3f getTargetPoint();

    /**
     * Returns the active pattern used to determine block placement.
     *
     * @return current pattern
     */
    Pattern getPattern();

    /**
     * Returns the active mask controlling where the pattern may apply.
     *
     * @return current mask
     */
    Mask getMask();

    /**
     * Returns the region within which this brush is allowed to operate.
     *
     * @return editable region
     */
    Region getRegion();

    /**
     * Returns optional execution parameters for this brush.
     * Implementation-defined key-value pairs.
     *
     * @return map of brush options
     */
    Map<String, Object> getOptions();

    /**
     * Returns the execution scheduler for async or main-thread tasks.
     *
     * @return scheduler instance
     */
    Scheduler getScheduler();
}