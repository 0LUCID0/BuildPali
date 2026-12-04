package dev.buildpali.core.platform.fabric.v1_21_1.command;

/**
 * Fixed search radii used when freeing a stuck player and when looking for a nearby safe spot.
 */
public final class CommandConstants {
    private CommandConstants() {}

    public static final int UNSTUCK_HR = 2; // radius for unstuck search (horizontal)
    public static final int UNSTUCK_VR_DOWN = 1; // vertical down search
    public static final int UNSTUCK_VR_UP = 2; // vertical up search

    public static final int DEFAULT_NEARBY_HR = 2;
}

