package dev.buildpali.core.platform.fabric.v1_21_1.clipboard;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Utility for transforming block states during rotation/flip operations.
 * Handles facing, axis, rotation, and other directional properties.
 */
public class BlockStateTransformer {

    private static final Pattern FACING_PATTERN = Pattern.compile("facing=(north|south|east|west|up|down)");
    private static final Pattern AXIS_PATTERN = Pattern.compile("axis=([xyz])");
    private static final Pattern ROTATION_PATTERN = Pattern.compile("rotation=(\\d+)");
    private static final Pattern HALF_PATTERN = Pattern.compile("half=(top|bottom|upper|lower)");
    private static final Pattern HINGE_PATTERN = Pattern.compile("hinge=(left|right)");
    private static final Pattern SHAPE_PATTERN = Pattern.compile("shape=(straight|inner_left|inner_right|outer_left|outer_right)");
    private static final Pattern TYPE_PATTERN = Pattern.compile("type=(top|bottom|double)");
    private static final Pattern RAIL_SHAPE_PATTERN = Pattern.compile("shape=(north_south|east_west|north_east|north_west|south_east|south_west|ascending_north|ascending_south|ascending_east|ascending_west)");
    private static final Pattern MODE_PATTERN = Pattern.compile("mode=(compare|subtract)");
    private static final Pattern DELAY_PATTERN = Pattern.compile("delay=(\\d+)");
    /**
     * Rotate a block state by the given angle (90, 180, 270).
     */
    public static String rotateBlockState(String blockId, int angle) {
        if (angle == 0 || angle == 360) return blockId;

        String result = blockId;

        // Rotate facing property (horizontal only)
        Matcher facingMatcher = FACING_PATTERN.matcher(result);
        if (facingMatcher.find()) {
            String facing = facingMatcher.group(1);
            String newFacing = rotateHorizontalFacing(facing, angle);
            result = result.replace("facing=" + facing, "facing=" + newFacing);
        }

        // Rotate axis property
        Matcher axisMatcher = AXIS_PATTERN.matcher(result);
        if (axisMatcher.find()) {
            String axis = axisMatcher.group(1);
            String newAxis = rotateAxis(axis, angle);
            result = result.replace("axis=" + axis, "axis=" + newAxis);
        }

        // Rotate rotation property (for signs, banners, skulls)
        Matcher rotationMatcher = ROTATION_PATTERN.matcher(result);
        if (rotationMatcher.find()) {
            int rotation = Integer.parseInt(rotationMatcher.group(1));
            int newRotation = rotateRotationValue(rotation, angle);
            result = result.replace("rotation=" + rotation, "rotation=" + newRotation);
        }

        // Rotate shape property (for stairs)
        Matcher shapeMatcher = SHAPE_PATTERN.matcher(result);
        if (shapeMatcher.find()) {
            String shape = shapeMatcher.group(1);
            String newShape = rotateStairShape(shape, angle);
            result = result.replace("shape=" + shape, "shape=" + newShape);
        }

        // Rotate rail shapes (handles normal & ascending rails)
        Matcher railMatcher = RAIL_SHAPE_PATTERN.matcher(result);
        if (railMatcher.find()) {
            String rshape = railMatcher.group(1);
            String newRail = rotateRailShape(rshape, angle);
            result = result.replace("shape=" + rshape, "shape=" + newRail);
        }

        // Ensure comparator/repeater mode/delay preserved (no-op) but included for clarity
        Matcher modeMatcher = MODE_PATTERN.matcher(result);
        if (modeMatcher.find()) {
            // leave as-is
        }
        Matcher delayMatcher = DELAY_PATTERN.matcher(result);
        if (delayMatcher.find()) {
            // leave as-is
        }

        // Preserve waterlogged/open/powered etc. (no change on rotation)
        // Hinge handling: generally hinge stays the same on pure rotation around Y,
        // but for flips the hinge may invert (handled in flipBlockState).

        return result;
    }

