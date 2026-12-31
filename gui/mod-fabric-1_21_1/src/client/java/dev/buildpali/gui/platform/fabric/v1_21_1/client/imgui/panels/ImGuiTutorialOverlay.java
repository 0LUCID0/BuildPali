package dev.buildpali.gui.platform.fabric.v1_21_1.client.imgui.panels;

import dev.buildpali.gui.common.camera.ViewportBindings;
import dev.buildpali.gui.integration.GuiEditorPackets;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.config.EditorConfigPersistenceManager;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.imgui.ImGuiFit;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.EditorUiSurface;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.EditorState;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.tutorial.EditorTutorialManager;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.ui.EditorStyle;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.util.BuildPaliKeybindingManager;
import imgui.ImGui;
import imgui.flag.ImGuiCond;
import imgui.flag.ImGuiStyleVar;
import imgui.flag.ImGuiWindowFlags;

import java.util.List;
import java.util.function.Consumer;

import static dev.buildpali.gui.platform.fabric.v1_21_1.client.imgui.panels.ImGuiWidgets.argbFloats;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.imgui.panels.ImGuiWidgets.sectionAccentHeader;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.imgui.panels.ImGuiWidgets.smallButton;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.imgui.panels.ImGuiWidgets.tr;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.imgui.panels.ImGuiWidgets.txt;

/**
 * Renders the in-editor interactive tutorial part list, floating step callout, and highlighted region frame.
 */
final class ImGuiTutorialOverlay {

    private ImGuiTutorialOverlay() {}

