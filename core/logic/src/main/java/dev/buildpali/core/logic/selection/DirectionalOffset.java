package dev.buildpali.core.logic.selection;

import java.util.Arrays;
import java.util.List;
import java.util.Locale;

/**
 * Parses named directional selection offsets for {@code selection expand|contract north=10 south=3 ...} and
 * {@code selection outset|inset <n> sides=horizontal|vertical}.
 */
public final class DirectionalOffset {

    /** Per-face expansion values (positive expands outward; negative contracts inward). */
    public static final class Spec {
        public final int north;
        public final int south;
        public final int east;
        public final int west;
        public final int up;
        public final int down;

        public Spec(int north, int south, int east, int west, int up, int down) {
            this.north = north;
            this.south = south;
            this.east = east;
            this.west = west;
            this.up = up;
            this.down = down;
        }

        public Spec negate() {
            return new Spec(-north, -south, -east, -west, -up, -down);
        }

        public boolean isZero() {
            return north == 0 && south == 0 && east == 0 && west == 0 && up == 0 && down == 0;
        }
    }

    private DirectionalOffset() {}

    /** Builds a {@link Spec} for {@code outset|inset <n> sides=<all|horizontal|vertical>}. */
    public static Spec forSides(int amount, String sides) {
        String s = sides == null ? "all" : sides.trim().toLowerCase(Locale.ROOT);
        switch (s) {
            case "horizontal":
            case "h":
                return new Spec(amount, amount, amount, amount, 0, 0);
            case "vertical":
            case "v":
                return new Spec(0, 0, 0, 0, amount, amount);
            case "all":
            default:
                return new Spec(amount, amount, amount, amount, amount, amount);
        }
    }

    /**
     * Parses {@code key=value} tokens in any order (for example {@code ["north=10", "south=3", "up=2"]}).
     * Throws {@link IllegalArgumentException} on unknown direction names or non-integer amounts.
     */
    public static Spec parseNamed(List<String> tokens) {
        int north = 0, south = 0, east = 0, west = 0, up = 0, down = 0;
        if (tokens == null) return new Spec(0, 0, 0, 0, 0, 0);
        for (String raw : tokens) {
            if (raw == null || raw.trim().isEmpty()) continue;
            int eq = raw.indexOf('=');
            if (eq <= 0 || eq == raw.length() - 1) {
                throw new IllegalArgumentException("Expected direction=amount, got: " + raw);
            }
            String key = raw.substring(0, eq).trim().toLowerCase(Locale.ROOT);
            int val;
            try {
                val = Integer.parseInt(raw.substring(eq + 1).trim());
            } catch (NumberFormatException e) {
                throw new IllegalArgumentException("Invalid amount for " + key + ": " + raw.substring(eq + 1), e);
            }
            switch (key) {
                case "north":
                case "n":
                    north += val;
                    break;
                case "south":
                case "s":
                    south += val;
                    break;
                case "east":
                case "e":
                    east += val;
                    break;
                case "west":
                case "w":
                    west += val;
                    break;
                case "up":
                case "u":
                    up += val;
                    break;
                case "down":
                case "d":
                    down += val;
                    break;
                default:
                    throw new IllegalArgumentException("Unknown direction: " + key);
            }
        }
        return new Spec(north, south, east, west, up, down);
    }

    /** Convenience overload for varargs calls. */
    public static Spec parseNamed(String... tokens) {
        return parseNamed(Arrays.asList(tokens));
    }
}