    /**
     * Flip a block state along the given direction.
     */
    public static String flipBlockState(String blockId, String direction) {
        String result = blockId;

        // Flip facing property
        Matcher facingMatcher = FACING_PATTERN.matcher(result);
        if (facingMatcher.find()) {
            String facing = facingMatcher.group(1);
            String newFacing = flipFacing(facing, direction);
            result = result.replace("facing=" + facing, "facing=" + newFacing);
        }

        // Flip hinge property (for doors)
        if (direction.equalsIgnoreCase("east") || direction.equalsIgnoreCase("west") || direction.equalsIgnoreCase("north") || direction.equalsIgnoreCase("south")) {
            Matcher hingeMatcher = HINGE_PATTERN.matcher(result);
            if (hingeMatcher.find()) {
                String hinge = hingeMatcher.group(1);
                String newHinge = hinge.equals("left") ? "right" : "left";
                result = result.replace("hinge=" + hinge, "hinge=" + newHinge);
            }
        }

        // Flip 'half' and slab 'type' when flipping vertically
        if (direction.equalsIgnoreCase("up") || direction.equalsIgnoreCase("down")) {
            Matcher halfMatcher = HALF_PATTERN.matcher(result);
            if (halfMatcher.find()) {
                String half = halfMatcher.group(1);
                String newHalf = flipHalf(half);
                result = result.replace("half=" + half, "half=" + newHalf);
            }

            Matcher typeMatcher = TYPE_PATTERN.matcher(result);
            if (typeMatcher.find()) {
                String type = typeMatcher.group(1);
                if (type.equals("top")) result = result.replace("type=top", "type=bottom");
                else if (type.equals("bottom")) result = result.replace("type=bottom", "type=top");
            }
        }

        // Flip shape property (for stairs)
        Matcher shapeMatcher = SHAPE_PATTERN.matcher(result);
        if (shapeMatcher.find()) {
            String shape = shapeMatcher.group(1);
            String newShape = flipStairShape(shape, direction);
            result = result.replace("shape=" + shape, "shape=" + newShape);
        }

        // Flip rail shapes
        Matcher railMatcher = RAIL_SHAPE_PATTERN.matcher(result);
        if (railMatcher.find()) {
            String rshape = railMatcher.group(1);
            String newRail = flipRailShape(rshape, direction);
            result = result.replace("shape=" + rshape, "shape=" + newRail);
        }

        // Flip rotation (for signs, banners)
        Matcher rotationMatcher = ROTATION_PATTERN.matcher(result);
        if (rotationMatcher.find()) {
            int rotation = Integer.parseInt(rotationMatcher.group(1));
            int newRotation = flipRotationValue(rotation, direction);
            result = result.replace("rotation=" + rotation, "rotation=" + newRotation);
        }

        // Preserve comparator mode and repeater delay explicitly (no-op preserved)
        Matcher modeMatcher2 = MODE_PATTERN.matcher(result);
        if (modeMatcher2.find()) {
            // no-op
        }
        Matcher delayMatcher2 = DELAY_PATTERN.matcher(result);
        if (delayMatcher2.find()) {
            // no-op
        }

        return result;
    }

    private static String rotateHorizontalFacing(String facing, int angle) {
        // Only rotate horizontal facings
        if (facing.equals("up") || facing.equals("down")) return facing;

        String[] order = {"north", "east", "south", "west"};
        int index = -1;
        for (int i = 0; i < order.length; i++) {
            if (order[i].equals(facing)) {
                index = i;
                break;
            }
        }
        if (index == -1) return facing;

        int steps = ((angle % 360) + 360) % 360 / 90;
        int newIndex = (index + steps) % 4;
        return order[newIndex];
    }

    private static String rotateAxis(String axis, int angle) {
        // Y axis doesn't change with horizontal rotation
        if (axis.equals("y")) return axis;

        // 90 or 270 degrees swaps X and Z
        if (angle == 90 || angle == 270) {
            return axis.equals("x") ? "z" : "x";
        }
        // 180 degrees keeps the same
        return axis;
    }

