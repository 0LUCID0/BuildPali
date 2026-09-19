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

    public enum CameraControlMode { SCROLL_SPEED, ORBIT, STANDARD }
    public enum BlockPlaceMode { STANDARD, DISTANCE_LOCKED, DRAG_LINE }

    public GizmoRenderStyle gizmoRenderStyle = GizmoRenderStyle.ARROW;
    public OverlapResolutionPolicy overlapResolutionPolicy = OverlapResolutionPolicy.ASK;

    public CameraControlMode activeCameraMode = CameraControlMode.STANDARD;
    public boolean editorCameraActive = false;
    public BlockPlaceMode activePlaceMode = BlockPlaceMode.STANDARD;
    public boolean isControlConfigured = false;
    public double flightSpeed = 1.0;
    public double fixedPlaceDistance = 5.0;

    // 지형 & 노이즈
    public double hydraulicErosionIntensity = 0.65; // 0.0 ~ 1.0 (65%)
    public int    seaLevelY                 = 63;   // Y=63 (Minecraft Datum Sea Level)

    // ── Core Module Settings ──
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
    public boolean showProgressBar = true;
    public boolean showActionBarProgress = true;
    public boolean playSoundOnComplete = true;

    // ── Terrain Module Settings ──
    public int terrainBrushRadius = 10;
    public double terrainBrushFalloff = 0.5;
    public int terrainNoiseScale = 50;
    public int terrainOctaves = 4;

    // ── 3D I/O Module Settings ──
    public String schematicDirectory = "config/buildpali/schematics";
    public boolean exportPrettyJson = true;

    // ── AI Module Settings ──
    public boolean useLocalLlm = true;
    public double aiTemperature = 0.4;
    public int aiMaxTokens = 512;
    public boolean aiAutoExecute = false;
    public boolean aiEnableChainOfThought = true;
    public boolean aiEnableFewShot = true;
    public String aiBaseUrl = "https://api.openai.com/v1/chat/completions";
    public int localModelsCacheTtlSeconds = 300;

    // ⚙ 모달 설정창 전역 상태 (Global Settings State)
    // Camera
    public boolean noclipActive = true;
    public double shiftSpeedMultiplier = 2.5; // Shift 누름 가속 배율 (2.0 ~ 8.0)
    public int selectedCamMode = 0;
    public int selectedPivotAlgo = 0;
    public int selectedLens = 1;

    // Building
    public int selectedBuildMode = 0;
    public int selectedGridSnap = 0;
    public int selectedPattern = 0;
    public boolean ghostPreview = true;

    // Terrain
    public int selectedNoiseAlgo = 0;
    public boolean isFixedSeed = false;
    public String fixedSeedValue = "12345";

    // 3D Models & Schematics
    public int selectedSchemFormat = 0;
    public boolean includeAir = true;
    public boolean includeEntities = true;
    public int selectedVoxelAlgo = 0;
    public int maxVoxelResolution = 128; // 최대 복셀 해상도 (16 ~ 256)
    public boolean asyncIo = true;

    // AI Agent
    /** The provider: 0 Google Gemini, 1 Anthropic Claude, 2 OpenAI (their OpenAI-style APIs), 3 a local server. */
    public int selectedAiModel = 3;
    public int selectedAgentRole = 0;
    /** The cloud API key: kept in the AI module's config only, never in the editor's settings file. */
    public transient String aiApiKey = "";
    /** The cloud model id, as the provider names it. */
    public String aiModel = "";
    public String localLlmUrl = "http://localhost:11434/api/chat";
    public String localLlmModel = "qwen2.5-coder:7b";
    public int maxGeneratedBlocksPerStep = 250; // 1회 최대 생성 블록 한도 (10 ~ 1000)
    public boolean requirePreviewApproval = true;
    public boolean autoSnapshotUndo = true;
    public boolean autoScanBiome = true;

    // Performance & System
    public int selectedGpuAccel = 0;
    public int selectedFpsLimit = 0;
    public int selectedThreads = 0;
    public boolean occlusionCulling = true;
    public int memoryLockMb = 1024;
    public boolean autoGcCleanup = true;
    public boolean verboseLogging = false;

    // UI & Theme
    public int panelGlassOpacity = 85; // 패널 유리 투명도 (10 ~ 100%)
    public int selectedThemePreset = 0; // 0: Deep Dark, 1: Cyberpunk, 2: Slate, 3: Light
    public int uiAccentColor = 0xFF4A9EFF; // 2D UI 액센트 색상
    /** Style editor: the overridden colours, as EditorStyle.export() writes them ("" = the preset). */
    public String styleOverrides = "";
    /** Style editor: the theme's name. */
    public String styleName = "";
    public int selectionBoxColor = 0xFF00E5FF; // 3D 선택 바운딩 박스
    public int hologramColor = 0xFF55FF55; // 3D 청사진 홀로그램

    /** 모든 모달 설정 카테고리 상태를 표준 디폴트로 초기화 */
    public void resetDefaults() {
        flightSpeed = 1.0;
        fixedPlaceDistance = 10.0;
        hydraulicErosionIntensity = 0.65;
        seaLevelY = 63;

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
        showProgressBar = true;
        showActionBarProgress = true;
        playSoundOnComplete = true;

        terrainBrushRadius = 10;
        terrainBrushFalloff = 0.5;
        terrainNoiseScale = 50;
        terrainOctaves = 4;

        schematicDirectory = "config/buildpali/schematics";
        exportPrettyJson = true;

        useLocalLlm = true;
        aiTemperature = 0.4;
        aiMaxTokens = 512;
        aiAutoExecute = false;
        aiEnableChainOfThought = true;
        aiEnableFewShot = true;
        aiBaseUrl = "https://api.openai.com/v1/chat/completions";
        localModelsCacheTtlSeconds = 300;

        noclipActive = true;
        shiftSpeedMultiplier = 2.5;
        selectedCamMode = 0;
        selectedPivotAlgo = 0;
        selectedLens = 1;

        selectedBuildMode = 0;
        selectedGridSnap = 0;
        selectedPattern = 0;
        ghostPreview = true;
        gizmoRenderStyle = GizmoRenderStyle.ARROW;
        overlapResolutionPolicy = OverlapResolutionPolicy.ASK;

        selectedNoiseAlgo = 0;
        isFixedSeed = false;
        fixedSeedValue = "12345";

        selectedSchemFormat = 0;
        includeAir = true;
        includeEntities = true;
        selectedVoxelAlgo = 0;
        maxVoxelResolution = 128;
        asyncIo = true;

        selectedAiModel = 3;
        selectedAgentRole = 0;
        aiModel = "";
        localLlmUrl = "http://localhost:11434/api/chat";
        localLlmModel = "qwen2.5-coder:7b";
        maxGeneratedBlocksPerStep = 250;
        requirePreviewApproval = true;
        autoSnapshotUndo = true;
        autoScanBiome = true;

        selectedGpuAccel = 0;
        selectedFpsLimit = 0;
        selectedThreads = 0;
        occlusionCulling = true;
        memoryLockMb = 1024;
        autoGcCleanup = true;
        verboseLogging = false;
        panelGlassOpacity = 85;
        selectedThemePreset = 0;
        uiAccentColor = 0xFF4A9EFF;
        styleOverrides = "";
        styleName = "";
        selectionBoxColor = 0xFF00E5FF;
        hologramColor = 0xFF55FF55;
    }
}
