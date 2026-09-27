package dev.buildpali.core.logic.pos;


/**
 * Operations for modifying regions (expand, contract, shift, inset, outset).
 * All methods return new Region instances (immutable pattern).
 * Delegates to specialized operation engines (CuboidRegionOperations, RegionSetOperations).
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
            switch (input.toLowerCase(java.util.Locale.ROOT)) {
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

    // ── Cuboid Transformations ───────────────────────────
    public static Region expand(Region region, Direction direction, int amount) {
        return CuboidRegionOperations.expand(region, direction, amount);
    }

    public static Region expandBoth(Region region, Direction direction, int amount) {
        return CuboidRegionOperations.expandBoth(region, direction, amount);
    }

    public static Region expandHorizontal(Region region, int amount) {
        return CuboidRegionOperations.expandHorizontal(region, amount);
    }

    public static Region expandVertical(Region region, int amount) {
        return CuboidRegionOperations.expandVertical(region, amount);
    }

    public static Region contract(Region region, Direction direction, int amount) {
        return CuboidRegionOperations.contract(region, direction, amount);
    }

    public static Region contractBoth(Region region, Direction direction, int amount) {
        return CuboidRegionOperations.contractBoth(region, direction, amount);
    }

    public static Region shift(Region region, Direction direction, int amount) {
        return CuboidRegionOperations.shift(region, direction, amount);
    }

    public static Region shift(Region region, int dx, int dy, int dz) {
        return CuboidRegionOperations.shift(region, dx, dy, dz);
    }

    public static Region inset(Region region, int amount) {
        return CuboidRegionOperations.inset(region, amount);
    }

    public static Region inset(Region region, int horizontal, int vertical) {
        return CuboidRegionOperations.inset(region, horizontal, vertical);
    }

    public static Region outset(Region region, int amount) {
        return CuboidRegionOperations.outset(region, amount);
    }

    public static Region outset(Region region, int horizontal, int vertical) {
        return CuboidRegionOperations.outset(region, horizontal, vertical);
    }

    // ── Region Set Operations ────────────────────────────
    public static Region union(Region a, Region b) {
        return RegionSetOperations.union(a, b);
    }

    public static Region intersection(Region a, Region b) {
        return RegionSetOperations.intersection(a, b);
    }

    public static Region clampToWorld(Region region, int minY, int maxY) {
        return RegionSetOperations.clampToWorld(region, minY, maxY);
    }
}
