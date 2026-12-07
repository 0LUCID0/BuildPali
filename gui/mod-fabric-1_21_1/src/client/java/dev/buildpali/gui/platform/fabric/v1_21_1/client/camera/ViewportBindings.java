package dev.buildpali.gui.platform.fabric.v1_21_1.client.camera;

import java.util.Arrays;

/** Viewport chords encode the button (wheel = 3) and Shift/Ctrl/Alt modifier bits. */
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
    private static final int[] MINECRAFT = {0, 2, 1, 16, 2, 17, 19, 11, 7};
    private static final int[] BLENDER = {0, 2, 1, 2, 6, 10, 3, 11, 7};
    private static final int[] AXIOM = {1, 2, 0, 16, 2, 17, 19, 11, 7};

    private ViewportBindings() {}

    public static int chord(int button, boolean shift, boolean ctrl, boolean alt) {
        return button + (shift ? 4 : 0) + (ctrl ? 8 : 0) + (alt ? 16 : 0);
    }

    public static boolean isWheelAction(Action action) {
        return action == Action.ZOOM || action == Action.BRUSH_RADIUS || action == Action.BRUSH_STRENGTH;
    }

    private static int[] defaults(String scheme) {
        return "axiom".equals(scheme) ? AXIOM : "blender".equals(scheme) ? BLENDER : MINECRAFT;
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
        if (bindings == null && "blender".equals(scheme) && chord == 16) return Action.ORBIT;
        if (get(scheme, bindings, Action.PICK) == chord && (chord & 3) == get(scheme, bindings, Action.USE)) return null;
        // Preserve a plain-button gesture with flight modifiers unless an explicit chord owns it.
        for (Action action : Action.values()) {
            if (action != Action.PICK && !isWheelAction(action) && get(scheme, bindings, action) == (chord & 3)) return action;
        }
        return null;
    }
}
