package dev.buildpali.gui.platform.fabric.v1_21_1.client.gizmo;

import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.EditorState;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.panel.PanelConfig;

public final class SelectionGizmoStyleManager {

    private SelectionGizmoStyleManager() {}

    public static EditorState.GizmoRenderStyle normalize(String raw) {
        if (raw == null || raw.isBlank()) {
            return EditorState.GizmoRenderStyle.ARROW;
        }
        try {
            return EditorState.GizmoRenderStyle.valueOf(raw);
        } catch (IllegalArgumentException ignored) {
            return EditorState.GizmoRenderStyle.ARROW;
        }
    }

    public static String label(EditorState.GizmoRenderStyle style) {
        return switch (style) {
            case VOXEL -> "Voxel 큐브 핸들";
            case ARROW -> "Arrow/다이아 핸들";
        };
    }

    public static EditorState.GizmoRenderStyle next(EditorState.GizmoRenderStyle style) {
        return switch (style) {
            case ARROW -> EditorState.GizmoRenderStyle.VOXEL;
            case VOXEL -> EditorState.GizmoRenderStyle.ARROW;
        };
    }

    public static void persist(EditorState.GizmoRenderStyle style) {
        EditorState.get().gizmoRenderStyle = style;
        PanelConfig.SettingsData settings = PanelConfig.loadSettings();
        settings.gizmoRenderStyle = style.name();
        PanelConfig.saveSettings(settings);
    }
}
