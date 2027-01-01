package dev.buildpali.gui.platform.fabric.v1_21_1.client.imgui.panels;

import dev.buildpali.gui.integration.GuiEditorPackets;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.config.EditorConfigPersistenceManager;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.EditorScreenId;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.EditorUiSurface;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.CurrentMaterial;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.EditorState;
import imgui.ImGui;
import imgui.type.ImString;
import net.minecraft.util.hit.BlockHitResult;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Consumer;
import java.util.function.Predicate;

import static dev.buildpali.gui.platform.fabric.v1_21_1.client.imgui.panels.ImGuiWidgets.smallButton;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.imgui.panels.ImGuiWidgets.tr;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.imgui.panels.ImGuiWidgets.txt;

/**
 * Coordinates the editor's modal, popup, and studio overlay owners and shared replace/slot helpers.
 */
public final class ImGuiOverlayPanels {

    public enum PickerMode { BRUSH, BIOME }

    public record DecisionRequest(
        String title,
        String headline,
        String detail1,
        String detail2,
        String rememberLabel,
        String confirmLabel,
        String cancelLabel,
        Consumer<Boolean> onResolve
    ) {}

    /** Set by a harness case that looks at the first-run question, which otherwise stays away from tests. */
    public static boolean onboardingInTests;

    /** The window that chooses the current material. */
    public final PatternWindow pattern = new PatternWindow();
    /** What the settings window shows. */
    public final ImGuiSettingsPanel settings = new ImGuiSettingsPanel(this);
    public boolean editingWorkspace;

    private final ImGuiMaskBuilderModal maskBuilder = new ImGuiMaskBuilderModal();
    private final ImGuiKeybindSheetPanel keybindSheet = new ImGuiKeybindSheetPanel();
    private final ImGuiDeformStudioPanel deformStudio = new ImGuiDeformStudioPanel();
    private final MacroWindow macroWindow = new MacroWindow();
    private final ImGuiNbtEditorPanel nbtEditor = new ImGuiNbtEditorPanel();
    private final ImGuiPickerPopup picker = new ImGuiPickerPopup();
    private final ImGuiAssetModals assetModals = new ImGuiAssetModals();
    private final ImGuiMaterialStudios materialStudios = new ImGuiMaterialStudios();
    private final ImGuiOnboardingModal onboarding = new ImGuiOnboardingModal();

    private final ImString replaceFromInput = new ImString("", 128);
    private final ImString replaceToInput = new ImString("", 256);
    private EditorUiSurface.RegionSnapshot lastTutorialSnapshot = null;

    public static void setPendingDecision(DecisionRequest req) {
        ImGuiOnboardingModal.setPendingDecision(req);
    }

    public void setPickerModeBrush() {
        picker.setBrushMode();
    }

    public void setPickerModeBiome() {
        picker.setBiomeMode();
    }

    public boolean isBiomePickerMode() {
        return picker.isBiomeMode();
    }

    public void drawOverlayContent(
        EditorScreenId id,
        EditorState st,
        EditorScreenId activeSectionPopupTarget,
        Set<String> visibleControlIds,
        Predicate<String> invokeAction,
        Runnable closePopup,
        Runnable closeModal
    ) {
        switch (id) {
            case KEYBIND_SHEET -> keybindSheet.draw(false);
            case PATTERN -> pattern.draw(visibleControlIds, invokeAction);
            case MASK_BUILDER -> maskBuilder.draw(closeModal, () -> runAction("mask_builder.apply"));
            case SCHEMATIC_BROWSER -> assetModals.drawSchematicBrowser(closeModal);
            case CLIPBOARD_HISTORY -> assetModals.drawClipboardHistory(closePopup);
            case EXPORT -> assetModals.drawExport(closeModal);
            case SECTION_POPUP -> drawSectionPopup(st, activeSectionPopupTarget, closePopup);
            case PICKER -> picker.draw(st, closePopup);
            case BLOCK_ENTITY_EDITOR -> nbtEditor.drawBlockEntityEditor(st);
            case ENTITY_EDITOR -> nbtEditor.drawEntityEditor();
            case DEFORM_STUDIO -> deformStudio.draw(st);
            case SCATTER_STUDIO -> materialStudios.drawScatterStudio(st);
            case MULTI_GRADIENT -> materialStudios.drawMultiGradient(st);
            case ACTION_STUDIO -> macroWindow.draw();
            case DECISION -> onboarding.drawDecision(closeModal);
            default -> ImGuiWidgets.paragraph(txt(id.id));
        }
    }

    public boolean isCapturingKeybind() {
        return keybindSheet.isCapturingKeybind();
    }

    public void cancelKeybindCapture() {
        keybindSheet.cancelKeybindCapture();
    }

    /** Captures the next non-modifier keypress when rebinding a shortcut in Settings -> Keybinds. */
    public boolean handleKeybindCapture(int keyCode, int modifiers) {
        return keybindSheet.handleKeybindCapture(keyCode, modifiers);
    }

    /** The first run's one question, how to hold the editor, over the dimmed screen; the choice applies at once. */
    public void drawOnboardingCard(EditorState st, int screenWidth, int screenHeight) {
        onboarding.drawOnboardingCard(st, screenWidth, screenHeight);
    }

