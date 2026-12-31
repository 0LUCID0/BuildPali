package dev.buildpali.gui.platform.fabric.v1_21_1.client.imgui.panels;

import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.block.entity.SignBlockEntity;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.RegistryIdStore;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.autocomplete.BiomeAutocomplete;
import dev.buildpali.gui.common.camera.ViewportBindings;
import dev.buildpali.gui.integration.EditCommandHelper;
import dev.buildpali.gui.integration.GuiEditorPackets;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.config.EditorConfigPersistenceManager;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.imgui.ImGuiFit;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.pattern.BlockPatternModel;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.EditorScreenId;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.EditorUiSurface;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.GuiIconResources;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.tool.ToolIcons;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.tutorial.EditorTutorialManager;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.ClipboardHistoryStore;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.CurrentMaterial;
import dev.buildpali.gui.fabric.GuiEventHandler;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.EditorSettingsState.CloseKeyMode;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.EditorState;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.MaskRecipe;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.NbtViewStore;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.SchematicListStore;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.tool.BrushToolLogic;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.tool.QuickToolRegistry;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.ui.EditorGuiScale;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.ui.EditorStyle;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.util.BuildPaliKeybindingManager;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.util.GuiText;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.util.KeymapPresetManager;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.util.LargeNumberFormatter;
import imgui.ImGui;
import imgui.flag.ImGuiCol;
import imgui.flag.ImGuiCond;
import imgui.flag.ImGuiWindowFlags;
import imgui.type.ImBoolean;
import imgui.type.ImInt;
import imgui.type.ImString;
import net.minecraft.client.MinecraftClient;
import net.minecraft.util.math.BlockPos;
import org.lwjgl.glfw.GLFW;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.function.Consumer;
import java.util.function.Predicate;

import static dev.buildpali.gui.platform.fabric.v1_21_1.client.imgui.panels.ImGuiWidgets.argbFloats;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.imgui.panels.ImGuiWidgets.editableIntBox;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.imgui.panels.ImGuiWidgets.iconButtonSized;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.imgui.panels.ImGuiWidgets.iconCardButton;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.imgui.panels.ImGuiWidgets.sectionAccentHeader;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.imgui.panels.ImGuiWidgets.smallButton;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.imgui.panels.ImGuiWidgets.toggleSwitchRow;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.imgui.panels.ImGuiWidgets.tr;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.imgui.panels.ImGuiWidgets.txt;

/**
 * Draws the editor's overlay windows (Mask Builder, schematic browser, studios, entity editors) and
 * Settings.
 * <p>Parts: onboarding card, mouse settings and keybind sheet with key capture · mask, schematic, export, clipboard and picker popups · studio windows (NBT,
 * deform, scatter, gradient, action, entity, block entity) · decision modal and settings tabs
 */
public final class ImGuiOverlayPanels {

    public enum PickerMode { BRUSH, BIOME }

    private PickerMode pickerMode = PickerMode.BRUSH;

    public void setPickerModeBrush() {
        this.pickerMode = PickerMode.BRUSH;
    }

    public void setPickerModeBiome() {
        this.pickerMode = PickerMode.BIOME;
        this.pickerSearch.set("");
    }

    public boolean isBiomePickerMode() {
        return this.pickerMode == PickerMode.BIOME;
    }

    /** The window that chooses the current material. */
    public final PatternWindow pattern = new PatternWindow();
    private final ImGuiMaskBuilderModal maskBuilder = new ImGuiMaskBuilderModal();
    private final ImString pickerSearch = new ImString("", 128);
    private final ImString schemSearch = new ImString("", 128);
    private final ImString schemSaveName = new ImString("build", 64);
    private final ImString exportFileName = new ImString("build_export", 64);
    private final ImGuiKeybindSheetPanel keybindSheet = new ImGuiKeybindSheetPanel();
    private ImString nbtEditInput = new ImString("", 1024);

    private int exportFormatIdx = 0;
    private final ImString replaceFromInput = new ImString("", 128);
    private final ImString replaceToInput = new ImString("", 256);

    // ── Studio & Entity/BlockEntity/Decision state (lazy null-guarded for SF hotswap) ──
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


