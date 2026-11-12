package dev.buildpali.gui.platform.fabric.v1_21_1.client.config;

import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.EditorSettingsState;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.util.BuildPaliKeybindingManager;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Handles DTO mapping, state copy, and field conversions for editor settings serialization.
 */
public final class EditorSettingsDtoMapper {

    /** 단축키 직렬화용 DTO */
    public static class KeyConfigDto {
        public boolean useCtrl;
        public boolean useShift;
        public boolean useAlt;
        public int keyCode;

        public KeyConfigDto() {}

        public KeyConfigDto(boolean useCtrl, boolean useShift, boolean useAlt, int keyCode) {
            this.useCtrl = useCtrl;
            this.useShift = useShift;
            this.useAlt = useAlt;
            this.keyCode = keyCode;
        }
    }

    /** 최상위 설정 파일 구조 DTO */
    public static class EditorSettingsFileDto {
        public int version = 1;
        public EditorSettingsState settings = new EditorSettingsState();
        public Map<String, KeyConfigDto> keybindings = new LinkedHashMap<>();
        public String[] userPatternPresets = new String[4];
    }

    private EditorSettingsDtoMapper() {}

    public static void copySettings(EditorSettingsState src, EditorSettingsState dest) {
        if (src == null || dest == null) return;

        // Core Module
        dest.wandItemId = src.wandItemId != null ? src.wandItemId : "minecraft:wooden_axe";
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
        dest.selectedGridSnap = src.selectedGridSnap;
        dest.editorGuiScale = src.editorGuiScale;
        dest.editorModernFont = src.editorModernFont;
        dest.editorCustomFont = src.editorCustomFont != null ? src.editorCustomFont : "";
        dest.ghostPreview = src.ghostPreview;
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
                dto.keybindings.put(entry.getKey(), new KeyConfigDto(ke.useCtrl, ke.useShift, ke.useAlt, ke.keyCode));
            }
        }
        return dto;
    }

    public static void restoreKeybindings(EditorSettingsFileDto dto, BuildPaliKeybindingManager keyManager) {
        if (dto == null || dto.keybindings == null || dto.keybindings.isEmpty() || keyManager == null) return;
        for (Map.Entry<String, KeyConfigDto> entry : dto.keybindings.entrySet()) {
            KeyConfigDto k = entry.getValue();
            if (k != null) {
                // the frame-the-selection key was G, which the gizmo's grab takes: a saved plain G moves to "."
                if ("pivot_focus".equals(entry.getKey()) && k.keyCode == org.lwjgl.glfw.GLFW.GLFW_KEY_G
                    && !k.useCtrl && !k.useShift && !k.useAlt) {
                    keyManager.rebind(entry.getKey(), false, false, false, org.lwjgl.glfw.GLFW.GLFW_KEY_PERIOD);
                    continue;
                }
                keyManager.rebind(entry.getKey(), k.useCtrl, k.useShift, k.useAlt, k.keyCode);
            }
        }
    }

    public static void restorePatternPresets(EditorSettingsFileDto dto, String[] targetPresets) {
        if (dto == null || dto.userPatternPresets == null || targetPresets == null) return;
        for (int i = 0; i < Math.min(targetPresets.length, dto.userPatternPresets.length); i++) {
            targetPresets[i] = dto.userPatternPresets[i];
        }
    }
}
