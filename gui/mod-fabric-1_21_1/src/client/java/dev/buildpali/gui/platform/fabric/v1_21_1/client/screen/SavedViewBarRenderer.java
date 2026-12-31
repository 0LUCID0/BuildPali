package dev.buildpali.gui.platform.fabric.v1_21_1.client.screen;

import dev.buildpali.gui.platform.fabric.v1_21_1.client.imgui.ImGuiFit;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.imgui.ImGuiLayoutState;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.imgui.ImGuiThemeBridge;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.imgui.panels.ImGuiWidgets;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.AnnotationStore;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.EditorState;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.SavedViewStore;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.ui.EditorStyle;
import imgui.ImGui;
import imgui.flag.ImGuiCol;
import imgui.flag.ImGuiCond;
import imgui.flag.ImGuiHoveredFlags;
import imgui.flag.ImGuiStyleVar;
import imgui.flag.ImGuiWindowFlags;
import imgui.type.ImBoolean;
import imgui.type.ImString;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

import static dev.buildpali.gui.platform.fabric.v1_21_1.client.imgui.panels.ImGuiWidgets.iconTile;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.imgui.panels.ImGuiWidgets.smallButton;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.imgui.panels.ImGuiWidgets.tr;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.imgui.panels.ImGuiWidgets.txt;

/**
 * Owns saved-camera-view UI state and rendering (dropdown list, tab bar, overflow menu, save popup, and context menu)
 * extracted from {@link BuildPaliEditorScreen}.
 */
final class SavedViewBarRenderer {

    private final ImString savedViewInput = new ImString("", 48);
    private final ImString renameViewInput = new ImString("", 48);
    private final Set<String> hiddenViewTabs = new LinkedHashSet<>();
    private String activeSavedView = "";
    private String draggingSavedView = null;

    String activeSavedView() {
        return activeSavedView;
    }

    void setActiveSavedView(String name) {
        this.activeSavedView = name != null ? name : "";
    }

    /** Saved views as a list under one button: where the camera can go, and saving where it is. */
    void drawSavedViewList() {
        if (iconTile("##tb_views", GuiIconResources.icon16("camera"), 18f, tr("gui.views.title"),
            activeSavedView == null || activeSavedView.isEmpty() ? null : activeSavedView, false)) {
            ImGui.openPopup("##BPViewList");
        }
        if (!ImGuiFit.beginPopup("##BPViewList")) return;
        for (SavedViewStore.View v : SavedViewStore.list()) {
            if (ImGui.menuItem(txt(v.name()), "", v.name().equals(activeSavedView))) {
                activeSavedView = v.name();
                SavedViewStore.go(v.name());
            }
            if (ImGui.isItemClicked(1)) renameViewInput.set(v.name());
            if (drawViewMenu(v, EditorState.get())) break;
        }
        if (SavedViewStore.list().isEmpty()) ImGuiWidgets.note(tr("gui.views.none"));
        ImGui.separator();
        drawSaveView();
        ImGuiFit.endPopup();
    }

