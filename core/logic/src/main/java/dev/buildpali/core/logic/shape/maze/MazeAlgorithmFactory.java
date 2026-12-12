package dev.buildpali.core.logic.shape.maze;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import java.util.Locale;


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

        MazeAlgorithmKind kind = MazeAlgorithmKind.of(name);
        if (kind == null) return autoSelect(spec);
        switch (kind) {
            case DFS:
                warnIfRandom(spec, "Backtracker works best with fixed sizes. Using min values.");
                return new RecursiveBacktrackingMaze(kind.word());
            case PRIM:
                warnIfRandom(spec, "Prim's algorithm requires fixed sizes. Using min values.");
                return new RecursiveBacktrackingMaze(kind.word());
            case BSP:
                return new BSPDungeonMaze();
            default:
                return new RecursiveBacktrackingMaze(kind.word());
        }
    }

    /**
     * Gets default algorithm for the spec type.
     */
    public static MazeAlgorithm getDefault(RoomSizeSpec spec) {
        return autoSelect(spec);
    }

    private static String normalize(String name) {
        if (name == null || name.isEmpty()) {
            return null;
        }
        return name.trim().toLowerCase(Locale.ROOT);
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
        LoggerFactory.getLogger("buildpali-shape");

    private static void logInfo(String message) {
        LOGGER.debug(message);
    }
}


