package dev.buildpali.core.logic.clipboard.transform;

import java.util.HashMap;
import java.util.Map;

/**
 * Helper class for rotating and flipping block-state strings and directional properties.
 */
public final class ClipboardBlockStateHelper {

    private ClipboardBlockStateHelper() {}

    /**
     * Rotates directional block state properties.
     */
    public static String rotateBlockState(String blockState, ClipboardTransform.Rotation rotation) {
        if (rotation == ClipboardTransform.Rotation.NONE) return blockState;

        int bracketStart = blockState.indexOf('[');
        if (bracketStart < 0) return blockState;

        String blockId = blockState.substring(0, bracketStart);
        String propsStr = blockState.substring(bracketStart + 1, blockState.length() - 1);
        Map<String, String> props = parseProperties(propsStr);

        String facing = props.get("facing");
        if (facing != null) {
            props.put("facing", rotateFacing(facing, rotation));
        }

        String axis = props.get("axis");
        if (axis != null) {
            props.put("axis", rotateAxis(axis, rotation));
        }

        String rot = props.get("rotation");
        if (rot != null) {
            props.put("rotation", rotateSignRotation(rot, rotation));
        }

        String shape = props.get("shape");
        if (shape != null) {
            props.put("shape", rotateStairShape(shape, rotation));
        }

        return blockId + "[" + serializeProperties(props) + "]";
    }

    private static String rotateFacing(String facing, ClipboardTransform.Rotation rotation) {
        if (facing.equals("up") || facing.equals("down")) {
            return facing;
        }

        String[] cardinals = { "north", "east", "south", "west" };
        int index = -1;
        for (int i = 0; i < cardinals.length; i++) {
            if (cardinals[i].equals(facing)) {
                index = i;
                break;
            }
        }
        if (index < 0) return facing;

        int rotations = rotation.getDegrees() / 90;
        return cardinals[(index + rotations) % 4];
    }

    private static String rotateAxis(String axis, ClipboardTransform.Rotation rotation) {
        if (axis.equals("y")) return "y";

        if (rotation == ClipboardTransform.Rotation.CW_90 || rotation == ClipboardTransform.Rotation.CW_270) {
            return axis.equals("x") ? "z" : "x";
        }
        return axis;
    }

    private static String rotateSignRotation(String rotationStr, ClipboardTransform.Rotation rotation) {
        try {
            int rot = Integer.parseInt(rotationStr);
            int add = rotation.getDegrees() / 90 * 4;
            return String.valueOf((rot + add) % 16);
        } catch (NumberFormatException e) {
            return rotationStr;
        }
    }

    private static String rotateStairShape(String shape, ClipboardTransform.Rotation rotation) {
        return shape;
    }

    /**
     * Flips directional block state properties.
     */
    public static String flipBlockState(String blockState, ClipboardTransform.FlipAxis axis) {
        int bracketStart = blockState.indexOf('[');
        if (bracketStart < 0) return blockState;

        String blockId = blockState.substring(0, bracketStart);
        String propsStr = blockState.substring(bracketStart + 1, blockState.length() - 1);
        Map<String, String> props = parseProperties(propsStr);

        String facing = props.get("facing");
        if (facing != null) {
            props.put("facing", flipFacing(facing, axis));
        }

        if (axis != ClipboardTransform.FlipAxis.Y) {
            String hinge = props.get("hinge");
            if (hinge != null) {
                props.put("hinge", hinge.equals("left") ? "right" : "left");
            }
        }

        if (axis == ClipboardTransform.FlipAxis.Y) {
            String half = props.get("half");
            if (half != null) {
                if (half.equals("top")) props.put("half", "bottom");
                else if (half.equals("bottom")) props.put("half", "top");
                else if (half.equals("upper")) props.put("half", "lower");
                else if (half.equals("lower")) props.put("half", "upper");
            }
            swapValue(props, "type", "top", "bottom");
            swapValue(props, "face", "floor", "ceiling");
            swapValue(props, "attachment", "floor", "ceiling");
            swapValue(props, "vertical_direction", "up", "down");
            swapValue(props, "hanging", "true", "false");
        }

        if (axis != ClipboardTransform.FlipAxis.Y) {
            String shape = props.get("shape");
            if (shape != null) {
                if (shape.contains("left")) {
                    props.put("shape", shape.replace("left", "right"));
                } else if (shape.contains("right")) {
                    props.put("shape", shape.replace("right", "left"));
                }
            }
        }

        return blockId + "[" + serializeProperties(props) + "]";
    }

    private static void swapValue(Map<String, String> props, String key, String a, String b) {
        String v = props.get(key);
        if (a.equals(v)) props.put(key, b);
        else if (b.equals(v)) props.put(key, a);
    }

    private static String flipFacing(String facing, ClipboardTransform.FlipAxis axis) {
        switch (axis) {
            case X:
                if (facing.equals("east")) return "west";
                if (facing.equals("west")) return "east";
                break;
            case Y:
                if (facing.equals("up")) return "down";
                if (facing.equals("down")) return "up";
                break;
            case Z:
                if (facing.equals("north")) return "south";
                if (facing.equals("south")) return "north";
                break;
        }
        return facing;
    }

    public static Map<String, String> parseProperties(String propsStr) {
        Map<String, String> props = new HashMap<>();
        if (propsStr == null || propsStr.isEmpty()) return props;

        int start = 0;
        int len = propsStr.length();
        while (start < len) {
            int comma = propsStr.indexOf(',', start);
            if (comma < 0) comma = len;
            int eq = propsStr.indexOf('=', start);
            if (eq > start && eq < comma) {
                props.put(propsStr.substring(start, eq).trim(), propsStr.substring(eq + 1, comma).trim());
            }
            start = comma + 1;
        }
        return props;
    }

    public static String serializeProperties(Map<String, String> props) {
        StringBuilder sb = new StringBuilder();
        boolean first = true;
        for (Map.Entry<String, String> entry : props.entrySet()) {
            if (!first) sb.append(",");
            sb.append(entry.getKey()).append("=").append(entry.getValue());
            first = false;
        }
        return sb.toString();
    }

    public static boolean isAir(String blockId) {
        return blockId == null ||
               blockId.equals("minecraft:air") ||
               blockId.equals("air") ||
               blockId.endsWith(":air");
    }
}
