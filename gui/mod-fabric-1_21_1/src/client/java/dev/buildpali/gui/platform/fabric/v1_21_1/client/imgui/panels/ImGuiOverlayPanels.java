package dev.buildpali.gui.platform.fabric.v1_21_1.client.imgui.panels;

import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.block.entity.SignBlockEntity;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.RegistryIdStore;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.gizmo.EntityGizmoMath;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.gizmo.EntityValues;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.autocomplete.BiomeAutocomplete;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.camera.ViewportBindings;
import dev.buildpali.gui.common.macro.ActionSequenceStore;
import dev.buildpali.gui.integration.CommandContextHelper;
import dev.buildpali.gui.integration.EditCommandHelper;
import dev.buildpali.gui.integration.GuiEditorPackets;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.config.EditorConfigPersistenceManager;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.imgui.EditorWorkspaceLayout;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.imgui.ImGuiFit;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.imgui.ImGuiMinecraftOverlay;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.imgui.ImGuiThemeBridge;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.pattern.BlockCatalogRegistry;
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
import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.FavoriteBlocks;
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
import imgui.type.ImFloat;
import imgui.type.ImInt;
import imgui.type.ImString;
import net.minecraft.client.MinecraftClient;
import net.minecraft.util.math.BlockPos;
import org.lwjgl.glfw.GLFW;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.UUID;
import java.util.function.Consumer;
import java.util.function.Predicate;

import static dev.buildpali.gui.platform.fabric.v1_21_1.client.imgui.panels.ImGuiWidgets.argbFloats;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.imgui.panels.ImGuiWidgets.editableFloat3;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.imgui.panels.ImGuiWidgets.editableIntBox;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.imgui.panels.ImGuiWidgets.iconButton;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.imgui.panels.ImGuiWidgets.iconButtonSized;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.imgui.panels.ImGuiWidgets.iconCardButton;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.imgui.panels.ImGuiWidgets.sectionAccentHeader;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.imgui.panels.ImGuiWidgets.smallButton;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.imgui.panels.ImGuiWidgets.stepperSliderFloat;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.imgui.panels.ImGuiWidgets.stepperSliderInt;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.imgui.panels.ImGuiWidgets.toggleSwitchRow;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.imgui.panels.ImGuiWidgets.tr;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.imgui.panels.ImGuiWidgets.txt;

