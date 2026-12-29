package dev.buildpali.gui.platform.fabric.v1_21_1.client.input;

import dev.buildpali.gui.platform.fabric.v1_21_1.client.camera.ViewportBindings;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.EditorState;
import net.minecraft.client.gui.screen.Screen;

/**
 * Resolves the effective selection combine mode ({@code "new"}, {@code "union"}, {@code "subtract"},
 * {@code "intersect"}), supporting temporary {@code Shift} (union), {@code Alt} (subtract), and
 * {@code Shift+Alt} (intersect) overrides while never stealing modifiers owned by the configured
 * {@link ViewportBindings.Action#USE} chord.
 */
public final class SelectionModeResolver {

    private SelectionModeResolver() {}

    public static String resolve(String configuredMode, boolean shift, boolean alt, int useChord) {
        boolean addMod = shift && (useChord & 4) == 0;
        boolean subMod = alt && (useChord & 16) == 0;
        if (addMod && subMod) return "intersect";
        if (addMod) return "union";
        if (subMod) return "subtract";
        return (configuredMode == null || configuredMode.isBlank()) ? "new" : configuredMode;
    }

    public static String resolveForCurrentInput(EditorState state) {
        if (state == null) return "new";
        int useChord = ViewportBindings.get(state.controlScheme, state.viewportBindings, ViewportBindings.Action.USE);
        return resolve(state.selToolMode, Screen.hasShiftDown(), Screen.hasAltDown(), useChord);
    }

    public static String resolveForActiveStroke(EditorState state) {
        if (state == null) return "new";
        if (state.activeStrokeSelMode != null && !state.activeStrokeSelMode.isBlank()) {
            return state.activeStrokeSelMode;
        }
        return (state.selToolMode == null || state.selToolMode.isBlank()) ? "new" : state.selToolMode;
    }
}
