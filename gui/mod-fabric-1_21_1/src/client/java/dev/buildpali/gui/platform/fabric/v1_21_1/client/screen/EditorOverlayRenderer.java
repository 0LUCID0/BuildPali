package dev.buildpali.gui.platform.fabric.v1_21_1.client.screen;

import dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.palette.CommandAssist;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.imgui.ImGuiFit;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.imgui.panels.ImGuiOverlayPanels;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.imgui.ImGuiWindowManager;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.imgui.panels.ImGuiSettingsPanel;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.imgui.panels.ImGuiWidgets;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.palette.PaletteEntry;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.ClientPermissionStore;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.EditorState;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.ui.EditorStyle;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.imgui.EditorWorkspaceLayout;
import imgui.ImGui;
import imgui.ImVec2;
import imgui.flag.ImGuiCol;
import imgui.flag.ImGuiCond;
import imgui.flag.ImGuiStyleVar;
import imgui.flag.ImGuiWindowFlags;
import imgui.type.ImBoolean;
import imgui.type.ImString;

import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Predicate;

import static dev.buildpali.gui.platform.fabric.v1_21_1.client.imgui.panels.ImGuiWidgets.smallButton;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.imgui.panels.ImGuiWidgets.tr;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.imgui.panels.ImGuiWidgets.txt;

/**
 * Renders editor overlay popups (including the command palette), modals, independent windows, and onboarding card.
 */
final class EditorOverlayRenderer {

    interface Host {
        int width();
        int height();
        boolean shouldShowOnboarding(EditorState st);
        boolean consumePaletteFocusPending();
        ImString paletteSearch();
        int paletteInputEpoch();
        int paletteSelectedIdx();
        void recordCommandAssist(String error, String hint);
        void setControlText(String controlId, String text);
        List<PaletteEntry> searchPalette(String query);
        void executePaletteEntry(PaletteEntry entry);
        EditorScreenId activeSectionPopupTarget();
        Predicate<String> actionInvoker();
        String settingsCategory();
        void setSettingsCategory(String category);
        boolean sectionOpenAsPopup();
        void setSectionOpenAsPopup(boolean popup);
        EditorWorkspaceLayout workspaceLayout();
        void setWorkspaceLayout(EditorWorkspaceLayout layout);
        void saveWorkspaceLayout();
    }

    private EditorOverlayRenderer() {}

    static void drawOverlays(EditorState st, ImGuiWindowManager windowManager, ImGuiOverlayPanels overlayPanels,
                             Set<String> visibleControlIds, Map<String, String> controlTexts, Host host) {
        if (windowManager.activePopup() != null) {
            drawActivePopup(windowManager.activePopup(), st, windowManager, overlayPanels, visibleControlIds, controlTexts, host);
        }
        if (windowManager.activeModal() != null && !(overlayPanels.editingWorkspace
                && windowManager.activeModal() == EditorScreenId.SETTINGS)) {
            drawActiveModal(windowManager.activeModal(), st, windowManager, overlayPanels, visibleControlIds, controlTexts, host);
        }
        for (ImGuiWindowManager.WindowRect w : windowManager.windowsSnapshot()) {
            drawIndependentWindow(w, st, windowManager, overlayPanels, visibleControlIds, host);
        }
        if (host.shouldShowOnboarding(st)) {
            overlayPanels.drawOnboardingCard(st, host.width(), host.height());
        }
    }