    /** What a right click on a saved view offers; true when the views changed under the caller's loop. */
    private boolean drawViewMenu(SavedViewStore.View v, EditorState st) {
        if (!ImGuiFit.beginPopupContextItem("ctx_sv_" + v.name())) return false;
        ImGui.setNextItemWidth(110f);
        ImGui.inputText("##sv_ren_" + v.name(), renameViewInput);
        ImGui.sameLine(0, 4f);
        if (smallButton(tr("gui.views.rename") + "##sv_ren_btn_" + v.name())) {
            String nextName = renameViewInput.get().trim();
            if (SavedViewStore.rename(v.name(), nextName)) {
                if (v.name().equals(activeSavedView)) activeSavedView = nextName;
                if (hiddenViewTabs.remove(v.name())) hiddenViewTabs.add(nextName);
                ImGui.closeCurrentPopup();
                ImGuiFit.endPopup();
                return true;
            }
        }
        if (ImGui.menuItem(tr("gui.views.update"))) {
            SavedViewStore.save(v.name());
        }
        if (ImGui.menuItem(tr(v.isPinned() ? "gui.views.unpin" : "gui.views.pin"))) {
            SavedViewStore.togglePinned(v.name());
            if (v.isPinned()) hiddenViewTabs.remove(v.name());
        }
        ImGui.separator();
        ImGuiWidgets.note(tr("gui.views.layers"));
        boolean curSel = v.showSelection() != null ? v.showSelection() : (st == null || st.showSelectionHud);
        boolean curGhost = v.showGhost() != null ? v.showGhost() : (st == null || st.ghostPreview);
        boolean curNotes = v.showNotes() != null ? v.showNotes() : AnnotationStore.isVisible();
        boolean curSym = v.showSymmetry() != null ? v.showSymmetry() : (st == null || st.showSymmetryPlanes);
        ImBoolean bSel = new ImBoolean(curSel);
        ImBoolean bGhost = new ImBoolean(curGhost);
        ImBoolean bNotes = new ImBoolean(curNotes);
        ImBoolean bSym = new ImBoolean(curSym);
        boolean layerChanged = ImGuiWidgets.checkbox(tr("gui.views.layer.selection") + "##svl_s_" + v.name(), bSel);
        layerChanged |= ImGuiWidgets.checkbox(tr("gui.views.layer.ghost") + "##svl_g_" + v.name(), bGhost);
        layerChanged |= ImGuiWidgets.checkbox(tr("gui.views.layer.notes") + "##svl_n_" + v.name(), bNotes);
        layerChanged |= ImGuiWidgets.checkbox(tr("gui.views.layer.symmetry") + "##svl_m_" + v.name(), bSym);
        if (layerChanged) {
            SavedViewStore.updateLayers(v.name(), bSel.get(), bGhost.get(), bNotes.get(), bSym.get(), v.sliceHeight());
            if (v.name().equals(activeSavedView)) {
                if (st != null) {
                    st.showSelectionHud = bSel.get();
                    st.ghostPreview = bGhost.get();
                    st.showSymmetryPlanes = bSym.get();
                }
                AnnotationStore.setVisible(bNotes.get());
            }
        }
        if (!v.isPinned()) {
            ImGui.separator();
            if (ImGui.menuItem(tr("gui.views.hide_tab"))) {
                hiddenViewTabs.add(v.name());
            }
            if (ImGui.menuItem(tr("gui.common.delete"))) {
                if (v.name().equals(activeSavedView)) activeSavedView = "";
                hiddenViewTabs.remove(v.name());
                SavedViewStore.delete(v.name());
                ImGuiFit.endPopup();
                return true;
            }
        }
        ImGuiFit.endPopup();
        return false;
    }

    private void drawSaveView() {
        ImGui.setNextItemWidth(110f);
        ImGui.inputTextWithHint("##sv_name", tr("gui.views.name_hint"), savedViewInput);
        ImGui.sameLine(0, 4f);
        if (smallButton(tr("gui.common.save") + "##sv_save_btn")) {
            String n = savedViewInput.get().trim();
            if (!n.isEmpty() && SavedViewStore.save(n)) {
                hiddenViewTabs.remove(n);
                activeSavedView = n;
                savedViewInput.set("");
                ImGui.closeCurrentPopup();
            }
        }
    }

