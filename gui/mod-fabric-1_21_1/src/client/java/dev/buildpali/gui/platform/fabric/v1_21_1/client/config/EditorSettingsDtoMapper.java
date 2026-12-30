package dev.buildpali.gui.platform.fabric.v1_21_1.client.config;

import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.ControlDensity;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.EditorSettingsState;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.util.BuildPaliKeybindingManager;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.util.KeymapPresetManager;
import org.lwjgl.glfw.GLFW;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Handles DTO mapping, state copy, and field conversions for editor settings serialization.
 */
public final class EditorSettingsDtoMapper {

    /** 단축키 직렬화용 DTO (nullable secondary로 구버전 JSON 호환 유지). */
    public static class KeyConfigDto {
        public boolean useCtrl;
        public boolean useShift;
        public boolean useAlt;
        public int keyCode;
        public KeyConfigDto secondary;

        public KeyConfigDto() {}

        public KeyConfigDto(boolean useCtrl, boolean useShift, boolean useAlt, int keyCode) {
            this(useCtrl, useShift, useAlt, keyCode, null);
        }

        public KeyConfigDto(boolean useCtrl, boolean useShift, boolean useAlt, int keyCode, KeyConfigDto secondary) {
            this.useCtrl = useCtrl;
            this.useShift = useShift;
            this.useAlt = useAlt;
            this.keyCode = keyCode;
            this.secondary = secondary;
        }
    }

    /** 최상위 설정 파일 구조 DTO */
    public static class EditorSettingsFileDto {
        public int version = 1;
        public EditorSettingsState settings = new EditorSettingsState();
        public Map<String, KeyConfigDto> keybindings = new LinkedHashMap<>();
        public Map<String, KeyConfigDto> userKeymapPreset = new LinkedHashMap<>();
        public String[] userPatternPresets = new String[4];
    }

    private EditorSettingsDtoMapper() {}

