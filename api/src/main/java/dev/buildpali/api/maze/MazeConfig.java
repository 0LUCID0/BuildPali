// dev/buildpali/api/maze/MazeConfig.java
package dev.buildpali.api.maze;

/**
 * Immutable high-level configuration for maze generation.
 *
 * MazeConfig describes how large each maze cell should be (in blocks),
 * how thick walls must be, which algorithm to use, and whether the maze
 * should automatically adjust to the selected region size.
 *
 * Implementations should be simple value objects (immutable).
 */
public interface MazeConfig {

    /**
     * @return width of one maze cell in blocks (X-axis).
     */
    int getCellWidth();

    /**
     * @return depth of one maze cell in blocks (Z-axis).
     */
    int getCellHeight();

    /**
     * @return thickness (in blocks) of the outer border wall.
     */
    int getOuterWallThickness();

    /**
     * @return thickness (in blocks) of inner walls separating cells.
     */
    int getInnerWallThickness();

    /**
     * @return algorithm identifier, e.g. "backtracker", "prim", "eller", "kruskal".
     */
    String getAlgorithmId();

    /**
     * @return RNG seed used for maze generation.
     *         If 0 or negative, platform may treat this as "random".
     */
    long getSeed();

    /**
     * @return true if the maze should auto-fit to the selected region,
     *         adjusting cell size or maze dimensions.
     */
    boolean isAutoFitToRegion();
}