package dev.buildpali.core.logic.shape.maze;

import dev.buildpali.core.logic.type.Keyword;
import dev.buildpali.core.logic.type.KeywordSet;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

/**
 * The maze algorithm set ({@code algo=}): each algorithm's word and old names, and whether it works on any cell graph
 * (rings, cut shapes) or needs a full grid of rows, so the command, GUI and engine read one list.
 */
public enum MazeAlgorithmKind implements Keyword {
    /** Depth-first backtracker: long corridors. */
    DFS("dfs", true, "backtracker"),
    PRIM("prim", true),
    KRUSKAL("kruskal", true),
    /** Growing tree, half newest half random. */
    GROW("grow", true, "growing"),
    /** Recursive division: needs a full grid. */
    DIV("div", false, "division"),
    /** Eller's row-by-row: needs a full grid. */
    ELLER("eller", false),
    /** Rooms split by binary space partition (random room sizes). */
    BSP("bsp", false, "dungeon");

    private final String word;
    private final boolean graph;
    private final List<String> synonyms;

    MazeAlgorithmKind(String word, boolean graph, String... synonyms) {
        this.word = word;
        this.graph = graph;
        this.synonyms = Collections.unmodifiableList(Arrays.asList(synonyms));
    }

    @Override public String word() { return word; }
    @Override public List<String> synonyms() { return synonyms; }
    @Override public String setName() { return "maze_algorithm"; }

    /** Whether it carves any cell graph (rings, a cut shape); the others need full rows and fall back to {@link #DFS}. */
    public boolean onAnyGraph() { return graph; }

    /** The keyword type of this set. */
    public static final KeywordSet<MazeAlgorithmKind> SET =
        new KeywordSet<>("maze_algorithm", MazeAlgorithmKind.class, Collections.emptyMap());

    /** The algorithm for {@code word} (a canonical word or old name, any case); null when unknown or blank. */
    public static MazeAlgorithmKind of(String word) {
        if (word == null) return null;
        String w = word.trim();
        return SET.accepts(w) ? SET.parse(w) : null;
    }

    /** Every canonical word, in the order suggestions and pickers show them. */
    public static List<String> words() {
        return words(false);
    }

    /** The words of the algorithms that carve any cell graph ({@link #onAnyGraph}). */
    public static List<String> anyGraphWords() {
        return words(true);
    }

    private static List<String> words(boolean graphOnly) {
        List<String> out = new ArrayList<>();
        for (MazeAlgorithmKind k : values()) if (!graphOnly || k.graph) out.add(k.word);
        return Collections.unmodifiableList(out);
    }
}