    public static void copySettings(EditorSettingsState src, EditorSettingsState dest) {
        if (src == null || dest == null) return;

        dest.closeKeyMode = src.closeKeyMode != null ? src.closeKeyMode : EditorSettingsState.CloseKeyMode.OPEN;
        dest.customCloseKey = src.customCloseKey;

        // Core Module
        dest.wandItemId = src.wandItemId != null ? src.wandItemId : "minecraft:wooden_axe";
        dest.navWandItemId = src.navWandItemId != null ? src.navWandItemId : "minecraft:compass";
        dest.rayTraceDistance = src.rayTraceDistance;
        dest.includeFluids = src.includeFluids;
        dest.tickTimeBudgetMs = src.tickTimeBudgetMs;
        dest.historyMaxSize = src.historyMaxSize;
        dest.historyMaxUndoCount = src.historyMaxUndoCount;
        dest.historyPersistenceMode = src.historyPersistenceMode;
        dest.clipboardMaxBlocks = src.clipboardMaxBlocks;
        dest.maxSelectionVolume = src.maxSelectionVolume;
        dest.unknownMappingPolicy = src.unknownMappingPolicy;
        dest.unknownMappingFallback = src.unknownMappingFallback != null ? src.unknownMappingFallback : "minecraft:air";

        // AI Module
        dest.useLocalLlm = src.useLocalLlm;
        dest.aiTemperature = src.aiTemperature;
        dest.aiMaxTokens = src.aiMaxTokens;
        dest.aiAutoExecute = src.aiAutoExecute;
        dest.aiEnableChainOfThought = src.aiEnableChainOfThought;
        dest.aiEnableFewShot = src.aiEnableFewShot;
        dest.aiBaseUrl = src.aiBaseUrl != null ? src.aiBaseUrl : "https://api.openai.com/v1/chat/completions";
        dest.localModelsCacheTtlSeconds = src.localModelsCacheTtlSeconds;

        dest.flightSpeed = src.flightSpeed;
        dest.shiftSpeedMultiplier = src.shiftSpeedMultiplier;
        dest.viewportBindings = src.viewportBindings == null ? null : src.viewportBindings.clone();
        dest.leftDockFolded = src.leftDockFolded;
        dest.rightDockFolded = src.rightDockFolded;
        dest.classicMenuBar = src.classicMenuBar;
        dest.uiAnimationSpeed = EditorSettingsState.validAnimationSpeed(src.uiAnimationSpeed);
        dest.controlScheme = KeymapPresetManager.Preset.of(src.controlScheme).id;
        dest.mouseInvertX = src.mouseInvertX;
        dest.mouseInvertY = src.mouseInvertY;
        dest.mousePanInvert = src.mousePanInvert;
        dest.mouseDollyInvert = src.mouseDollyInvert;
        dest.selectedGridSnap = src.selectedGridSnap;
        dest.editorGuiScale = src.editorGuiScale;
        dest.editorModernFont = src.editorModernFont;
        dest.editorCustomFont = src.editorCustomFont != null ? src.editorCustomFont : "";
        dest.ghostPreview = src.ghostPreview;
        dest.ghostHighlightOverwrite = src.ghostHighlightOverwrite;
        dest.ghostSimplifyThreshold = src.ghostSimplifyThreshold > 0
            ? Math.max(500, Math.min(50000, src.ghostSimplifyThreshold))
            : 5000;
        dest.alwaysShowAllOptions = src.alwaysShowAllOptions;
        dest.sectionOpenAsPopup = src.sectionOpenAsPopup;
        dest.controlDensity = src.controlDensity != null ? src.controlDensity : ControlDensity.ICONS;
        dest.showCommandInStatusBar = src.showCommandInStatusBar;
        dest.reopenWindowsOnOpen = src.reopenWindowsOnOpen;
        dest.savedViewTabs = src.savedViewTabs;
        dest.showFps = src.showFps;
        dest.checkUpdates = src.checkUpdates;
        dest.skippedVersion = src.skippedVersion == null ? "" : src.skippedVersion;
        dest.hiddenStatusWidgets = src.hiddenStatusWidgets == null ? "" : src.hiddenStatusWidgets;
        dest.lastRightPanels = src.lastRightPanels == null ? "" : src.lastRightPanels;
        dest.onboardingCompleted = src.onboardingCompleted != null ? src.onboardingCompleted : Boolean.FALSE;
        dest.completedTutorialParts = src.completedTutorialParts != null ? src.completedTutorialParts : "";
        dest.rightQuickBarItems = src.rightQuickBarItems != null && !src.rightQuickBarItems.isBlank()
            ? src.rightQuickBarItems : "time,weather,noclip,reach,force_place,grid_snap";
        dest.numberFormatStyle = src.numberFormatStyle != null ? src.numberFormatStyle : "comma";
        dest.numberFormatDecimals = Math.max(0, Math.min(4, src.numberFormatDecimals));
        dest.numberFormatTrimZeros = src.numberFormatTrimZeros;
        dest.numberFormatDecimalSep = src.numberFormatDecimalSep != null ? src.numberFormatDecimalSep : "dot";
        dest.numberFormatThreshold = Math.max(0, src.numberFormatThreshold);
        dest.workspaceLayoutJson = src.workspaceLayoutJson != null ? src.workspaceLayoutJson : "";
        dest.gizmoRenderStyle = src.gizmoRenderStyle;
        dest.overlapResolutionPolicy = src.overlapResolutionPolicy;

        dest.selectedAiModel = src.selectedAiModel;
        dest.aiModel = src.aiModel != null ? src.aiModel : "";
        dest.localLlmUrl = src.localLlmUrl != null ? src.localLlmUrl : "http://localhost:11434/api/chat";
        dest.localLlmModel = src.localLlmModel != null ? src.localLlmModel : "qwen2.5-coder:7b";

        dest.panelGlassOpacity = src.panelGlassOpacity;
        dest.selectedThemePreset = src.selectedThemePreset;
        dest.uiAccentColor = src.uiAccentColor;
        dest.styleOverrides = src.styleOverrides != null ? src.styleOverrides : "";
        dest.styleName = src.styleName != null ? src.styleName : "";
        dest.settingsSectionsOpen = src.settingsSectionsOpen != null
            ? new java.util.HashMap<>(src.settingsSectionsOpen) : new java.util.HashMap<>();
        dest.deformSlots = src.deformSlots != null ? new LinkedHashMap<>(src.deformSlots) : new LinkedHashMap<>();
        dest.poseSlots = src.poseSlots != null ? new LinkedHashMap<>(src.poseSlots) : new LinkedHashMap<>();
        if (src.favoriteBlocks != null) dest.favoriteBlocks = new java.util.ArrayList<>(src.favoriteBlocks);
        if (src.recentBlocks != null) dest.recentBlocks = new java.util.ArrayList<>(src.recentBlocks);
        dest.selectionBoxColor = src.selectionBoxColor;
        dest.hologramColor = src.hologramColor;
    }

    public static EditorSettingsFileDto buildDto(
            EditorSettingsState settingsState,
            String[] userPatternPresets,
            BuildPaliKeybindingManager keyManager
    ) {
        EditorSettingsFileDto dto = new EditorSettingsFileDto();
        copySettings(settingsState, dto.settings);
        dto.userPatternPresets = userPatternPresets != null ? userPatternPresets.clone() : new String[4];

        if (keyManager != null) {
            for (Map.Entry<String, BuildPaliKeybindingManager.KeyEntry> entry : keyManager.getKeybindings().entrySet()) {
                BuildPaliKeybindingManager.KeyEntry ke = entry.getValue();
                KeyConfigDto sec = toDto(ke.secondaryChord());
                dto.keybindings.put(entry.getKey(), new KeyConfigDto(ke.useCtrl, ke.useShift, ke.useAlt, ke.keyCode, sec));
            }
        }
        for (Map.Entry<String, BuildPaliKeybindingManager.KeySnapshot> entry : KeymapPresetManager.getUserSlotSnapshot().entrySet()) {
            BuildPaliKeybindingManager.KeySnapshot snap = entry.getValue();
            if (snap != null) {
                dto.userKeymapPreset.put(entry.getKey(),
                        new KeyConfigDto(snap.useCtrl, snap.useShift, snap.useAlt, snap.keyCode, toDto(snap.secondary)));
            }
        }
        return dto;
    }

