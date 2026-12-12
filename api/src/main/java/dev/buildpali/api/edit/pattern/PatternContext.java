package dev.buildpali.api.edit.pattern;

import java.util.Map;

import dev.buildpali.api.identity.Player;
import dev.buildpali.api.io.WorldAccess;
import dev.buildpali.api.region.Region;

/**
 * Provides contextual information required for evaluating a Pattern.
 *
 * A PatternContext is immutable and supplied for each pattern application.
 * Patterns should use the context only for reading world state, region info,
 * random sources, and optional parameters. No mutation of the world or context
 * is allowed inside a pattern.
 *
 * The context may also include the invoking player if available, allowing
 * relative or player-based patterns.
 */
public interface PatternContext {

    /**
     * Returns the world to be sampled by this pattern.
     * The world may be queried for block, biome, or entity state.
     *
     * @return world access interface
     */
    WorldAccess getWorld();

    /**
     * Returns the region in which this pattern is applied.
     * Patterns may use region boundaries for clamping or fast-out checks.
     *
     * @return region associated with this pattern context
     */
    Region getRegion();

    /**
     * Returns the player associated with this pattern evaluation, if any.
     * Useful for relative patterns, orientation-based patterns, or permissions.
     *
     * @return player instance or null
     */
    Player getPlayer();

    /**
     * Returns the seed random patterns pick from, together with each cell's position. One command
     * evaluates every cell with the same seed, so the result does not depend on which thread or in
     * which order cells are processed, and giving the same seed again repeats the result.
     *
     * @return the command's seed
     */
    long getSeed();

    /**
     * Returns user-defined or implementation-specific parameters.
     * These may include thresholds, color values, noise settings, etc.
     *
     * The returned map must be immutable.
     *
     * @return immutable map of parameters
     */
    Map<String, Object> getParameters();
}