package dev.buildpali.gui.platform.fabric.v1_21_1.client.state;

import dev.buildpali.core.logic.edit.operation.EditTickBudget;

/**
 * 에디터 모달 설정 및 전역 환경설정 상태.
 * 단일 책임 원칙(SRP)에 따라 모달 설정 상태와 기본값 복원 책임을 전담합니다.
 */
public class EditorSettingsState {

    public enum CloseKeyMode { ESCAPE, OPEN, CUSTOM }
    public CloseKeyMode closeKeyMode = CloseKeyMode.OPEN;
    public int customCloseKey = -1;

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
    public String navWandItemId = "minecraft:compass";
    public double rayTraceDistance = 256.0;
    public boolean includeFluids = false;
    public int tickTimeBudgetMs = EditTickBudget.DEFAULT_MS;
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

    // Mouse: the buttons changed from the control scheme's (camera.ViewportBindings; null: none)
    public int[] viewportBindings;
    /** Whether each dock was folded last. */
    public boolean leftDockFolded = false, rightDockFolded = true;
    public boolean classicMenuBar;
    public float uiAnimationSpeed = 1f;

    public static float validAnimationSpeed(float speed) {
        return speed == 0f || speed == 0.5f || speed == 2f ? speed : 1f;
    }

    public float animationAlpha(float rate, float seconds) {
        float speed = validAnimationSpeed(uiAnimationSpeed);
        return speed == 0f ? 1f : (float) -Math.expm1(-rate * seconds * speed);
    }
    /** The scheme the keys and the mouse follow (util.KeymapPresetManager). */
    public String controlScheme = "standard";
    public boolean mouseInvertX = false, mouseInvertY = false;
    /** Middle-drag pan reversed: off, the view moves the way the mouse goes; on, the world follows the cursor. */
    public boolean mousePanInvert = false;
    /** The forward / back drag reversed: off, pushing the mouse away (up) comes closer. */
    public boolean mouseDollyInvert = false;

    // Building
    public int selectedGridSnap = 0;
    /** The editor's own GUI scale: 0 auto (readable controls, more room on big screens), else 1..4. See EditorGuiScale. */
    /** Editor GUI scale: 0.0 = Auto (adaptive 0.25x steps), or explicit 1.0..4.0 in 0.25x steps. */
    public double editorGuiScale = 0.0;
    /** Uses the bundled SUIT TTF UI font inside the editor screen when true, falling back to vanilla default when false. */
    public boolean editorModernFont = true;
    /** Optional user TTF/OTF filename in config/buildpali/fonts ("" = bundled SUIT-Medium). */
    public String editorCustomFont = "";
    /** Whether shape, brush and paste previews are drawn in the world. */
    public boolean ghostPreview = true;
    /** Draws a pale-yellow outline over existing non-air blocks that will be overwritten (§7). */
    public boolean ghostHighlightOverwrite = true;
    /** Block count above which block-model ghosts switch to simplified outer surface + outline (§7). */
    public int ghostSimplifyThreshold = 5000;
    /** Shows all tool options without Basic/Advanced collapsing per GUI_SCREEN_SPEC.md §9.10. */
    public boolean alwaysShowAllOptions = false;
    /** Opens section items selected from Command Palette as a popup instead of focusing the left dock. */
    public boolean sectionOpenAsPopup = false;
    /** How much tools and action tiles write beside their icon. */
    public ControlDensity controlDensity = ControlDensity.ICONS;
    /** Shows the last executed /bp command pill inside the bottom status bar (Principle 3 / spec §9.6). */
    public boolean showCommandInStatusBar = true;
    /** Reopens independent editor windows that were open when the editor was last closed (spec §9.3). */
    public boolean reopenWindowsOnOpen = false;
    /** Saved views as a row of tabs over the viewport; they are always in the top bar's list. */
    public boolean savedViewTabs = false;
    public boolean showFps = false;
    /** Asks the release site once per game start whether there is a newer version (UpdateNotice). */
    public boolean checkUpdates = true;
    /** The version the player said not to be told about again. */
    public String skippedVersion = "";
    /** Parts of the bottom bar that are switched off, by id. */
    public String hiddenStatusWidgets = "";
    /** The right dock's panels last looked at, one per activity, by id. */
    public String lastRightPanels = "";
    /** Whether the first-run question has been completed or skipped (null in old files -> treated true). */
    public Boolean onboardingCompleted = Boolean.FALSE;
    /** Comma-separated completed tutorial part IDs (spec §9.6). */
    public String completedTutorialParts = "";
    /** Default comma-separated items in the Right Dock top Quick Bar. */
    public static final String DEFAULT_RIGHT_QUICK_BAR_ITEMS = "time,weather,noclip,reach,force_place,grid_snap";
    /** Comma-separated pinned items in the Right Dock top Quick Bar (built-in ids or {@code rule:<name>}). */
    public String rightQuickBarItems = DEFAULT_RIGHT_QUICK_BAR_ITEMS;
    /** Large number notation style: comma, kr_hangul, kr_hanja, en_short, scientific, engineering, abc. */
    public String numberFormatStyle = "comma";
    /** Decimal digits shown in compact/scientific large-number formats (0..4). */
    public int numberFormatDecimals = 2;
    /** Trims trailing fractional zeros (e.g. 1.50M -> 1.5M, 2.00만 -> 2만). */
    public boolean numberFormatTrimZeros = true;
    /** Grouping/decimal separator preset: dot (1,234.56), comma (1.234,56), space (1 234.56), none (1234.56). */
    public String numberFormatDecimalSep = "dot";
    /** Minimum absolute value before applying compact/unit notation (0..1_000_000_000). */
    public int numberFormatThreshold = 1000;
    /** Serialized workspace block layout and dynamic pinned shortcuts JSON. */
    public String workspaceLayoutJson = "";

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
    public int panelGlassOpacity = 100; // 패널 유리 투명도 (10 ~ 100%)
    public int selectedThemePreset = 0; // EditorStyle.DARK, LIGHT, CONTRAST
    public int uiAccentColor = 0xFF4A9EFF; // 2D UI 액센트 색상
    /** Style editor: the overridden colours, as EditorStyle.export() writes them ("" = the preset). */
    public String styleOverrides = "";
    /** Style editor: the theme's name. */
    public String styleName = "";
    /** Settings sections the user opened or closed, by their title (a section not named here opens as it defaults). */
    public java.util.Map<String, Boolean> settingsSectionsOpen = new java.util.HashMap<>();
    /** The player's saved deform formulas and armor stand poses, by name (a settings reset keeps them). */
    public java.util.Map<String, String> deformSlots = new java.util.LinkedHashMap<>();
    public java.util.Map<String, float[]> poseSlots = new java.util.LinkedHashMap<>();
    /** The blocks marked in the block list, and the ones used last, newest first. */
    public java.util.List<String> favoriteBlocks = new java.util.ArrayList<>(java.util.List.of(
        "stone", "stone_bricks", "deepslate_tiles", "smooth_quartz", "oak_planks", "spruce_planks", "cherry_planks", "dark_oak_stairs",
        "glass", "iron_bars", "lantern", "sea_lantern", "moss_block", "glowstone", "terracotta", "obsidian"));
    public java.util.List<String> recentBlocks = new java.util.ArrayList<>();
    /** The selection box in the world. */
    public int selectionBoxColor = 0xFF4A9EFF;
    /** Shape, brush and paste previews (ghosts) in the world. */
    public int hologramColor = 0xFF4A9EFF;

