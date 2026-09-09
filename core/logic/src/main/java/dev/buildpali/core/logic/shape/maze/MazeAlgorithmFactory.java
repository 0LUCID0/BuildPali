package dev.buildpali.core.logic.shape.maze;
import java.util.logging.Level;
import java.util.logging.Logger;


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
        String normalized = normalize(flagAlgo);
        if (normalized != null) {
            return getByName(normalized, spec);
        }

        return autoSelect(spec);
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
            return autoSelect(spec);
        }

        switch (name.toLowerCase(java.util.Locale.ROOT)) {
            case ALGO_BACKTRACKER:
            case ALGO_DFS:
                warnIfRandom(spec, "Backtracker works best with fixed sizes. Using min values.");
                return new RecursiveBacktrackingMaze(ALGO_DFS);

            case ALGO_PRIM:
                warnIfRandom(spec, "Prim's algorithm requires fixed sizes. Using min values.");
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
                logInfo("Unknown algorithm: " + name + ", using auto-select");
                return autoSelect(spec);
        }
    }

    /**
     * Gets default algorithm for the spec type.
     */
    public static MazeAlgorithm getDefault(RoomSizeSpec spec) {
        return autoSelect(spec);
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
        String normalized = normalize(name);
        if (normalized == null) return false;
        for (String algo : getAvailableAlgorithms()) {
            if (algo.equalsIgnoreCase(normalized)) return true;
        }
        return false;
    }

    private static String normalize(String name) {
        if (name == null || name.isEmpty()) {
            return null;
        }
        return name.trim().toLowerCase(java.util.Locale.ROOT);
    }

    private static MazeAlgorithm autoSelect(RoomSizeSpec spec) {
        if (spec.isRandom()) {
            return new BSPDungeonMaze();
        }
        return new RecursiveBacktrackingMaze();
    }

    private static void warnIfRandom(RoomSizeSpec spec, String message) {
        if (spec.isRandom()) {
            logInfo("Warning: " + message);
        }
    }

    private static final Logger LOGGER =
        Logger.getLogger(MazeAlgorithmFactory.class.getSimpleName());

    private static void logInfo(String message) {
        LOGGER.log(Level.FINE, message);
    }
}


