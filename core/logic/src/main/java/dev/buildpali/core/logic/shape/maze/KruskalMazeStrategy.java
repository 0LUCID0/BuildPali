package dev.buildpali.core.logic.shape.maze;

import java.util.*;

/**
 * Kruskal's Algorithm Maze Strategy.
 *
 * Uses Union-Find to create mazes by randomly removing walls
 * that connect different regions.
 * - Very uniform, random appearance
 * - No bias toward any direction
 * - Good for "natural" looking mazes
 *
 * Best for: Uniform random mazes, no directional bias
 */
public class KruskalMazeStrategy implements MazeStrategy {

    @Override
    public String getId() {
        return "kruskal";
    }

    @Override
    public String getName() {
        return "Kruskal's Algorithm";
    }

    @Override
    public boolean supportsRandomSize() {
        return false;
    }

    @Override
    public MazeGrid generate(int gridWidth, int gridHeight, Random random) {
        MazeGrid grid = new MazeGrid(gridWidth, gridHeight);
        grid.fillAllWalls();

        int totalCells = gridWidth * gridHeight;

        // Union-Find data structure
        int[] parent = new int[totalCells];
        int[] rank = new int[totalCells];
        for (int i = 0; i < totalCells; i++) {
            parent[i] = i;
            rank[i] = 0;
        }

        // List all walls as edges: {x, z, direction} where direction: 0=right, 1=bottom
        List<int[]> edges = new ArrayList<>();
        for (int x = 0; x < gridWidth; x++) {
            for (int z = 0; z < gridHeight; z++) {
                if (x < gridWidth - 1) {
                    edges.add(new int[]{x, z, 0}); // Right wall
                }
                if (z < gridHeight - 1) {
                    edges.add(new int[]{x, z, 1}); // Bottom wall
                }
            }
        }

        // Shuffle edges
        Collections.shuffle(edges, random);

        // Process edges
        for (int[] edge : edges) {
            int x = edge[0];
            int z = edge[1];
            int dir = edge[2];

            int cell1 = grid.index(x, z);
            int cell2;

            if (dir == 0) { // Right
                cell2 = grid.index(x + 1, z);
            } else { // Bottom
                cell2 = grid.index(x, z + 1);
            }

            // If cells are in different sets, remove wall and union
            int root1 = find(parent, cell1);
            int root2 = find(parent, cell2);

            if (root1 != root2) {
                // Remove wall
                if (dir == 0) {
                    grid.setRightWall(x, z, false);
                } else {
                    grid.setBottomWall(x, z, false);
                }

                // Union
                union(parent, rank, root1, root2);
            }
        }

        return grid;
    }

    private int find(int[] parent, int x) {
        if (parent[x] != x) {
            parent[x] = find(parent, parent[x]); // Path compression
        }
        return parent[x];
    }

    private void union(int[] parent, int[] rank, int x, int y) {
        if (rank[x] < rank[y]) {
            parent[x] = y;
        } else if (rank[x] > rank[y]) {
            parent[y] = x;
        } else {
            parent[y] = x;
            rank[x]++;
        }
    }
}

