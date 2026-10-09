package dev.buildpali.core.logic.shape.maze;

/**
 * How a maze's openings look, the same for every shape: how wide doorways and passages between rooms are ({@code -w};
 * default 2, never wider than the room, and at least 2 on a curve where a 1-wide cut can come out as a staircase that
 * cannot be walked), and in a maze of several levels the share of rooms with a way up ({@code -v}; default 10%).
 */
public final class MazeStyle {

    /** The usual doorway: 2 wide. */
    public static final int DEFAULT_DOOR = 2;
    /** The usual share of rooms on a level with a way up to the next. */
    public static final double DEFAULT_UP_SHARE = 0.10;
    /** The defaults. */
    public static final MazeStyle DEFAULT = new MazeStyle(DEFAULT_DOOR, DEFAULT_UP_SHARE);

    private final int door;
    private final double upShare;

    public MazeStyle(int door, double upShare) {
        this.door = Math.max(1, door);
        this.upShare = Math.max(0, Math.min(1, upShare));
    }

    /** The doorway asked for (before fitting it to a room). */
    public int door() { return door; }

    /** The doorway in a box-style maze with {@code room}-wide rooms. */
    public int doorFor(int room) { return Math.max(1, Math.min(door, room)); }

    /** The doorway in a round maze: at least 2 (see the class note), at most the room. */
    public int curvedDoorFor(int room) { return Math.max(2, Math.min(door, room)); }

    /** The share of rooms with a way up, 0..1. */
    public double upShare() { return upShare; }
}