    private static volatile DecisionRequest pendingDecision;
    private boolean decisionRemember = false;
    public boolean editingWorkspace;
    /** What the settings window shows. */
    public final ImGuiSettingsPanel settings = new ImGuiSettingsPanel(this);

    private final ImGuiDeformStudioPanel deformStudio = new ImGuiDeformStudioPanel();

    private List<String> scatterBlocks = new ArrayList<>();
    private List<Integer> scatterWeights = new ArrayList<>();
    /** The material the scatter rows show. */
    private String scatterShown;
    private ImString scatterSurfaceInput = new ImString("", 64);

    private final MacroWindow macroWindow = new MacroWindow();


    // 6 joints * 3 Euler axes (Head, Body, LeftArm, RightArm, LeftLeg, RightLeg)
    /** The block the block entity window was opened on, and the sign text it last read there. */
    private BlockPos blockEntityPos;
    private String signShown;
    private NbtViewStore.View nbtShown;
    /** The target whose NBT was asked for and has not come yet. */
    private String nbtAsked;

    private ImString signLine1 = new ImString("", 60);
    private ImString signLine2 = new ImString("", 60);
    private ImString signLine3 = new ImString("", 60);
    private ImString signLine4 = new ImString("", 60);
    private boolean blockEntitySnbtOpen = false;

    public static void setPendingDecision(DecisionRequest req) {
        pendingDecision = req;
    }

