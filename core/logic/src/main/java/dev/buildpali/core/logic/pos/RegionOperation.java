package dev.buildpali.core.logic.pos;
import java.util.Locale;


/**
 * The {@link Direction} region operations take. The operations themselves are in
 * {@link CuboidRegionOperations} (expand, contract, shift, inset, outset) and
 * {@link RegionSetOperations} (union, intersection, clamp); this class used to forward to them.
 */
public final class RegionOperation {

    private RegionOperation() {}

    /**
     * Direction for region operations.
     */
    public enum Direction {
        UP(0, 1, 0),
        DOWN(0, -1, 0),
        NORTH(0, 0, -1),
        SOUTH(0, 0, 1),
        EAST(1, 0, 0),
        WEST(-1, 0, 0);

        private final int dx, dy, dz;

        Direction(int dx, int dy, int dz) {
            this.dx = dx;
            this.dy = dy;
            this.dz = dz;
        }

        public int getDx() { return dx; }
        public int getDy() { return dy; }
        public int getDz() { return dz; }

        public Direction opposite() {
            switch (this) {
                case UP:    return DOWN;
                case DOWN:  return UP;
                case NORTH: return SOUTH;
                case SOUTH: return NORTH;
                case EAST:  return WEST;
                case WEST:  return EAST;
                default:    return this;
            }
        }

        public static Direction fromLookAngle(float pitch, float yaw) {
            if (pitch < -45) return UP;
            if (pitch > 45)  return DOWN;

            yaw = ((yaw % 360) + 360) % 360;
            if (yaw >= 315 || yaw < 45) {
                return SOUTH;
            } else if (yaw >= 45 && yaw < 135) {
                return WEST;
            } else if (yaw >= 135 && yaw < 225) {
                return NORTH;
            } else {
                return EAST;
            }
        }

        public static Direction parse(String input) {
            if (input == null || input.isEmpty()) return null;
            switch (input.toLowerCase(Locale.ROOT)) {
                case "up":
                case "u":
                case "y":
                case "+y":
                    return UP;
                case "down":
                case "d":
                case "-y":
                    return DOWN;
                case "north":
                case "n":
                case "-z":
                    return NORTH;
                case "south":
                case "s":
                case "+z":
                    return SOUTH;
                case "east":
                case "e":
                case "+x":
                    return EAST;
                case "west":
                case "w":
                case "-x":
                    return WEST;
                default:
                    return null;
            }
        }
    }
}
