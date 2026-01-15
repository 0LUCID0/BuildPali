package dev.buildpali.api.shape;

import dev.buildpali.api.world.BlockPos3i;
import java.util.stream.Stream;

/**
 * Represents a 3D shape that can generate block positions.
 * Used by shape generation commands like sphere, cylinder, pyramid, etc.
 */
public interface Shape {

    /**
     * Gets the unique identifier for this shape type.
     * Examples: "sphere", "cylinder", "pyramid", "torus"
     *
     * @return shape type identifier
     */
    String getShapeType();

    /**
     * Generates all block positions that make up this shape.
     * Positions are relative to the shape's center/origin.
     *
     * @return stream of block positions
     */
    Stream<BlockPos3i> generatePositions();

    /**
     * Generates only the surface (hollow) positions of this shape.
     *
     * @return stream of surface block positions
     */
    Stream<BlockPos3i> generateSurface();

    /**
     * Estimates the total number of blocks in this shape.
     * Used for progress tracking and memory allocation.
     *
     * @return estimated block count, or -1 if unknown
     */
    long estimateBlockCount();

    /**
     * Checks if a position is inside this shape.
     *
     * @param pos position to check (relative to shape center)
     * @return true if position is inside the shape
     */
    boolean contains(BlockPos3i pos);

    /**
     * Gets the bounding box dimensions of this shape.
     *
     * @return shape bounds
     */
    ShapeBounds getBounds();

    /**
     * Shape bounds information.
     */
    interface ShapeBounds {
        int getMinX();
        int getMinY();
        int getMinZ();
        int getMaxX();
        int getMaxY();
        int getMaxZ();

        default int getWidth() {
            return getMaxX() - getMinX() + 1;
        }

        default int getHeight() {
            return getMaxY() - getMinY() + 1;
        }

        default int getDepth() {
            return getMaxZ() - getMinZ() + 1;
        }
    }
}