/**
 * Draws the editor's overlay windows (Pattern, Mask Builder, schematic browser, studios, entity editors) and
 * Settings.
 * <p>Parts: onboarding card, mouse settings and keybind sheet with key capture · Pattern window (type controls,
 * weighted entries, catalog grid) · mask, schematic, export, clipboard and picker popups · studio windows (NBT,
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

    private final BlockPatternModel patternModel = new BlockPatternModel();
    private MaskRecipe maskRecipe = new MaskRecipe();
    /** The builder edits the brush's mask, not the one every edit goes through. */
    private boolean maskForBrush;
    /** The mask in force as last heard from the server. */
    private List<String> maskHeard = List.of();
    private final ImString catalogSearch = new ImString("", 128);
    private final ImString pickerSearch = new ImString("", 128);
    private final ImString schemSearch = new ImString("", 128);
    private final ImString schemSaveName = new ImString("build", 64);
    private final ImString exportFileName = new ImString("build_export", 64);
    private final ImString keybindSearch = new ImString("", 64);
    private final ImString patternPresetName = new ImString("", 48);
    private ImString nbtEditInput = new ImString("", 1024);

    private int exportFormatIdx = 0;
    private final ImString replaceFromInput = new ImString("", 128);
    private final ImString replaceToInput = new ImString("", 256);

    // ── Multi-pattern composer & divided block catalog state (lazy null-guarded for SF hotswap) ──
    private String lastSyncedMaterial;
    private BlockCatalogRegistry.Category selectedCatalogCategory;
    private BlockCatalogRegistry.ShapeFilter selectedShapeFilter;
    private BlockCatalogRegistry.ColorFilter selectedColorFilter;
    private boolean catalogReplaceMode;
    private int selectedPatternEntryIdx;
    private static final String PATTERN_ENTRY_PAYLOAD = "BP_PATTERN_ENTRY";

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

    private ImString deformXInput = new ImString("x", 96);
    private ImString deformYInput = new ImString("y", 96);
    private ImString deformZInput = new ImString("z", 96);
    private ImString deformSaveName = new ImString("", 48);
    /** The formula the boxes show; the brush's options change the same one. */
    private String deformShown;
    /** The formula has a part the x, y and z boxes cannot show: one box with its text. */
    private boolean deformRaw;

    private List<String> scatterBlocks = new ArrayList<>();
    private List<Integer> scatterWeights = new ArrayList<>();
    /** The material the scatter rows show. */
    private String scatterShown;
    private ImString scatterSurfaceInput = new ImString("", 64);

    private ImString actionSeqNameInput = new ImString("", 48);
    private ImString actionCardCmdInput = new ImString("", 128);

    private int entityTabIdx = 0; // 0: Display, 1: Armor Stand, 2: SNBT
    private UUID syncedEntityUuid = null;
    private float[] selectedEntityPos = new float[3];
    private float[] selectedEntityTurn = new float[3];
    private float[] selectedEntitySize = {1f, 1f, 1f};
    /** What the entity window last read from the selected entity. */
    private EntityValues shownEntity;
    private int displayBillboardIdx = 3; // fixed, vertical, horizontal, center
    private float displayViewRange = 1.0f;
    private int displayInterp = 0;
    private boolean displayAdvOpen = false;
    private ImString displayContentInput = new ImString("stone", 128);
    private int displayTextWidth = 200;
    private boolean displayTextShadow = false;
    private boolean displayTextSeeThrough = false;

    private boolean standShowArms = true;
    private boolean standNoBasePlate = false;
    private boolean standSmall = false;
    private boolean standInvisible = false;
    private boolean standNoGravity = true;
    // 6 joints * 3 Euler axes (Head, Body, LeftArm, RightArm, LeftLeg, RightLeg)
    private float[] standPose = new float[18];
    private ImString standSaveName = new ImString("", 48);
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

    /** Syncs live entity state into the unified Entity Editor window when opened from the viewport (§9.12). */
    public void syncEntityForEditor(net.minecraft.entity.Entity entity) {
        if (entity == null) return;
        ensureStudioFields();
        syncedEntityUuid = entity.getUuid();
        shownEntity = null;
        showEntityValues(entity);

        EditorState st = EditorState.get();
        if (entity instanceof net.minecraft.entity.decoration.DisplayEntity d) {
            entityTabIdx = 0;
            st.displaySelected = d.getUuid();
            if (d instanceof net.minecraft.entity.decoration.DisplayEntity.BlockDisplayEntity) {
                st.displayKind = "block";
            } else if (d instanceof net.minecraft.entity.decoration.DisplayEntity.ItemDisplayEntity) {
                st.displayKind = "item";
            } else {
                st.displayKind = "text";
            }
            displayViewRange = d.getViewRange();
            displayBillboardIdx = switch (d.getBillboardMode()) {
                case FIXED -> 0;
                case VERTICAL -> 1;
                case HORIZONTAL -> 2;
                case CENTER -> 3;
            };
        } else if (entity instanceof net.minecraft.entity.decoration.ArmorStandEntity) {
            entityTabIdx = 1;
            st.displaySelected = null;
        } else {
            entityTabIdx = 2;
            st.displaySelected = null;
            GuiEditorPackets.nbtEdit("entity:" + entity.getUuid(), "");
        }
    }

    /** Reads the entity's values again when they changed in the world (the gizmo, an undo, another player). */
    private void showEntityValues(net.minecraft.entity.Entity entity) {
        EntityValues now = EntityValues.of(entity);
        if (now.equals(shownEntity)) return;
        EntityValues was = shownEntity;
        shownEntity = now;
        selectedEntityPos = new float[]{(float) now.pos().x, (float) now.pos().y, (float) now.pos().z};
        selectedEntityTurn = new float[]{now.turn().x, now.turn().y, now.turn().z};
        if (now.size() != null) {
            selectedEntitySize = new float[]{now.size().x, now.size().y, now.size().z};
            EditorState st = EditorState.get();
            st.displayYaw = Math.floorMod(Math.round(entity.getYaw()), 360);
            // content typed but not applied yet stays while only the place changes
            if (was == null || !was.content().equals(now.content())) st.displayContent = now.content();
        }
        // so does a pose not applied yet
        if (entity instanceof net.minecraft.entity.decoration.ArmorStandEntity stand
                && (was == null || !was.stand().equals(now.stand()))) {
            standShowArms = stand.shouldShowArms();
            standNoBasePlate = stand.shouldHideBasePlate();
            standSmall = stand.isSmall();
            standInvisible = stand.isInvisible();
            standNoGravity = stand.hasNoGravity();
            copyEuler(stand.getHeadRotation(), 0);
            copyEuler(stand.getBodyRotation(), 3);
            copyEuler(stand.getLeftArmRotation(), 6);
            copyEuler(stand.getRightArmRotation(), 9);
            copyEuler(stand.getLeftLegRotation(), 12);
            copyEuler(stand.getRightLegRotation(), 15);
        }
    }

    private void copyEuler(net.minecraft.util.math.EulerAngle angle, int offset) {
        if (angle == null || standPose == null || offset + 2 >= standPose.length) return;
        standPose[offset] = angle.getPitch();
        standPose[offset + 1] = angle.getYaw();
        standPose[offset + 2] = angle.getRoll();
    }

    private void ensureStudioFields() {
        if (selectedEntityPos == null || selectedEntityPos.length != 3) selectedEntityPos = new float[3];
        if (deformXInput == null) deformXInput = new ImString("x", 96);
        if (deformYInput == null) deformYInput = new ImString("y", 96);
        if (deformZInput == null) deformZInput = new ImString("z", 96);
        if (deformSaveName == null) deformSaveName = new ImString("", 48);
        if (scatterBlocks == null) scatterBlocks = new ArrayList<>();
        if (scatterWeights == null) scatterWeights = new ArrayList<>();
        if (scatterSurfaceInput == null) scatterSurfaceInput = new ImString("", 64);
        if (actionSeqNameInput == null) actionSeqNameInput = new ImString("", 48);
        if (actionCardCmdInput == null) actionCardCmdInput = new ImString("", 128);
        if (displayContentInput == null) displayContentInput = new ImString("stone", 128);
        if (standPose == null || standPose.length != 18) standPose = new float[18];
        if (standSaveName == null) standSaveName = new ImString("", 48);
        if (signLine1 == null) signLine1 = new ImString("", 60);
        if (signLine2 == null) signLine2 = new ImString("", 60);
        if (signLine3 == null) signLine3 = new ImString("", 60);
        if (signLine4 == null) signLine4 = new ImString("", 60);
    }

    public ImString catalogSearchInput() {
        return catalogSearch;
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
            case PATTERN -> drawPatternWindow(visibleControlIds, invokeAction);
            case MASK_BUILDER -> drawMaskBuilderModal(closeModal);
            case SCHEMATIC_BROWSER -> drawSchematicBrowserModal(closeModal);
            case CLIPBOARD_HISTORY -> drawClipboardHistoryPopup(closePopup);
            case EXPORT -> drawExportModal(closeModal);
            case SECTION_POPUP -> drawSectionPopup(st, activeSectionPopupTarget, closePopup);
            case PICKER -> drawPickerPopup(st, closePopup);
            case BLOCK_ENTITY_EDITOR -> drawBlockEntityEditorWindow(st);
            case ENTITY_EDITOR -> drawEntityEditorWindow(st);
            case DEFORM_STUDIO -> drawDeformStudioWindow(st);
            case SCATTER_STUDIO -> drawScatterStudioWindow(st);
            case MULTI_GRADIENT -> drawMultiGradientWindow(st);
            case ACTION_STUDIO -> drawActionStudioWindow();
            case DECISION -> drawDecisionModal(closeModal);
            default -> ImGuiWidgets.paragraph(txt(id.id));
        }
    }

    private String capturingKeyId = null;
    private int capturingKeySlot = 0;

    public boolean isCapturingKeybind() {
        return capturingKeyId != null;
    }

    public void cancelKeybindCapture() {
        capturingKeyId = null;
    }

    /** Captures the next non-modifier keypress when rebinding a shortcut in Settings -> Keybinds. */
    public boolean handleKeybindCapture(int keyCode, int modifiers) {
        if (capturingKeyId == null) return false;
        if ("editor_close".equals(capturingKeyId)) {
            capturingKeyId = null;
            if (keyCode != GLFW.GLFW_KEY_ESCAPE && keyCode != GLFW.GLFW_KEY_UNKNOWN) {
                EditorState.get().customCloseKey = keyCode;
                EditorState.get().closeKeyMode = CloseKeyMode.CUSTOM;
                EditorConfigPersistenceManager.autoSaveSettings();
            }
            return true;
        }
        if (keyCode == GLFW.GLFW_KEY_LEFT_CONTROL || keyCode == GLFW.GLFW_KEY_RIGHT_CONTROL
            || keyCode == GLFW.GLFW_KEY_LEFT_SHIFT || keyCode == GLFW.GLFW_KEY_RIGHT_SHIFT
            || keyCode == GLFW.GLFW_KEY_LEFT_ALT || keyCode == GLFW.GLFW_KEY_RIGHT_ALT
            || keyCode == GLFW.GLFW_KEY_LEFT_SUPER || keyCode == GLFW.GLFW_KEY_RIGHT_SUPER) {
            return true;
        }
        BuildPaliKeybindingManager km = BuildPaliKeybindingManager.get();
        if (keyCode == GLFW.GLFW_KEY_ESCAPE) {
            capturingKeyId = null;
            return true;
        }
        if (keyCode == GLFW.GLFW_KEY_BACKSPACE || keyCode == GLFW.GLFW_KEY_DELETE) {
            km.unbindSlot(capturingKeyId, capturingKeySlot);
            EditorConfigPersistenceManager.autoSaveSettings();
            capturingKeyId = null;
            return true;
        }
        boolean ctrl = (modifiers & GLFW.GLFW_MOD_CONTROL) != 0;
        boolean shift = (modifiers & GLFW.GLFW_MOD_SHIFT) != 0;
        boolean alt = (modifiers & GLFW.GLFW_MOD_ALT) != 0;
        km.rebindSlot(capturingKeyId, capturingKeySlot, ctrl, shift, alt, keyCode);
        EditorConfigPersistenceManager.autoSaveSettings();
        capturingKeyId = null;
        return true;
    }

    /** Renders the §9.6 first-run 4-item setup wizard centered over a dim backdrop. Returns true if dismissed. */
    public boolean drawOnboardingCard(EditorState st, int screenWidth, int screenHeight, Runnable applyAxiomProfile) {
        if (st == null) return false;
        ImGui.setNextWindowPos(0, 0, ImGuiCond.Always);
        ImGui.setNextWindowSize(Math.max(1f, screenWidth), Math.max(1f, screenHeight), ImGuiCond.Always);
        int bgFlags = ImGuiWindowFlags.NoTitleBar | ImGuiWindowFlags.NoResize | ImGuiWindowFlags.NoMove
            | ImGuiWindowFlags.NoScrollbar | ImGuiWindowFlags.NoSavedSettings | ImGuiWindowFlags.NoBringToFrontOnFocus;
        ImGui.pushStyleColor(ImGuiCol.WindowBg, 0, 0, 0, 145);
        if (ImGui.begin("##BPOnboardingDim", bgFlags)) {
        }
        ImGuiFit.end();
        ImGui.popStyleColor();

        float cw = Math.min(540f, Math.max(280f, screenWidth - 32f));
        float ch = Math.min(390f, Math.max(230f, screenHeight - 40f));
        ImGui.setNextWindowPos((screenWidth - cw) * 0.5f, (screenHeight - ch) * 0.5f, ImGuiCond.Always);
        ImGui.setNextWindowSize(cw, ch, ImGuiCond.Always);
        ImGui.pushStyleVar(imgui.flag.ImGuiStyleVar.WindowRounding, 6.0f);
        boolean dismissed = false;
        int cardFlags = ImGuiWindowFlags.NoResize | ImGuiWindowFlags.NoCollapse | ImGuiWindowFlags.NoMove
            | ImGuiWindowFlags.NoSavedSettings;
        if (ImGui.begin(tr("gui.onboarding.title") + "##BPOnboarding", cardFlags)) {
            ImGuiWidgets.paragraph(tr("gui.onboarding.subtitle"));
            ImGui.separator();

            if (smallButton(tr("gui.setup.axiom"))) {
                applyAxiomProfile.run();
            }
            ImGuiWidgets.paragraph(tr("gui.setup.axiom_hint"));
            // 1. Keymap Preset (live applied)
            sectionAccentHeader(tr("gui.onboarding.step1.title"));
            KeymapPresetManager.Preset activePreset = KeymapPresetManager.detectActivePreset();
            KeymapPresetManager.Preset[] presets = KeymapPresetManager.Preset.values();
            for (int i = 0; i < presets.length; i++) {
                KeymapPresetManager.Preset p = presets[i];
                if (i > 0) ImGui.sameLine(0, 4f);
                boolean active = p == activePreset;
                if (active) ImGui.pushStyleColor(ImGuiCol.Button, ImGui.getColorU32(ImGuiCol.ButtonActive));
                if (smallButton(txt(p.getTitleText().getString()) + "##ob_km_" + p.name())) {
                    KeymapPresetManager.applyPreset(p);
                    EditorState.get().keymapBase = p.name();
                    EditorConfigPersistenceManager.autoSaveSettings();
                }
                if (active) ImGui.popStyleColor();
            }
            if (activePreset != null) {
                ImGuiWidgets.note(txt(activePreset.getDescText().getString()));
            }
            ImGui.spacing();

            // 2. Camera Mouse Scheme (live applied)
            sectionAccentHeader(tr("gui.onboarding.step2.title"));
            drawMouseScheme(st);
            ImGui.spacing();

            // 3. Editor UI Scale (live applied via EditorGuiScale.apply())
            sectionAccentHeader(tr("gui.onboarding.step3.title"));
            double[] scales = {0.0, 1.0, 1.5, 2.0, 3.0, 4.0};
            for (int i = 0; i < scales.length; i++) {
                double sc = scales[i];
                if (i > 0) ImGui.sameLine(0, 4f);
                boolean active = Math.abs(st.editorGuiScale - sc) < 0.01;
                if (active) ImGui.pushStyleColor(ImGuiCol.Button, ImGui.getColorU32(ImGuiCol.ButtonActive));
                String lbl = sc == 0.0 ? tr("gui.onboarding.scale.auto") : EditorGuiScale.formatScale(sc);
                if (smallButton(txt(lbl) + "##ob_sc_" + i)) {
                    st.editorGuiScale = sc;
                    EditorGuiScale.apply();
                    EditorConfigPersistenceManager.autoSaveSettings();
                }
                if (active) ImGui.popStyleColor();
            }
            ImGui.spacing();

            // 4. Always Show All Options (live applied)
            sectionAccentHeader(tr("gui.onboarding.step4.title"));
            ImBoolean showAll = new ImBoolean(st.alwaysShowAllOptions);
            if (ImGuiWidgets.checkbox(tr("gui.settings.build.always_show_all") + "##ob_show_all", showAll)) {
                st.alwaysShowAllOptions = showAll.get();
                EditorConfigPersistenceManager.autoSaveSettings();
            }

            ImGui.separator();
            if (smallButton(tr("gui.onboarding.skip") + "##ob_skip")) {
                st.onboardingCompleted = Boolean.TRUE;
                EditorConfigPersistenceManager.autoSaveSettings();
                dismissed = true;
            }
            ImGui.sameLine(0, 8f);
            if (smallButton(tr("gui.onboarding.defaults") + "##ob_def")) {
                KeymapPresetManager.applyPreset(KeymapPresetManager.Preset.BUILDPALI);
                st.mouseScheme = "minecraft";
                st.viewportBindings = null;
                st.keymapBase = "BUILDPALI";
                st.editorGuiScale = 0.0;
                st.alwaysShowAllOptions = false;
                st.onboardingCompleted = Boolean.TRUE;
                EditorGuiScale.apply();
                EditorConfigPersistenceManager.autoSaveSettings();
                dismissed = true;
            }
            ImGui.sameLine(0, 8f);
            if (smallButton(tr("gui.tutorial.try_basic") + "##ob_tut")) {
                st.onboardingCompleted = Boolean.TRUE;
                EditorConfigPersistenceManager.autoSaveSettings();
                EditorTutorialManager.startPart(st.compactWorkspace ? "axiom" : "select");
                dismissed = true;
            }
            ImGui.sameLine(0, 8f);
            ImGui.pushStyleColor(ImGuiCol.Button, ImGui.getColorU32(ImGuiCol.ButtonActive));
            if (smallButton(tr("gui.onboarding.finish") + "##ob_fin")) {
                st.onboardingCompleted = Boolean.TRUE;
                EditorConfigPersistenceManager.autoSaveSettings();
                dismissed = true;
            }
            ImGui.popStyleColor();
        }
        ImGuiFit.end();
        ImGui.popStyleVar();
        return dismissed;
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

    /** The mouse scheme to pick and what its main drags do; each drag is set in the settings window. */
    private void drawMouseScheme(EditorState st) {
        String current = tr("gui.settings.mouse.scheme." + st.mouseScheme);
        if (st.viewportBindings != null) current = tr("gui.setup.modified", current);
        if (ImGui.beginCombo(tr("gui.settings.mouse.header"), current)) {
            for (String scheme : dev.buildpali.gui.platform.fabric.v1_21_1.client.camera.MouseScheme.SCHEMES) {
                if (ImGui.selectable(tr("gui.settings.mouse.scheme." + scheme))) {
                    st.mouseScheme = scheme;
                    st.viewportBindings = null;
                    EditorConfigPersistenceManager.autoSaveSettings();
                }
                if (ImGui.isItemHovered()) ImGuiWidgets.tooltip(tr("gui.settings.mouse.scheme." + scheme + ".tip"), null);
            }
            ImGui.endCombo();
        }
        for (var action : ViewportBindings.Action.values()) {
            int selected = ViewportBindings.get(st.mouseScheme, st.viewportBindings, action);
            if (action == ViewportBindings.Action.LOOK || action == ViewportBindings.Action.PAN || action == ViewportBindings.Action.ZOOM) {
                ImGuiWidgets.note(txt(tr(action.langKey) + "  " + mouseChordLabel(selected)));
            }
        }
    }

    private static String keySection(String id) {
        if (id.startsWith("focus_")) return "panels";
        if (id.startsWith("tool_")) return "tools";
        return switch (id) {
            case "command_palette", "cheat_sheet" -> "editor";
            case "undo", "redo", "copy", "cut", "paste" -> "edit";
            case "camera_teleport", "camera_return", "precision_zoom", "pivot_focus" -> "camera";
            default -> "transform";
        };
    }

    /** Opens the shortcut list on what was sought elsewhere. */
    void searchKeybinds(String sought) {
        keybindSearch.set(sought);
    }

    void drawKeybindSheet(boolean editable) {
        BuildPaliKeybindingManager km = BuildPaliKeybindingManager.get();
        if (!editable) {
            var settings = EditorState.get();
            String close = settings.closeKeyMode == CloseKeyMode.OPEN ? GuiEventHandler.getOpenGuiKeyName()
                : settings.closeKeyMode == CloseKeyMode.CUSTOM ? net.minecraft.client.util.InputUtil.fromKeyCode(settings.customCloseKey, 0).getLocalizedText().getString() : "Esc";
            ImGui.textUnformatted(tr("gui.setup.open_close", GuiEventHandler.getOpenGuiKeyName(), close));
            if (smallButton(tr("gui.tutorial.open_btn") + "##kb_tut")) {
                EditorTutorialManager.openPartList();
            }
            ImGui.separator();
        }
        if (editable) {
            var settings = EditorState.get();
            ImGui.textUnformatted(tr("gui.setup.open_key", GuiEventHandler.getOpenGuiKeyName()));
            if (KeymapPresetManager.detectActivePreset() == null && settings.keymapBase != null) {
                for (var preset : KeymapPresetManager.Preset.values()) if (preset.name().equals(settings.keymapBase))
                    ImGuiWidgets.note(tr("gui.setup.modified", preset.getTitleText().getString()));
            }
            String open = tr("gui.close.open") + " (" + GuiEventHandler.getOpenGuiKeyName() + ")";
            String current = settings.closeKeyMode == CloseKeyMode.OPEN ? open : "Esc";
            if (settings.closeKeyMode == CloseKeyMode.CUSTOM) {
                current = net.minecraft.client.util.InputUtil.fromKeyCode(settings.customCloseKey, 0).getLocalizedText().getString();
            }
            if (ImGui.beginCombo(tr("gui.close.key"), current)) {
                if (ImGui.selectable("Esc")) {
                    settings.closeKeyMode = CloseKeyMode.ESCAPE;
                    capturingKeyId = null;
                    EditorConfigPersistenceManager.autoSaveSettings();
                }
                if (ImGui.selectable(open)) {
                    settings.closeKeyMode = CloseKeyMode.OPEN;
                    capturingKeyId = null;
                    EditorConfigPersistenceManager.autoSaveSettings();
                }
                if (ImGui.selectable(tr("gui.close.custom"))) capturingKeyId = "editor_close";
                ImGui.endCombo();
            }
            KeymapPresetManager.Preset activePreset = KeymapPresetManager.detectActivePreset();
            KeymapPresetManager.Preset[] presets = KeymapPresetManager.Preset.values();
            for (int i = 0; i < presets.length; i++) {
                KeymapPresetManager.Preset p = presets[i];
                if (i > 0) ImGui.sameLine(0, 4f);
                boolean active = p == activePreset;
                if (active) ImGui.pushStyleColor(ImGuiCol.Button, ImGui.getColorU32(ImGuiCol.ButtonActive));
                if (smallButton(txt(p.getTitleText().getString()) + "##kb_pre_" + p.name())) {
                    capturingKeyId = null;
                    KeymapPresetManager.applyPreset(p);
                    EditorState.get().keymapBase = p.name();
                    EditorConfigPersistenceManager.autoSaveSettings();
                }
                if (active) ImGui.popStyleColor();
            }
            ImGui.sameLine(0, 8f);
            if (smallButton(tr("gui.settings.keybinds.reset_all") + "##kb_reset_all")) {
                capturingKeyId = null;
                settings.closeKeyMode = CloseKeyMode.ESCAPE;
                settings.customCloseKey = -1;
                km.resetAllDefaults();
                EditorConfigPersistenceManager.autoSaveSettings();
            }
            if (capturingKeyId != null) {
                ImGuiWidgets.colored(0.95f, 0.80f, 0.30f, 1.0f, tr("editor_close".equals(capturingKeyId) ? "gui.close.capture" : "gui.settings.keybinds.press_key"));
            }
            ImGui.separator();
        }

        ImGui.setNextItemWidth(Math.max(120f, ImGui.getContentRegionAvail().x));
        ImGui.inputTextWithHint("##kb_search", tr("gui.settings.keybinds.filter"), keybindSearch);
        String q = keybindSearch.get().toLowerCase(Locale.ROOT);
        ImGui.separator();
        int flags = imgui.flag.ImGuiTableFlags.SizingFixedFit | imgui.flag.ImGuiTableFlags.ScrollY | imgui.flag.ImGuiTableFlags.NoSavedSettings;
        ImGui.pushStyleVar(imgui.flag.ImGuiStyleVar.CellPadding, 4f, 1f);
        if (ImGui.beginTable("##keybindings", editable ? 4 : 2, flags)) {
            ImGui.tableSetupScrollFreeze(0, 1);
            ImGui.tableSetupColumn(txt(tr("gui.settings.keys.col.action")), imgui.flag.ImGuiTableColumnFlags.WidthStretch);
            if (editable) {
                // as wide as the widest key: a button in a column that fits its content would fold into it instead
                float primary = ImGui.calcTextSize(tr("gui.settings.keys.press_key")).x, secondary = primary;
                for (var binding : km.getKeybindings().values()) {
                    primary = Math.max(primary, ImGui.calcTextSize(binding.getPrimaryDisplay()).x);
                    secondary = Math.max(secondary, ImGui.calcTextSize(binding.getSecondaryDisplay()).x);
                }
                float padding = 2f * ImGui.getStyle().getFramePaddingX() + 2f;
                ImGui.tableSetupColumn(txt(tr("gui.settings.keys.col.primary")), imgui.flag.ImGuiTableColumnFlags.WidthFixed, primary + padding);
                ImGui.tableSetupColumn(txt(tr("gui.settings.keys.col.secondary")), imgui.flag.ImGuiTableColumnFlags.WidthFixed, secondary + padding);
            } else {
                ImGui.tableSetupColumn(txt(tr("gui.settings.keys.col.keys")));
            }
            if (editable) ImGui.tableSetupColumn("##reset");
            ImGui.tableHeadersRow();
            boolean compactSlots = !editable && q.isEmpty();
            for (int slot = 1; compactSlots && slot <= 5; slot++)
                compactSlots = !km.isModified(km.getEntry("tool_preset_" + slot));
            for (String section : new String[]{"editor", "edit", "transform", "camera", "tools", "panels"}) {
                boolean sectionStarted = false;
                for (var entry : km.getKeybindings().entrySet()) {
                    String keyName = entry.getKey();
                    if (!keySection(keyName).equals(section)) continue;
                    boolean slots = compactSlots && keyName.startsWith("tool_preset_");
                    if (slots && !keyName.equals("tool_preset_1")) continue;
                    var b = entry.getValue();
                    String label = slots ? tr("gui.setup.slots") : b.getName();
                    String pDisp = slots ? "Alt+1-5" : b.getPrimaryDisplay();
                    String sDisp = b.getSecondaryDisplay();
                    String chord = BuildPaliKeybindingManager.KeyChord.formatPairDisplay(b.primaryChord(), b.secondaryChord());
                    if (!q.isEmpty()
                        && !keyName.toLowerCase(Locale.ROOT).contains(q)
                        && !tr("gui.keysection." + section).toLowerCase(Locale.ROOT).contains(q)
                        && !label.toLowerCase(Locale.ROOT).contains(q)
                        && !chord.toLowerCase(Locale.ROOT).contains(q)) {
                        continue;
                    }
                    if (!sectionStarted) {
                        ImGui.tableNextRow();
                        ImGui.tableNextColumn();
                        ImGuiWidgets.note(tr("gui.keysection." + section));
                        sectionStarted = true;
                    }
                    ImGui.tableNextRow();
                    ImGui.tableNextColumn();
                    ImGui.textUnformatted(txt(label));
                    if (ImGui.isItemHovered()) ImGuiWidgets.tooltip(b.scope.getDisplay(), null);
                    if (km.hasConflict(b)) {
                        ImGui.sameLine(0, 4f);
                        ImGuiWidgets.colored(0.95f, 0.45f, 0.40f, 1.0f, txt("!"));
                        if (ImGui.isItemHovered()) {
                            ImGuiWidgets.tooltip(tr("gui.settings.keybinds.conflict"), null);
                        }
                    }
                    ImGui.tableNextColumn();
                    if (!editable) {
                        // both on one line that sets the column's width: a wrapped chord cannot be read at a glance
                        boolean first = !"NONE".equals(pDisp), second = !"NONE".equals(sDisp);
                        String keys = first && second ? pDisp + "  /  " + sDisp : first ? pDisp : second ? sDisp : "-";
                        ImGui.pushStyleColor(ImGuiCol.Text, ImGui.getColorU32(ImGuiCol.TextDisabled));
                        ImGui.textUnformatted(txt(keys));
                        ImGui.popStyleColor();
                    } else {
                        boolean cap0 = keyName.equals(capturingKeyId) && capturingKeySlot == 0;
                        if (cap0) ImGui.pushStyleColor(ImGuiCol.Button, ImGui.getColorU32(ImGuiCol.ButtonActive));
                        String b0Txt = cap0 ? tr("gui.settings.keys.press_key") : ("NONE".equals(pDisp) ? "-" : pDisp);
                        if (smallButton(txt(b0Txt) + "##kb0_" + keyName)) {
                            capturingKeyId = keyName;
                            capturingKeySlot = 0;
                        }
                        if (cap0) ImGui.popStyleColor();

                        ImGui.tableNextColumn();
                        boolean cap1 = keyName.equals(capturingKeyId) && capturingKeySlot == 1;
                        if (cap1) ImGui.pushStyleColor(ImGuiCol.Button, ImGui.getColorU32(ImGuiCol.ButtonActive));
                        String b1Txt = cap1 ? tr("gui.settings.keys.press_key") : ("NONE".equals(sDisp) ? "+" : sDisp);
                        if (smallButton(txt(b1Txt) + "##kb1_" + keyName)) {
                            capturingKeyId = keyName;
                            capturingKeySlot = 1;
                        }
                        if (cap1) ImGui.popStyleColor();

                        if (km.isModified(b)) {
                            ImGui.tableNextColumn();
                            if (smallButton(tr("gui.common.reset") + "##kbr_" + keyName)) {
                                capturingKeyId = null;
                                km.resetEntry(keyName);
                                EditorConfigPersistenceManager.autoSaveSettings();
                            }
                        }
                    }
                }
            }
            ImGui.endTable();
        }
        ImGui.popStyleVar();
    }

    private void ensurePatternUiState() {
        if (selectedCatalogCategory == null) selectedCatalogCategory = BlockCatalogRegistry.Category.ALL;
        if (selectedShapeFilter == null) selectedShapeFilter = BlockCatalogRegistry.ShapeFilter.ALL;
        if (selectedColorFilter == null) selectedColorFilter = BlockCatalogRegistry.ColorFilter.ALL;

    }

    private void storePatternSlot(int slot, String pattern) {
        EditorConfigPersistenceManager.setUserPatternPreset(slot, pattern);
    }

    private void commitPatternModel() {
        String pat = patternModel.toPatternString();
        lastSyncedMaterial = pat;
        CurrentMaterial.set(pat);
    }

    private boolean isBlockInModel(String blockId) {
        String norm = blockId.startsWith("minecraft:") ? blockId.substring(10) : blockId;
        for (BlockPatternModel.PatternEntry e : patternModel.getEntries()) {
            String eid = e.getBlockId();
            int st = eid.indexOf('[');
            if (st >= 0) eid = eid.substring(0, st);
            if (eid.equals(norm)) return true;
        }
        return false;
    }

    private void wrapSameLineIfFits(float nextEstW, float spacing) {
        float nextX = ImGui.getItemRectMaxX() + spacing + nextEstW;
        float limitX = ImGui.getWindowPosX() + ImGui.getWindowContentRegionMaxX();
        if (nextX < limitX) {
            ImGui.sameLine(0, spacing);
        }
    }

    private boolean drawPillButton(String label, String idSuffix, boolean active) {
        if (active) {
            ImGui.pushStyleColor(ImGuiCol.Button, ImGui.getColorU32(ImGuiCol.ButtonActive));
        }
        boolean clicked = smallButton(txt(label) + idSuffix);
        if (active) {
            ImGui.popStyleColor();
        }
        return clicked;
    }

    private void syncPatternFromMaterial() {
        String curMat = CurrentMaterial.get();
        if (!java.util.Objects.equals(curMat, lastSyncedMaterial)) {
            patternModel.loadFromPatternString(curMat);
            lastSyncedMaterial = curMat;
            int sz = patternModel.getEntries().size();
            if (selectedPatternEntryIdx >= sz) selectedPatternEntryIdx = Math.max(0, sz - 1);
        }
    }

    public void applyPattern() {
        syncPatternFromMaterial();
        commitPatternModel();
    }

    public void togglePatternUnits() {
        syncPatternFromMaterial();
        if (BlockPatternModel.integerMode) patternModel.toPercentMode();
        else patternModel.toIntegerMode();
        commitPatternModel();
    }

    public boolean setPatternShare(String text) {
        try {
            double share = Double.parseDouble(text);
            if (!Double.isFinite(share)) return false;
            syncPatternFromMaterial();
            patternModel.setShare(selectedPatternEntryIdx, share);
            commitPatternModel();
            return true;
        } catch (NumberFormatException ignored) {
            return false;
        }
    }

    private void drawPatternWindow(Set<String> visibleControlIds, Predicate<String> invokeAction) {
        ensurePatternUiState();
        BlockCatalogRegistry.ensureInitialized();

        syncPatternFromMaterial();

        visibleControlIds.add("pattern.bar");
        float availW = Math.max(120f, ImGui.getContentRegionAvail().x);
        float barW = Math.max(40f, availW - 4 * 20f - 10f);
        String editedPat = ImGuiWidgets.editablePatternBar("##pat_edit_bar", CurrentMaterial.get(), barW, 20f);
        if (editedPat != null) {
            patternModel.loadFromPatternString(editedPat);
            commitPatternModel();
        }
        ImGui.sameLine(0, 4f);
        if (ImGuiWidgets.iconTile("##pat_eq", GuiIconResources.icon16("equalize"), 20f, tr("gui.pattern.equalize_tip"), null, false)) {
            patternModel.equalize();
            commitPatternModel();
        }
        ImGui.sameLine(0, 2f);
        if (ImGuiWidgets.iconTile("##pat_int", GuiIconResources.icon16("format_code"), 20f,
            tr(BlockPatternModel.integerMode ? "gui.pattern.mode_int" : "gui.pattern.mode_pct"), null, BlockPatternModel.integerMode)) {
            invokeAction.test("pattern.mode_int");
        }
        ImGui.sameLine(0, 2f);
        if (ImGuiWidgets.iconTile("##pat_rst", GuiIconResources.REFRESH, 20f,
            tr("gui.common.reset"), tr("gui.pattern.tip.reset"), false)) {
            patternModel.clear();
            selectedPatternEntryIdx = 0;
            commitPatternModel();
        }
        ImGui.sameLine(0, 2f);
        if (ImGuiWidgets.iconTile("##pat_apply", GuiIconResources.icon16("check"), 20f,
            tr("gui.common.apply"), null, false)) {
            invokeAction.test("pattern.apply");
        }

        float bodyH = Math.max(140f, ImGui.getContentRegionAvail().y);
        boolean split = availW >= 360f;
        float leftW = split ? Math.max(156f, Math.min(245f, availW * 0.44f)) : availW;
        float leftH = split ? bodyH : Math.min(190f, bodyH * 0.48f);

        if (ImGui.beginChild("##pat_left_pane", leftW, leftH, true)) {
            drawPatternLeftPane();
        }
        ImGuiFit.endChild();

        if (split) {
            ImGui.sameLine(0, 4f);
        }
        float rightW = split ? Math.max(160f, ImGui.getContentRegionAvail().x) : availW;
        float rightH = split ? bodyH : Math.max(110f, ImGui.getContentRegionAvail().y);
        if (ImGui.beginChild("##pat_right_pane", rightW, rightH, true)) {
            drawPatternRightPane(visibleControlIds);
        }
        ImGuiFit.endChild();
    }

    private void drawPatternLeftPane() {
        float paneW = Math.max(110f, ImGui.getContentRegionAvail().x);

        // 1. Pattern type selector pills (Random / Gradient / Perlin / Simplex / Voronoi / Linear / Scatter / Surface)
        BlockPatternModel.PatternType[] types = BlockPatternModel.PatternType.values();
        for (int i = 0; i < types.length; i++) {
            BlockPatternModel.PatternType pt = types[i];
            String lbl = tr(pt.labelKey);
            if (i > 0) wrapSameLineIfFits(ImGui.calcTextSize(lbl).x + 12f, 2f);
            boolean active = patternModel.getPatternType() == pt && patternModel.getRawSpecialPattern() == null;
            if (drawPillButton(lbl, "##pt_" + pt.name(), active)) {
                patternModel.setPatternType(pt);
                commitPatternModel();
            }
        }

        // 2. Contextual parameters for active pattern type
        drawPatternTypeControls(paneW);

        ImGui.separator();

        // 3. Pattern entry list (3D icon + block + reorder + lock + weight + remove)
        float reserveBottom = 78f;
        float entriesH = Math.max(58f, ImGui.getContentRegionAvail().y - reserveBottom);
        if (ImGui.beginChild("##pat_entries", 0f, entriesH, false)) {
            drawPatternEntriesList();
        }
        ImGuiFit.endChild();

        ImGui.separator();

        // 4. Quick special tokens, 6 quick slots & named $preset pack bar
        drawPatternQuickFooter(paneW);
    }

    private void drawPatternTypeControls(float paneW) {
        BlockPatternModel.PatternType pt = patternModel.getPatternType();
        if (pt == BlockPatternModel.PatternType.RANDOM) return;

        switch (pt) {
            case GRADIENT -> {
                String[][] axes = {
                    {"y", "gui.pattern.axis.y"},
                    {"-y", "gui.pattern.axis.neg_y"},
                    {"x", "gui.pattern.axis.x"},
                    {"z", "gui.pattern.axis.z"},
                    {"radial", "gui.pattern.axis.radial"}
                };
                for (int i = 0; i < axes.length; i++) {
                    String lbl = tr(axes[i][1]);
                    if (i > 0) wrapSameLineIfFits(ImGui.calcTextSize(lbl).x + 10f, 2f);
                    if (drawPillButton(lbl, "##ax_" + i, axes[i][0].equals(patternModel.getGradientAxis()))) {
                        patternModel.setGradientAxis(axes[i][0]);
                        commitPatternModel();
                    }
                }
                ImBoolean dith = new ImBoolean(patternModel.isGradientDither());
                if (ImGuiWidgets.checkbox(tr("gui.pattern.param.dither") + "##gd_dith", dith)) {
                    patternModel.setGradientDither(dith.get());
                    commitPatternModel();
                }
                ImGui.sameLine(0, 8f);
                ImBoolean sm = new ImBoolean(patternModel.isGradientSmooth());
                if (ImGuiWidgets.checkbox(tr("gui.pattern.param.smooth") + "##gd_sm", sm)) {
                    patternModel.setGradientSmooth(sm.get());
                    commitPatternModel();
                }
            }
            case PERLIN, SIMPLEX, VORONOI -> {
                ImGui.alignTextToFramePadding();
                ImGuiWidgets.note(tr("gui.pattern.param.scale"));
                ImGui.sameLine(0, 4f);
                ImFloat sc = new ImFloat((float) patternModel.getNoiseScale());
                ImGui.setNextItemWidth(Math.max(60f, Math.min(110f, paneW - 60f)));
                if (ImGui.dragFloat("##pat_nscale", sc.getData(), 0.5f, 1.0f, 64.0f, "%.1f")) {
                    patternModel.setNoiseScale(sc.get());
                    commitPatternModel();
                }
            }
            case LINEAR -> {
                String[] dims = {"1D", "2D", "3D"};
                for (int d = 1; d <= 3; d++) {
                    if (d > 1) ImGui.sameLine(0, 2f);
                    if (drawPillButton(dims[d - 1], "##ld_" + d, patternModel.getLinearDims() == d)) {
                        patternModel.setLinearDims(d);
                        commitPatternModel();
                    }
                }
                if (patternModel.getLinearDims() > 1) {
                    ImGui.sameLine(0, 8f);
                    ImInt lsc = new ImInt(patternModel.getLinearScale());
                    ImGui.setNextItemWidth(Math.max(46f, paneW - 110f));
                    if (ImGui.dragInt("##pat_lscale", lsc.getData(), 0.15f, 1, 16, "%d")) {
                        patternModel.setLinearScale(lsc.get());
                        commitPatternModel();
                    }
                }
            }
            case SCATTER -> {
                ImGui.alignTextToFramePadding();
                ImGuiWidgets.note(tr("gui.pattern.param.density"));
                ImGui.sameLine(0, 4f);
                ImFloat dn = new ImFloat((float) patternModel.getScatterDensity());
                ImGui.setNextItemWidth(Math.max(60f, Math.min(110f, paneW - 64f)));
                if (ImGui.dragFloat("##pat_sdens", dn.getData(), 0.02f, 0.05f, 1.0f, "%.2f")) {
                    patternModel.setScatterDensity(dn.get());
                    commitPatternModel();
                }
            }
            case SURFACE -> {
                ImGui.alignTextToFramePadding();
                ImGuiWidgets.note(tr("gui.pattern.param.depth"));
                ImGui.sameLine(0, 4f);
                ImInt dp = new ImInt(patternModel.getSurfaceDepth());
                ImGui.setNextItemWidth(Math.max(54f, Math.min(96f, paneW - 64f)));
                if (ImGui.dragInt("##pat_sdepth", dp.getData(), 0.15f, 1, 16, "%d")) {
                    patternModel.setSurfaceDepth(dp.get());
                    commitPatternModel();
                }
            }
            default -> {}
        }
    }

    private void drawPatternEntriesList() {
        List<BlockPatternModel.PatternEntry> entries = patternModel.getEntries();
        boolean weighted = patternModel.isWeightedType();
        float cw = Math.max(100f, ImGui.getContentRegionAvail().x);
        if (selectedPatternEntryIdx >= entries.size()) {
            selectedPatternEntryIdx = Math.max(0, entries.size() - 1);
        }

        int moveFrom = -1;
        int moveTo = -1;
        int remove = -1;
        for (int i = 0; i < entries.size(); i++) {
            var e = entries.get(i);
            ImGui.beginGroup();
            boolean sel = i == selectedPatternEntryIdx;
            if (sel) {
                imgui.ImVec2 rp = ImGui.getCursorScreenPos();
                ImGui.getWindowDrawList().addRectFilled(
                    rp.x, rp.y, rp.x + cw, rp.y + 18f,
                    ImGuiThemeBridge.abgr(EditorStyle.withAlpha(EditorStyle.get(EditorStyle.Token.ACCENT), 0x30)), 2f
                );
            }
            imgui.ImVec2 ep = ImGui.getCursorScreenPos();
            float labelWidth = Math.max(36f, cw - (weighted ? 110f : 80f));
            if (ImGui.invisibleButton("##pe_sel_" + i, labelWidth, 18f)) {
                selectedPatternEntryIdx = i;
            }
            ImGuiMinecraftOverlay.submitBlock(e.getBlockId(), ep.x + 1f, ep.y + 1f, 16f);
            var dl = ImGui.getWindowDrawList();
            dl.pushClipRect(ep.x + 20f, ep.y, ep.x + labelWidth, ep.y + 18f, true);
            dl.addText(ep.x + 20f, ep.y + (18f - ImGui.getTextLineHeight()) * 0.5f,
                ImGuiThemeBridge.abgr(EditorStyle.get(EditorStyle.Token.TEXT)), txt(e.getBlockId()));
            dl.popClipRect();
            if (entries.size() > 1 && ImGui.beginDragDropSource()) {
                ImGui.setDragDropPayload(PATTERN_ENTRY_PAYLOAD, e, imgui.flag.ImGuiCond.Once);
                ImGui.textUnformatted(txt(e.getBlockId()));
                ImGui.endDragDropSource();
            } else if (ImGui.isItemHovered()) {
                ImGuiWidgets.tooltip(e.getBlockId(), entries.size() > 1 ? tr("gui.pattern.tip.reorder") : null);
            }

            if (entries.size() > 1) {
                ImGui.sameLine(0, 2f);
                if (i > 0 && smallButton("^##up_" + i)) {
                    moveFrom = i;
                    moveTo = i - 1;
                }
                if (i < entries.size() - 1) {
                    if (i > 0) ImGui.sameLine(0, 2f);
                    if (smallButton("v##dn_" + i)) {
                        moveFrom = i;
                        moveTo = i + 1;
                    }
                }
            }

            if (weighted) {
                ImGui.sameLine(Math.max(88f, cw - 72f));
                ImFloat wt = new ImFloat((float) e.getWeight());
                ImGui.setNextItemWidth(42f);
                if (ImGui.dragFloat("##wt_" + i, wt.getData(), BlockPatternModel.integerMode ? 0.5f : 0.5f,
                    BlockPatternModel.integerMode ? 1f : 0.1f, 100f,
                    BlockPatternModel.integerMode ? "%.0f" : "%.1f")) {
                    patternModel.setShare(i, wt.get());
                    commitPatternModel();
                }
                ImGui.sameLine(0, 2f);
                if (drawPillButton(e.isLocked() ? "L" : "-", "##lk_" + i, e.isLocked())) {
                    e.setLocked(!e.isLocked());
                }
                if (ImGui.isItemHovered()) {
                    ImGuiWidgets.tooltip(tr("gui.pattern.tip.lock"), null);
                }
            } else {
                ImGui.sameLine(Math.max(88f, cw - 42f));
                ImGuiWidgets.note("#" + (i + 1));
            }

            if (entries.size() > 1) {
                ImGui.sameLine(0, 2f);
                if (smallButton("x##pe_" + i)) {
                    remove = i;
                }
            }
            ImGui.endGroup();
            if (ImGui.beginDragDropTarget()) {
                var dropped = ImGui.acceptDragDropPayload(PATTERN_ENTRY_PAYLOAD, BlockPatternModel.PatternEntry.class);
                if (dropped != null && dropped != e) {
                    moveFrom = entries.indexOf(dropped);
                    moveTo = i;
                }
                ImGui.endDragDropTarget();
            }
        }
        if (moveFrom >= 0) {
            patternModel.moveEntry(moveFrom, moveTo);
            selectedPatternEntryIdx = moveTo;
            commitPatternModel();
        } else if (remove >= 0) {
            patternModel.removeEntry(remove);
            if (selectedPatternEntryIdx > remove) selectedPatternEntryIdx--;
            selectedPatternEntryIdx = Math.max(0, Math.min(selectedPatternEntryIdx, entries.size() - 1));
            commitPatternModel();
        }
    }

    private void drawPatternQuickFooter(float paneW) {
        // Special native pattern functions
        String[][] specials = {
            {"existing()", "gui.pattern.special.keep"},
            {"hand()", "gui.pattern.special.hand"},
            {"hotbar()", "gui.pattern.special.hotbar"},
            {"biomesurface()", "gui.pattern.special.biome"},
            {"clipboard()", "gui.pattern.special.clipboard"},
            {"darken()", "gui.pattern.special.darken"},
            {"lighten()", "gui.pattern.special.lighten"}
        };
        for (int i = 0; i < specials.length; i++) {
            String tok = specials[i][0];
            String lbl = tr(specials[i][1]);
            if (i > 0) wrapSameLineIfFits(ImGui.calcTextSize(lbl).x + 10f, 2f);
            boolean active = tok.equals(patternModel.getRawSpecialPattern());
            if (drawPillButton(lbl, "##sp_" + i, active)) {
                patternModel.setSpecialPattern(tok);
                commitPatternModel();
            }
            if (ImGui.isItemHovered()) {
                ImGuiWidgets.tooltip(tok, null);
            }
        }

        // 6 quick-switch multi-pattern slots (Left: load or save if empty; Right: save; Shift+Right: clear)
        ImGui.alignTextToFramePadding();
        ImGuiWidgets.note(tr("gui.pattern.slots_label"));
        ImGui.beginChild("##pattern_slot_strip", 0f, ImGui.getFrameHeightWithSpacing() + ImGui.getStyle().getScrollbarSize(),
            false, ImGuiWindowFlags.HorizontalScrollbar);
        String[] quickPatternSlots = EditorConfigPersistenceManager.getUserPatternPresets();
        for (int s = 0; s < quickPatternSlots.length; s++) {
            if (s > 0) ImGui.sameLine(0, 2f);
            String slotVal = quickPatternSlots[s];
            boolean empty = slotVal == null || slotVal.isBlank();
            boolean active = !empty && slotVal.equals(CurrentMaterial.get());
            if (drawPillButton(empty ? String.valueOf(s + 1) : "[" + (s + 1) + "]", "##qslot_" + s, active)) {
                if (empty) {
                    storePatternSlot(s, CurrentMaterial.get());
                    EditorState.get().showToast(tr("gui.pattern.storage.saved", s + 1), false);
                } else {
                    patternModel.loadFromPatternString(slotVal);
                    commitPatternModel();
                    EditorState.get().showToast(tr("gui.pattern.storage.loaded", s + 1), false);
                }
            }
            if (ImGui.isItemClicked(1)) {
                if (ImGui.getIO().getKeyShift()) {
                    storePatternSlot(s, "");
                } else {
                    storePatternSlot(s, CurrentMaterial.get());
                    EditorState.get().showToast(tr("gui.pattern.storage.saved", s + 1), false);
                }
            }
            if (ImGui.isItemHovered()) {
                ImGuiWidgets.tooltip(
                    empty ? tr("gui.pattern.slot.empty_tip", s + 1) : tr("gui.pattern.slot.saved_tip", s + 1, slotVal),
                    null
                );
            }
        }

        ImGuiFit.endChild();

        // Named preset pack bar ($name save, /bp custom preset export, /bp custom preset list)
        float saveBtnW = Math.max(44f, ImGui.calcTextSize(tr("gui.pattern.preset_save")).x + 12f);
        float packsBtnW = Math.max(44f, ImGui.calcTextSize(tr("gui.pattern.preset_packs")).x + 12f);
        ImGui.setNextItemWidth(Math.max(54f, paneW - saveBtnW - packsBtnW - 10f));
        ImGui.inputTextWithHint("##pat_preset_name", tr("gui.pattern.preset_name_hint"), patternPresetName);
        ImGui.sameLine(0, 4f);
        if (smallButton(tr("gui.pattern.preset_save") + "##pat_save_var")) {
            String pname = patternPresetName.get().trim().replaceAll("[^a-zA-Z0-9_\\-]", "_");
            String pat = CurrentMaterial.get();
            if (!pname.isEmpty() && pat != null && !pat.isBlank()) {
                GuiEditorPackets.bpCommand("custom arguments add " + pname + " " + pat);
                GuiEditorPackets.bpCommand("custom preset export " + pname + " patterns");
            }
        }
        ImGui.sameLine(0, 4f);
        if (smallButton(tr("gui.pattern.preset_packs") + "##pat_list_packs")) {
            GuiEditorPackets.bpCommand("custom preset list");
        }
    }

    private void drawPatternRightPane(Set<String> visibleControlIds) {
        float paneW = Math.max(120f, ImGui.getContentRegionAvail().x);
        List<BlockCatalogRegistry.BlockCatalogEntry> catalog = BlockCatalogRegistry.query(
            selectedCatalogCategory, selectedShapeFilter, selectedColorFilter, catalogSearch.get()
        );

        // 1. Search bar + clear + match count + Add/Replace click mode toggle
        visibleControlIds.add("catalog.search");
        String modeLbl = tr(catalogReplaceMode ? "gui.pattern.catalog.mode_replace" : "gui.pattern.catalog.mode_add");
        float modeBtnW = Math.max(46f, ImGui.calcTextSize(modeLbl).x + 12f);
        String countTxt = String.valueOf(catalog.size());
        float countW = ImGui.calcTextSize(countTxt).x + 6f;
        boolean hasQuery = !catalogSearch.get().isEmpty();
        float clrW = hasQuery ? 20f : 0f;
        float searchW = Math.max(60f, paneW - modeBtnW - countW - clrW - 12f);
        ImGui.setNextItemWidth(searchW);
        ImGui.inputTextWithHint("##cat_search", tr("gui.pattern.search_blocks"), catalogSearch);
        if (hasQuery) {
            ImGui.sameLine(0, 2f);
            if (smallButton("x##cat_clr")) {
                catalogSearch.set("");
            }
        }
        ImGui.sameLine(0, 4f);
        ImGuiWidgets.note(countTxt);
        ImGui.sameLine(0, 4f);
        if (drawPillButton(modeLbl, "##cat_click_mode", catalogReplaceMode)) {
            catalogReplaceMode = !catalogReplaceMode;
        }

        // 2. Category filter pills
        BlockCatalogRegistry.Category[] cats = BlockCatalogRegistry.DISPLAY_ORDER;
        for (int i = 0; i < cats.length; i++) {
            BlockCatalogRegistry.Category cat = cats[i];
            String lbl = tr(cat.labelKey);
            if (i > 0) wrapSameLineIfFits(ImGui.calcTextSize(lbl).x + 10f, 2f);
            if (drawPillButton(lbl, "##ccat_" + cat.name(), selectedCatalogCategory == cat)) {
                selectedCatalogCategory = cat;
            }
            if (ImGui.isItemHovered()) {
                ImGuiWidgets.tooltip(lbl, tr(cat.descKey));
            }
        }

        // 3. Shape filter pills
        BlockCatalogRegistry.ShapeFilter[] shapes = BlockCatalogRegistry.ShapeFilter.values();
        for (int i = 0; i < shapes.length; i++) {
            BlockCatalogRegistry.ShapeFilter sf = shapes[i];
            String lbl = tr(sf.labelKey);
            if (i > 0) wrapSameLineIfFits(ImGui.calcTextSize(lbl).x + 10f, 2f);
            if (drawPillButton(lbl, "##cshp_" + sf.name(), selectedShapeFilter == sf)) {
                selectedShapeFilter = sf;
            }
        }

        // 4. 16-Color swatch strip + reset filters button
        BlockCatalogRegistry.ColorFilter[] colors = BlockCatalogRegistry.ColorFilter.values();
        var dlSw = ImGui.getWindowDrawList();
        for (int i = 0; i < colors.length; i++) {
            BlockCatalogRegistry.ColorFilter cf = colors[i];
            boolean sel = selectedColorFilter == cf;
            if (i > 0) wrapSameLineIfFits(cf == BlockCatalogRegistry.ColorFilter.ALL ? 26f : 13f, 2f);
            if (cf == BlockCatalogRegistry.ColorFilter.ALL) {
                if (drawPillButton(tr(cf.labelKey), "##ccol_all", sel)) {
                    selectedColorFilter = BlockCatalogRegistry.ColorFilter.ALL;
                }
            } else {
                imgui.ImVec2 cp = ImGui.getCursorScreenPos();
                if (ImGui.invisibleButton("##ccol_" + cf.name(), 12f, 12f)) {
                    selectedColorFilter = sel ? BlockCatalogRegistry.ColorFilter.ALL : cf;
                }
                boolean hov = ImGui.isItemHovered();
                dlSw.addRectFilled(cp.x, cp.y, cp.x + 12f, cp.y + 12f, ImGuiThemeBridge.abgr(cf.swatchRgb), 2f);
                int bdr = sel ? 0xFFFFFFFF : (hov ? ImGuiThemeBridge.abgr(EditorStyle.get(EditorStyle.Token.ACCENT)) : 0x88000000);
                dlSw.addRect(cp.x, cp.y, cp.x + 12f, cp.y + 12f, bdr, 2f, 0, sel ? 1.5f : 1f);
                if (hov) {
                    ImGuiWidgets.tooltip(tr(cf.labelKey), null);
                }
            }
        }
        boolean anyFilter = selectedCatalogCategory != BlockCatalogRegistry.Category.ALL
            || selectedShapeFilter != BlockCatalogRegistry.ShapeFilter.ALL
            || selectedColorFilter != BlockCatalogRegistry.ColorFilter.ALL
            || !catalogSearch.get().isBlank();
        if (anyFilter) {
            wrapSameLineIfFits(46f, 4f);
            if (smallButton(tr("gui.pattern.catalog.reset_filters") + "##cat_rst_flt")) {
                selectedCatalogCategory = BlockCatalogRegistry.Category.ALL;
                selectedShapeFilter = BlockCatalogRegistry.ShapeFilter.ALL;
                selectedColorFilter = BlockCatalogRegistry.ColorFilter.ALL;
                catalogSearch.set("");
            }
        }

        ImGui.separator();

        // 5. Full virtualized 3D block catalog grid (no 96-item cap)
        float listH = Math.max(70f, ImGui.getContentRegionAvail().y);
        if (ImGui.beginChild("##cat_list", 0f, listH, false)) {
            if (catalog.isEmpty()) {
                ImGuiWidgets.note(tr("gui.pattern.no_match"));
            } else {
                drawVirtualizedCatalogGrid(catalog);
            }
        }
        ImGuiFit.endChild();
    }

    private void drawVirtualizedCatalogGrid(List<BlockCatalogRegistry.BlockCatalogEntry> catalog) {
        float childW = ImGui.getContentRegionAvail().x;
        float tile = 24f;
        float gap = 3f;
        int cols = Math.max(1, (int) ((childW + gap) / (tile + gap)));
        int totalItems = catalog.size();
        int totalRows = (totalItems + cols - 1) / cols;
        var dl = ImGui.getWindowDrawList();
        boolean shiftDown = ImGui.getIO().getKeyShift();
        imgui.ImGuiListClipper.forEach(totalRows, new imgui.callback.ImListClipperCallback() {
            @Override
            public void accept(int row) {
                int rowStart = row * cols;
                int rowEnd = Math.min(totalItems, rowStart + cols);
                for (int i = rowStart; i < rowEnd; i++) {
                    var item = catalog.get(i);
                    if (i > rowStart) ImGui.sameLine(0, gap);
                    imgui.ImVec2 tp = ImGui.getCursorScreenPos();
                    boolean inPattern = isBlockInModel(item.id());
                    boolean isFav = FavoriteBlocks.contains(item.id());
                    if (ImGui.invisibleButton("##cat_tile_" + i, tile, tile)) {
                        if (shiftDown) {
                            patternModel.setSingleBlock(item.id());
                            selectedPatternEntryIdx = 0;
                        } else if (catalogReplaceMode) {
                            int idx = Math.max(0, Math.min(selectedPatternEntryIdx, patternModel.getEntries().size() - 1));
                            patternModel.replaceEntry(idx, item.id());
                        } else {
                            patternModel.addShare(item.id());
                            selectedPatternEntryIdx = Math.max(0, patternModel.getEntries().size() - 1);
                        }
                        commitPatternModel();
                    }
                    if (ImGui.isItemClicked(1)) {
                        FavoriteBlocks.toggle(item.id());
                    }
                    boolean hov = ImGui.isItemHovered();
                    int fill = EditorStyle.get(inPattern ? EditorStyle.Token.CHIP_ARMED
                        : (hov ? EditorStyle.Token.BUTTON_HOVERED : EditorStyle.Token.BUTTON));
                    int bdr = EditorStyle.get(inPattern || hov ? EditorStyle.Token.ACCENT : EditorStyle.Token.BORDER);
                    dl.addRectFilled(tp.x, tp.y, tp.x + tile, tp.y + tile, ImGuiThemeBridge.abgr(fill), 2f);
                    dl.addRect(tp.x, tp.y, tp.x + tile, tp.y + tile, ImGuiThemeBridge.abgr(bdr), 2f);
                    ImGuiMinecraftOverlay.submitBlock(item.id(), tp.x + 4f, tp.y + 4f, 16f);
                    if (isFav) {
                        dl.addCircleFilled(tp.x + tile - 4f, tp.y + 4f, 2.0f, 0xFF30D0FF);
                    }
                    if (hov) {
                        ImGuiWidgets.tooltip(
                            item.displayName(),
                            tr(catalogReplaceMode ? "gui.pattern.catalog.hint_replace" : "gui.pattern.catalog.hint_add", item.id())
                        );
                    }
                }
            }
        });
    }

    /** Opens the builder on the mask it will write: the brush's, or the one in force (asked from the server). */
    public void openMaskBuilder(boolean forBrush) {
        maskForBrush = forBrush;
        if (forBrush) {
            maskRecipe = MaskRecipe.parse(EditorState.get().brushMask);
        } else {
            maskHeard = RegistryIdStore.get("global_mask");
            maskRecipe = MaskRecipe.parse(maskHeard.isEmpty() ? "" : maskHeard.get(0));
            RegistryIdStore.request("global_mask");
        }
    }

    private void drawMaskBuilderModal(Runnable closeModal) {
        List<String> now = RegistryIdStore.get("global_mask");
        if (!maskForBrush && !now.equals(maskHeard)) {
            maskHeard = now;
            maskRecipe = MaskRecipe.parse(now.isEmpty() ? "" : now.get(0));
        }
        List<List<MaskRecipe.Cond>> groups = maskRecipe.groups;
        if (groups.isEmpty()) ImGuiWidgets.note(tr("gui.mask_builder.empty_group"));
        for (int gi = 0; gi < groups.size(); gi++) {
            List<MaskRecipe.Cond> g = groups.get(gi);
            if (gi > 0) ImGui.separator();
            if (groups.size() > 1) ImGuiWidgets.note(tr("gui.mask_builder.group", gi + 1));
            for (int i = 0; i < g.size(); i++) {
                if (!drawMaskCondition(g, i, gi + "_" + i)) {
                    g.remove(i);
                    if (g.isEmpty()) groups.remove(gi);
                    break;
                }
            }
            if (gi < groups.size() && groups.get(gi) == g
                    && smallButton("+ " + tr("gui.mask_builder.add_condition") + "##mb_add_" + gi)) {
                g.add(new MaskRecipe.Cond(MaskRecipe.Kind.BLOCK));
            }
        }
        ImGui.separator();
        if (smallButton("+ " + tr(groups.isEmpty() ? "gui.mask_builder.add_condition" : "gui.mask_builder.add_group") + "##mb_add_group")) {
            groups.add(new ArrayList<>(List.of(new MaskRecipe.Cond(MaskRecipe.Kind.BLOCK))));
        }
        String preview = maskRecipe.text();
        ImGuiWidgets.paragraph(txt((preview.isEmpty() ? tr("gui.mask_builder.everything") : preview)));
        String apply = tr(maskForBrush ? "gui.mask_builder.apply_brush" : "gui.mask_builder.apply_global");
        ImGuiWidgets.endButtons(apply);
        if (ImGuiWidgets.primaryButton(apply + "##mb_apply")) {
            runAction("mask_builder.apply");
            closeModal.run();
        }
    }

    private void applyMaskBuilder() {
        if (maskForBrush) {
            EditorState st = EditorState.get();
            st.brushMask = maskRecipe.text();
            BrushToolLogic.reconfigureBrush(st);
        } else {
            EditCommandHelper.sendGlobalMaskCommand(maskRecipe.text());
        }
    }

    /** One condition's row; false when its x was pressed. */
    private static boolean drawMaskCondition(List<MaskRecipe.Cond> g, int i, String id) {
        MaskRecipe.Cond c = g.get(i);
        ImBoolean not = new ImBoolean(c.not);
        if (ImGuiWidgets.checkbox(tr("gui.mask_builder.not_short") + "##not_" + id, not)) c.not = not.get();
        ImGui.sameLine(0, 4f);
        String kindKey = "gui.mask_builder.kind." + c.kind.name().toLowerCase(Locale.ROOT);
        boolean next = smallButton(tr(kindKey) + "##mk_" + id);
        if (ImGui.isItemHovered()) ImGuiWidgets.tooltip(tr(kindKey), tr(kindKey + ".tip"));
        if (next) {
            MaskRecipe.Kind[] kinds = MaskRecipe.Kind.values();
            MaskRecipe.Cond to = new MaskRecipe.Cond(kinds[(c.kind.ordinal() + 1) % kinds.length]);
            to.not = c.not;
            g.set(i, to);
            return true;
        }
        if (c.hasWhat()) {
            ImGui.sameLine(0, 4f);
            ImString w = new ImString(c.what == null ? "" : c.what, 256);
            ImGui.setNextItemWidth(140f);
            if (ImGui.inputText("##mw_" + id, w)) c.what = w.get();
        }
        int min = c.kind == MaskRecipe.Kind.HEIGHT ? -2048 : 0;
        int max = switch (c.kind) {
            case HEIGHT -> 2048;
            case ANGLE -> 90;
            case RANDOM -> 100;
            case BESIDE -> 4;
            default -> 6;
        };
        if (c.numbers() > 0) {
            ImGui.sameLine(0, 4f);
            ImInt a = new ImInt(c.a);
            if (editableIntBox("mb_a_" + id, a, min, max, 48f)) c.a = a.get();
        }
        if (c.numbers() > 1) {
            ImGui.sameLine(0, 4f);
            ImInt b = new ImInt(c.b);
            if (editableIntBox("mb_b_" + id, b, min, max, 48f)) c.b = b.get();
        }
        ImGui.sameLine(0, 4f);
        return !smallButton("x##md_" + id);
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
        ImGui.setNextItemWidth(-1f);
        ImGui.inputTextWithHint("##sec_from", tr("gui.panel.edit.replace_from"), replaceFromInput);
        ImGui.setNextItemWidth(-1f);
        ImGui.inputTextWithHint("##sec_to", CurrentMaterial.get(), replaceToInput);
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
            case "mask_builder.text" -> maskRecipe.text();
            case "deform.y" -> deformYInput.get();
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
            nbtEditInput = new ImString(v.snbt(), Math.max(1024, v.snbt().length() * 4 + 1024));
        }
        ImGuiWidgets.note(tr("gui.nbt.target_fmt", v.target()));
        ImGui.inputTextMultiline("##nbt_snbt", nbtEditInput, Math.max(180f, ImGui.getContentRegionAvail().x), 120f);
        if (ImGuiWidgets.secondaryButton(tr("gui.nbt.apply") + "##nbt_apply")) {
            GuiEditorPackets.nbtEdit(target, nbtEditInput.get());
        }
    }

    private void drawDeformStudioWindow(EditorState st) {
        ensureStudioFields();
        ImGuiWidgets.note(tr("gui.deform.vars_hint"));
        EditorState shared = EditorState.get();
        showDeform(shared.deformExpression);
        boolean typed;
        if (deformRaw) {
            ImGui.setNextItemWidth(-1f);
            typed = ImGui.inputText("##df_raw", deformYInput);
        } else {
            typed = deformField("x", deformXInput) | deformField("y", deformYInput) | deformField("z", deformZInput);
        }
        if (typed) setDeform(shared, deformRaw ? deformYInput.get() : buildDeformExpr());

        String combined = shared.deformExpression;
        if (ImGuiWidgets.primaryButton(tr("gui.deform.apply") + "##df_apply_sel", "/bp edit deform")) {
            if (!combined.isBlank()) {
                EditCommandHelper.sendDeformCommand(combined);
            }
        }
        if (st != null) {
            ImGui.sameLine(0, 8f);
            if (ImGuiWidgets.secondaryButton(tr("gui.deform.arm_brush") + "##df_arm_brush")) {
                QuickToolRegistry.armBrush(st, "deform");
            }
        }

        ImGui.separator();
        ImGuiWidgets.note(tr("gui.slots.user_saved"));
        ImGui.setNextItemWidth(140f);
        ImGui.inputTextWithHint("##df_sname", tr("gui.slots.save_name_hint"), deformSaveName);
        ImGui.sameLine(0, 4f);
        if (iconButtonSized("##df_save", GuiIconResources.icon16("plus"), 14f, tr("gui.deform.presets.save.tooltip"), null, false)) {
            String n = deformSaveName.get().trim();
            shared.deformSlots.put(slotName(n, "gui.deform.default_slot_name", shared.deformSlots.keySet()), combined);
            EditorConfigPersistenceManager.saveSettings();
            deformSaveName.set("");
        }
        if (shared.deformSlots.isEmpty()) ImGuiWidgets.note(tr("gui.deform.empty_slots"));
        String picked = drawSlots("dfs", shared.deformSlots);
        if (picked != null) setDeform(shared, shared.deformSlots.get(picked));
    }

    /** {@code typed}, or the first free numbered name. */
    private static String slotName(String typed, String numberedKey, Set<String> taken) {
        if (!typed.isEmpty()) return typed;
        int n = 1;
        while (taken.contains(tr(numberedKey, n))) n++;
        return tr(numberedKey, n);
    }

    /** The saved slots, each with its x; the name of the one pressed, or null. */
    private static String drawSlots(String id, Map<String, ?> slots) {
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

    private void setDeform(EditorState st, String expr) {
        st.deformExpression = expr;
        if (deformRaw || !expr.equals(buildDeformExpr())) showDeform(expr);
        deformShown = expr;
        if ("left_brush".equals(st.activeTool) && "deform".equals(st.brushType)) BrushToolLogic.reconfigureBrush(st);
    }

    /** One axis: its name, and a box that starts where the boxes of the other axes do. */
    private static boolean deformField(String axis, ImString value) {
        float boxX = ImGui.getCursorPosX() + ImGui.calcTextSize("x =").x + 8f;
        ImGui.alignTextToFramePadding();
        ImGui.textUnformatted(axis + " =");
        ImGui.sameLine();
        ImGui.setCursorPosX(boxX);
        ImGui.setNextItemWidth(-1f);
        return ImGui.inputText("##df_" + axis, value);
    }

    private String buildDeformExpr() {
        List<String> parts = new ArrayList<>();
        String x = deformXInput.get().trim();
        String y = deformYInput.get().trim();
        String z = deformZInput.get().trim();
        if (!x.isEmpty() && !"x".equals(x)) parts.add("x=" + x);
        if (!y.isEmpty() && !"y".equals(y)) parts.add("y=" + y);
        if (!z.isEmpty() && !"z".equals(z)) parts.add("z=" + z);
        if (parts.isEmpty()) return "y=y";
        return String.join(";", parts);
    }

    private static final Pattern DEFORM_PART = Pattern.compile("([xyz])\\s*([-+*/]?)=\\s*(.+)");

    /** Puts the formula in the boxes when it is not the one they show: {@code y-=0.2} is y's box with {@code y-0.2}. */
    private void showDeform(String expr) {
        if (expr == null || expr.equals(deformShown)) return;
        deformShown = expr;
        Map<String, String> axes = new HashMap<>();
        deformRaw = false;
        for (String part : expr.split(";")) {
            Matcher m = DEFORM_PART.matcher(part.trim());
            if (!m.matches() || axes.containsKey(m.group(1)) || m.group(3).startsWith("=")) {
                deformRaw = true;
                break;
            }
            String value = m.group(3).trim();
            if (!m.group(2).isEmpty()) value = m.group(1) + m.group(2) + (value.matches("[\\w.]+") ? value : "(" + value + ")");
            axes.put(m.group(1), value);
        }
        deformXInput.set(axes.getOrDefault("x", "x"));
        deformYInput.set(deformRaw ? expr : axes.getOrDefault("y", "y"));
        deformZInput.set(axes.getOrDefault("z", "z"));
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
        ImGui.setNextItemWidth(130f);
        ImGui.inputTextWithHint("##sc_surf", tr("gui.scatter.surface_hint"), scatterSurfaceInput);

        for (int i = 0; i < scatterBlocks.size(); i++) {
            float sx = ImGui.getCursorScreenPosX();
            float sy = ImGui.getCursorScreenPosY();
            ImGui.dummy(18f, 18f);
            ImGuiMinecraftOverlay.submitBlock(scatterBlocks.get(i), sx, sy, 16f);
            ImGui.sameLine(0, 4f);
            ImString bIn = new ImString(scatterBlocks.get(i), 64);
            ImGui.setNextItemWidth(120f);
            if (ImGui.inputText("##scb_" + i, bIn)) {
                scatterBlocks.set(i, bIn.get().trim());
            }
            changed |= ImGui.isItemDeactivatedAfterEdit();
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
            float sx = ImGui.getCursorScreenPosX();
            float sy = ImGui.getCursorScreenPosY();
            ImGui.dummy(18f, 18f);
            if (!blk.isEmpty()) {
                ImGuiMinecraftOverlay.submitBlock(blk, sx, sy, 16f);
            }
            ImGui.sameLine(0, 4f);
            ImString sIn = new ImString(blk, 64);
            ImGui.setNextItemWidth(140f);
            if (ImGui.inputText("##mgs_" + i, sIn)) {
                st.gradientMultiStops[i] = sIn.get().trim();
            }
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

    private void drawActionStudioWindow() {
        ensureStudioFields();
        ActionSequenceStore.ActionSequence active = ActionSequenceStore.getActiveSequence();
        List<ActionSequenceStore.ActionSequence> seqs = ActionSequenceStore.getSequences();

        for (int i = 0; i < seqs.size(); i++) {
            var s = seqs.get(i);
            if (i > 0) ImGui.sameLine(0, 4f);
            boolean sel = active != null && s.getId().equals(active.getId());
            if (sel) ImGui.pushStyleColor(ImGuiCol.Button, ImGui.getColorU32(ImGuiCol.ButtonActive));
            if (smallButton(txt(GuiText.label(s.getName())) + "##aseq_" + i)) {
                ActionSequenceStore.setActiveSequenceId(s.getId());
                active = s;
            }
            if (sel) ImGui.popStyleColor();
        }

        ImGui.setNextItemWidth(120f);
        ImGui.inputTextWithHint("##as_new_n", tr("gui.action_studio.new_seq_hint"), actionSeqNameInput);
        ImGui.sameLine(0, 4f);
        if (iconButtonSized("##as_new_b", GuiIconResources.icon16("plus"), 14f, tr("gui.action_studio.new_seq_btn"), null, false)) {
            String n = actionSeqNameInput.get().trim();
            ActionSequenceStore.createNewSequence(n.isEmpty() ? tr("gui.action_studio.seq_default", seqs.size() + 1) : n);
            actionSeqNameInput.set("");
            active = ActionSequenceStore.getActiveSequence();
        }
        ImGui.sameLine(0, 8f);
        boolean rec = ActionSequenceStore.isRecording();
        if (ImGuiWidgets.actionTile("##as_rec", GuiIconResources.icon16("record"),
            tr(rec ? "gui.action_studio.rec_stop" : "gui.action_studio.rec_start"), null, rec)) {
            ActionSequenceStore.setRecording(!rec);
        }
        if (active != null && !active.getActions().isEmpty()) {
            final ActionSequenceStore.ActionSequence seqToRun = active;
            ImGui.sameLine(0, 4f);
            if (ImGuiWidgets.actionTile("##as_play", GuiIconResources.icon16("play"), tr("gui.action_studio.btn_run_all"), null, false)) {
                for (ActionSequenceStore.ActionCard card : seqToRun.getActions()) {
                    if (card.isEnabled() && card.getCommand() != null && !card.getCommand().isBlank()) {
                        GuiEditorPackets.bpCommand(card.getCommand());
                    }
                }
            }
            ImGui.sameLine(0, 4f);
            if (ImGuiWidgets.actionTile("##as_step", GuiIconResources.icon16("step_forward"), tr("gui.action_studio.btn_step"), null, false)) {
                int idx = seqToRun.advanceStepCursor();
                if (idx >= 0 && idx < seqToRun.getActions().size()) {
                    ActionSequenceStore.ActionCard card = seqToRun.getActions().get(idx);
                    if (card.getCommand() != null && !card.getCommand().isBlank()) {
                        GuiEditorPackets.bpCommand(card.getCommand());
                    }
                }
            }
        }

        ImGui.separator();
        if (active != null) {
            List<ActionSequenceStore.ActionCard> cards = active.getActions();
            if (cards.isEmpty()) {
                ImGuiWidgets.note(tr("gui.action_studio.empty_cards"));
            } else if (ImGui.beginChild("##as_cards", 0f, 140f, true)) {
                for (int i = 0; i < cards.size(); i++) {
                    ActionSequenceStore.ActionCard c = cards.get(i);
                    ImBoolean en = new ImBoolean(c.isEnabled());
                    if (ImGuiWidgets.checkbox("##ac_en_" + i, en)) c.setEnabled(en.get());
                    ImGui.sameLine(0, 4f);
                    ImGuiWidgets.note(txt("[" + c.getCategory().icon + "]"));
                    ImGui.sameLine(0, 4f);
                    ImGui.textUnformatted(txt(GuiText.label(c.getTitle())));
                    ImGui.sameLine(0, 8f);
                    if (smallButton("^##acu_" + i)) { active.moveUp(i); break; }
                    ImGui.sameLine(0, 2f);
                    if (smallButton("v##acd_" + i)) { active.moveDown(i); break; }
                    ImGui.sameLine(0, 2f);
                    if (smallButton("x##acr_" + i)) { active.removeAction(i); break; }
                }
            }
            if (!cards.isEmpty()) ImGuiFit.endChild();

            ImGui.setNextItemWidth(Math.max(140f, ImGui.getContentRegionAvail().x - 32f));
            ImGui.inputTextWithHint("##as_cmd_in", tr("gui.action_studio.cmd_hint"), actionCardCmdInput);
            ImGui.sameLine(0, 4f);
            if (iconButtonSized("##as_cmd_add", GuiIconResources.icon16("plus"), 14f, tr("gui.action_studio.add_card_tip"), null, false)) {
                String cmd = actionCardCmdInput.get().trim();
                if (!cmd.isEmpty()) {
                    active.addAction(new ActionSequenceStore.ActionCard(
                        UUID.randomUUID().toString(),
                        ActionSequenceStore.ActionCategory.CUSTOM,
                        cmd, cmd, cmd, true
                    ));
                    actionCardCmdInput.set("");
                }
            }
        }
    }

    private void drawEntityEditorWindow(EditorState st) {
        ensureStudioFields();
        MinecraftClient mc = MinecraftClient.getInstance();
        net.minecraft.entity.Entity selected = dev.buildpali.gui.platform.fabric.v1_21_1.client.gizmo.EntityGizmoController.getSelectedEntity();
        if (selected != null) {
            if (!selected.getUuid().equals(syncedEntityUuid)) {
                syncEntityForEditor(selected);
            } else {
                showEntityValues(selected);
            }
            ImGui.textUnformatted(txt(selected.getName().getString()));
            if (smallButton(tr("gui.entity.gizmo.duplicate") + "##ent_dup")) {
                GuiEditorPackets.entityDuplicate(selected.getUuid());
                if (st != null) st.showToast(tr("gui.entity.gizmo.duplicated"), false);
            }
            ImGui.sameLine(0, 4f);
            if (smallButton(tr("gui.common.delete") + "##ent_del")) {
                dev.buildpali.gui.platform.fabric.v1_21_1.client.gizmo.EntityGizmoController.deleteSelected();
            }
            ImGui.sameLine(0, 4f);
            if (smallButton(tr("gui.entity.gizmo.copy_summon") + "##ent_sum") && mc != null && mc.keyboard != null) {
                var id = net.minecraft.registry.Registries.ENTITY_TYPE.getId(selected.getType());
                mc.keyboard.setClipboard(String.format(Locale.ROOT, "/summon %s %.3f %.3f %.3f",
                    id, selected.getX(), selected.getY(), selected.getZ()));
                if (st != null) st.showToast(tr("gui.entity.gizmo.copied_summon"), false);
            }
            ImGui.sameLine(0, 4f);
            if (smallButton(tr("gui.entity.gizmo.deselect") + "##ent_desel")) {
                dev.buildpali.gui.platform.fabric.v1_21_1.client.gizmo.EntityGizmoController.deselect();
            }
            ImGuiWidgets.note(tr("gui.entity.gizmo.position"));
            if (editableFloat3("ent_pos", selectedEntityPos, -30_000_000f, 30_000_000f, "%.2f")) {
                GuiEditorPackets.entityTransform(selected.getUuid(),
                    String.format(Locale.ROOT, "abs=1;pos=%.4f,%.4f,%.4f",
                        selectedEntityPos[0], selectedEntityPos[1], selectedEntityPos[2]));
            }
            if (shownEntity.size() != null) {
                ImGuiWidgets.note(tr("gui.entity.gizmo.rotation"));
                if (editableFloat3("ent_rot", selectedEntityTurn, -360f, 360f, "%.1f")) {
                    GuiEditorPackets.entityTransform(selected.getUuid(), EntityGizmoMath.formatTurnSpec(selectedEntityTurn));
                }
                ImGuiWidgets.note(tr("gui.entity.gizmo.size"));
                if (editableFloat3("ent_size", selectedEntitySize, 0.05f, 16f, "%.2f")) {
                    GuiEditorPackets.entityTransform(selected.getUuid(), EntityGizmoMath.formatSizeSpec(selectedEntitySize));
                }
            }
            ImGui.separator();
        }

        String[] tabKeys = {"gui.entity.tab.display", "gui.entity.tab.armor_stand", "gui.entity.tab.snbt"};
        for (int i = 0; i < tabKeys.length; i++) {
            if (i > 0) ImGui.sameLine(0, 4f);
            boolean act = i == entityTabIdx;
            if (act) ImGui.pushStyleColor(ImGuiCol.Button, ImGui.getColorU32(ImGuiCol.ButtonActive));
            if (smallButton(tr(tabKeys[i]) + "##ent_tab_" + i)) entityTabIdx = i;
            if (act) ImGui.popStyleColor();
        }
        ImGui.separator();

        BlockPos aim = CommandContextHelper.getCrosshairTarget();
        BlockPos spawnAt = aim != null ? aim.up() : (mc != null && mc.player != null ? mc.player.getBlockPos() : BlockPos.ORIGIN);

        if (entityTabIdx == 0 && st != null) {
            String[] kinds = {"block", "item", "text"};
            String[] kindKeys = {"gui.panel.display.block", "gui.panel.display.item", "gui.panel.display.text"};
            for (int i = 0; i < kinds.length; i++) {
                if (i > 0) ImGui.sameLine(0, 4f);
                boolean act = kinds[i].equals(st.displayKind);
                if (act) ImGui.pushStyleColor(ImGuiCol.Button, ImGui.getColorU32(ImGuiCol.ButtonActive));
                if (smallButton(tr(kindKeys[i]) + "##dk_" + kinds[i])) st.displayKind = kinds[i];
                if (act) ImGui.popStyleColor();
            }
            if (!displayContentInput.get().equals(st.displayContent)) {
                displayContentInput.set(st.displayContent == null ? "" : st.displayContent);
            }
            float materialW = ImGui.calcTextSize(tr("gui.entity.display.material_btn")).x + 2f * ImGui.getStyle().getFramePaddingX();
            ImGui.setNextItemWidth(Math.max(80f, ImGui.getContentRegionAvail().x - materialW - 4f));
            String hintKey = "item".equals(st.displayKind) ? "gui.panel.display.content.item"
                : ("text".equals(st.displayKind) ? "gui.panel.display.content.text" : "gui.panel.display.content.block");
            if (ImGui.inputTextWithHint("##dc_in", tr(hintKey), displayContentInput)) {
                st.displayContent = displayContentInput.get();
            }
            ImGui.sameLine(0, 4f);
            if (smallButton(tr("gui.entity.display.material_btn") + "##dc_mat")) {
                st.displayContent = CurrentMaterial.get();
                displayContentInput.set(st.displayContent);
            }
            // for the next one placed; a selected display has its own turn and size above
            if (st.displaySelected == null) {
                ImInt scaleT = new ImInt(Math.max(1, Math.min(50, st.displayScaleTenths)));
                if (stepperSliderInt("disp_scl", tr("gui.panel.display.scale"), scaleT, 1, 50)) {
                    st.displayScaleTenths = scaleT.get();
                }
                ImInt yaw = new ImInt(st.displayYaw);
                if (stepperSliderInt("disp_yaw", tr("gui.panel.display.yaw"), yaw, 0, 360)) {
                    st.displayYaw = yaw.get();
                }
            }
            if ("text".equals(st.displayKind)) {
                ImInt lw = new ImInt(displayTextWidth);
                if (stepperSliderInt("disp_lw", tr("gui.entity.display.line_width"), lw, 40, 400)) displayTextWidth = lw.get();
                if (toggleSwitchRow("##dt_shd", tr("gui.entity.display.shadow"), displayTextShadow)) displayTextShadow = !displayTextShadow;
                if (toggleSwitchRow("##dt_see", tr("gui.entity.display.see_through"), displayTextSeeThrough)) displayTextSeeThrough = !displayTextSeeThrough;
            }
            if (ImGuiWidgets.primaryButton(tr("gui.panel.display.place") + "##disp_sp")) {
                GuiEditorPackets.displaySpawn(spawnAt, st.displayKind, st.displayContent, st.displayScaleTenths / 10.0f, st.displayYaw);
            }
            if (st.displaySelected != null) {
                ImGui.sameLine(0, 4f);
                if (ImGuiWidgets.actionTile("##disp_ed", GuiIconResources.icon16("check"), tr("gui.panel.display.apply"), null, false)) {
                    GuiEditorPackets.displayEdit(st.displaySelected, st.displayContent,
                        Math.max(selectedEntitySize[0], Math.max(selectedEntitySize[1], selectedEntitySize[2])), st.displayYaw);
                }
                ImGui.sameLine(0, 4f);
                if (smallButton(tr("gui.entity.gizmo.reset_transform") + "##disp_rst")) {
                    GuiEditorPackets.entityTransform(st.displaySelected, "reset=1");
                }
                ImGui.sameLine(0, 4f);
                if (ImGuiWidgets.actionTile("##disp_rm", GuiIconResources.icon16("trash"), tr("gui.panel.display.delete"), null, false)) {
                    GuiEditorPackets.displayDelete(st.displaySelected);
                }

                boolean showDispAdv = st.alwaysShowAllOptions || displayAdvOpen;
                if (!st.alwaysShowAllOptions) {
                    if (ImGuiWidgets.disclosure("##disp_adv_tog", tr("gui.entity.gizmo.advanced"), displayAdvOpen)) {
                        displayAdvOpen = !displayAdvOpen;
                        showDispAdv = displayAdvOpen;
                    }
                }
                if (showDispAdv) {
                    String[] bbModes = {"fixed", "vertical", "horizontal", "center"};
                    ImGuiWidgets.note(tr("gui.entity.gizmo.billboard"));
                    for (int bi = 0; bi < bbModes.length; bi++) {
                        if (bi > 0) ImGui.sameLine(0, 4f);
                        boolean bact = displayBillboardIdx == bi;
                        if (bact) ImGui.pushStyleColor(ImGuiCol.Button, ImGui.getColorU32(ImGuiCol.ButtonActive));
                        if (smallButton(txt(bbModes[bi]) + "##dbb_" + bi)) displayBillboardIdx = bi;
                        if (bact) ImGui.popStyleColor();
                    }
                    ImFloat vr = new ImFloat(displayViewRange);
                    if (stepperSliderFloat("disp_vr", tr("gui.entity.gizmo.view_range"), vr, 0.1f, 8.0f, "%.1f")) {
                        displayViewRange = vr.get();
                    }
                    ImInt ip = new ImInt(displayInterp);
                    if (stepperSliderInt("disp_ip", tr("gui.entity.gizmo.interpolation"), ip, 0, 40)) {
                        displayInterp = ip.get();
                    }
                    if (smallButton(tr("gui.entity.gizmo.apply_adv") + "##disp_adv_apply")) {
                        StringBuilder spec = new StringBuilder();
                        spec.append("billboard=").append(bbModes[Math.max(0, Math.min(3, displayBillboardIdx))]);
                        spec.append(";view_range=").append(String.format(Locale.ROOT, "%.2f", displayViewRange));
                        spec.append(";interp=").append(displayInterp);
                        if ("text".equals(st.displayKind)) {
                            spec.append(";line_width=").append(displayTextWidth);
                            spec.append(";shadow=").append(displayTextShadow ? 1 : 0);
                            spec.append(";see_through=").append(displayTextSeeThrough ? 1 : 0);
                        }
                        GuiEditorPackets.displayEditAdvanced(st.displaySelected, st.displayKind, spec.toString());
                    }
                }
            }
        } else if (entityTabIdx == 1) {
            if (toggleSwitchRow("##as_arms", tr("gui.entity_pose_modal.toggle.arms"), standShowArms)) standShowArms = !standShowArms;
            if (toggleSwitchRow("##as_nbp", tr("gui.entity_pose_modal.toggle.no_plate"), standNoBasePlate)) standNoBasePlate = !standNoBasePlate;
            if (toggleSwitchRow("##as_sml", tr("gui.entity_pose_modal.toggle.small"), standSmall)) standSmall = !standSmall;
            if (toggleSwitchRow("##as_inv", tr("gui.entity_pose_modal.toggle.invisible"), standInvisible)) standInvisible = !standInvisible;
            if (toggleSwitchRow("##as_ngr", tr("gui.entity_pose_modal.toggle.no_gravity"), standNoGravity)) standNoGravity = !standNoGravity;

            String[] jointKeys = {
                "gui.panel.entity.joint.head", "gui.panel.entity.joint.body",
                "gui.panel.entity.joint.left_arm", "gui.panel.entity.joint.right_arm",
                "gui.panel.entity.joint.left_leg", "gui.panel.entity.joint.right_leg"
            };
            for (int j = 0; j < 6; j++) {
                ImGuiWidgets.note(tr("gui.entity.pose.joint_axes", tr(jointKeys[j])));
                float[] triplet = {standPose[j * 3], standPose[j * 3 + 1], standPose[j * 3 + 2]};
                if (editableFloat3("jp_" + j, triplet, -180f, 180f, "%.0f")) {
                    standPose[j * 3] = triplet[0];
                    standPose[j * 3 + 1] = triplet[1];
                    standPose[j * 3 + 2] = triplet[2];
                }
            }
            if (ImGuiWidgets.primaryButton(tr("gui.panel.entity.summon_pose") + "##as_summon")) {
                GuiEditorPackets.entitySummon("minecraft:armor_stand", spawnAt, buildArmorStandSnbt());
            }
            if (selected instanceof net.minecraft.entity.decoration.ArmorStandEntity) {
                ImGui.sameLine(0, 8f);
                if (smallButton(tr("gui.entity.gizmo.apply_pose") + "##as_apply_sel")) {
                    GuiEditorPackets.entityPose(selected.getUuid(), buildArmorStandSnbt());
                }
            }
            ImGui.sameLine(0, 8f);
            if (smallButton(tr("gui.entity.pose.reset") + "##as_reset")) {
                standPose = new float[18];
            }

            ImGui.separator();
            ImGuiWidgets.note(tr("gui.slots.user_saved"));
            ImGui.setNextItemWidth(130f);
            ImGui.inputTextWithHint("##ps_name", tr("gui.slots.save_name_hint"), standSaveName);
            ImGui.sameLine(0, 4f);
            if (iconButtonSized("##ps_save", GuiIconResources.icon16("plus"), 14f, tr("gui.common.save"), null, false)) {
                String n = standSaveName.get().trim();
                EditorState shared = EditorState.get();
                shared.poseSlots.put(slotName(n, "gui.entity.pose.default_slot_name", shared.poseSlots.keySet()), standPose.clone());
                EditorConfigPersistenceManager.saveSettings();
                standSaveName.set("");
            }
            Map<String, float[]> poses = EditorState.get().poseSlots;
            if (poses.isEmpty()) ImGuiWidgets.note(tr("gui.entity.pose.empty_slots"));
            String picked = drawSlots("psl", poses);
            if (picked != null && poses.get(picked).length == 18) standPose = poses.get(picked).clone();
        } else {
            drawNbtEditor(selected == null ? null : "entity:" + selected.getUuid());
        }
    }

    private String buildArmorStandSnbt() {
        return String.format(Locale.ROOT,
            "{ShowArms:%db,NoBasePlate:%db,Small:%db,Invisible:%db,NoGravity:%db,"
                + "Pose:{Head:[%.0ff,%.0ff,%.0ff],Body:[%.0ff,%.0ff,%.0ff],"
                + "LeftArm:[%.0ff,%.0ff,%.0ff],RightArm:[%.0ff,%.0ff,%.0ff],"
                + "LeftLeg:[%.0ff,%.0ff,%.0ff],RightLeg:[%.0ff,%.0ff,%.0ff]}}",
            standShowArms ? 1 : 0, standNoBasePlate ? 1 : 0, standSmall ? 1 : 0,
            standInvisible ? 1 : 0, standNoGravity ? 1 : 0,
            standPose[0], standPose[1], standPose[2],
            standPose[3], standPose[4], standPose[5],
            standPose[6], standPose[7], standPose[8],
            standPose[9], standPose[10], standPose[11],
            standPose[12], standPose[13], standPose[14],
            standPose[15], standPose[16], standPose[17]
        );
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
        if (!EditorTutorialManager.isOpen()) {
            lastTutorialSnapshot = null;
            return;
        }
        if (EditorTutorialManager.mode() == EditorTutorialManager.Mode.PART_LIST) {
            float pw = Math.min(430f, Math.max(260f, screenW - 32f));
            float ph = Math.min(340f, Math.max(220f, screenH - 48f));
            ImGui.setNextWindowPos((screenW - pw) * 0.5f, (screenH - ph) * 0.5f, ImGuiCond.Always);
            ImGui.setNextWindowSize(pw, ph, ImGuiCond.Always);
            ImGui.pushStyleVar(imgui.flag.ImGuiStyleVar.WindowRounding, 6.0f);
            int flags = ImGuiWindowFlags.NoResize | ImGuiWindowFlags.NoCollapse | ImGuiWindowFlags.NoSavedSettings;
            if (ImGui.begin(tr("gui.tutorial.title") + "##BPTutorialParts", flags)) {
                var wp = ImGui.getWindowPos();
                var ws = ImGui.getWindowSize();
                lastTutorialSnapshot = new EditorUiSurface.RegionSnapshot(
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
            return;
        }

        EditorTutorialManager.Part part = EditorTutorialManager.activePart();
        EditorTutorialManager.Step step = EditorTutorialManager.currentStep();
        if (part == null || step == null) {
            EditorTutorialManager.close();
            lastTutorialSnapshot = null;
            return;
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

        float cw = Math.min(360f, Math.max(240f, screenW - 32f));
        float ch = Math.min(230f, Math.max(160f, screenH - 56f));
        float cx = Math.max(8f, Math.min((screenW - cw) * 0.5f, screenW - cw - 8f));
        float cy = Math.max(36f, Math.min(screenH - ch - 32f, screenH - ch - 28f));
        ImGui.setNextWindowPos(cx, cy, ImGuiCond.Always);
        ImGui.setNextWindowSize(cw, ch, ImGuiCond.Always);
        ImGui.pushStyleVar(imgui.flag.ImGuiStyleVar.WindowRounding, 6.0f);
        int cFlags = ImGuiWindowFlags.NoResize | ImGuiWindowFlags.NoCollapse | ImGuiWindowFlags.NoSavedSettings;
        if (ImGui.begin(tr("gui.tutorial.title") + "##BPTutorialCallout", cFlags)) {
            var wp = ImGui.getWindowPos();
            var ws = ImGui.getWindowSize();
            lastTutorialSnapshot = new EditorUiSurface.RegionSnapshot(
                "tutorial.callout", (int) wp.x, (int) wp.y, (int) ws.x, (int) ws.y, true, true);
            ImGuiWidgets.note(tr(part.titleKey()) + " (" + (EditorTutorialManager.stepIndex() + 1)
                + "/" + part.steps().size() + ")");
            sectionAccentHeader(tr(step.titleKey()));
            if ("gui.setup.tour_camera".equals(step.bodyKey())) {
                if (smallButton(tr("gui.setup.axiom")) && openScreenAction != null) openScreenAction.accept("setup.axiom");
                ImGuiWidgets.paragraph(tr(step.bodyKey(),
                    mouseChordLabel(ViewportBindings.get(st.mouseScheme, st.viewportBindings, ViewportBindings.Action.LOOK)),
                    mouseChordLabel(ViewportBindings.get(st.mouseScheme, st.viewportBindings, ViewportBindings.Action.PICK))));
            } else if ("gui.setup.tour_edit".equals(step.bodyKey())) {
                String use = mouseChordLabel(ViewportBindings.get(st.mouseScheme, st.viewportBindings, ViewportBindings.Action.USE));
                String undo = BuildPaliKeybindingManager.get().getEntry("undo").getPrimaryDisplay();
                ImGuiWidgets.paragraph(tr(step.bodyKey(), use, undo));
            } else if ("gui.tutorial.part.select.s2.body".equals(step.bodyKey())) {
                int use = ViewportBindings.get(st.mouseScheme, st.viewportBindings, ViewportBindings.Action.USE);
                ImGuiWidgets.paragraph(tr("gui.setup.select_drag", mouseChordLabel(use)));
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
    }
}