    public static String mouseChordLabel(int chord) {
        String name = switch (chord & 3) {
            case 0 -> tr("gui.mouse.left");
            case 1 -> tr("gui.mouse.right");
            case 2 -> tr("gui.mouse.middle");
            default -> tr("gui.mouse.wheel");
        };
        return ((chord & 8) != 0 ? "Ctrl+" : "") + ((chord & 16) != 0 ? "Alt+" : "")
            + ((chord & 4) != 0 ? "Shift+" : "") + name;
    }

    /** Opens the shortcut list on what was sought elsewhere. */
    void searchKeybinds(String sought) {
        keybindSheet.searchKeybinds(sought);
    }

    void drawKeybindSheet(boolean editable) {
        keybindSheet.draw(editable);
    }

    /** Opens the builder on the mask it will write: the brush's, or the one in force (asked from the server). */
    public void openMaskBuilder(boolean forBrush) {
        maskBuilder.open(forBrush);
    }

    /** The window edits the block it was opened on, wherever the pointer goes after that. */
    public void openBlockEntity(BlockHitResult hit) {
        nbtEditor.openBlockEntity(hit);
    }

    private void drawSectionPopup(EditorState st, EditorScreenId target, Runnable closePopup) {
        ImGui.textUnformatted(tr((target != null ? target : EditorScreenId.OPERATIONS).langKey));
        drawReplaceSection(st, closePopup);
    }

    /** Fill and replace over the selection: which blocks (a mask), and what they become (blank: the current material). */
    public void drawReplaceSection(EditorState st, Runnable done) {
        float width = ImGui.getContentRegionAvail().x;
        BlockField.draw("sec_from", tr("gui.panel.edit.replace_from"), replaceFromInput, width, "|");
        BlockField.draw("sec_to", CurrentMaterial.get(), replaceToInput, width, ",");
        boolean selected = st != null && st.selectionPos1 != null && st.selectionPos2 != null;
        String from = replaceFromInput.get().replace(" ", "");
        if (!selected || from.isEmpty()) ImGui.beginDisabled();
        if (ImGuiWidgets.primaryButton(tr("gui.panel.edit.btn_replace") + "##sp_rep", "/bp edit replace")) {
            runAction("section.replace");
            done.run();
        }
        if (!selected || from.isEmpty()) ImGui.endDisabled();
        ImGui.sameLine(0, 4f);
        if (!selected) ImGui.beginDisabled();
        if (ImGuiWidgets.secondaryButton(tr("gui.panel.actions.fill") + "##sp_fill")) {
            GuiEditorPackets.op("set", replaceTo());
            done.run();
        }
        if (!selected) ImGui.endDisabled();
    }

    /** Does what a window's main button does, by its action id; false for an id that is not here. */
    public boolean runAction(String id) {
        if ("section.replace".equals(id)) {
            GuiEditorPackets.op("replace", replaceTo(), 1, "", replaceFromInput.get().replace(" ", ""));
        } else if ("mask_builder.apply".equals(id)) {
            maskBuilder.apply();
        } else {
            return false;
        }
        return true;
    }

    public boolean setReplaceText(String id, String text) {
        ImString box = "section.replace_from".equals(id) ? replaceFromInput : "section.replace_to".equals(id) ? replaceToInput : null;
        if (box != null) box.set(text == null ? "" : text);
        return box != null;
    }

    private String replaceTo() {
        return replaceToInput.get().isBlank() ? CurrentMaterial.get() : replaceToInput.get().trim();
    }

    /** What an editing window shows now, for the interaction tests; null for a control that is not here. */
    public String valueShown(String id) {
        return switch (id == null ? "" : id) {
            case "mask_builder.text" -> maskBuilder.text();
            case "section.replace_from" -> replaceFromInput.get();
            case "deform.y" -> deformStudio.deformY();
            case "scatter.rows" -> materialStudios.scatterRowsSummary();
            case "sign.line1" -> nbtEditor.signLine1Text();
            case "nbt.text" -> nbtEditor.nbtText();
            default -> null;
        };
    }

    /** {@code typed}, or the first free numbered name. */
    static String slotName(String typed, String numberedKey, Set<String> taken) {
        if (!typed.isEmpty()) return typed;
        int n = 1;
        while (taken.contains(tr(numberedKey, n))) n++;
        return tr(numberedKey, n);
    }

    /** The saved slots, each with its x; the name of the one pressed, or null. */
    static String drawSlots(String id, Map<String, ?> slots) {
        String picked = null;
        int i = 0;
        for (String name : new ArrayList<>(slots.keySet())) {
            if (smallButton(txt(name) + "##" + id + "_" + i)) picked = name;
            ImGui.sameLine(0, 4f);
            if (smallButton("x##" + id + "x_" + i)) {
                slots.remove(name);
                EditorConfigPersistenceManager.saveSettings();
                if (name.equals(picked)) picked = null;
            }
            i++;
        }
        return picked;
    }

    public EditorUiSurface.RegionSnapshot lastTutorialSnapshot() {
        return lastTutorialSnapshot;
    }

    /** Renders the §9.6 in-editor interactive tutorial (part list or floating step callout + region highlight). */
    public void drawTutorialOverlay(
        EditorState st,
        List<EditorUiSurface.RegionSnapshot> regions,
        int screenW,
        int screenH,
        Consumer<String> openScreenAction
    ) {
        lastTutorialSnapshot = ImGuiTutorialOverlay.draw(st, regions, screenW, screenH, openScreenAction);
    }
}