    void drawSavedViewsBar(ImGuiLayoutState.Rect r, EditorState st) {
        if (r.height() <= 0 || r.width() <= 24) return;
        ImGui.setNextWindowPos(r.x(), r.y(), ImGuiCond.Always);
        ImGui.setNextWindowSize(r.width(), r.height(), ImGuiCond.Always);
        int flags = ImGuiWindowFlags.NoTitleBar | ImGuiWindowFlags.NoResize | ImGuiWindowFlags.NoMove
            | ImGuiWindowFlags.NoCollapse | ImGuiWindowFlags.NoScrollbar | ImGuiWindowFlags.NoSavedSettings;
        ImGui.pushStyleColor(ImGuiCol.WindowBg, ImGuiThemeBridge.abgr(EditorStyle.get(EditorStyle.Token.ACTIVITY_BAR)));
        ImGui.pushStyleVar(ImGuiStyleVar.WindowPadding, 4f, 1f);
        if (ImGui.begin("##BPSavedViews", flags)) {
            boolean defActive = activeSavedView == null || activeSavedView.isEmpty();
            if (defActive) ImGui.pushStyleColor(ImGuiCol.Button, ImGui.getColorU32(ImGuiCol.ButtonActive));
            String defLabel = tr("gui.views.default_tab");
            if (smallButton(defLabel + "##sv_default")) {
                activeSavedView = "";
            }
            if (defActive) ImGui.popStyleColor();

            List<SavedViewStore.View> all = SavedViewStore.list();
            List<SavedViewStore.View> ordered = new ArrayList<>(all.size());
            for (SavedViewStore.View v : all) if (v.isPinned()) ordered.add(v);
            for (SavedViewStore.View v : all) if (!v.isPinned()) ordered.add(v);

            float usedW = ImGui.calcTextSize(defLabel).x + 16f;
            float maxTabW = Math.max(0f, r.width() - 56f);
            List<SavedViewStore.View> overflowViews = new ArrayList<>();
            boolean fitting = true;

            for (SavedViewStore.View v : ordered) {
                if (!v.isPinned() && hiddenViewTabs.contains(v.name())) {
                    overflowViews.add(v);
                    continue;
                }
                String tabTxt = v.isPinned() ? ("* " + v.name()) : v.name();
                float estW = ImGui.calcTextSize(tabTxt).x + 18f;
                if (!fitting || usedW + estW > maxTabW) {
                    fitting = false;
                    overflowViews.add(v);
                    continue;
                }
                usedW += estW;
                ImGui.sameLine(0, 4f);
                boolean sel = v.name().equals(activeSavedView);
                if (sel) ImGui.pushStyleColor(ImGuiCol.Button, ImGui.getColorU32(ImGuiCol.ButtonActive));
                if (smallButton(txt(tabTxt) + "##sv_tab_" + v.name())) {
                    activeSavedView = v.name();
                    SavedViewStore.go(v.name());
                }
                if (sel) ImGui.popStyleColor();
                if (ImGui.isItemActive() && ImGui.isMouseDragging(0, 4f)) {
                    draggingSavedView = v.name();
                }
                if (draggingSavedView != null && !draggingSavedView.equals(v.name())
                        && ImGui.isItemHovered(ImGuiHoveredFlags.AllowWhenBlockedByActiveItem)) {
                    SavedViewStore.reorder(draggingSavedView, v.name());
                }
                if (!v.isPinned() && ImGui.isItemClicked(2)) {
                    hiddenViewTabs.add(v.name());
                    continue;
                }
                if (ImGui.isItemClicked(1)) {
                    renameViewInput.set(v.name());
                }
                if (drawViewMenu(v, st)) break;
            }
            if (!ImGui.isMouseDown(0)) {
                draggingSavedView = null;
            }

            if (!overflowViews.isEmpty()) {
                ImGui.sameLine(0, 4f);
                if (smallButton("+" + overflowViews.size() + "##sv_more")) {
                    ImGui.openPopup("##BPOverflowViewsPopup");
                }
                if (ImGui.isItemHovered()) {
                    ImGuiWidgets.tooltip(tr("gui.views.overflow_tip"), null);
                }
                if (ImGuiFit.beginPopup("##BPOverflowViewsPopup")) {
                    for (SavedViewStore.View ov : overflowViews) {
                        String ovLabel = ov.isPinned() ? ("* " + ov.name()) : ov.name();
                        if (ImGui.menuItem(txt(ovLabel))) {
                            hiddenViewTabs.remove(ov.name());
                            activeSavedView = ov.name();
                            SavedViewStore.go(ov.name());
                        }
                    }
                    ImGuiFit.endPopup();
                }
            }

            ImGui.sameLine(0, 4f);
            if (iconTile("##sv_add", GuiIconResources.icon16("plus"), 16f,
                tr("gui.views.save_tip"), null, false)) {
                ImGui.openPopup("##BPSaveViewPopup");
            }
            if (ImGuiFit.beginPopup("##BPSaveViewPopup")) {
                drawSaveView();
                ImGuiFit.endPopup();
            }
        }
        ImGuiFit.end();
        ImGui.popStyleVar();
        ImGui.popStyleColor();
    }
}
