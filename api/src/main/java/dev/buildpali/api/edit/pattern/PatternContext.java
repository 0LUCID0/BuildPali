package dev.buildpali.api.edit.pattern;

import java.util.Map;
import java.util.Random;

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
     * Returns the random generator used for nondeterministic pattern sampling.
     * This random instance is guaranteed to remain consistent for the lifetime
     * of the pattern evaluation.
     *
     * @return random number generator
     */
    Random getRandom();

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