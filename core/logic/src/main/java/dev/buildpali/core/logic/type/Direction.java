package dev.buildpali.core.logic.type;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

/**
 * The direction set: the six block directions plus {@code me}, used where the sign matters (move, stack, expand,
 * shape facing); {@link #fromLook} is the one place {@code me} becomes a block direction.
 */
public enum Direction implements Keyword {
    UP("up", 0, 1, 0, "u"),
    DOWN("down", 0, -1, 0, "d"),
    NORTH("north", 0, 0, -1, "n"),
    SOUTH("south", 0, 0, 1, "s"),
    EAST("east", 1, 0, 0, "e"),
    WEST("west", -1, 0, 0, "w"),
    /** Where the player looks; turned into one of the six by {@link #fromLook}. */
    ME("me", 0, 0, 0);

    private final String word;
    private final int dx, dy, dz;
    private final List<String> synonyms;

    Direction(String word, int dx, int dy, int dz, String... synonyms) {
        this.word = word;
        this.dx = dx;
        this.dy = dy;
        this.dz = dz;
        this.synonyms = Collections.unmodifiableList(Arrays.asList(synonyms));
    }

    @Override public String word() { return word; }
    @Override public List<String> synonyms() { return synonyms; }
    @Override public String setName() { return "direction"; }

    public int dx() { return dx; }
    public int dy() { return dy; }
    public int dz() { return dz; }

    /** One of the six block directions for {@code word} (a canonical word or synonym, any case); null for {@code me} or an unknown word. */
    public static Direction block(String word) {
        if (!SET.accepts(word)) return null;
        Direction d = SET.parse(word);
        return d == ME ? null : d;
    }

    /** The canonical words of the six block directions (no {@code me}), for suggestions and choice lists. */
    public static List<String> blockWords() {
        return words(false);
    }

    /** The canonical words of the four horizontal directions ({@code north south east west}). */
    public static List<String> horizontalWords() {
        return words(true);
    }

    private static List<String> words(boolean horizontalOnly) {
        List<String> out = new ArrayList<>();
        for (Direction d : values()) if (d != ME && !(horizontalOnly && d.dy != 0)) out.add(d.word);
        return Collections.unmodifiableList(out);
    }

    /** The step of {@code amount} blocks this way, as {@code {dx, dy, dz}}. */
    public int[] times(int amount) {
        return new int[]{dx * amount, dy * amount, dz * amount};
    }

    /** The axis this direction runs along; {@link Axis#ME} for {@code me}. */
    public Axis axis() {
        if (this == ME) return Axis.ME;
        return dx != 0 ? Axis.X : dy != 0 ? Axis.Y : Axis.Z;
    }

    /**
     * The block direction a vector points along most: up/down when its y part is the largest, then east/west over
     * north/south (a tie between x and z goes to z). Null for the zero vector.
     */
    public static Direction toward(double dx, double dy, double dz) {
        double ax = Math.abs(dx), ay = Math.abs(dy), az = Math.abs(dz);
        if (ax == 0 && ay == 0 && az == 0) return null;
        if (ay > ax && ay > az) return dy > 0 ? UP : DOWN;
        if (ax > az) return dx > 0 ? EAST : WEST;
        return dz > 0 ? SOUTH : NORTH;
    }

    /**
     * The block direction of a look: up or down when the pitch is 45 degrees or steeper, otherwise the horizontal
     * facing of the yaw (Minecraft's: 0 = south, 90 = west, 180 = north, 270 = east).
     */
    public static Direction fromLook(float yaw, float pitch) {
        if (pitch <= -45.0f) return UP;
        if (pitch >= 45.0f) return DOWN;
        int quarter = Math.floorMod(Math.round(yaw / 90.0f), 4);
        switch (quarter) {
            case 0: return SOUTH;
            case 1: return WEST;
            case 2: return NORTH;
            default: return EAST;
        }
    }

    /** The keyword type of this set. */
    public static final KeywordSet<Direction> SET = new KeywordSet<>("direction", Direction.class, Collections.emptyMap());
}
