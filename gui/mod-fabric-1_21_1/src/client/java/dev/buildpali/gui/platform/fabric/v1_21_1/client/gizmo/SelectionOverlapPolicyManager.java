package dev.buildpali.gui.platform.fabric.v1_21_1.client.gizmo;

import dev.buildpali.gui.platform.fabric.v1_21_1.client.config.EditorConfigPersistenceManager;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.EditorState;
import net.minecraft.text.Text;

/**
 * Decides what happens when a moved selection would overlap blocks (ask, always allow, always cancel), and saves that
 * choice.
 */
public final class SelectionOverlapPolicyManager {

    private SelectionOverlapPolicyManager() {}

    public static EditorState.OverlapResolutionPolicy normalize(String raw) {
        if (raw == null || raw.isBlank()) {
            return EditorState.OverlapResolutionPolicy.ASK;
        }
        try {
            return EditorState.OverlapResolutionPolicy.valueOf(raw);
        } catch (IllegalArgumentException ignored) {
            return EditorState.OverlapResolutionPolicy.ASK;
        }
    }

    public static String label(EditorState.OverlapResolutionPolicy policy) {
        return switch (policy) {
            case ALWAYS_ALLOW -> Text.translatable("gui.gizmo.overlap.always_allow").getString();
            case ALWAYS_CANCEL -> Text.translatable("gui.gizmo.overlap.always_cancel").getString();
            case ASK -> Text.translatable("gui.gizmo.overlap.ask").getString();
        };
    }

    public static EditorState.OverlapResolutionPolicy next(EditorState.OverlapResolutionPolicy policy) {
        return switch (policy) {
            case ASK -> EditorState.OverlapResolutionPolicy.ALWAYS_ALLOW;
            case ALWAYS_ALLOW -> EditorState.OverlapResolutionPolicy.ALWAYS_CANCEL;
            case ALWAYS_CANCEL -> EditorState.OverlapResolutionPolicy.ASK;
        };
    }

    public static void persist(EditorState.OverlapResolutionPolicy policy) {
        EditorState.get().overlapResolutionPolicy = policy;
        EditorConfigPersistenceManager.autoSaveSettings();
    }
}
