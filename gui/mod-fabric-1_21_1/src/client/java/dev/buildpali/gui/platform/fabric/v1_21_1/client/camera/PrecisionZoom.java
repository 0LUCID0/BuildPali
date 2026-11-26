package dev.buildpali.gui.platform.fabric.v1_21_1.client.camera;

import dev.buildpali.gui.platform.fabric.v1_21_1.client.input.ViewportRaycastManager;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.BuildPaliOwoMainScreen;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.util.BuildPaliKeybindingManager;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.util.InputUtil;
import net.minecraft.util.math.Vec3d;
import org.joml.Quaternionf;
import org.joml.Vector3f;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.input.HeldKeys;
import java.util.Locale;
import net.minecraft.client.gui.widget.TextFieldWidget;

/**
 * Precision zoom: while its key is held in the editor (C), the view narrows to {@link #ZOOM} times, toward the cursor -
 * the editor camera turns so the spot under the cursor stays under it - and letting go goes back. The viewport's reach
 * and the gizmo follow the narrower view (InteractionReach), so far blocks can be pointed at precisely.
 */
public final class PrecisionZoom {

    public static final float ZOOM = 3.0f;

    private static float current = 1.0f;
    private static boolean zooming;
    /** The world direction under the cursor when the zoom began; the camera's yaw and pitch then. */
    private static Vec3d aim;
    private static float yawBefore, pitchBefore;
    /** For the harness: held without the key, with the cursor at this place on screen (-1..1 each way). */
    private static boolean heldForTest;
    private static double[] testNdc;

    private PrecisionZoom() {}

    public static void setHeldForTest(boolean held, double ndcX, double ndcY) {
        heldForTest = held;
        testNdc = held ? new double[]{ ndcX, ndcY } : null;
    }

    public static void setHeldForTest(boolean held) {
        heldForTest = held;
        if (!held) testNdc = null;
    }

    private static double[] ndc() {
        return testNdc != null ? testNdc : ViewportRaycastManager.lastNdc();
    }

    /** For the harness: the aim's yaw/pitch, the camera's, the zoom. */
    public static String debug() {
        return aim == null ? "no aim" : String.format(Locale.ROOT, "aim %.1f/%.1f cam %.1f/%.1f zoom %.2f active %s",
            yawOf(aim), pitchOf(aim), EditorCameraManager.getYaw(1f), EditorCameraManager.getPitch(1f), current, EditorCameraManager.isActive());
    }

    public static boolean isZooming() {
        return zooming;
    }

    private static boolean held(MinecraftClient client) {
        if (heldForTest) return true;
        if (!(client.currentScreen instanceof BuildPaliOwoMainScreen screen)) return false;
        if (screen.getFocused() instanceof TextFieldWidget) return false;   // typing
        var entry = BuildPaliKeybindingManager.get().getEntry("precision_zoom");
        if (entry == null) return false;
        long window = client.getWindow().getHandle();
        return isChordHeld(window, entry.primaryChord()) || isChordHeld(window, entry.secondaryChord());
    }

    private static boolean isChordHeld(long window, BuildPaliKeybindingManager.KeyChord chord) {
        if (chord == null || !chord.isBound()) return false;
        boolean ctrlDown = HeldKeys.isDown(window, org.lwjgl.glfw.GLFW.GLFW_KEY_LEFT_CONTROL)
            || HeldKeys.isDown(window, org.lwjgl.glfw.GLFW.GLFW_KEY_RIGHT_CONTROL);
        boolean shiftDown = HeldKeys.isDown(window, org.lwjgl.glfw.GLFW.GLFW_KEY_LEFT_SHIFT)
            || HeldKeys.isDown(window, org.lwjgl.glfw.GLFW.GLFW_KEY_RIGHT_SHIFT);
        boolean altDown = HeldKeys.isDown(window, org.lwjgl.glfw.GLFW.GLFW_KEY_LEFT_ALT)
            || HeldKeys.isDown(window, org.lwjgl.glfw.GLFW.GLFW_KEY_RIGHT_ALT);
        return chord.useCtrl() == ctrlDown
            && chord.useShift() == shiftDown
            && chord.useAlt() == altDown
            && HeldKeys.isDown(window, chord.keyCode());
    }

    public static void tick(MinecraftClient client) {
        if (client.world == null) return;
        boolean held = held(client);
        if (held && !zooming) {
            zooming = true;
            yawBefore = EditorCameraManager.getYaw(1f);
            pitchBefore = EditorCameraManager.getPitch(1f);
            // where the cursor points now, at the unzoomed view
            double[] ndc = ndc();
            boolean inView = testNdc != null || ViewportRaycastManager.isCursorInViewport();
            aim = ndc == null || !inView ? null : cursorDir(ndc, Math.tan(Math.toRadians(CameraOffsetHelper.baseFov() / current / 2)),
                aspect(client), yawBefore, pitchBefore);
        }
        float target = held ? ZOOM : 1.0f;
        if (!zooming && current == 1.0f) return;   // not ours to touch
        current += (target - current) * 0.45f;
        if (Math.abs(current - target) < 0.01f) current = target;
        CameraOffsetHelper.setFovMultiplier(current);
        if (held && aim != null && EditorCameraManager.isActive()) keepAimUnderCursor(client);
        if (!held && current == 1.0f) {
            zooming = false;
            if (aim != null && EditorCameraManager.isActive()) {
                EditorCameraManager.setView(EditorCameraManager.getPos(), yawBefore, pitchBefore);
            }
            aim = null;
        }
    }

    /** Turns the editor camera so the cursor's ray (at the narrower view) points where it pointed when the zoom began. */
    private static void keepAimUnderCursor(MinecraftClient client) {
        double[] ndc = ndc();
        if (ndc == null) return;
        double fov = CameraOffsetHelper.baseFov() / current;
        double t = Math.tan(Math.toRadians(fov / 2));
        double aspect = aspect(client);
        float yaw = EditorCameraManager.getYaw(1f), pitch = EditorCameraManager.getPitch(1f);
        for (int i = 0; i < 4; i++) {   // a few steps: yaw and pitch move the cursor's ray almost independently
            Vec3d now = cursorDir(ndc, t, aspect, yaw, pitch);
            yaw += (float) (yawOf(aim) - yawOf(now));
            pitch += (float) (pitchOf(aim) - pitchOf(now));
            pitch = Math.max(-89.9f, Math.min(89.9f, pitch));
        }
        EditorCameraManager.setView(EditorCameraManager.getPos(), yaw, pitch);
    }

    private static double aspect(MinecraftClient client) {
        return (double) client.getWindow().getFramebufferWidth() / Math.max(1, client.getWindow().getFramebufferHeight());
    }

    private static Vec3d cursorDir(double[] ndc, double t, double aspect, float yaw, float pitch) {
        Quaternionf rot = new Quaternionf().rotationYXZ((float) Math.PI - yaw * 0.017453292f, -pitch * 0.017453292f, 0f);
        Vector3f v = new Vector3f((float) (ndc[0] * t * aspect), (float) (ndc[1] * t), -1f);
        rot.transform(v);
        v.normalize();
        return new Vec3d(v.x, v.y, v.z);
    }

    private static double yawOf(Vec3d d) {
        return Math.toDegrees(Math.atan2(-d.x, d.z));
    }

    private static double pitchOf(Vec3d d) {
        return Math.toDegrees(-Math.asin(Math.max(-1, Math.min(1, d.y))));
    }
}
