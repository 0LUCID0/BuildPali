package dev.buildpali.core.logic.pos;

/**
 * Operations for modifying regions (expand, contract, shift, inset, outset).
 * All methods return new Region instances (immutable pattern).
 *
 * <h2>Commands Supported</h2>
 * <ul>
 *   <li>{@code /bp expand <amount> [direction]} - Expand region in a direction</li>
 *   <li>{@code /bp contract <amount> [direction]} - Contract region in a direction</li>
 *   <li>{@code /bp shift <amount> [direction]} - Move region without changing size</li>
 *   <li>{@code /bp inset <amount>} - Contract all faces inward</li>
 *   <li>{@code /bp outset <amount>} - Expand all faces outward</li>
 * </ul>
 *
 * @author BuildPali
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

        /**
         * Gets the opposite direction.
         */
        public Direction opposite() {
            switch (this) {
                case UP: return DOWN;
                case DOWN: return UP;
                case NORTH: return SOUTH;
                case SOUTH: return NORTH;
                case EAST: return WEST;
                case WEST: return EAST;
                default: return this;
            }
        }

        /**
         * Determines direction from player's pitch and yaw.
         *
         * @param pitch vertical rotation (-90 to 90, negative = looking up)
         * @param yaw horizontal rotation (0 = south, 90 = west, etc.)
         * @return the closest cardinal direction
         */
        public static Direction fromLookAngle(float pitch, float yaw) {
            // Check vertical first (if looking steeply up or down)
            if (pitch < -45) {
                return UP;
            }
            if (pitch > 45) {
                return DOWN;
            }

            // Normalize yaw to 0-360
            yaw = ((yaw % 360) + 360) % 360;

            // Determine horizontal direction
            // 0 = South, 90 = West, 180 = North, 270 = East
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

        /**
         * Parses a direction from a string.
         *
         * @param input direction string (case-insensitive)
         * @return the direction, or null if not recognized
         */
        public static Direction parse(String input) {
            if (input == null || input.isEmpty()) {
                return null;
            }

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
                case "me":
                case "forward":
                case "f":
                    return null; // Requires player look direction
                case "back":
                case "b":
                    return null; // Requires player look direction (opposite)
                default:
                    return null;
            }
        }
    }

    // ========================================================================
    // Expand Operation
    // ========================================================================

    /**
     * Expands a region in the specified direction.
     * Moves the face of the cuboid in the given direction.
     *
     * <p>Example: expand(region, UP, 5) increases maxY by 5</p>
     *
     * @param region the region to expand
     * @param direction the direction to expand
     * @param amount the amount to expand (positive)
     * @return a new expanded region
     */
    public static Region expand(Region region, Direction direction, int amount) {
        if (amount < 0) {
            // Negative expand = contract in opposite direction
            return contract(region, direction.opposite(), -amount);
        }

        int minX = region.getMinX();
        int minY = region.getMinY();
        int minZ = region.getMinZ();
        int maxX = region.getMaxX();
        int maxY = region.getMaxY();
        int maxZ = region.getMaxZ();

        switch (direction) {
            case UP:
                maxY += amount;
                break;
            case DOWN:
                minY -= amount;
                break;
            case NORTH:
                minZ -= amount;
                break;
            case SOUTH:
                maxZ += amount;
                break;
            case EAST:
                maxX += amount;
                break;
            case WEST:
                minX -= amount;
                break;
        }

        return Region.of(minX, minY, minZ, maxX, maxY, maxZ);
    }

    /**
     * Expands a region in two opposite directions (symmetrically).
     *
     * @param region the region to expand
     * @param direction the primary direction (will also expand in opposite)
     * @param amount the amount to expand on each side
     * @return a new expanded region
     */
    public static Region expandBoth(Region region, Direction direction, int amount) {
        Region expanded = expand(region, direction, amount);
        return expand(expanded, direction.opposite(), amount);
    }

    /**
     * Expands a region in all horizontal directions (N, S, E, W).
     *
     * @param region the region to expand
     * @param amount the amount to expand
     * @return a new expanded region
     */
    public static Region expandHorizontal(Region region, int amount) {
        return Region.of(
            region.getMinX() - amount,
            region.getMinY(),
            region.getMinZ() - amount,
            region.getMaxX() + amount,
            region.getMaxY(),
            region.getMaxZ() + amount
        );
    }

    /**
     * Expands a region in all vertical directions (UP, DOWN).
     *
     * @param region the region to expand
     * @param amount the amount to expand
     * @return a new expanded region
     */
    public static Region expandVertical(Region region, int amount) {
        return Region.of(
            region.getMinX(),
            region.getMinY() - amount,
            region.getMinZ(),
            region.getMaxX(),
            region.getMaxY() + amount,
            region.getMaxZ()
        );
    }

    // ========================================================================
    // Contract Operation
    // ========================================================================

    /**
     * Contracts a region in the specified direction.
     * Moves the face of the cuboid inward.
     *
     * <p>Example: contract(region, UP, 5) decreases maxY by 5</p>
     *
     * @param region the region to contract
     * @param direction the direction to contract from
     * @param amount the amount to contract (positive)
     * @return a new contracted region
     */
    public static Region contract(Region region, Direction direction, int amount) {
        if (amount < 0) {
            // Negative contract = expand in opposite direction
            return expand(region, direction.opposite(), -amount);
        }

        int minX = region.getMinX();
        int minY = region.getMinY();
        int minZ = region.getMinZ();
        int maxX = region.getMaxX();
        int maxY = region.getMaxY();
        int maxZ = region.getMaxZ();

        switch (direction) {
            case UP:
                maxY = Math.max(minY, maxY - amount);
                break;
            case DOWN:
                minY = Math.min(maxY, minY + amount);
                break;
            case NORTH:
                minZ = Math.min(maxZ, minZ + amount);
                break;
            case SOUTH:
                maxZ = Math.max(minZ, maxZ - amount);
                break;
            case EAST:
                maxX = Math.max(minX, maxX - amount);
                break;
            case WEST:
                minX = Math.min(maxX, minX + amount);
                break;
        }

        return Region.of(minX, minY, minZ, maxX, maxY, maxZ);
    }

    /**
     * Contracts a region in two opposite directions (symmetrically).
     *
     * @param region the region to contract
     * @param direction the primary direction
     * @param amount the amount to contract on each side
     * @return a new contracted region
     */
    public static Region contractBoth(Region region, Direction direction, int amount) {
        Region contracted = contract(region, direction, amount);
        return contract(contracted, direction.opposite(), amount);
    }

    // ========================================================================
    // Shift Operation
    // ========================================================================

    /**
     * Shifts (moves) a region in the specified direction without changing its size.
     *
     * @param region the region to shift
     * @param direction the direction to shift
     * @param amount the amount to shift
     * @return a new shifted region
     */
    public static Region shift(Region region, Direction direction, int amount) {
        int dx = direction.getDx() * amount;
        int dy = direction.getDy() * amount;
        int dz = direction.getDz() * amount;

        return Region.of(
            region.getMinX() + dx,
            region.getMinY() + dy,
            region.getMinZ() + dz,
            region.getMaxX() + dx,
            region.getMaxY() + dy,
            region.getMaxZ() + dz
        );
    }

    /**
     * Shifts a region by explicit offsets.
     *
     * @param region the region to shift
     * @param dx X offset
     * @param dy Y offset
     * @param dz Z offset
     * @return a new shifted region
     */
    public static Region shift(Region region, int dx, int dy, int dz) {
        return Region.of(
            region.getMinX() + dx,
            region.getMinY() + dy,
            region.getMinZ() + dz,
            region.getMaxX() + dx,
            region.getMaxY() + dy,
            region.getMaxZ() + dz
        );
    }

    // ========================================================================
    // Inset / Outset Operations
    // ========================================================================

    /**
     * Insets a region - contracts all faces inward by the specified amount.
     * Equivalent to /bp contract in all 6 directions.
     *
     * @param region the region to inset
     * @param amount the amount to inset
     * @return a new inset region
     */
    public static Region inset(Region region, int amount) {
        int minX = Math.min(region.getMaxX(), region.getMinX() + amount);
        int minY = Math.min(region.getMaxY(), region.getMinY() + amount);
        int minZ = Math.min(region.getMaxZ(), region.getMinZ() + amount);
        int maxX = Math.max(minX, region.getMaxX() - amount);
        int maxY = Math.max(minY, region.getMaxY() - amount);
        int maxZ = Math.max(minZ, region.getMaxZ() - amount);

        return Region.of(minX, minY, minZ, maxX, maxY, maxZ);
    }

    /**
     * Insets a region with separate horizontal and vertical amounts.
     *
     * @param region the region to inset
     * @param horizontal horizontal inset amount
     * @param vertical vertical inset amount
     * @return a new inset region
     */
    public static Region inset(Region region, int horizontal, int vertical) {
        int minX = Math.min(region.getMaxX(), region.getMinX() + horizontal);
        int minY = Math.min(region.getMaxY(), region.getMinY() + vertical);
        int minZ = Math.min(region.getMaxZ(), region.getMinZ() + horizontal);
        int maxX = Math.max(minX, region.getMaxX() - horizontal);
        int maxY = Math.max(minY, region.getMaxY() - vertical);
        int maxZ = Math.max(minZ, region.getMaxZ() - horizontal);

        return Region.of(minX, minY, minZ, maxX, maxY, maxZ);
    }

    /**
     * Outsets a region - expands all faces outward by the specified amount.
     * Equivalent to /bp expand in all 6 directions.
     *
     * @param region the region to outset
     * @param amount the amount to outset
     * @return a new outset region
     */
    public static Region outset(Region region, int amount) {
        return Region.of(
            region.getMinX() - amount,
            region.getMinY() - amount,
            region.getMinZ() - amount,
            region.getMaxX() + amount,
            region.getMaxY() + amount,
            region.getMaxZ() + amount
        );
    }

    /**
     * Outsets a region with separate horizontal and vertical amounts.
     *
     * @param region the region to outset
     * @param horizontal horizontal outset amount
     * @param vertical vertical outset amount
     * @return a new outset region
     */
    public static Region outset(Region region, int horizontal, int vertical) {
        return Region.of(
            region.getMinX() - horizontal,
            region.getMinY() - vertical,
            region.getMinZ() - horizontal,
            region.getMaxX() + horizontal,
            region.getMaxY() + vertical,
            region.getMaxZ() + horizontal
        );
    }

    // ========================================================================
    // Utility Operations
    // ========================================================================

    /**
     * Gets the union of two regions (smallest region containing both).
     *
     * @param a first region
     * @param b second region
     * @return the union region
     */
    public static Region union(Region a, Region b) {
        return Region.of(
            Math.min(a.getMinX(), b.getMinX()),
            Math.min(a.getMinY(), b.getMinY()),
            Math.min(a.getMinZ(), b.getMinZ()),
            Math.max(a.getMaxX(), b.getMaxX()),
            Math.max(a.getMaxY(), b.getMaxY()),
            Math.max(a.getMaxZ(), b.getMaxZ())
        );
    }

    /**
     * Gets the intersection of two regions (overlap area).
     * Returns null if regions don't intersect.
     *
     * @param a first region
     * @param b second region
     * @return the intersection region, or null if no intersection
     */
    public static Region intersection(Region a, Region b) {
        int minX = Math.max(a.getMinX(), b.getMinX());
        int minY = Math.max(a.getMinY(), b.getMinY());
        int minZ = Math.max(a.getMinZ(), b.getMinZ());
        int maxX = Math.min(a.getMaxX(), b.getMaxX());
        int maxY = Math.min(a.getMaxY(), b.getMaxY());
        int maxZ = Math.min(a.getMaxZ(), b.getMaxZ());

        if (minX > maxX || minY > maxY || minZ > maxZ) {
            return null; // No intersection
        }

        return Region.of(minX, minY, minZ, maxX, maxY, maxZ);
    }

    /**
     * Clamps a region to world bounds.
     *
     * @param region the region to clamp
     * @param minY minimum Y coordinate (e.g., -64)
     * @param maxY maximum Y coordinate (e.g., 320)
     * @return a new clamped region
     */
    public static Region clampToWorld(Region region, int minY, int maxY) {
        return Region.of(
            region.getMinX(),
            Math.max(minY, region.getMinY()),
            region.getMinZ(),
            region.getMaxX(),
            Math.min(maxY, region.getMaxY()),
            region.getMaxZ()
        );
    }
}