    private void ensureStudioFields() {
        if (scatterBlocks == null) scatterBlocks = new ArrayList<>();
        if (scatterWeights == null) scatterWeights = new ArrayList<>();
        if (scatterSurfaceInput == null) scatterSurfaceInput = new ImString("", 64);
        if (signLine1 == null) signLine1 = new ImString("", 60);
        if (signLine2 == null) signLine2 = new ImString("", 60);
        if (signLine3 == null) signLine3 = new ImString("", 60);
        if (signLine4 == null) signLine4 = new ImString("", 60);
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
            case KEYBIND_SHEET -> drawKeybindSheet(false);
            case PATTERN -> pattern.draw(visibleControlIds, invokeAction);
            case MASK_BUILDER -> drawMaskBuilderModal(closeModal);
            case SCHEMATIC_BROWSER -> drawSchematicBrowserModal(closeModal);
            case CLIPBOARD_HISTORY -> drawClipboardHistoryPopup(closePopup);
            case EXPORT -> drawExportModal(closeModal);
            case SECTION_POPUP -> drawSectionPopup(st, activeSectionPopupTarget, closePopup);
            case PICKER -> drawPickerPopup(st, closePopup);
            case BLOCK_ENTITY_EDITOR -> drawBlockEntityEditorWindow(st);
            case ENTITY_EDITOR -> drawEntityEditorWindow();
            case DEFORM_STUDIO -> drawDeformStudioWindow(st);
            case SCATTER_STUDIO -> drawScatterStudioWindow(st);
            case MULTI_GRADIENT -> drawMultiGradientWindow(st);
            case ACTION_STUDIO -> macroWindow.draw();
            case DECISION -> drawDecisionModal(closeModal);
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

    /** Set by a harness case that looks at the first-run question, which otherwise stays away from tests. */
    public static boolean onboardingInTests;

    /** The first run's one question, how to hold the editor, over the dimmed screen; the choice applies at once. */
    public void drawOnboardingCard(EditorState st, int screenWidth, int screenHeight) {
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
        ImGui.pushStyleVar(imgui.flag.ImGuiStyleVar.WindowRounding, 6.0f);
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

    private void drawMaskBuilderModal(Runnable closeModal) {
        maskBuilder.draw(closeModal, () -> runAction("mask_builder.apply"));
    }

    private void applyMaskBuilder() {
        maskBuilder.apply();
    }

    private void drawSchematicBrowserModal(Runnable closeModal) {
        if (iconButtonSized("##sb_back", GuiIconResources.icon16("back"), 14f, tr("gui.schem_browser.parent"), null, false)) {
            SchematicListStore.setFolder(SchematicListStore.parentOf(SchematicListStore.getFolder()));
        }
        ImGui.sameLine(0, 4f);
        if (iconButtonSized("##sb_ref", GuiIconResources.icon16("refresh"), 14f, tr("gui.common.refresh"), "/bp schematic list", false)) {
            GuiEditorPackets.schemList();
        }
        ImGui.sameLine(0, 8f);
        schemSearch.set(SchematicListStore.getQuery());
        ImGui.setNextItemWidth(180f);
        if (ImGui.inputTextWithHint("##sb_q", tr("gui.schem_browser.search"), schemSearch)) {
            SchematicListStore.setQuery(schemSearch.get());
        }

        ImGui.setNextItemWidth(160f);
        ImGui.inputTextWithHint("##sb_save_n", tr("gui.schem_browser.save_hint"), schemSaveName);
        ImGui.sameLine(0, 4f);
        if (ImGuiWidgets.actionTile("##sb_save", GuiIconResources.icon16("save"), tr("gui.schem_browser.save_btn"), null, false)) {
            String n = schemSaveName.get().trim();
            if (!n.isEmpty()) GuiEditorPackets.schemSaveSelection(n);
        }

        ImGui.separator();
        List<SchematicListStore.Row> rows = SchematicListStore.rows(
            SchematicListStore.getEntries(), SchematicListStore.getFolder(), SchematicListStore.getQuery()
        );
        float availH = Math.max(80f, ImGui.getContentRegionAvail().y - 28f);
        if (ImGui.beginChild("##sb_rows", 0f, availH, false)) {
            if (rows.isEmpty()) {
                ImGuiWidgets.note(tr(SchematicListStore.getQuery().isBlank() ? "gui.panel.io.empty" : "gui.palette.no_match"));
            }
            for (var r : rows) {
                if (r.folder()) {
                    if (ImGui.selectable(txt("[Dir] " + r.label()))) {
                        SchematicListStore.setFolder(r.path());
                    }
                } else {
                    boolean sel = r.path().equals(SchematicListStore.getSelected());
                    if (ImGui.selectable(txt(r.label() + " (" + r.size() + ")"), sel)) {
                        SchematicListStore.setSelected(r.path());
                    }
                }
            }
        }
        ImGuiFit.endChild();

        String sel = SchematicListStore.getSelected();
        if (sel != null && !sel.isBlank()) {
            if (ImGuiWidgets.primaryButton(tr("gui.schem_browser.load_btn") + "##sb_load", "/bp schematic load " + sel)) {
                GuiEditorPackets.schemLoad(sel);
                closeModal.run();
            }
            ImGui.sameLine(0, 8f);
            if (ImGuiWidgets.actionTile("##sb_del", GuiIconResources.icon16("trash"), tr("gui.schem_browser.delete_btn"), null, false)) {
                GuiEditorPackets.schemDelete(sel);
            }
        }
    }

    private void drawClipboardHistoryPopup(Runnable closePopup) {
        if (iconButtonSized("##ch_ref", GuiIconResources.icon16("refresh"), 14f, tr("gui.common.refresh"), null, false)) {
            ClipboardHistoryStore.request();
        }
        ImGui.separator();
        if (ClipboardHistoryStore.getEntries().isEmpty()) ImGuiWidgets.note(tr("gui.panel.clipboard.empty_hint"));
        for (var ce : ClipboardHistoryStore.getEntries()) {
            String label = "#" + ce.slot() + " " + ce.formattedTime()
                + " (" + ce.width() + "x" + ce.height() + "x" + ce.depth() + ", "
                + LargeNumberFormatter.format(ce.blockCount()) + ")";
            if (ImGui.selectable(txt(label), ce.current())) {
                GuiEditorPackets.bpCommand("history clipboard use " + ce.slot());
                closePopup.run();
                break;
            }
        }
    }

    private void drawExportModal(Runnable closeModal) {
        String[] formats = {"schem", "litematic", "obj", "gltf"};
        for (int i = 0; i < formats.length; i++) {
            if (i > 0) ImGui.sameLine(0, 4f);
            boolean sel = i == exportFormatIdx;
            if (sel) ImGui.pushStyleColor(ImGuiCol.Button, ImGui.getColorU32(ImGuiCol.ButtonActive));
            if (smallButton(formats[i] + "##ef_" + i)) exportFormatIdx = i;
            if (sel) ImGui.popStyleColor();
        }
        ImGui.setNextItemWidth(-1f);
        ImGui.inputTextWithHint("##exp_name", tr("gui.export.file_hint"), exportFileName);
        ImGui.separator();
        ImGuiWidgets.endButtons(tr("gui.export_modal.export_button"));
        if (ImGuiWidgets.primaryButton(tr("gui.export_modal.export_button") + "##exp_go")) {
            String fn = exportFileName.get().trim();
            if (!fn.isEmpty()) {
                GuiEditorPackets.bpCommand("schematic export " + fn + " " + formats[exportFormatIdx]);
                closeModal.run();
            }
        }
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
            applyMaskBuilder();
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
            case "scatter.rows" -> scatterBlocks + " " + scatterWeights;
            case "sign.line1" -> signLine1.get();
            case "nbt.text" -> nbtEditInput.get();
            default -> null;
        };
    }

    private String pickerGroupFilter = "all";

    private void drawPickerPopup(EditorState st, Runnable closePopup) {
        if (pickerMode == PickerMode.BIOME) {
            drawBiomePickerPopup(st, closePopup);
            return;
        }
        ImGui.setNextItemWidth(Math.max(120f, ImGui.getContentRegionAvail().x));
        ImGui.inputTextWithHint("##pick_s", tr("gui.picker.search_hint"), pickerSearch);
        String q = pickerSearch.get().toLowerCase(Locale.ROOT);
        ImGui.separator();

        float totalH = Math.max(90f, ImGui.getContentRegionAvail().y - 20f);
        if (ImGui.beginChild("##pick_cats", 72f, totalH, true)) {
            String[] groups = {"all", "form", "sculpt", "terrain", "paint", "scatter", "line"};
            for (String g : groups) {
                boolean sel = g.equals(pickerGroupFilter);
                if (sel) ImGui.pushStyleColor(ImGuiCol.Button, ImGui.getColorU32(ImGuiCol.ButtonActive));
                if (ImGui.button(tr(pickerGroupKey(g)) + "##pg_" + g, 58f, 0f)) {
                    pickerGroupFilter = g;
                }
                if (sel) ImGui.popStyleColor();
            }
        }
        ImGuiFit.endChild();
        ImGui.sameLine(0, 8f);

        if (ImGui.beginChild("##pick_grid", 0f, totalH, true)) {
            float cardW = 68f;
            float cardH = 44f;
            float availW = Math.max(cardW, ImGui.getContentRegionAvail().x);
            int cols = Math.max(1, (int) Math.floor((availW + 4f) / (cardW + 4f)));
            int idx = 0;
            for (String[][] grp : BrushToolLogic.BRUSH_GROUPS) {
                String fam = grp[0][0];
                if (!"all".equals(pickerGroupFilter) && !fam.equals(pickerGroupFilter)) continue;
                for (int j = 1; j < grp.length; j++) {
                    String b = grp[j][0];
                    String name = tr(ImGuiToolOptionsPanel.brushModeKey(b));
                    if (!q.isEmpty() && !b.contains(q) && !name.toLowerCase(Locale.ROOT).contains(q)) continue;
                    if (idx % cols != 0) ImGui.sameLine(0, 4f);
                    boolean active = st != null && b.equals(st.brushType);
                    String icName = ToolIcons.brush(b);
                    if (iconCardButton("##pc_" + b, GuiIconResources.icon16(icName), name, cardW, cardH, active)) {
                        QuickToolRegistry.armBrush(st, b);
                        closePopup.run();
                        ImGuiFit.endChild();
                        ImGuiWidgets.note(tr("gui.picker.footer_hint"));
                        return;
                    }
                    idx++;
                }
            }
        }
        ImGuiFit.endChild();
        ImGuiWidgets.note(tr("gui.picker.footer_hint"));
    }

    private void drawBiomePickerPopup(EditorState st, Runnable closePopup) {
        ImGui.setNextItemWidth(Math.max(120f, ImGui.getContentRegionAvail().x));
        ImGui.inputTextWithHint("##pick_s", tr("gui.picker.search_hint"), pickerSearch);
        String q = pickerSearch.get().trim().toLowerCase(Locale.ROOT);
        ImGui.separator();

        float totalH = Math.max(90f, ImGui.getContentRegionAvail().y - 20f);
        if (ImGui.beginChild("##bio_pick_grid", 0f, totalH, true)) {
            float btnW = 112f;
            float btnH = 22f;
            float availW = Math.max(btnW, ImGui.getContentRegionAvail().x);
            int cols = Math.max(1, (int) Math.floor((availW + 4f) / (btnW + 4f)));
            int idx = 0;
            String curBiome = st != null && st.biomeToolId != null ? st.biomeToolId : "minecraft:plains";
            for (String biomeId : BiomeAutocomplete.getAllBiomes()) {
                String shortName = biomeId.contains(":") ? biomeId.substring(biomeId.indexOf(':') + 1) : biomeId;
                if (!q.isEmpty() && !biomeId.toLowerCase(Locale.ROOT).contains(q) && !shortName.toLowerCase(Locale.ROOT).contains(q)) {
                    continue;
                }
                if (idx % cols != 0) ImGui.sameLine(0, 4f);
                boolean active = biomeId.equals(curBiome);
                if (active) ImGui.pushStyleColor(ImGuiCol.Button, ImGui.getColorU32(ImGuiCol.ButtonActive));
                if (ImGui.button(txt(shortName) + "##bp_" + biomeId, btnW, btnH)) {
                    if (st != null) {
                        st.biomeToolId = biomeId;
                        st.activateBiomeTool(biomeId, false);
                    }
                    closePopup.run();
                    if (active) ImGui.popStyleColor();
                    ImGuiFit.endChild();
                    ImGuiWidgets.note(tr("gui.picker.footer_hint"));
                    return;
                }
                if (active) ImGui.popStyleColor();
                idx++;
            }
        }
        ImGuiFit.endChild();
        ImGuiWidgets.note(tr("gui.picker.footer_hint"));
    }

    private static String pickerGroupKey(String g) {
        return switch (g) {
            case "form" -> "gui.picker.group.form";
            case "sculpt" -> "gui.picker.group.sculpt";
            case "terrain" -> "gui.picker.group.terrain";
            case "paint" -> "gui.picker.group.paint";
            case "scatter" -> "gui.picker.group.scatter";
            case "line" -> "gui.picker.group.line";
            default -> "gui.picker.group.all";
        };
    }

    /** The target's NBT as text. The box shows only what the server sent for this target, so it cannot write another's. */
    private void drawNbtEditor(String target) {
        NbtViewStore.View v = NbtViewStore.last();
        if (target == null || !target.equals(v.target())) {
            ImGuiWidgets.note(tr("gui.nbt.target_default"));
            if (target != null && !target.equals(nbtAsked)) {
                nbtAsked = target;
                GuiEditorPackets.nbtEdit(target, "");
            }
            return;
        }
        if (v != nbtShown) {
            nbtShown = v;
            nbtAsked = null;
            String formatted = prettySnbt(v.snbt());
            nbtEditInput = new ImString(formatted, Math.max(1024, formatted.length() * 4 + 1024));
        }
        ImGuiWidgets.note(tr("gui.nbt.target_fmt", v.target()));
        float editorH = Math.max(220f, Math.min(420f, ImGui.getContentRegionAvail().y - 34f));
        ImGui.inputTextMultiline("##nbt_snbt", nbtEditInput, Math.max(180f, ImGui.getContentRegionAvail().x), editorH);
        if (ImGuiWidgets.secondaryButton(tr("gui.nbt.apply") + "##nbt_apply")) {
            GuiEditorPackets.nbtEdit(target, nbtEditInput.get());
        }
    }

    /** Formats single-line SNBT with 2-space indentation outside quotes; keeps empty brackets and scalar lists compact. */
    private static String prettySnbt(String snbt) {
        if (snbt == null || snbt.isEmpty()) return "";
        StringBuilder out = new StringBuilder(snbt.length() + 128);
        int indent = 0;
        char quote = 0;
        boolean escaped = false;
        boolean[] inlineBracket = new boolean[64];
        int depth = 0;
        for (int i = 0; i < snbt.length(); i++) {
            char c = snbt.charAt(i);
            if (quote != 0) {
                out.append(c);
                if (escaped) {
                    escaped = false;
                } else if (c == '\\') {
                    escaped = true;
                } else if (c == quote) {
                    quote = 0;
                }
                continue;
            }
            if (c == '"' || c == '\'') {
                quote = c;
                out.append(c);
                continue;
            }
            if (c == '{' || c == '[') {
                char close = c == '{' ? '}' : ']';
                boolean compact = isSimpleBracket(snbt, i, close);
                out.append(c);
                if (depth < inlineBracket.length) inlineBracket[depth] = compact;
                depth++;
                if (!compact) {
                    indent++;
                    appendNewlineIndent(out, indent);
                }
            } else if (c == '}' || c == ']') {
                depth = Math.max(0, depth - 1);
                boolean compact = depth < inlineBracket.length && inlineBracket[depth];
                if (!compact) {
                    indent = Math.max(0, indent - 1);
                    appendNewlineIndent(out, indent);
                }
                out.append(c);
            } else if (c == ',') {
                out.append(c);
                boolean compact = depth > 0 && depth - 1 < inlineBracket.length && inlineBracket[depth - 1];
                if (compact) {
                    out.append(' ');
                } else {
                    appendNewlineIndent(out, indent);
                }
            } else if (c == ':') {
                out.append(": ");
            } else if (!Character.isWhitespace(c)) {
                out.append(c);
            }
        }
        return out.toString();
    }

    /** True for empty brackets or short scalar lists (e.g. {@code [0.0f,1.0f,0.0f]} or {@code [I;1,2]}). */
    private static boolean isSimpleBracket(String s, int openIdx, char close) {
        int j = openIdx + 1;
        while (j < s.length() && Character.isWhitespace(s.charAt(j))) j++;
        if (j < s.length() && s.charAt(j) == close) return true;
        if (s.charAt(openIdx) != '[') return false;
        int len = 0;
        char q = 0;
        boolean esc = false;
        for (int i = openIdx + 1; i < s.length(); i++) {
            char ch = s.charAt(i);
            if (++len > 80) return false;
            if (q != 0) {
                if (esc) esc = false;
                else if (ch == '\\') esc = true;
                else if (ch == q) q = 0;
                continue;
            }
            if (ch == '"' || ch == '\'') q = ch;
            else if (ch == '{' || ch == '[') return false;
            else if (ch == close) return true;
        }
        return false;
    }

    private static void appendNewlineIndent(StringBuilder out, int indent) {
        out.append('\n');
        for (int k = 0; k < indent; k++) out.append("  ");
    }

    private void drawDeformStudioWindow(EditorState st) {
        deformStudio.draw(st);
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

    private void drawScatterStudioWindow(EditorState st) {
        ensureStudioFields();
        // the rows are the current material's blocks: the palette, the brush and this window change the same one
        String material = CurrentMaterial.get();
        if (!material.equals(scatterShown)) {
            scatterShown = material;
            BlockPatternModel m = new BlockPatternModel();
            m.loadFromPatternString(material);
            if (m.isWeightedType() && m.getRawSpecialPattern() == null) {
                scatterBlocks = new ArrayList<>();
                scatterWeights = new ArrayList<>();
                for (BlockPatternModel.PatternEntry e : m.getEntries()) {
                    scatterBlocks.add(e.getBlockId());
                    scatterWeights.add((int) Math.max(1, Math.min(100, Math.round(e.getWeight()))));
                }
            }
        }
        boolean changed = false;
        if (iconButtonSized("##sc_add_mat", GuiIconResources.icon16("plus"), 14f, tr("gui.scatter.add_material"), null, false)) {
            scatterBlocks.add("stone");
            scatterWeights.add(1);
            changed = true;
        }
        ImGui.sameLine(0, 8f);
        BlockField.draw("sc_surf", tr("gui.scatter.surface_hint"), scatterSurfaceInput, 150f, "|");

        for (int i = 0; i < scatterBlocks.size(); i++) {
            ImString bIn = new ImString(scatterBlocks.get(i), 128);
            if (BlockField.draw("scb_" + i, "", bIn, 142f, null)) scatterBlocks.set(i, bIn.get().trim());
            changed |= BlockField.finished();
            ImGui.sameLine(0, 4f);
            ImInt w = new ImInt(scatterWeights.get(i));
            if (editableIntBox("scw_" + i, w, 1, 100, 56f)) {
                scatterWeights.set(i, w.get());
                changed = true;
            }
            if (scatterBlocks.size() < 2) continue;
            ImGui.sameLine(0, 4f);
            if (smallButton("x##scd_" + i)) {
                scatterBlocks.remove(i);
                scatterWeights.remove(i);
                changed = true;
                break;
            }
        }
        if (changed) {
            List<Integer> shares = Set.copyOf(scatterWeights).size() == 1 ? null : scatterWeights;
            String pattern = EditCommandHelper.weightedPattern(scatterBlocks, shares);
            if (!pattern.isEmpty()) {
                CurrentMaterial.set(pattern);
                scatterShown = CurrentMaterial.get();
            }
        }

        ImGui.separator();
        if (!scatterBlocks.isEmpty()) {
            if (ImGuiWidgets.primaryButton(tr("gui.scatter_modal.btn_scatter") + "##sc_apply", "/bp edit overlay")) {
                EditCommandHelper.sendScatterCommand(scatterBlocks, scatterWeights, scatterSurfaceInput.get());
            }
            if (st != null) {
                ImGui.sameLine(0, 8f);
                if (ImGuiWidgets.secondaryButton(tr("gui.scatter.arm_brush") + "##sc_brush")) {
                    QuickToolRegistry.armBrush(st, "scatter");
                }
            }
        }
    }

    private void drawMultiGradientWindow(EditorState st) {
        if (st == null) return;
        String[] axes = {"y", "-y", "x", "z", "radial"};
        for (int i = 0; i < axes.length; i++) {
            if (i > 0) ImGui.sameLine(0, 4f);
            boolean act = axes[i].equals(st.gradientAxis);
            if (act) ImGui.pushStyleColor(ImGuiCol.Button, ImGui.getColorU32(ImGuiCol.ButtonActive));
            if (smallButton(axes[i] + "##mg_ax_" + axes[i])) st.gradientAxis = axes[i];
            if (act) ImGui.popStyleColor();
        }
        ImGui.sameLine(0, 8f);
        if (toggleSwitchRow("##mg_dit", tr("gui.panel.gradient_tool.dither"), st.gradientMultiDither)) {
            st.gradientMultiDither = !st.gradientMultiDither;
        }
        if (toggleSwitchRow("##mg_fil", tr("gui.panel.gradient_tool.fill"), st.gradientFill)) {
            st.gradientFill = !st.gradientFill;
        }

        ImGui.separator();
        List<String> stops = new ArrayList<>();
        for (int i = 0; i < st.gradientMultiStops.length; i++) {
            String blk = st.gradientMultiStops[i] == null ? "" : st.gradientMultiStops[i].trim();
            ImString sIn = new ImString(blk, 128);
            if (BlockField.draw("mgs_" + i, "", sIn, 162f, null)) st.gradientMultiStops[i] = sIn.get().trim();
            ImGui.sameLine(0, 4f);
            if (smallButton(tr("gui.gradient.set_current") + "##mgc_" + i)) {
                st.gradientMultiStops[i] = CurrentMaterial.get();
            }
            if (!blk.isEmpty()) stops.add(blk);
        }

        ImGui.separator();
        if (ImGuiWidgets.primaryButton(tr("gui.panel.gradient.apply_btn") + "##mg_apply", "/bp edit replace")) {
            EditCommandHelper.sendGradientCommand(st.gradientAxis, stops, st.gradientMultiDither, st.gradientFill);
        }
        ImGui.sameLine(0, 8f);
        if (ImGuiWidgets.secondaryButton(tr("gui.gradient.set_as_material") + "##mg_pat")) {
            String pat = EditCommandHelper.gradientPattern(st.gradientAxis, stops, st.gradientMultiDither);
            CurrentMaterial.set(pat);
            st.showToast(tr("gui.gradient.pattern_toast", pat), false);
        }
    }

    /** The picked entity's data as text; everything with a box of its own is in the entity panel. */
    private void drawEntityEditorWindow() {
        var selected = dev.buildpali.gui.platform.fabric.v1_21_1.client.gizmo.EntityGizmoController.getSelectedEntity();
        drawNbtEditor(selected == null ? null : "entity:" + selected.getUuid());
    }

    /** The window edits the block it was opened on, wherever the pointer goes after that. */
    public void openBlockEntity(BlockHitResult hit) {
        blockEntityPos = hit != null && hit.getType() == HitResult.Type.BLOCK ? hit.getBlockPos().toImmutable() : null;
        signShown = null;
        nbtAsked = null;
    }

    private void drawBlockEntityEditorWindow(EditorState st) {
        ensureStudioFields();
        var world = MinecraftClient.getInstance().world;
        var be = world == null || blockEntityPos == null ? null : world.getBlockEntity(blockEntityPos);
        if (be == null) {
            ImGuiWidgets.note(tr("gui.block_entity.none"));
            return;
        }
        String target = "block:" + blockEntityPos.getX() + "," + blockEntityPos.getY() + "," + blockEntityPos.getZ();
        if (!(be instanceof SignBlockEntity sign)) {
            drawNbtEditor(target);
            return;
        }
        ImString[] boxes = {signLine1, signLine2, signLine3, signLine4};
        StringBuilder now = new StringBuilder();
        for (int i = 0; i < 4; i++) now.append(sign.getFrontText().getMessage(i, false).getString()).append('\n');
        if (!now.toString().equals(signShown)) {
            signShown = now.toString();
            String[] lines = signShown.split("\n", -1);
            for (int i = 0; i < 4; i++) boxes[i].set(lines[i]);
        }
        sectionAccentHeader(tr("gui.block_entity.sign_title"));
        ImGui.setNextItemWidth(Math.max(150f, ImGui.getContentRegionAvail().x));
        ImGui.inputTextWithHint("##sg1", tr("gui.block_entity.sign_line", 1), signLine1);
        ImGui.setNextItemWidth(Math.max(150f, ImGui.getContentRegionAvail().x));
        ImGui.inputTextWithHint("##sg2", tr("gui.block_entity.sign_line", 2), signLine2);
        ImGui.setNextItemWidth(Math.max(150f, ImGui.getContentRegionAvail().x));
        ImGui.inputTextWithHint("##sg3", tr("gui.block_entity.sign_line", 3), signLine3);
        ImGui.setNextItemWidth(Math.max(150f, ImGui.getContentRegionAvail().x));
        ImGui.inputTextWithHint("##sg4", tr("gui.block_entity.sign_line", 4), signLine4);
        if (ImGuiWidgets.primaryButton(tr("gui.block_entity.sign_apply") + "##sg_apply")) {
            EditCommandHelper.sendSignTextUpdateCommand(blockEntityPos, signLine1.get(), signLine2.get(), signLine3.get(), signLine4.get());
        }

        ImGui.separator();
        boolean showAdv = (st != null && st.alwaysShowAllOptions) || blockEntitySnbtOpen;
        if (st == null || !st.alwaysShowAllOptions) {
            if (ImGuiWidgets.disclosure("##be_snbt_tog", tr("gui.block_entity.snbt_toggle"), blockEntitySnbtOpen)) {
                blockEntitySnbtOpen = !blockEntitySnbtOpen;
                showAdv = blockEntitySnbtOpen;
            }
        }
        if (showAdv) {
            drawNbtEditor(target);
        }
    }

    private void drawDecisionModal(Runnable closeModal) {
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

    private EditorUiSurface.RegionSnapshot lastTutorialSnapshot = null;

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
