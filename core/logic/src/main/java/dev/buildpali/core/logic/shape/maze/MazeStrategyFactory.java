package dev.buildpali.core.logic.shape.maze;

/**
 * Picks the grid strategy for a maze algorithm word ({@link MazeAlgorithmKind}); the backtracker for anything that is
 * not a grid algorithm, so a box maze always gets a strategy.
 */
public final class MazeStrategyFactory {

    private MazeStrategyFactory() {}

    /** The strategy for {@code id} (a word of {@link MazeAlgorithmKind#SET}); the backtracker otherwise. */
    public static MazeStrategy get(String id) {
        MazeAlgorithmKind kind = MazeAlgorithmKind.of(id);
        if (kind == null) return new RecursiveBacktrackingStrategy();
        switch (kind) {
            case PRIM: return new PrimsMazeStrategy();
            case DIVISION: return new RecursiveDivisionStrategy();
            case GROW: return new GrowingTreeStrategy();
            case KRUSKAL: return new KruskalMazeStrategy();
            case ELLER: return new EllerMazeStrategy();
            default: return new RecursiveBacktrackingStrategy();
        }
    }
}
