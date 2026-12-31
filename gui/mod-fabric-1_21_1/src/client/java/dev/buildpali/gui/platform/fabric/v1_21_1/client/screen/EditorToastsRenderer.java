package dev.buildpali.gui.platform.fabric.v1_21_1.client.screen;

import dev.buildpali.gui.platform.fabric.v1_21_1.client.imgui.ImGuiFit;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.imgui.ImGuiLayoutState;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.imgui.panels.ImGuiWidgets;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.ui.ToastNotificationManager;
import imgui.ImGui;
import imgui.flag.ImGuiCond;
import imgui.flag.ImGuiStyleVar;
import imgui.flag.ImGuiWindowFlags;

import static dev.buildpali.gui.platform.fabric.v1_21_1.client.imgui.panels.ImGuiWidgets.txt;

/**
 * Renders transient toast notifications anchored inside the viewport's top-right edge.
 */
final class EditorToastsRenderer {

    private EditorToastsRenderer() {}

    static void draw(ImGuiLayoutState.Rect viewport) {
        ToastNotificationManager mgr = ToastNotificationManager.getInstance();
        var toasts = mgr.getSnapshot();
        if (toasts.isEmpty()) return;
        // inside the viewport, its right edge fixed, so a long message grows to the left and down, never over the dock
        float wrap = Math.max(80f, Math.min(240f, viewport.width() - 24f));
        ImGui.setNextWindowPos(viewport.x() + viewport.width() - 8f, Math.max(36f, viewport.y() + 8f), ImGuiCond.Always, 1f, 0f);
        int flags = ImGuiWindowFlags.NoTitleBar | ImGuiWindowFlags.NoResize | ImGuiWindowFlags.NoMove
            | ImGuiWindowFlags.AlwaysAutoResize | ImGuiWindowFlags.NoInputs | ImGuiWindowFlags.NoSavedSettings;
        ImGui.pushStyleVar(ImGuiStyleVar.WindowRounding, 4.0f);
        if (ImGui.begin("##BPToasts", flags)) {
            for (var t : toasts) {
                ImGui.textUnformatted(ImGuiWidgets.wrapped(txt(t.message()), wrap));
            }
        }
        ImGuiFit.end();
        ImGui.popStyleVar();
    }
}