    public static void restoreUserKeymapPreset(EditorSettingsFileDto dto) {
        if (dto == null || dto.userKeymapPreset == null || dto.userKeymapPreset.isEmpty()) {
            KeymapPresetManager.loadUserSlot(null);
            return;
        }
        Map<String, BuildPaliKeybindingManager.KeySnapshot> slot = new LinkedHashMap<>();
        for (Map.Entry<String, KeyConfigDto> entry : dto.userKeymapPreset.entrySet()) {
            if ("redo_alt".equals(entry.getKey())) continue;
            KeyConfigDto k = entry.getValue();
            if (k != null) {
                slot.put(entry.getKey(),
                        new BuildPaliKeybindingManager.KeySnapshot(k.useCtrl, k.useShift, k.useAlt, k.keyCode, toChord(k.secondary)));
            }
        }
        KeyConfigDto legacyAlt = dto.userKeymapPreset.get("redo_alt");
        if (legacyAlt != null && legacyAlt.keyCode != GLFW.GLFW_KEY_UNKNOWN) {
            BuildPaliKeybindingManager.KeySnapshot redo = slot.get("redo");
            BuildPaliKeybindingManager.KeyChord altChord = new BuildPaliKeybindingManager.KeyChord(
                    legacyAlt.useCtrl, legacyAlt.useShift, legacyAlt.useAlt, legacyAlt.keyCode);
            if (redo != null && redo.secondary == null) {
                slot.put("redo", new BuildPaliKeybindingManager.KeySnapshot(redo.useCtrl, redo.useShift, redo.useAlt, redo.keyCode, altChord));
            }
        }
        KeymapPresetManager.loadUserSlot(slot);
    }

    public static void restoreKeybindings(EditorSettingsFileDto dto, BuildPaliKeybindingManager keyManager) {
        if (dto == null || dto.keybindings == null || dto.keybindings.isEmpty() || keyManager == null) return;
        for (Map.Entry<String, KeyConfigDto> entry : dto.keybindings.entrySet()) {
            if ("redo_alt".equals(entry.getKey())) continue;
            KeyConfigDto k = entry.getValue();
            if (k == null) continue;
            BuildPaliKeybindingManager.KeyChord sec = toChord(k.secondary);
            // the frame-the-selection key was G, which the gizmo's grab takes: a saved plain G moves to "."
            if ("pivot_focus".equals(entry.getKey()) && k.keyCode == GLFW.GLFW_KEY_G
                    && !k.useCtrl && !k.useShift && !k.useAlt) {
                keyManager.rebindBoth(entry.getKey(), false, false, false, GLFW.GLFW_KEY_PERIOD, sec);
                continue;
            }
            keyManager.rebindBoth(entry.getKey(), k.useCtrl, k.useShift, k.useAlt, k.keyCode, sec);
        }
        KeyConfigDto legacyAlt = dto.keybindings.get("redo_alt");
        if (legacyAlt != null && legacyAlt.keyCode != GLFW.GLFW_KEY_UNKNOWN) {
            var redo = keyManager.getEntry("redo");
            KeyConfigDto savedRedo = dto.keybindings.get("redo");
            boolean redoHadExplicitNullSecondary = savedRedo != null && savedRedo.secondary == null;
            if (redo != null && (redoHadExplicitNullSecondary || !redo.hasSecondary())) {
                keyManager.rebindSecondary("redo", legacyAlt.useCtrl, legacyAlt.useShift, legacyAlt.useAlt, legacyAlt.keyCode);
            }
        }
    }

    private static KeyConfigDto toDto(BuildPaliKeybindingManager.KeyChord chord) {
        if (chord == null || !chord.isBound()) return null;
        return new KeyConfigDto(chord.useCtrl(), chord.useShift(), chord.useAlt(), chord.keyCode());
    }

    private static BuildPaliKeybindingManager.KeyChord toChord(KeyConfigDto dto) {
        if (dto == null || dto.keyCode == GLFW.GLFW_KEY_UNKNOWN) return null;
        return new BuildPaliKeybindingManager.KeyChord(dto.useCtrl, dto.useShift, dto.useAlt, dto.keyCode);
    }

    public static void restorePatternPresets(EditorSettingsFileDto dto, String[] targetPresets) {
        if (dto == null || dto.userPatternPresets == null || targetPresets == null) return;
        for (int i = 0; i < Math.min(targetPresets.length, dto.userPatternPresets.length); i++) {
            targetPresets[i] = dto.userPatternPresets[i];
        }
    }
}
