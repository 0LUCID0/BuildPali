package dev.buildpali.core.logic.shape.maze;

import java.util.BitSet;
import java.util.Random;

/**
 * Strategy interface for maze generation algorithms.
 *
 * Implementations:
 * - RecursiveBacktrackingStrategy (DFS) - Classic perfect maze
 * - PrimsMazeStrategy - Random expansion, complex paths
 * - RecursiveDivisionStrategy - Office/building style corridors
 * - GrowingTreeStrategy - Organic dungeon growth
 * - BSPMazeStrategy - Binary space partitioning
 */
public interface MazeStrategy {

    /**
     * Gets the strategy identifier.
     */
    String getId();

    /**
     * Gets a human-readable name.
     */
    String getName();

    /**
     * Whether this strategy supports random room sizes.
     */
    boolean supportsRandomSize();

    /**
     * Generates maze wall data.
     *
     * @param gridWidth grid width in cells
     * @param gridHeight grid height in cells
     * @param random RNG for randomization
     * @return MazeGrid containing wall data
     */
    MazeGrid generate(int gridWidth, int gridHeight, Random random);

    /**
     * Represents a generated maze grid with wall information.
     */
    class MazeGrid {
        public final int width;
        public final int height;
        public final BitSet rightWalls;  // Has wall to the right
        public final BitSet bottomWalls; // Has wall below

        public MazeGrid(int width, int height) {
            this.width = width;
            this.height = height;
            this.rightWalls = new BitSet(width * height);
            this.bottomWalls = new BitSet(width * height);
        }

        public int index(int x, int z) {
            return x * height + z;
        }

        public boolean hasRightWall(int x, int z) {
            return rightWalls.get(index(x, z));
        }

        public boolean hasBottomWall(int x, int z) {
            return bottomWalls.get(index(x, z));
        }

        public void setRightWall(int x, int z, boolean value) {
            if (value) rightWalls.set(index(x, z));
            else rightWalls.clear(index(x, z));
        }

        public void setBottomWall(int x, int z, boolean value) {
            if (value) bottomWalls.set(index(x, z));
            else bottomWalls.clear(index(x, z));
        }

        /** Initialize all walls as present. */
        public void fillAllWalls() {
            rightWalls.set(0, width * height);
            bottomWalls.set(0, width * height);
        }

        /** Initialize all walls as absent (empty grid). */
        public void clearAllWalls() {
            rightWalls.clear();
            bottomWalls.clear();
        }
    }
}

