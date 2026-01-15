package dev.buildpali.core.logic.shape.maze;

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
        if (id == null || id.isEmpty()) {
            return new RecursiveBacktrackingStrategy(); // Default
        }

        switch (id.toLowerCase()) {
            case DFS:
            case BACKTRACKER:
                return new RecursiveBacktrackingStrategy();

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
                return new RecursiveBacktrackingStrategy();
        }
    }

    /**
     * Gets the best strategy for the given spec.
     */
    public static MazeStrategy getForSpec(RoomSizeSpec spec, String preferredId) {
        if (preferredId != null && !preferredId.isEmpty()) {
            return get(preferredId);
        }

        // Auto-select based on spec
        if (spec.isRandom()) {
            return new GrowingTreeStrategy(); // Best for random sizes
        } else {
            return new RecursiveBacktrackingStrategy(); // Best for fixed grids
        }
    }

    /**
     * Lists all available strategy IDs.
     */
    public static String[] listAll() {
        return new String[]{DFS, PRIM, DIVISION, GROWING_TREE, KRUSKAL, ELLER};
    }
}