    static EditorUiSurface.RegionSnapshot draw(
        EditorState st,
        List<EditorUiSurface.RegionSnapshot> regions,
        int screenW,
        int screenH,
        Consumer<String> openScreenAction
    ) {
        if (!EditorTutorialManager.isOpen()) {
            return null;
        }
        if (EditorTutorialManager.mode() == EditorTutorialManager.Mode.PART_LIST) {
            EditorUiSurface.RegionSnapshot snapshot = null;
            float pw = Math.min(430f, Math.max(260f, screenW - 32f));
            float ph = Math.min(340f, Math.max(220f, screenH - 48f));
            ImGui.setNextWindowPos((screenW - pw) * 0.5f, (screenH - ph) * 0.5f, ImGuiCond.Always);
            ImGui.setNextWindowSize(pw, ph, ImGuiCond.Always);
            ImGui.pushStyleVar(ImGuiStyleVar.WindowRounding, 6.0f);
            int flags = ImGuiWindowFlags.NoResize | ImGuiWindowFlags.NoCollapse | ImGuiWindowFlags.NoSavedSettings;
            if (ImGui.begin(tr("gui.tutorial.title") + "##BPTutorialParts", flags)) {
                var wp = ImGui.getWindowPos();
                var ws = ImGui.getWindowSize();
                snapshot = new EditorUiSurface.RegionSnapshot(
                    "tutorial.parts", (int) wp.x, (int) wp.y, (int) ws.x, (int) ws.y, true, true);
                var parts = EditorTutorialManager.parts();
                ImGui.textUnformatted(tr("gui.tutorial.progress", EditorTutorialManager.completedCount(st), parts.size()));
                ImGui.sameLine(0, 8f);
                boolean canApply = EditorTutorialManager.canApplyInWorld();
                ImGuiWidgets.note(tr(canApply ? "gui.tutorial.mode.apply" : "gui.tutorial.mode.ghost_only"));
                ImGui.separator();
                for (EditorTutorialManager.Part part : parts) {
                    boolean done = EditorTutorialManager.isPartCompleted(st, part.id());
                    String mark = done ? "[v] " : "[ ] ";
                    ImGui.textUnformatted(txt(mark) + tr(part.titleKey()));
                    String go = tr(done ? "gui.tutorial.restart" : "gui.tutorial.start");
                    ImGui.sameLine();
                    float goW = ImGui.calcTextSize(go).x + 2f * ImGui.getStyle().getFramePaddingX();
                    ImGui.setCursorPosX(ImGui.getCursorPosX() + Math.max(0f, ImGui.getContentRegionAvailX() - goW));
                    if (smallButton(go + "##tut_p_" + part.id())) {
                        EditorTutorialManager.startPart(part.id());
                    }
                    ImGuiWidgets.note(tr(part.descKey()));
                }
                ImGui.separator();
                if (smallButton(tr("gui.tutorial.reset_progress") + "##tut_reset")) {
                    EditorTutorialManager.resetProgress(st);
                    EditorConfigPersistenceManager.autoSaveSettings();
                }
                ImGui.sameLine(0, 8f);
                if (smallButton(tr("gui.common.close") + "##tut_pclose")) {
                    EditorTutorialManager.close();
                }
            }
            ImGuiFit.end();
            ImGui.popStyleVar();
            return snapshot;
        }

        EditorTutorialManager.Part part = EditorTutorialManager.activePart();
        EditorTutorialManager.Step step = EditorTutorialManager.currentStep();
        if (part == null || step == null) {
            EditorTutorialManager.close();
            return null;
        }

        if (regions != null && step.highlightRegionId() != null) {
            for (EditorUiSurface.RegionSnapshot r : regions) {
                if (step.highlightRegionId().equals(r.id()) && r.visible() && r.width() > 0 && r.height() > 0) {
                    float[] ac = argbFloats(EditorStyle.get(EditorStyle.Token.ACCENT));
                    int col = ImGui.getColorU32(ac[0], ac[1], ac[2], 0.95f);
                    ImGui.getForegroundDrawList().addRect(
                        r.x(), r.y(), r.x() + r.width(), r.y() + r.height(), col, 3.0f, 0, 2.5f);
                    break;
                }
            }
        }

        EditorUiSurface.RegionSnapshot snapshot = null;
        float cw = Math.min(360f, Math.max(240f, screenW - 32f));
        float ch = Math.min(230f, Math.max(160f, screenH - 56f));
        float cx = Math.max(8f, Math.min((screenW - cw) * 0.5f, screenW - cw - 8f));
        float cy = Math.max(36f, Math.min(screenH - ch - 32f, screenH - ch - 28f));
        ImGui.setNextWindowPos(cx, cy, ImGuiCond.Always);
        ImGui.setNextWindowSize(cw, ch, ImGuiCond.Always);
        ImGui.pushStyleVar(ImGuiStyleVar.WindowRounding, 6.0f);
        int cFlags = ImGuiWindowFlags.NoResize | ImGuiWindowFlags.NoCollapse | ImGuiWindowFlags.NoSavedSettings;
        if (ImGui.begin(tr("gui.tutorial.title") + "##BPTutorialCallout", cFlags)) {
            var wp = ImGui.getWindowPos();
            var ws = ImGui.getWindowSize();
            snapshot = new EditorUiSurface.RegionSnapshot(
                "tutorial.callout", (int) wp.x, (int) wp.y, (int) ws.x, (int) ws.y, true, true);
            ImGuiWidgets.note(tr(part.titleKey()) + " (" + (EditorTutorialManager.stepIndex() + 1)
                + "/" + part.steps().size() + ")");
            sectionAccentHeader(tr(step.titleKey()));
            if ("gui.setup.tour_camera".equals(step.bodyKey())) {
                ImGuiWidgets.paragraph(tr(step.bodyKey(),
                    ImGuiOverlayPanels.mouseChordLabel(ViewportBindings.get(st.controlScheme, st.viewportBindings, ViewportBindings.Action.LOOK)),
                    ImGuiOverlayPanels.mouseChordLabel(ViewportBindings.get(st.controlScheme, st.viewportBindings, ViewportBindings.Action.PICK))));
            } else if ("gui.setup.tour_edit".equals(step.bodyKey())) {
                String use = ImGuiOverlayPanels.mouseChordLabel(ViewportBindings.get(st.controlScheme, st.viewportBindings, ViewportBindings.Action.USE));
                String undo = BuildPaliKeybindingManager.get().getEntry("undo").getPrimaryDisplay();
                ImGuiWidgets.paragraph(tr(step.bodyKey(), use, undo));
            } else if ("gui.tutorial.part.select.s2.body".equals(step.bodyKey())) {
                int use = ViewportBindings.get(st.controlScheme, st.viewportBindings, ViewportBindings.Action.USE);
                ImGuiWidgets.paragraph(tr("gui.setup.select_drag", ImGuiOverlayPanels.mouseChordLabel(use)));
            } else {
                ImGuiWidgets.paragraph(tr(step.bodyKey()));
            }

            boolean canApply = EditorTutorialManager.canApplyInWorld();
            if (step.worldEditStep() && !canApply) {
                ImGuiWidgets.colored(0.95f, 0.78f, 0.32f, 1f, tr("gui.tutorial.mp_ghost_only"));
            } else if (step.actionId() != null && openScreenAction != null) {
                if (smallButton(tr("gui.tutorial.try_step") + "##tut_act")) {
                    openScreenAction.accept(step.actionId());
                }
            }

            if (EditorTutorialManager.isLastStep() && step.worldEditStep() && part.editsWorld() && canApply) {
                if (smallButton(tr("gui.tutorial.undo_changes") + "##tut_undo")) {
                    GuiEditorPackets.op("undo");
                }
            }

            ImGui.separator();
            if (EditorTutorialManager.stepIndex() > 0) {
                if (smallButton(tr("gui.tutorial.prev") + "##tut_prev")) {
                    EditorTutorialManager.prevStep();
                }
                ImGui.sameLine(0, 4f);
            }
            if (smallButton(tr(EditorTutorialManager.isLastStep() ? "gui.tutorial.finish_part" : "gui.tutorial.next") + "##tut_next")) {
                EditorTutorialManager.nextStep(st);
                EditorConfigPersistenceManager.autoSaveSettings();
            }
            ImGui.sameLine(0, 4f);
            if (smallButton(tr("gui.tutorial.parts_list") + "##tut_list")) {
                EditorTutorialManager.openPartList();
            }
            ImGui.sameLine(0, 4f);
            if (smallButton(tr("gui.common.close") + "##tut_cclose")) {
                EditorTutorialManager.close();
            }
        }
        ImGuiFit.end();
        ImGui.popStyleVar();
        return snapshot;
    }
}
