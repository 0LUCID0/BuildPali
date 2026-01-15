package dev.buildpali.core.logic.shape.maze;

/**
 * Factory for selecting maze generation algorithms based on RoomSizeSpec.
 *
 * Uses Strategy Pattern to switch between:
 * - RecursiveBacktrackingMaze (fixed sizes)
 * - BSPDungeonMaze (random sizes)
 *
 * Can also force specific algorithms via flag.
 */
public class MazeAlgorithmFactory {

    // Algorithm identifiers
    public static final String ALGO_BACKTRACKER = "backtracker";
    public static final String ALGO_DFS = "dfs";
    public static final String ALGO_PRIM = "prim";
    public static final String ALGO_BSP = "bsp";
    public static final String ALGO_DUNGEON = "dungeon";
    public static final String ALGO_KRUSKAL = "kruskal";
    public static final String ALGO_ELLER = "eller";

    /**
     * Gets the appropriate algorithm based on RoomSizeSpec and optional flag.
     *
     * @param spec the room size specification
     * @param flagAlgo optional algorithm override (e.g., "prim", "bsp")
     * @return appropriate MazeAlgorithm implementation
     */
    public static MazeAlgorithm getAlgorithm(RoomSizeSpec spec, String flagAlgo) {
        // If explicit algorithm flag is provided
        if (flagAlgo != null && !flagAlgo.isEmpty()) {
            return getByName(flagAlgo, spec);
        }

        // Auto-select based on spec type
        if (spec.isRandom()) {
            // Random sizes -> BSP Dungeon
            return new BSPDungeonMaze();
        } else {
            // Fixed sizes -> Recursive Backtracking
            return new RecursiveBacktrackingMaze();
        }
    }

    /**
     * Gets algorithm by name.
     *
     * @param name algorithm identifier
     * @param spec room spec (needed for validation)
     * @return MazeAlgorithm implementation
     * @throws IllegalArgumentException if algorithm is incompatible with spec
     */
    public static MazeAlgorithm getByName(String name, RoomSizeSpec spec) {
        if (name == null) {
            return getAlgorithm(spec, null);
        }

        switch (name.toLowerCase()) {
            case ALGO_BACKTRACKER:
            case ALGO_DFS:
                if (spec.isRandom()) {
                    System.out.println("[MazeFactory] Warning: Backtracker works best with fixed sizes. Using min values.");
                }
                return new RecursiveBacktrackingMaze(ALGO_DFS);

            case ALGO_PRIM:
                if (spec.isRandom()) {
                    System.out.println("[MazeFactory] Warning: Prim's algorithm requires fixed sizes. Using min values.");
                }
                return new RecursiveBacktrackingMaze(ALGO_PRIM);

            case "div":
            case "division":
                return new RecursiveBacktrackingMaze("div");

            case "grow":
            case "growing":
                return new RecursiveBacktrackingMaze("grow");

            case ALGO_BSP:
            case ALGO_DUNGEON:
                return new BSPDungeonMaze();

            case ALGO_KRUSKAL:
                return new RecursiveBacktrackingMaze(ALGO_KRUSKAL);

            case ALGO_ELLER:
                return new RecursiveBacktrackingMaze(ALGO_ELLER);

            default:
                System.out.println("[MazeFactory] Unknown algorithm: " + name + ", using auto-select");
                return getAlgorithm(spec, null);
        }
    }

    /**
     * Gets default algorithm for the spec type.
     */
    public static MazeAlgorithm getDefault(RoomSizeSpec spec) {
        return getAlgorithm(spec, null);
    }

    /**
     * Lists available algorithm names.
     */
    public static String[] getAvailableAlgorithms() {
        return new String[] {
            ALGO_BACKTRACKER,
            ALGO_DFS,
            ALGO_PRIM,
            "div",
            "grow",
            ALGO_BSP,
            ALGO_DUNGEON,
            ALGO_KRUSKAL,
            ALGO_ELLER
        };
    }

    /**
     * Checks if an algorithm name is valid.
     */
    public static boolean isValidAlgorithm(String name) {
        if (name == null) return false;
        for (String algo : getAvailableAlgorithms()) {
            if (algo.equalsIgnoreCase(name)) return true;
        }
        return false;
    }
}

