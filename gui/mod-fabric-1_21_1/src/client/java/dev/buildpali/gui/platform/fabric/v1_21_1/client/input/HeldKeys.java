package dev.buildpali.gui.platform.fabric.v1_21_1.client.input;

import net.minecraft.client.util.InputUtil;
import org.lwjgl.glfw.GLFW;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

/**
 * The keys held down, as the key events said (press, release), next to the keyboard's own state. The editor's held
 * keys (precision zoom, the free camera's flight, the in-game Alt shortcuts) read the keyboard directly; with this they
 * also follow the key events, so a key event the game is handed (the editor harness drives the editor that way) holds
 * a key down as a real one does.
 *
 * <p>It also tells the flight a shortcut from flying: a key pressed with Ctrl or Alt down (Ctrl+D, Ctrl+S) is the
 * shortcut's until it is let go, and Shift flies down only once held a moment on its own (Shift+R's Shift is not a
 * dive).</p>
 */
public final class HeldKeys {

    private static final Set<Integer> HELD = ConcurrentHashMap.newKeySet();
    /** Keys pressed with Ctrl or Alt down: a shortcut's, not the flight's, until let go. */
    private static final Set<Integer> SHORTCUT = ConcurrentHashMap.newKeySet();
    /** How long Shift is held on its own before it flies down. */
    private static final long SHIFT_ALONE_MS = 150;
    private static volatile long shiftSince;
    private static volatile boolean shiftForShortcut;

    private HeldKeys() {}

    /** A key event from the game's keyboard handler. */
    public static void onKey(int key, int action, int mods) {
        if (action == GLFW.GLFW_PRESS) {
            HELD.add(key);
            if ((mods & (GLFW.GLFW_MOD_CONTROL | GLFW.GLFW_MOD_ALT)) != 0) SHORTCUT.add(key);
            if (key == GLFW.GLFW_KEY_LEFT_SHIFT) {
                shiftSince = System.currentTimeMillis();
                shiftForShortcut = false;
            } else if (HELD.contains(GLFW.GLFW_KEY_LEFT_SHIFT) && !isFlightKey(key)) {
                shiftForShortcut = true;   // Shift+R: the Shift was a modifier
            }
        } else if (action == GLFW.GLFW_RELEASE) {
            HELD.remove(key);
            SHORTCUT.remove(key);
        }
    }

    /**
     * A mouse button went down: a Shift held now is a modifier (Shift + click, Shift + middle drag), not a flight
     * down - the camera sank while it was held for the click.
     */
    public static void onMouseButton() {
        if (HELD.contains(GLFW.GLFW_KEY_LEFT_SHIFT)) shiftForShortcut = true;
    }

    public static void onKey(int key, int action) {
        onKey(key, action, 0);
    }

    private static boolean isFlightKey(int key) {
        return key == GLFW.GLFW_KEY_W || key == GLFW.GLFW_KEY_A || key == GLFW.GLFW_KEY_S || key == GLFW.GLFW_KEY_D
            || key == GLFW.GLFW_KEY_SPACE || key == GLFW.GLFW_KEY_LEFT_CONTROL;
    }

    /** Whether {@code key}'s last event was a press (the events alone, not the keyboard's state). */
    public static boolean heldByEvents(int key) {
        return HELD.contains(key);
    }

    /** Whether {@code key} is down: its last event was a press, or the keyboard says so. */
    public static boolean isDown(long window, int key) {
        return HELD.contains(key) || InputUtil.isKeyPressed(window, key);
    }

    /** {@code key} down for flying: down, and not pressed as part of a Ctrl/Alt shortcut. */
    public static boolean flies(long window, int key) {
        return isDown(window, key) && !SHORTCUT.contains(key);
    }

    /** Shift down for flying down: held a moment on its own, no other key pressed with it. */
    public static boolean fliesDown(long window) {
        if (!isDown(window, GLFW.GLFW_KEY_LEFT_SHIFT)) return false;
        if (!HELD.contains(GLFW.GLFW_KEY_LEFT_SHIFT)) return true;   // held before the events were seen
        return !shiftForShortcut && System.currentTimeMillis() - shiftSince >= SHIFT_ALONE_MS;
    }

    /** The keys held by events (for the harness's failure lines). */
    public static String debug() {
        return HELD.toString();
    }

    /** Nothing held (the window lost focus: its releases go elsewhere). */
    public static void clear() {
        HELD.clear();
        SHORTCUT.clear();
    }
}