    /** 모든 모달 설정 카테고리 상태를 표준 디폴트로 초기화 */
    public void resetDefaults() {
        closeKeyMode = CloseKeyMode.OPEN;
        customCloseKey = -1;
        flightSpeed = 1.0;

        wandItemId = "minecraft:wooden_axe";
        navWandItemId = "minecraft:compass";
        rayTraceDistance = 256.0;
        includeFluids = false;
        tickTimeBudgetMs = EditTickBudget.DEFAULT_MS;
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
        controlScheme = "standard";
        viewportBindings = null;
        leftDockFolded = false;
        rightDockFolded = true;
        classicMenuBar = false;
        uiAnimationSpeed = 1f;
        mouseInvertX = false;
        mouseInvertY = false;
        mousePanInvert = false;
        mouseDollyInvert = false;

        selectedGridSnap = 0;
        editorCustomFont = "";
        ghostPreview = true;
        ghostHighlightOverwrite = true;
        ghostSimplifyThreshold = 5000;
        alwaysShowAllOptions = false;
        sectionOpenAsPopup = false;
        controlDensity = ControlDensity.ICONS;
        showCommandInStatusBar = true;
        reopenWindowsOnOpen = false;
        savedViewTabs = false;
        showFps = false;
        checkUpdates = true;
        hiddenStatusWidgets = "";
        lastRightPanels = "";
        onboardingCompleted = Boolean.TRUE;
        rightQuickBarItems = DEFAULT_RIGHT_QUICK_BAR_ITEMS;
        numberFormatStyle = "comma";
        numberFormatDecimals = 2;
        numberFormatTrimZeros = true;
        numberFormatDecimalSep = "dot";
        numberFormatThreshold = 1000;
        workspaceLayoutJson = "";
        gizmoRenderStyle = GizmoRenderStyle.ARROW;
        overlapResolutionPolicy = OverlapResolutionPolicy.ASK;

        selectedAiModel = 3;
        aiModel = "";
        localLlmUrl = "http://localhost:11434/api/chat";
        localLlmModel = "qwen2.5-coder:7b";

        panelGlassOpacity = 100;
        selectedThemePreset = 0;
        uiAccentColor = 0xFF4A9EFF;
        styleOverrides = "";
        styleName = "";
        settingsSectionsOpen = new java.util.HashMap<>();
        selectionBoxColor = 0xFF4A9EFF;
        hologramColor = 0xFF4A9EFF;
    }
}