    private static int rotateRotationValue(int rotation, int angle) {
        // Rotation is 0-15 (16 directions), each step is 22.5 degrees
        int steps = ((angle % 360) + 360) % 360 / 90 * 4; // 4 rotation steps per 90 degrees
        return (rotation + steps) % 16;
    }

    private static String rotateStairShape(String shape, int angle) {
        // For 180 degrees, inner_left stays inner_left (direction changes via facing)
        if (angle == 180) return shape;

        // For 90 or 270, swap left/right
        if (angle == 90 || angle == 270) {
            if (shape.contains("left")) return shape.replace("left", "right");
            if (shape.contains("right")) return shape.replace("right", "left");
            return shape;
        }

        return shape;
    }

    private static String flipFacing(String facing, String direction) {
        switch (direction.toLowerCase()) {
            case "north":
            case "south":
                // Flip north/south
                if (facing.equals("north")) return "south";
                if (facing.equals("south")) return "north";
                break;
            case "east":
            case "west":
                // Flip east/west
                if (facing.equals("east")) return "west";
                if (facing.equals("west")) return "east";
                break;
            case "up":
            case "down":
                // Flip up/down
                if (facing.equals("up")) return "down";
                if (facing.equals("down")) return "up";
                break;
        }
        return facing;
    }

    private static String flipStairShape(String shape, String direction) {
        if (shape.equals("straight")) return shape;

        // Flip left/right for east/west flip and north/south flip
        if (direction.equalsIgnoreCase("east") || direction.equalsIgnoreCase("west") ||
            direction.equalsIgnoreCase("north") || direction.equalsIgnoreCase("south")) {
            if (shape.contains("left")) return shape.replace("left", "right");
            if (shape.contains("right")) return shape.replace("right", "left");
        }

        return shape;
    }

    private static int flipRotationValue(int rotation, String direction) {
        // Rotation 0 = south, 4 = west, 8 = north, 12 = east
        switch (direction.toLowerCase()) {
            case "north":
            case "south":
                // Mirror along north-south axis: rotation becomes (16 - rotation) % 16
                return (16 - rotation) % 16;
            case "east":
            case "west":
                // Mirror along east-west axis: rotation becomes (8 - rotation + 16) % 16
                return (8 - rotation + 16) % 16;
            default:
                return rotation;
        }
    }

    private static String flipHalf(String half) {
        if (half == null) return null;
        switch (half) {
            case "top": return "bottom";
            case "bottom": return "top";
            case "upper": return "lower";
            case "lower": return "upper";
            default: return half;
        }
    }

    // Helper to rotate composite rail shape strings like "north_east" or "ascending_north"
    private static String rotateRailShape(String shape, int angle) {
        if (angle == 0 || angle == 360) return shape;
        // keep 'ascending_' prefix if present
        String prefix = "";
        String core = shape;
        if (shape.startsWith("ascending_")) {
            prefix = "ascending_";
            core = shape.substring("ascending_".length());
        }
        String[] parts = core.split("_");
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < parts.length; i++) {
            String p = parts[i];
            String rotated = rotateHorizontalFacing(p, angle);
            if (i > 0) sb.append("_");
            sb.append(rotated);
        }
        return prefix + sb.toString();
    }

    private static String flipRailShape(String shape, String direction) {
        // flip each facing token
        String prefix = "";
        String core = shape;
        if (shape.startsWith("ascending_")) {
            prefix = "ascending_";
            core = shape.substring("ascending_".length());
        }
        String[] parts = core.split("_");
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < parts.length; i++) {
            String p = parts[i];
            String flipped = flipFacing(p, direction);
            if (i > 0) sb.append("_");
            sb.append(flipped);
        }
        return prefix + sb.toString();
    }
}
