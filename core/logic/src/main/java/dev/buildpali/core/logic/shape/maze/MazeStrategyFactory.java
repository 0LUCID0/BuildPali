package dev.buildpali.core.logic.shape.maze;
import java.util.Locale;

/**
 * Factory for selecting maze generation strategies.
 *
 * Usage:
 * MazeStrategy strategy = MazeStrategyFactory.get("prim");
 * MazeGrid grid = strategy.generate(width, height, random);
 */
public class MazeStrategyFactory {

    // Strategy identifiers
    public static final String DFS = "dfs";
    public static final String BACKTRACKER = "backtracker";
    public static final String PRIM = "prim";
    public static final String DIVISION = "div";
    public static final String GROWING_TREE = "grow";
    public static final String KRUSKAL = "kruskal";
    public static final String ELLER = "eller";

    private MazeStrategyFactory() {} // Prevent instantiation

    /**
     * Gets a strategy by identifier.
     *
     * @param id strategy identifier (dfs, prim, div, grow, etc.)
     * @return appropriate MazeStrategy implementation
     */
    public static MazeStrategy get(String id) {
        String normalized = normalize(id);
        if (normalized == null) {
            return defaultStrategy();
        }

        switch (normalized) {
            case DFS:
            case BACKTRACKER:
                return defaultStrategy();

            case PRIM:
                return new PrimsMazeStrategy();

            case DIVISION:
                return new RecursiveDivisionStrategy();

            case GROWING_TREE:
                return new GrowingTreeStrategy();

            case KRUSKAL:
                return new KruskalMazeStrategy();

            case ELLER:
                return new EllerMazeStrategy();

            default:
                return defaultStrategy();
        }
    }

    /**
     * Gets the best strategy for the given spec.
     */
    public static MazeStrategy getForSpec(RoomSizeSpec spec, String preferredId) {
        String normalized = normalize(preferredId);
        if (normalized != null) {
            return get(normalized);
        }

        return autoSelect(spec);
    }

    /**
     * Lists all available strategy IDs.
     */
    public static String[] listAll() {
        return new String[]{DFS, PRIM, DIVISION, GROWING_TREE, KRUSKAL, ELLER};
    }

    private static String normalize(String id) {
        if (id == null || id.isEmpty()) {
            return null;
        }
        return id.trim().toLowerCase(Locale.ROOT);
    }

    private static MazeStrategy defaultStrategy() {
        return new RecursiveBacktrackingStrategy();
    }

    private static MazeStrategy autoSelect(RoomSizeSpec spec) {
        if (spec.isRandom()) {
            return new GrowingTreeStrategy();
        }
        return defaultStrategy();
    }
}


