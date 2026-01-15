package dev.buildpali.api.maze;

import dev.buildpali.api.annotations.SPI;

/**
 * Service Provider Interface for generating maze layouts.
 *
 * A MazeGenerator produces a MazeLayout from the provided MazeConfig.
 * Implementations may use different algorithms such as backtracking,
 * Prim’s algorithm, Eller’s algorithm, or custom procedural systems.
 *
 * Core may bundle one or more implementations, and platform modules must
 * not implement this interface.
 */
@SPI
public interface MazeGenerator {

    /**
     * Generates a maze layout using the parameters provided in the config.
     * The resulting MazeLayout contains a 2-dimensional grid describing
     * path and wall cells.
     *
     * Implementations may use the seed specified in the config to provide
     * deterministic or random generation.
     *
     * @param config high-level maze configuration parameters
     * @return a generated maze layout
     */
    MazeLayout generate(MazeConfig config);
}