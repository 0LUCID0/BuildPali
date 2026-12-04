package dev.buildpali.gui.platform.fabric.v1_21_1.client.camera;

/**
 * What the viewport's drags and wheel do with the editor camera, one place for the viewport
 * (BuildPaliEditorScreen viewport input) and the guide that names them (the status bar, the settings page). The key presets change
 * keys only; this is the mouse's own setting.
 * <ul>
 *   <li><b>minecraft</b> (the default): a drag turns the view as moving the mouse does in Minecraft - right drag, or
 *       left drag with no tool; middle drag pans; Alt + right drag moves forward / back; Alt + left drag orbits; the
 *       wheel sets the flight speed (as in spectator mode), Alt + wheel moves forward / back. Shift and Ctrl stay
 *       Minecraft's flying keys (down, boost) and no drag uses them.</li>
 *   <li><b>blender</b>: middle drag orbits, Shift + middle pans, Ctrl + middle and the wheel move forward / back; right
 *       drag still looks; Alt + left orbits (Blender's three-button emulation).</li>
 * </ul>
 * Which way each goes (look left/right and up/down, pan grabbing the world or not, the forward / back drag) is set
 * apart ({@link #look}, {@link #pan}, {@link #dolly}).
 */
public final class MouseScheme {

    public enum Action { NONE, LOOK, ORBIT, PAN, DOLLY }

    public static final String MINECRAFT = "minecraft", BLENDER = "blender";
    public static final String AXIOM = "axiom";
    public static final String[] SCHEMES = { MINECRAFT, BLENDER, AXIOM };

    private MouseScheme() {}

    public static String normalize(String scheme) {
        return AXIOM.equals(scheme) ? AXIOM : BLENDER.equals(scheme) ? BLENDER : MINECRAFT;
    }

    /**
     * What a drag of {@code button} (0 left, 1 right, 2 middle) does. {@code noTool}: no tool is armed (a left drag is
     * the tool's otherwise, and NONE here leaves it to the tool).
     */
    public static Action drag(String scheme, int button, boolean alt, boolean shift, boolean ctrl, boolean noTool) {
        if (button < 0 || button > 2) return Action.NONE;
        if (BLENDER.equals(scheme) && alt && button == 0) return Action.ORBIT;
        var action = ViewportBindings.drag(scheme, null, ViewportBindings.chord(button, shift, ctrl, alt));
        if (action == null) return Action.NONE;
        return switch (action) {
            case LOOK -> Action.LOOK;
            case ORBIT -> Action.ORBIT;
            case PAN -> Action.PAN;
            case DOLLY -> Action.DOLLY;
            case USE -> MINECRAFT.equals(normalize(scheme)) && noTool ? Action.LOOK : Action.NONE;
            default -> Action.NONE;
        };
    }

    /** Whether the wheel moves the camera forward / back (else it sets the flight speed, as spectator mode does). */
    public static boolean wheelDollies(String scheme) {
        return BLENDER.equals(normalize(scheme));
    }

    /** Whether the wheel with Alt moves forward / back in small steps (the Minecraft scheme; Blender's wheel already does). */
    public static boolean altWheelDollies(String scheme) {
        return !BLENDER.equals(normalize(scheme));
    }

    /** A look or orbit drag's turn {yaw, pitch} for a mouse move: as the mouse moves in Minecraft, unless inverted. */
    public static double[] look(double dx, double dy, boolean invertX, boolean invertY) {
        return new double[] { invertX ? -dx : dx, invertY ? -dy : dy };
    }

    /**
     * A pan drag's camera move {right, up} in screen units for a mouse move: the view goes the way the mouse goes (drag
     * right, it moves right). Inverted, the world follows the cursor instead (the camera goes the other way).
     */
    public static double[] pan(double dx, double dy, boolean invert) {
        return invert ? new double[] { -dx, dy } : new double[] { dx, -dy };
    }

    /** A forward / back drag's move forward for a mouse move: pushing the mouse away (up) comes closer, unless inverted. */
    public static double dolly(double dy, boolean invert) {
        return invert ? dy : -dy;
    }
}