    private static void drawActivePopup(EditorScreenId id, EditorState st, ImGuiWindowManager windowManager,
                                        ImGuiOverlayPanels overlayPanels, Set<String> visibleControlIds,
                                        Map<String, String> controlTexts, Host host) {
        int width = host.width();
        int height = host.height();
        ImGui.pushStyleVar(ImGuiStyleVar.WindowRounding, 4.0f);
        if (id == EditorScreenId.COMMAND_PALETTE) {
            float pw = Math.min(440f, Math.max(240f, width - 24f));
            float ph = Math.min(300f, Math.max(160f, height - 48f));
            float px = (width - pw) * 0.5f;
            float py = 32f;
            ImGui.setNextWindowPos(px, py, ImGuiCond.Always);
            ImGui.setNextWindowSize(pw, ph, ImGuiCond.Always);
            int flags = ImGuiWindowFlags.NoTitleBar | ImGuiWindowFlags.NoResize | ImGuiWindowFlags.NoMove
                | ImGuiWindowFlags.NoSavedSettings;
            if (ImGui.begin("##BPCommandPalette", flags)) {
                ImVec2 wp = ImGui.getWindowPos();
                ImVec2 ws = ImGui.getWindowSize();
                windowManager.recordOverlayBounds(id, "popup.command_palette", (int) wp.x, (int) wp.y, (int) ws.x, (int) ws.y);
                if (host.consumePaletteFocusPending()) {
                    ImGui.setKeyboardFocusHere();
                }
                ImString paletteSearch = host.paletteSearch();
                visibleControlIds.add("palette.input");
                controlTexts.put("palette.input", paletteSearch.get());
                ImGui.setNextItemWidth(pw - 16f);
                ImGui.inputTextWithHint("##pal_in_" + host.paletteInputEpoch(),
                    tr("gui.palette.search_hint"), paletteSearch);
                String q = paletteSearch.get();
                if (q.startsWith("/")) {
                    CommandAssist.Hint hint = CommandAssist.of(q);
                    if (hint != null) {
                        String err = hint.error() == null ? "" : hint.error();
                        String nextHint = hint.next() + (hint.rest().isEmpty() ? "" : " " + hint.rest());
                        host.recordCommandAssist(err, nextHint);
                        controlTexts.put("palette.error", err);
                        controlTexts.put("palette.hint", nextHint);
                        if (!err.isEmpty()) ImGuiWidgets.colored(1f, 0.45f, 0.45f, 1f, txt(err));
                        if (!nextHint.isEmpty()) ImGuiWidgets.note(txt(nextHint));
                        if (!hint.choices().isEmpty()) {
                            visibleControlIds.add("palette.completion");
                            for (String c : hint.choices().keySet()) {
                                if (smallButton(txt(c))) {
                                    host.setControlText("palette.input", "/bp " + c + " ");
                                }
                            }
                        }
                    }
                } else {
                    List<PaletteEntry> hits = host.searchPalette(q);
                    int selectedIdx = host.paletteSelectedIdx();
                    for (int i = 0; i < hits.size(); i++) {
                        PaletteEntry e = hits.get(i);
                        visibleControlIds.add("palette.row." + e.id());
                        String reqNode = ClientPermissionStore.requiredNodeForPaletteEntry(e);
                        boolean locked = !ClientPermissionStore.has(reqNode);
                        String displayLabel = locked ? e.label() + " (" + reqNode + ")" : e.label();
                        if (locked) {
                            long lockGlId = ImGuiWidgets.iconGlId(GuiIconResources.LOCK);
                            if (lockGlId > 0L) {
                                ImGui.image(lockGlId, 12f, 12f);
                                ImGui.sameLine(0, 4f);
                            }
                            float[] muted = ImGuiWidgets.argbFloats(EditorStyle.get(EditorStyle.Token.TEXT_MUTED));
                            ImGui.pushStyleColor(ImGuiCol.Text, muted[0], muted[1], muted[2], muted[3]);
                        }
                        boolean clicked = ImGui.selectable(txt(displayLabel) + "##" + e.id(), i == selectedIdx);
                        if (locked) {
                            ImGui.popStyleColor();
                        }
                        if (clicked) {
                            if (locked) {
                                ClientPermissionStore.notifyDenied(reqNode);
                            } else {
                                host.executePaletteEntry(e);
                            }
                            break;
                        }
                    }
                }
            }
            ImGuiFit.end();
        } else {
            float pw = id == EditorScreenId.PICKER
                ? Math.min(540f, Math.max(300f, width - 32f))
                : Math.min(340f, Math.max(220f, width - 24f));
            float ph = id == EditorScreenId.PICKER
                ? Math.min(340f, Math.max(200f, height - 56f))
                : Math.min(240f, Math.max(140f, height - 64f));
            float px = windowManager.popupAnchorX() >= 0 ? windowManager.popupAnchorX() : (width - pw) * 0.5f;
            float py = windowManager.popupAnchorY() >= 0 ? windowManager.popupAnchorY() : 64f;
            px = Math.max(8f, Math.min(px, width - pw - 8f));
            py = Math.max(8f, Math.min(py, height - ph - 8f));
            ImGui.setNextWindowPos(px, py, ImGuiCond.Always);
            if (ImGuiWindowManager.fitsContent(id)) {
                ImGui.setNextWindowSizeConstraints(pw, 0f, pw, ph);
                ImGui.setNextWindowSize(pw, 0f, ImGuiCond.Always);
            } else {
                ImGui.setNextWindowSize(pw, ph, ImGuiCond.Always);
            }
            String popupTitle = (id == EditorScreenId.PICKER && overlayPanels.isBiomePickerMode())
                ? tr("gui.biome.select") : tr(id.langKey);
            if (ImGui.begin(popupTitle + "##popup_" + id.id, ImGuiWindowFlags.NoResize | ImGuiWindowFlags.NoCollapse)) {
                ImVec2 wp = ImGui.getWindowPos();
                ImVec2 ws = ImGui.getWindowSize();
                windowManager.recordOverlayBounds(id, "popup." + id.id, (int) wp.x, (int) wp.y, (int) ws.x, (int) ws.y);
                overlayPanels.drawOverlayContent(id, st, host.activeSectionPopupTarget(), visibleControlIds,
                    host.actionInvoker(), windowManager::closePopup, windowManager::closeModal);
            }
            ImGuiFit.end();
        }
        ImGui.popStyleVar();
    }

