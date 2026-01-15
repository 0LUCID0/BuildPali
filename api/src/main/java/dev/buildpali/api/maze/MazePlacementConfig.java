package dev.buildpali.api.maze;

import dev.buildpali.api.region.Region;
import dev.buildpali.api.math.Transform3f;

/**
 * Immutable value object describing how a generated MazeLayout should be
 * placed into the world.
 *
 * A MazePlacementConfig contains:
 *   - The target region for placement
 *   - The base Y-level where walls and floors begin
 *   - A spatial transform applied to all maze geometry
 *   - The material palette defining which blocks to place
 *   - A flag indicating whether existing terrain should be carved or preserved
 *
 * This object is strictly a configuration container and contains no logic.
 * All fields must be immutable and supplied at construction time.
 */
public final class MazePlacementConfig {

    private final Region targetRegion;
    private final int baseY;
    private final Transform3f transform;
    private final MazeMaterialPalette palette;
    private final boolean carveExistingTerrain;

    /**
     * Creates a new placement configuration.
     *
     * @param targetRegion          the world region where the maze will be placed
     * @param baseY                 the Y-level at which floors and walls begin
     * @param transform             spatial transform applied to all maze geometry
     * @param palette               block palette used for walls/floors/etc.
     * @param carveExistingTerrain  whether existing terrain should be removed before placement
     */
    public MazePlacementConfig(
            Region targetRegion,
            int baseY,
            Transform3f transform,
            MazeMaterialPalette palette,
            boolean carveExistingTerrain
    ) {
        this.targetRegion = targetRegion;
        this.baseY = baseY;
        this.transform = transform;
        this.palette = palette;
        this.carveExistingTerrain = carveExistingTerrain;
    }

    /**
     * Returns the region into which the maze will be placed.
     *
     * @return target region
     */
    public Region getTargetRegion() {
        return targetRegion;
    }

    /**
     * Returns the base Y-level for maze placement.
     *
     * @return base Y coordinate
     */
    public int getBaseY() {
        return baseY;
    }

    /**
     * Returns the transform applied to the maze layout before placement.
     *
     * @return spatial transform
     */
    public Transform3f getTransform() {
        return transform;
    }

    /**
     * Returns the block palette used for generating walls, floors, ceilings,
     * and optional elements.
     *
     * @return material palette
     */
    public MazeMaterialPalette getPalette() {
        return palette;
    }

    /**
     * Indicates whether existing terrain should be carved away before
     * placing maze blocks.
     *
     * @return true if terrain should be removed
     */
    public boolean carveExistingTerrain() {
        return carveExistingTerrain;
    }
}