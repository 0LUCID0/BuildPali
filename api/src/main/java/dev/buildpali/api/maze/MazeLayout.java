// dev/buildpali/api/maze/MazeLayout.java
package dev.buildpali.api.maze;

/**
 * Represents an abstract 2D maze grid layout.
 *
 * <p>This interface defines only the logical maze structure:
 * walls vs. passages, expressed on a cell-based grid. It does NOT
 * include any block-level or world-level mapping. Platform and
 * core implementations can convert this grid into actual blocks.</p>
 *
 * <p>MazeLayout is immutable from the API perspective. Implementations
 * are free to choose any internal storage representation (boolean[][],
 * bitset, compressed form, procedural regeneration, etc.).</p>
 */
public interface MazeLayout {

    /**
     * @return the width of the maze grid in cells (X-axis).
     */
    int getWidth();

    /**
     * @return the height of the maze grid in cells (Z-axis).
     */
    int getHeight();

    /**
     * Returns whether the cell at (x, z) is a wall.
     *
     * @param x the X coordinate in the cell grid
     * @param z the Z coordinate in the cell grid
     * @return true if this cell is considered a wall, false if it is a passage
     */
    boolean isWall(int x, int z);

    /* ------------------------------------------------------------
     * Optional helper methods (default)
     * ------------------------------------------------------------ */

    /**
     * @return true if (x,z) is within the maze grid bounds.
     */
    default boolean isInside(int x, int z) {
        return x >= 0 && x < getWidth() && z >= 0 && z < getHeight();
    }

    /**
     * Iterates all grid coordinates and applies the given visitor.
     *
     * @param visitor callback receiving (x,z,isWall)
     */
    default void forEach(CellVisitor visitor) {
        int w = getWidth();
        int h = getHeight();
        for (int x = 0; x < w; x++) {
            for (int z = 0; z < h; z++) {
                visitor.visit(x, z, isWall(x, z));
            }
        }
    }

    /**
     * Visitor for iterating through all cells.
     */
    @FunctionalInterface
    interface CellVisitor {
        /**
         * Called for each cell in the maze grid.
         *
         * @param x      X coordinate
         * @param z      Z coordinate
         * @param isWall whether this cell is a wall
         */
        void visit(int x, int z, boolean isWall);
    }
}