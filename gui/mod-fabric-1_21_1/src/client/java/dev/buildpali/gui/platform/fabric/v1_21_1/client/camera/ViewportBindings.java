package dev.buildpali.gui.platform.fabric.v1_21_1.client.camera;

import java.util.Arrays;

/**
 * Which button, wheel and modifier keys do what in the viewport, for each control scheme and as the user changed it.
 *
 * <p>A chord is the button (left 0, right 1, middle 2, wheel 3) plus Shift 4, Ctrl 8 and Alt 16.</p>
 */
public final class ViewportBindings {
    public enum Action {
        USE("gui.settings.mouse.action.use"), PICK("gui.settings.mouse.action.pick"),
        LOOK("gui.settings.mouse.action.look"), ORBIT("gui.settings.mouse.action.orbit"),
        PAN("gui.settings.mouse.action.pan"), DOLLY("gui.settings.mouse.action.dolly"),
        ZOOM("gui.settings.mouse.action.zoom"),
        BRUSH_RADIUS("gui.settings.mouse.action.brush_radius"),
        BRUSH_STRENGTH("gui.settings.mouse.action.brush_strength");

        public final String langKey;
        Action(String langKey) { this.langKey = langKey; }
    }
    /** The scheme the editor starts with: the left button looks around, the right one uses the tool. */
    public static final String STANDARD = "standard";
    public static final String BLENDER = "blender";
    private static final int[] STANDARD_CHORDS = {1, 2, 0, 16, 2, 17, 19, 11, 7};
    private static final int[] BLENDER_CHORDS = {0, 2, 1, 2, 6, 10, 3, 11, 7};

    private ViewportBindings() {}

    public static int chord(int button, boolean shift, boolean ctrl, boolean alt) {
        return button + (shift ? 4 : 0) + (ctrl ? 8 : 0) + (alt ? 16 : 0);
    }

    public static boolean isWheelAction(Action action) {
        return action == Action.ZOOM || action == Action.BRUSH_RADIUS || action == Action.BRUSH_STRENGTH;
    }

    private static int[] defaults(String scheme) {
        return BLENDER.equals(scheme) ? BLENDER_CHORDS : STANDARD_CHORDS;
    }

    /** Whether the tool and the look drag have each other's button. */
    public static boolean swapped(String scheme, int[] bindings) {
        return get(scheme, bindings, Action.USE) == get(scheme, null, Action.LOOK)
            && get(scheme, bindings, Action.LOOK) == get(scheme, null, Action.USE);
    }

    /** The bindings with the tool's and the look drag's buttons exchanged; null when that is the scheme as it comes. */
    public static int[] swap(String scheme, int[] bindings) {
        int use = get(scheme, bindings, Action.USE), look = get(scheme, bindings, Action.LOOK);
        int[] result = bind(scheme, bind(scheme, bindings, Action.USE, look), Action.LOOK, use);
        // a pick sharing the look drag's button goes with it: the tool leaves it no room
        if (get(scheme, bindings, Action.PICK) == look) result[Action.PICK.ordinal()] = use;
        return Arrays.equals(result, defaults(scheme)) ? null : result;
    }

    /** Whether the tool's button looks around while no tool is in hand (Blender's left button does nothing then). */
    public static boolean looksWithoutTool(String scheme) {
        return !BLENDER.equals(scheme);
    }

    public static int get(String scheme, int[] bindings, Action action) {
        int i = action.ordinal();
        return bindings != null && i < bindings.length ? bindings[i] : defaults(scheme)[i];
    }

    public static int[] bind(String scheme, int[] bindings, Action action, int chord) {
        int[] def = defaults(scheme);
        int[] result = Arrays.copyOf(def, def.length);
        if (bindings != null) {
            System.arraycopy(bindings, 0, result, 0, Math.min(bindings.length, result.length));
        }
        result[action.ordinal()] = chord;
        return result;
    }

    public static boolean available(String scheme, int[] bindings, Action action, int chord) {
        for (Action other : Action.values()) {
            if (other == action || get(scheme, bindings, other) != chord) continue;
            // Picking on release and dragging the camera may share a button.
            if ((other == Action.PICK || action == Action.PICK) && other != Action.USE && action != Action.USE) continue;
            return false;
        }
        return true;
    }

    public static Action drag(String scheme, int[] bindings, int chord) {
        for (Action action : Action.values()) {
            if (action != Action.PICK && !isWheelAction(action) && get(scheme, bindings, action) == chord) return action;
        }
        if (bindings == null && BLENDER.equals(scheme) && chord == 16) return Action.ORBIT;
        if (get(scheme, bindings, Action.PICK) == chord && (chord & 3) == get(scheme, bindings, Action.USE)) return null;
        // Preserve a plain-button gesture with flight modifiers unless an explicit chord owns it.
        for (Action action : Action.values()) {
            if (action != Action.PICK && !isWheelAction(action) && get(scheme, bindings, action) == (chord & 3)) return action;
        }
        return null;
    }
}
