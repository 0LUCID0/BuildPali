package dev.buildpali.gui.platform.fabric.v1_21_1.client.imgui.panels;

import dev.buildpali.gui.platform.fabric.v1_21_1.client.config.EditorConfigPersistenceManager;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.imgui.ImGuiFit;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.imgui.panels.ImGuiOverlayPanels.DecisionRequest;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.EditorState;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.tutorial.EditorTutorialManager;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.util.KeymapPresetManager;
import imgui.ImGui;
import imgui.flag.ImGuiCol;
import imgui.flag.ImGuiCond;
import imgui.flag.ImGuiStyleVar;
import imgui.flag.ImGuiWindowFlags;
import imgui.type.ImBoolean;

import static dev.buildpali.gui.platform.fabric.v1_21_1.client.imgui.panels.ImGuiWidgets.smallButton;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.imgui.panels.ImGuiWidgets.tr;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.imgui.panels.ImGuiWidgets.txt;

/**
 * Renders the first-run control-scheme onboarding card and confirmation decision modal.
 */
final class ImGuiOnboardingModal {

    private static volatile DecisionRequest pendingDecision;
    private boolean decisionRemember = false;

    static void setPendingDecision(DecisionRequest req) {
        pendingDecision = req;
    }

    /** The first run's one question, how to hold the editor, over the dimmed screen; the choice applies at once. */
    void drawOnboardingCard(EditorState st, int screenWidth, int screenHeight) {
        ImGui.setNextWindowPos(0, 0, ImGuiCond.Always);
        ImGui.setNextWindowSize(Math.max(1f, screenWidth), Math.max(1f, screenHeight), ImGuiCond.Always);
        int bgFlags = ImGuiWindowFlags.NoTitleBar | ImGuiWindowFlags.NoResize | ImGuiWindowFlags.NoMove
            | ImGuiWindowFlags.NoScrollbar | ImGuiWindowFlags.NoSavedSettings | ImGuiWindowFlags.NoBringToFrontOnFocus;
        ImGui.pushStyleColor(ImGuiCol.WindowBg, 0, 0, 0, 145);
        ImGui.begin("##BPOnboardingDim", bgFlags);
        ImGuiFit.end();
        ImGui.popStyleColor();

        ImGui.setNextWindowPos(screenWidth * 0.5f, screenHeight * 0.5f, ImGuiCond.Always, 0.5f, 0.5f);
        ImGui.setNextWindowSize(Math.min(380f, Math.max(240f, screenWidth - 32f)), 0f, ImGuiCond.Always);
        ImGui.pushStyleVar(ImGuiStyleVar.WindowRounding, 6.0f);
        int cardFlags = ImGuiWindowFlags.NoResize | ImGuiWindowFlags.NoCollapse | ImGuiWindowFlags.NoMove
            | ImGuiWindowFlags.NoSavedSettings;
        if (ImGui.begin(tr("gui.onboarding.title") + "##BPOnboarding", cardFlags)) {
            for (KeymapPresetManager.Preset p : KeymapPresetManager.Preset.values()) {
                if (ImGuiWidgets.radioButton(tr(p.titleKey) + "##ob_" + p.id, p.id.equals(st.controlScheme))) {
                    KeymapPresetManager.applyControls(st, p);
                    EditorConfigPersistenceManager.autoSaveSettings();
                }
                ImGuiWidgets.note(tr(p.descKey));
                ImGui.spacing();
            }
            ImGui.separator();
            ImGuiWidgets.note(tr("gui.onboarding.later"));
            ImGui.spacing();
            boolean start = ImGuiWidgets.primaryButton(tr("gui.onboarding.start") + "##ob_fin");
            ImGui.sameLine(0, 8f);
            boolean tour = smallButton(tr("gui.tutorial.try_basic") + "##ob_tut");
            if (start || tour) {
                st.onboardingCompleted = Boolean.TRUE;
                EditorConfigPersistenceManager.autoSaveSettings();
                if (tour) EditorTutorialManager.startPart("tour");
            }
        }
        ImGuiFit.end();
        ImGui.popStyleVar();
    }

    void drawDecision(Runnable closeModal) {
        DecisionRequest req = pendingDecision;
        if (req == null) {
            ImGuiWidgets.paragraph(tr("gui.decision.empty"));
            ImGuiWidgets.endButtons(tr("gui.common.close"));
            if (ImGuiWidgets.secondaryButton(tr("gui.common.close") + "##dec_close")) {
                closeModal.run();
            }
            return;
        }
        ImGuiWidgets.paragraph(txt(req.headline()));
        if (req.detail1() != null && !req.detail1().isBlank()) ImGuiWidgets.note(txt(req.detail1()));
        if (req.detail2() != null && !req.detail2().isBlank()) ImGuiWidgets.note(txt(req.detail2()));
        if (req.rememberLabel() != null && !req.rememberLabel().isBlank()) {
            ImBoolean rem = new ImBoolean(decisionRemember);
            if (ImGuiWidgets.checkbox(txt(req.rememberLabel()), rem)) {
                decisionRemember = rem.get();
            }
        }
        ImGui.separator();
        String ok = (req.confirmLabel() == null || req.confirmLabel().isBlank()) ? tr("gui.decision.confirm") : req.confirmLabel();
        String cancel = (req.cancelLabel() == null || req.cancelLabel().isBlank()) ? tr("gui.decision.cancel") : req.cancelLabel();
        ImGuiWidgets.endButtons(txt(ok), txt(cancel));
        if (ImGuiWidgets.primaryButton(txt(ok) + "##dec_ok")) {
            pendingDecision = null;
            if (req.onResolve() != null) req.onResolve().accept(true);
            closeModal.run();
        }
        ImGui.sameLine(0, 8f);
        if (ImGuiWidgets.secondaryButton(txt(cancel) + "##dec_cancel")) {
            pendingDecision = null;
            if (req.onResolve() != null) req.onResolve().accept(false);
            closeModal.run();
        }
    }
}