    private static void drawActiveModal(EditorScreenId id, EditorState st, ImGuiWindowManager windowManager,
                                        ImGuiOverlayPanels overlayPanels, Set<String> visibleControlIds,
                                        Map<String, String> controlTexts, Host host) {
        int width = host.width();
        int height = host.height();
        ImGui.setNextWindowPos(0, 0, ImGuiCond.Always);
        ImGui.setNextWindowSize(width, height, ImGuiCond.Always);
        int bgFlags = ImGuiWindowFlags.NoTitleBar | ImGuiWindowFlags.NoResize | ImGuiWindowFlags.NoMove
            | ImGuiWindowFlags.NoScrollbar | ImGuiWindowFlags.NoSavedSettings | ImGuiWindowFlags.NoBringToFrontOnFocus;
        ImGui.pushStyleColor(ImGuiCol.WindowBg, 0, 0, 0, 120);
        if (ImGui.begin("##BPModalDim", bgFlags)) {
        }
        ImGuiFit.end();
        ImGui.popStyleColor();

        float mw = Math.min(640f, Math.max(260f, width - 32f));
        float mh = Math.min(440f, Math.max(200f, height - 48f));
        boolean fills = !ImGuiWindowManager.fitsContent(id);
        if (!fills) mw = Math.min(mw, 340f);
        ImGui.setNextWindowPos(width * 0.5f, height * 0.5f, ImGuiCond.Always, 0.5f, 0.5f);
        ImGui.setNextWindowSizeConstraints(mw, 0f, mw, mh);
        ImGui.setNextWindowSize(mw, fills ? mh : 0f, ImGuiCond.Always);
        ImBoolean open = new ImBoolean(true);
        ImGui.pushStyleVar(ImGuiStyleVar.WindowRounding, 4.0f);
        if (ImGui.begin(tr(id.langKey) + "##modal_" + id.id, open, ImGuiWindowFlags.NoResize | ImGuiWindowFlags.NoCollapse)) {
            ImVec2 wp = ImGui.getWindowPos();
            ImVec2 ws = ImGui.getWindowSize();
            windowManager.recordOverlayBounds(id, "modal." + id.id, (int) wp.x, (int) wp.y, (int) ws.x, (int) ws.y);
            if (id == EditorScreenId.SETTINGS) {
                String category = host.settingsCategory();
                controlTexts.put("settings.active_category", category);
                host.setSettingsCategory(overlayPanels.settings.draw(st, category, new ImGuiSettingsPanel.Host(
                    host.sectionOpenAsPopup(), host::setSectionOpenAsPopup,
                    host.workspaceLayout(), host::setWorkspaceLayout,
                    host::saveWorkspaceLayout, windowManager::closeModal)));
            } else {
                overlayPanels.drawOverlayContent(id, st, host.activeSectionPopupTarget(), visibleControlIds,
                    host.actionInvoker(), windowManager::closePopup, windowManager::closeModal);
            }
        }
        ImGuiFit.end();
        ImGui.popStyleVar();
        if (!open.get()) {
            windowManager.closeModal();
        }
    }

    private static void drawIndependentWindow(ImGuiWindowManager.WindowRect w, EditorState st,
                                              ImGuiWindowManager windowManager, ImGuiOverlayPanels overlayPanels,
                                              Set<String> visibleControlIds, Host host) {
        int width = host.width();
        int height = host.height();
        if (w.repositionRequested) {
            ImGui.setNextWindowPos(Math.max(0f, Math.min(w.x, width - w.width)),
                Math.max(0f, Math.min(w.y, height - w.height)), ImGuiCond.Always);
            ImGui.setNextWindowSize(w.width, w.height, ImGuiCond.Always);
            w.repositionRequested = false;
        }
        boolean fits = ImGuiWindowManager.fitsContent(w.id);
        if (fits) ImGui.setNextWindowSize(w.width, 0f, ImGuiCond.Always);   // its width is the user's, its height follows what it holds
        ImGui.setNextWindowSizeConstraints(Math.min(160, width), fits ? 0f : Math.min(120, height), width, Math.max(1f, height - 48f));
        ImBoolean open = new ImBoolean(true);
        ImGui.pushStyleVar(ImGuiStyleVar.WindowRounding, 4.0f);
        boolean expanded = ImGui.begin(tr(w.id.langKey) + "##win_" + w.id.id, open);
        if (ImGui.isWindowFocused()) windowManager.markFocused(w.id);
        ImVec2 wp = ImGui.getWindowPos();
        ImVec2 ws = ImGui.getWindowSize();
        w.x = wp.x;
        w.y = wp.y;
        windowManager.recordOverlayBounds(w.id, "window." + w.id.id, (int) wp.x, (int) wp.y, (int) ws.x, (int) ws.y);
        if (expanded) {
            w.width = ws.x;
            w.height = ws.y;
            overlayPanels.drawOverlayContent(w.id, st, host.activeSectionPopupTarget(), visibleControlIds,
                host.actionInvoker(), windowManager::closePopup, windowManager::closeModal);
        }
        windowManager.rememberBounds(w.id, w.x, w.y, w.width, w.height);
        ImGuiFit.end();
        ImGui.popStyleVar();
        if (!open.get()) {
            windowManager.close(w.id);
        }
    }
}
