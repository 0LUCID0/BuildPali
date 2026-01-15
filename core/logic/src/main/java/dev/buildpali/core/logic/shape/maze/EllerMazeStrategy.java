package dev.buildpali.core.logic.shape.maze;

import java.util.*;

/**
 * Eller's Algorithm Maze Strategy.
 *
 * Generates mazes row by row with minimal memory usage.
 * - Only needs to keep track of one row at a time
 * - Very memory efficient for huge mazes
 * - Creates perfect mazes
 *
 * Best for: Very large mazes, memory-constrained environments
 */
public class EllerMazeStrategy implements MazeStrategy {

    @Override
    public String getId() {
        return "eller";
    }

    @Override
    public String getName() {
        return "Eller's Algorithm";
    }

    @Override
    public boolean supportsRandomSize() {
        return false;
    }

    @Override
    public MazeGrid generate(int gridWidth, int gridHeight, Random random) {
        MazeGrid grid = new MazeGrid(gridWidth, gridHeight);
        grid.fillAllWalls();

        // Each cell belongs to a set (identified by set number)
        int[] sets = new int[gridWidth];
        int nextSet = 0;

        // Initialize first row with unique sets
        for (int x = 0; x < gridWidth; x++) {
            sets[x] = nextSet++;
        }

        for (int z = 0; z < gridHeight; z++) {
            boolean isLastRow = (z == gridHeight - 1);

            // Step 1: Randomly join adjacent cells in same row
            for (int x = 0; x < gridWidth - 1; x++) {
                if (sets[x] != sets[x + 1]) {
                    // Different sets - randomly decide to join
                    if (random.nextBoolean() || isLastRow) {
                        // Remove right wall and merge sets
                        grid.setRightWall(x, z, false);
                        int oldSet = sets[x + 1];
                        int newSet = sets[x];
                        for (int i = 0; i < gridWidth; i++) {
                            if (sets[i] == oldSet) {
                                sets[i] = newSet;
                            }
                        }
                    }
                }
            }

            if (!isLastRow) {
                // Step 2: For each set, randomly connect at least one cell to next row
                // Group cells by set
                Map<Integer, List<Integer>> setMembers = new HashMap<>();
                for (int x = 0; x < gridWidth; x++) {
                    setMembers.computeIfAbsent(sets[x], k -> new ArrayList<>()).add(x);
                }

                // New sets for next row
                int[] nextRowSets = new int[gridWidth];
                Arrays.fill(nextRowSets, -1);

                for (Map.Entry<Integer, List<Integer>> entry : setMembers.entrySet()) {
                    int setId = entry.getKey();
                    List<Integer> members = entry.getValue();

                    // Shuffle members
                    Collections.shuffle(members, random);

                    // At least one must connect down
                    int numConnections = 1 + random.nextInt(members.size());
                    for (int i = 0; i < numConnections && i < members.size(); i++) {
                        int x = members.get(i);
                        grid.setBottomWall(x, z, false);
                        nextRowSets[x] = setId; // Keep same set
                    }
                }

                // Assign new sets to unconnected cells
                for (int x = 0; x < gridWidth; x++) {
                    if (nextRowSets[x] == -1) {
                        nextRowSets[x] = nextSet++;
                    }
                }

                sets = nextRowSets;
            }
        }

        return grid;
    }
}

