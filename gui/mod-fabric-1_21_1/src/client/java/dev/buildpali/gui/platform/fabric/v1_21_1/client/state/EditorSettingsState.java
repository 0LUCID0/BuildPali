package dev.buildpali.gui.platform.fabric.v1_21_1.client.state;

/**
 * 에디터 모달 설정 및 전역 환경설정 상태.
 * 단일 책임 원칙(SRP)에 따라 모달 설정 상태와 기본값 복원 책임을 전담합니다.
 */
public class EditorSettingsState {

    public enum GizmoRenderStyle {
        ARROW,
        VOXEL
    }

    public enum OverlapResolutionPolicy {
        ASK,
        ALWAYS_ALLOW,
        ALWAYS_CANCEL
    }

    public GizmoRenderStyle gizmoRenderStyle = GizmoRenderStyle.ARROW;
    public OverlapResolutionPolicy overlapResolutionPolicy = OverlapResolutionPolicy.ASK;

    public double flightSpeed = 1.0;

    // ── Core Module Settings (written to config/buildpali-core.json) ──
    public String wandItemId = "minecraft:wooden_axe";
    public double rayTraceDistance = 256.0;
    public boolean includeFluids = false;
    public int tickTimeBudgetMs = 40;
    public int historyMaxSize = 20;
    public int historyMaxUndoCount = 20;
    public int historyPersistenceMode = 0; // 0: HYBRID, 1: MEMORY, 2: DISK
    public int clipboardMaxBlocks = 500000;
    public int maxSelectionVolume = 10000000;
    public int unknownMappingPolicy = 0; // 0: WARN_AND_FALLBACK, 1: STRICT, 2: SILENT_FALLBACK
    public String unknownMappingFallback = "minecraft:air";

    // ── AI Module Settings (written to config/buildpali/ai/config.json) ──
    public boolean useLocalLlm = true;
    public double aiTemperature = 0.4;
    public int aiMaxTokens = 512;
    public boolean aiAutoExecute = false;
    public boolean aiEnableChainOfThought = true;
    public boolean aiEnableFewShot = true;
    public String aiBaseUrl = "https://api.openai.com/v1/chat/completions";
    public int localModelsCacheTtlSeconds = 300;

    // Camera: the editor camera's sprint (Ctrl) multiplier
    public double shiftSpeedMultiplier = 2.5; // 2.0 ~ 8.0

    // Mouse: the viewport drags' scheme (camera.MouseScheme) and their directions
    public String mouseScheme = "minecraft";
    public boolean mouseInvertX = false, mouseInvertY = false;
    /** Middle-drag pan reversed: off, the view moves the way the mouse goes; on, the world follows the cursor. */
    public boolean mousePanInvert = false;
    /** The forward / back drag reversed: off, pushing the mouse away (up) comes closer. */
    public boolean mouseDollyInvert = false;

    // Building
    public int selectedGridSnap = 0;
    /** The editor's own GUI scale: 0 auto (the largest leaving at least 640x360), else 1..4. See EditorGuiScale. */
    /** Editor GUI scale: 0.0 = Auto (adaptive 0.25x steps), or explicit 1.0..4.0 in 0.25x steps. */
    public double editorGuiScale = 0.0;
    /** Uses the bundled SUIT TTF UI font inside the editor screen when true, falling back to vanilla default when false. */
    public boolean editorModernFont = true;
    /** Optional user TTF/OTF filename in config/buildpali/fonts ("" = bundled SUIT-Medium). */
    public String editorCustomFont = "";
    /** Whether shape, brush and paste previews are drawn in the world. */
    public boolean ghostPreview = true;

    // AI Agent
    /** The provider: 0 Google Gemini, 1 Anthropic Claude, 2 OpenAI (their OpenAI-style APIs), 3 a local server. */
    public int selectedAiModel = 3;
    /** The cloud API key: kept in the AI module's config only, never in the editor's settings file. */
    public transient String aiApiKey = "";
    /** The cloud model id, as the provider names it. */
    public String aiModel = "";
    public String localLlmUrl = "http://localhost:11434/api/chat";
    public String localLlmModel = "qwen2.5-coder:7b";

    // UI & Theme
    public int panelGlassOpacity = 85; // 패널 유리 투명도 (10 ~ 100%)
    public int selectedThemePreset = 0; // EditorStyle.DARK, LIGHT, CONTRAST
    public int uiAccentColor = 0xFF4A9EFF; // 2D UI 액센트 색상
    /** Style editor: the overridden colours, as EditorStyle.export() writes them ("" = the preset). */
    public String styleOverrides = "";
    /** Style editor: the theme's name. */
    public String styleName = "";
    /** Settings sections the user opened or closed, by their title (a section not named here opens as it defaults). */
    public java.util.Map<String, Boolean> settingsSectionsOpen = new java.util.HashMap<>();
    /** The selection box in the world. */
    public int selectionBoxColor = 0xFF4A9EFF;
    /** Shape, brush and paste previews (ghosts) in the world. */
    public int hologramColor = 0xFF4A9EFF;

    /** 모든 모달 설정 카테고리 상태를 표준 디폴트로 초기화 */
    public void resetDefaults() {
        flightSpeed = 1.0;

        wandItemId = "minecraft:wooden_axe";
        rayTraceDistance = 256.0;
        includeFluids = false;
        tickTimeBudgetMs = 40;
        historyMaxSize = 20;
        historyMaxUndoCount = 20;
        historyPersistenceMode = 0;
        clipboardMaxBlocks = 500000;
        maxSelectionVolume = 10000000;
        unknownMappingPolicy = 0;
        unknownMappingFallback = "minecraft:air";

        useLocalLlm = true;
        aiTemperature = 0.4;
        aiMaxTokens = 512;
        aiAutoExecute = false;
        aiEnableChainOfThought = true;
        aiEnableFewShot = true;
        aiBaseUrl = "https://api.openai.com/v1/chat/completions";
        localModelsCacheTtlSeconds = 300;

        shiftSpeedMultiplier = 2.5;
        mouseScheme = "minecraft";
        mouseInvertX = false;
        mouseInvertY = false;
        mousePanInvert = false;
        mouseDollyInvert = false;

        selectedGridSnap = 0;
        editorCustomFont = "";
        ghostPreview = true;
        gizmoRenderStyle = GizmoRenderStyle.ARROW;
        overlapResolutionPolicy = OverlapResolutionPolicy.ASK;

        selectedAiModel = 3;
        aiModel = "";
        localLlmUrl = "http://localhost:11434/api/chat";
        localLlmModel = "qwen2.5-coder:7b";

        panelGlassOpacity = 85;
        selectedThemePreset = 0;
        uiAccentColor = 0xFF4A9EFF;
        styleOverrides = "";
        styleName = "";
        settingsSectionsOpen = new java.util.HashMap<>();
        selectionBoxColor = 0xFF4A9EFF;
        hologramColor = 0xFF4A9EFF;
    }
}
