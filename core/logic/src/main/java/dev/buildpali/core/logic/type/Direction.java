package dev.buildpali.core.logic.type;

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

    /** The axis this direction runs along; {@link Axis#ME} for {@code me}. */
    public Axis axis() {
        if (this == ME) return Axis.ME;
        return dx != 0 ? Axis.X : dy != 0 ? Axis.Y : Axis.Z;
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
