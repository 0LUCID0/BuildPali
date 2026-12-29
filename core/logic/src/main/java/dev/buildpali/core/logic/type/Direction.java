package dev.buildpali.core.logic.type;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

/**
 * The direction set: the six block directions, {@code me}, and the four that go by the player's facing, used where the
 * sign matters (move, stack, expand, shape facing); {@link #resolve} is the one place those become a block direction.
 */
public enum Direction implements Keyword {
    UP("up", 0, 1, 0),
    DOWN("down", 0, -1, 0),
    NORTH("north", 0, 0, -1),
    SOUTH("south", 0, 0, 1),
    EAST("east", 1, 0, 0),
    WEST("west", -1, 0, 0),
    /** Where the player looks; turned into one of the six by {@link #fromLook}. */
    ME("me", 0, 0, 0),
    /** The horizontal direction the player faces, however far up or down they look. */
    FORWARD("forward", 0, 0, 0),
    BACK("back", 0, 0, 0),
    /** The player's left hand side. */
    LEFT("left", 0, 0, 0),
    RIGHT("right", 0, 0, 0);

    private final String word;
    private final int dx, dy, dz;

    Direction(String word, int dx, int dy, int dz) {
        this.word = word;
        this.dx = dx;
        this.dy = dy;
        this.dz = dz;
    }

    @Override public String word() { return word; }
    @Override public String setName() { return "direction"; }

    public int dx() { return dx; }
    public int dy() { return dy; }
    public int dz() { return dz; }

    /** Whether it depends on where the player looks ({@code me}, {@code forward}, {@code left} ...). */
    public boolean relative() {
        return dx == 0 && dy == 0 && dz == 0;
    }

    /** The block direction this is for a player looking that way; a block direction is itself. */
    public Direction resolve(float yaw, float pitch) {
        switch (this) {
            case ME: return fromLook(yaw, pitch);
            case FORWARD: return fromLook(yaw, 0f);
            case RIGHT: return fromLook(yaw + 90f, 0f);
            case BACK: return fromLook(yaw + 180f, 0f);
            case LEFT: return fromLook(yaw - 90f, 0f);
            default: return this;
        }
    }

    /** The other way along the same axis; null for {@code me}, which has to be resolved first. */
    public Direction opposite() {
        switch (this) {
            case UP: return DOWN;
            case DOWN: return UP;
            case NORTH: return SOUTH;
            case SOUTH: return NORTH;
            case EAST: return WEST;
            case WEST: return EAST;
            case FORWARD: return BACK;
            case BACK: return FORWARD;
            case LEFT: return RIGHT;
            case RIGHT: return LEFT;
            default: return null;
        }
    }

    /** One of the six block directions for {@code word} (a canonical word or word alias, any case); null for a relative or an unknown word. */
    public static Direction block(String word) {
        if (!SET.accepts(word)) return null;
        Direction d = SET.parse(word);
        return d.relative() ? null : d;
    }

    /** The canonical words of the six block directions (no relative ones), for suggestions and choice lists. */
    public static List<String> blockWords() {
        return words(false);
    }

    /** The canonical words of the four horizontal directions ({@code north south east west}). */
    public static List<String> horizontalWords() {
        return words(true);
    }

    /** Every word but {@code up} and {@code down}: what a recipe that stands on the ground takes. */
    public static List<String> groundWords() {
        List<String> out = new ArrayList<>();
        for (Direction d : values()) if (d.dy == 0) out.add(d.word);
        return Collections.unmodifiableList(out);
    }

    private static List<String> words(boolean horizontalOnly) {
        List<String> out = new ArrayList<>();
        for (Direction d : values()) if (!d.relative() && !(horizontalOnly && d.dy != 0)) out.add(d.word);
        return Collections.unmodifiableList(out);
    }

    /** The step of {@code amount} blocks this way, as {@code {dx, dy, dz}}. */
    public int[] times(int amount) {
        return new int[]{dx * amount, dy * amount, dz * amount};
    }

    /** The axis this direction runs along; {@link Axis#ME} for {@code me}, null for the other relative ones (resolve them first). */
    public Axis axis() {
        if (relative()) return this == ME ? Axis.ME : null;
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
