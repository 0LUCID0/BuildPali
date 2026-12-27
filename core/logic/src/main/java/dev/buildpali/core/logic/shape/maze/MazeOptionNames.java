package dev.buildpali.core.logic.shape.maze;

/**
 * The maze command's option names and the engine letter each stands for, kept in one table so the command and the GUI
 * that writes maze lines agree on them.
 */
public final class MazeOptionNames {
    private MazeOptionNames() {}

    /** Name, engine letter ("" for none), and values to suggest separated by "|". */
    public static final String[][] OPTIONS = {
        {"algo", "a", String.join("|", MazeAlgorithmKind.words())}, {"shape", "s", "rect|circle|half|quarter"},
        {"entrances", "e", "1|2|4|0|n|n,s|e,w|ne,sw|45d|in|n,in"}, {"levels", "l", "2|3|4"}, {"up", "v", "0.05|0.1|0.2|0.4"},
        {"width", "w", "1|2|3"}, {"seed", "r", "1|42|2026"}, {"loops", "b", "0.1|0.25|0.5"},
        {"goal", "g", "gold_block|diamond_block|beacon|lantern"}, {"climb", "c", "scaffolding|ladder"},
        {"difficulty", "d", "easy|normal|hard"}, {"path", "p", "red_carpet|red_carpet,first|white_carpet|redstone_wire"},
        {"materials", "m", "stone_bricks/mossy_stone_bricks/cracked_stone_bricks|oak_leaves/spruce_leaves"},
        {"height", "h", "3|4|5|8"}, {"at", "", ""}};

    /** The names the engine line takes, as a regex alternation ({@code algo|shape|...}). */
    public static String engineNames() {
        StringBuilder b = new StringBuilder();
        for (String[] o : OPTIONS) if (!o[1].isEmpty()) b.append(b.length() == 0 ? "" : "|").append(o[0]);
        return b.toString();
    }

    /** The engine's key for option {@code name} ("algo" gives 'a'), or null for a name the engine does not take. */
    public static Character key(String name) {
        for (String[] o : OPTIONS) if (o[0].equals(name) && !o[1].isEmpty()) return o[1].charAt(0);
        return null;
    }

    /** The option name for the engine's letter ('a' gives "algo"). */
    public static String name(char letter) {
        for (String[] o : OPTIONS) if (o[1].equals(String.valueOf(letter))) return o[0];
        throw new IllegalArgumentException("no maze option for letter " + letter);
    }
}
