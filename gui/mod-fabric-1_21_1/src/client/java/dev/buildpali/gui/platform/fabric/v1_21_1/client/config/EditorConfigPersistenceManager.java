package dev.buildpali.gui.platform.fabric.v1_21_1.client.config;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonObject;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.EditorSettingsState;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.EditorState;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.util.BuildPaliKeybindingManager;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.Reader;
import java.io.Writer;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.LinkedHashMap;
import java.util.Map;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.ui.EditorStyle;

/**
 * 에디터 환경 설정 및 단축키 디스크 영속성 매니저 (JSON 기반).
 * 게임 재시작 시에도 변경된 설정과 단축키를 온전히 유지하며, 백엔드 AI 모듈과의 동기화를 수행합니다.
 */
public final class EditorConfigPersistenceManager {

    private static final Logger LOGGER = LoggerFactory.getLogger("BuildPali-SettingsConfig");
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static final Path CONFIG_PATH = Paths.get("config", "buildpali-editor-settings.json");
    private static boolean initialized = false;

    private static final java.util.concurrent.ScheduledExecutorService AUTO_SAVE_EXECUTOR =
        java.util.concurrent.Executors.newSingleThreadScheduledExecutor(r -> {
            Thread t = new Thread(r, "buildpali-settings-autosave");
            t.setDaemon(true);
            return t;
        });
    private static final java.util.concurrent.atomic.AtomicInteger AUTO_SAVE_SEQ = new java.util.concurrent.atomic.AtomicInteger();

    private static final String[] USER_PATTERN_PRESETS = new String[4];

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

    public static synchronized String[] getUserPatternPresets() {
        return USER_PATTERN_PRESETS.clone();
    }

    public static synchronized void setUserPatternPreset(int index, String pattern) {
        if (index >= 0 && index < USER_PATTERN_PRESETS.length) {
            USER_PATTERN_PRESETS[index] = pattern;
            autoSaveSettings();
        }
    }

    private EditorConfigPersistenceManager() {}

    /**
     * 클라이언트 최초 로드 시 호출 (1회 보장).
     */
    public static synchronized void ensureLoaded() {
        ensureLoaded(EditorState.get());
    }

    /**
     * Loads into {@code target} — EditorState passes itself from its constructor, where
     * EditorState.get() is still null. Loading into get() there copied into nothing, so the saved
     * settings were never read back at start-up (only the key bindings were).
     */
    public static synchronized void ensureLoaded(EditorSettingsState target) {
        if (!initialized) {
            loadSettings(target);
            syncStyle(target);   // also with no settings file yet: the defaults' opacity
            initialized = true;
        }
    }

    /**
     * 디스크에서 설정을 읽어 EditorState 및 BuildPaliKeybindingManager에 반영합니다.
     */
    public static synchronized void loadSettings() {
        loadSettings(EditorState.get());
    }

    public static synchronized void loadSettings(EditorSettingsState target) {
        if (target == null) return;
        if (!Files.exists(CONFIG_PATH)) {
            LOGGER.info("Editor settings config not found, using defaults: {}", CONFIG_PATH);
            target.aiApiKey = readAiApiKey();
            return;
        }

        try (Reader reader = Files.newBufferedReader(CONFIG_PATH, StandardCharsets.UTF_8)) {
            EditorSettingsFileDto dto = GSON.fromJson(reader, EditorSettingsFileDto.class);
            if (dto == null || dto.settings == null) {
                LOGGER.warn("Invalid editor settings file, skipping load.");
                return;
            }

            // 1. EditorSettingsState 복원
            copySettings(dto.settings, target);
            // the key is the AI module's; older files kept a copy here, which moves over on this sync
            String oldKey = oldEditorFileKey();
            target.aiApiKey = oldKey != null ? oldKey : readAiApiKey();
            // the local server was used whenever useLocalLlm was on, whatever the list showed
            if (target.useLocalLlm) target.selectedAiModel = 3;
            syncStyle(target);   // the editor's colours follow the saved theme

            // 2. 단축키 복원
            if (dto.keybindings != null && !dto.keybindings.isEmpty()) {
                BuildPaliKeybindingManager keyManager = BuildPaliKeybindingManager.get();
                for (Map.Entry<String, KeyConfigDto> entry : dto.keybindings.entrySet()) {
                    KeyConfigDto k = entry.getValue();
                    if (k != null) {
                        keyManager.rebind(entry.getKey(), k.useCtrl, k.useShift, k.useAlt, k.keyCode);
                    }
                }
            }

            // 3. 백엔드 AI 설정 동기화
            syncWithAiBackend(target);

            // 4. 커스텀 패턴 프리셋 복원
            if (dto.userPatternPresets != null) {
                for (int i = 0; i < Math.min(4, dto.userPatternPresets.length); i++) {
                    USER_PATTERN_PRESETS[i] = dto.userPatternPresets[i];
                }
            }

            LOGGER.info("Successfully loaded editor settings from {}", CONFIG_PATH);
        } catch (Exception e) {
            LOGGER.error("Failed to load editor settings config", e);
        }
    }

    /**
     * 현재 EditorState와 Keybinding 상태를 디스크에 JSON으로 저장합니다.
     */
    public static synchronized void saveSettings() {
        try {
            Path parent = CONFIG_PATH.getParent();
            if (parent != null && !Files.exists(parent)) {
                Files.createDirectories(parent);
            }

            EditorSettingsFileDto dto = new EditorSettingsFileDto();
            copySettings(EditorState.get(), dto.settings);
            dto.userPatternPresets = USER_PATTERN_PRESETS.clone();

            BuildPaliKeybindingManager keyManager = BuildPaliKeybindingManager.get();
            for (Map.Entry<String, BuildPaliKeybindingManager.KeyEntry> entry : keyManager.getKeybindings().entrySet()) {
                BuildPaliKeybindingManager.KeyEntry ke = entry.getValue();
                dto.keybindings.put(entry.getKey(), new KeyConfigDto(ke.useCtrl, ke.useShift, ke.useAlt, ke.keyCode));
            }

            try (Writer writer = Files.newBufferedWriter(CONFIG_PATH, StandardCharsets.UTF_8)) {
                GSON.toJson(dto, writer);
            }

            // 백엔드 AI 및 Core 모듈 설정 동기화
            syncWithAiBackend(EditorState.get());
            syncWithCoreBackend(EditorState.get());

            LOGGER.info("Successfully saved editor settings to {}", CONFIG_PATH);
        } catch (Exception e) {
            LOGGER.error("Failed to save editor settings config", e);
        }
    }

    /**
     * 일반 환경설정(슬라이더, 체크박스 등) 변경 시 호출되어 디스크에 350ms 디바운스 후 안전하게 비동기 자동 저장합니다.
     * 슬라이더 연속 드래그 시 렌더 스레드 블로킹 및 프레임 드랍을 원천 차단합니다.
     */
    public static void autoSaveSettings() {
        int seq = AUTO_SAVE_SEQ.incrementAndGet();
        AUTO_SAVE_EXECUTOR.schedule(() -> {
            if (AUTO_SAVE_SEQ.get() == seq) {
                saveSettings();
            }
        }, 350, java.util.concurrent.TimeUnit.MILLISECONDS);
    }

    /** Puts the theme settings into the editor's palette (EditorStyle). */
    public static void syncStyle() {
        syncStyle(EditorState.get());
    }

    public static void syncStyle(EditorSettingsState s) {
        if (s == null) return;
        EditorStyle.load(
            s.selectedThemePreset, s.styleOverrides, s.uiAccentColor, s.panelGlassOpacity, s.styleName);
    }

    /**
     * 기본값 복원 후 즉시 디스크에 저장합니다.
     */
    public static synchronized void resetSettings() {
        EditorState.get().resetDefaults();
        syncStyle();
        BuildPaliKeybindingManager.get().resetAllDefaults();
        java.util.Arrays.fill(USER_PATTERN_PRESETS, null);
        saveSettings();
        LOGGER.info("Editor settings reset to defaults and saved.");
    }

    private static void copySettings(EditorSettingsState src, EditorSettingsState dest) {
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
        dest.showProgressBar = src.showProgressBar;
        dest.showActionBarProgress = src.showActionBarProgress;
        dest.playSoundOnComplete = src.playSoundOnComplete;

        // Terrain Module
        dest.terrainBrushRadius = src.terrainBrushRadius;
        dest.terrainBrushFalloff = src.terrainBrushFalloff;
        dest.terrainNoiseScale = src.terrainNoiseScale;
        dest.terrainOctaves = src.terrainOctaves;

        // 3D I/O Module
        dest.schematicDirectory = src.schematicDirectory != null ? src.schematicDirectory : "config/buildpali/schematics";
        dest.exportPrettyJson = src.exportPrettyJson;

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
        dest.fixedPlaceDistance = src.fixedPlaceDistance;
        dest.hydraulicErosionIntensity = src.hydraulicErosionIntensity;
        dest.seaLevelY = src.seaLevelY;

        dest.noclipActive = src.noclipActive;
        dest.shiftSpeedMultiplier = src.shiftSpeedMultiplier;
        dest.selectedCamMode = src.selectedCamMode;
        dest.selectedPivotAlgo = src.selectedPivotAlgo;
        dest.selectedLens = src.selectedLens;

        dest.selectedBuildMode = src.selectedBuildMode;
        dest.selectedGridSnap = src.selectedGridSnap;
        dest.selectedPattern = src.selectedPattern;
        dest.ghostPreview = src.ghostPreview;
        dest.gizmoRenderStyle = src.gizmoRenderStyle;
        dest.overlapResolutionPolicy = src.overlapResolutionPolicy;

        dest.selectedNoiseAlgo = src.selectedNoiseAlgo;
        dest.isFixedSeed = src.isFixedSeed;
        dest.fixedSeedValue = src.fixedSeedValue != null ? src.fixedSeedValue : "12345";

        dest.selectedSchemFormat = src.selectedSchemFormat;
        dest.includeAir = src.includeAir;
        dest.includeEntities = src.includeEntities;
        dest.selectedVoxelAlgo = src.selectedVoxelAlgo;
        dest.maxVoxelResolution = src.maxVoxelResolution;
        dest.asyncIo = src.asyncIo;

        dest.selectedAiModel = src.selectedAiModel;
        dest.selectedAgentRole = src.selectedAgentRole;
        dest.aiModel = src.aiModel != null ? src.aiModel : "";
        dest.localLlmUrl = src.localLlmUrl != null ? src.localLlmUrl : "http://localhost:11434/api/chat";
        dest.localLlmModel = src.localLlmModel != null ? src.localLlmModel : "qwen2.5-coder:7b";
        dest.maxGeneratedBlocksPerStep = src.maxGeneratedBlocksPerStep;
        dest.requirePreviewApproval = src.requirePreviewApproval;
        dest.autoSnapshotUndo = src.autoSnapshotUndo;
        dest.autoScanBiome = src.autoScanBiome;

        dest.selectedGpuAccel = src.selectedGpuAccel;
        dest.selectedFpsLimit = src.selectedFpsLimit;
        dest.selectedThreads = src.selectedThreads;
        dest.occlusionCulling = src.occlusionCulling;
        dest.memoryLockMb = src.memoryLockMb;
        dest.autoGcCleanup = src.autoGcCleanup;
        dest.verboseLogging = src.verboseLogging;

        dest.panelGlassOpacity = src.panelGlassOpacity;
        // the theme tab: these were saved in the file but never read back
        dest.selectedThemePreset = src.selectedThemePreset;
        dest.uiAccentColor = src.uiAccentColor;
        dest.styleOverrides = src.styleOverrides != null ? src.styleOverrides : "";
        dest.styleName = src.styleName != null ? src.styleName : "";
    }

    /**
     * GUI 모달의 AI 설정을 백엔드 AiConfig 파일 및 런타임과 양방향 연동합니다.
     */
    /** The AI module's config file (it holds the cloud API key). */
    private static final Path AI_CONFIG_PATH = Paths.get("config", "buildpali", "ai", "config.json");

    /** The cloud providers' OpenAI-style chat endpoints and a model each (index = selectedAiModel). */
    public static final String[] PROVIDER_URLS = {
        "https://generativelanguage.googleapis.com/v1beta/openai/chat/completions",
        "https://api.anthropic.com/v1/chat/completions",
        "https://api.openai.com/v1/chat/completions",
    };
    public static final String[] PROVIDER_MODELS = {"gemini-3.8-flash", "claude-sonnet-5", "gpt-5.6-terra"};

    /** The key the AI module has saved, or "". */
    public static String readAiApiKey() {
        try (Reader r = Files.newBufferedReader(AI_CONFIG_PATH, StandardCharsets.UTF_8)) {
            JsonObject o = GSON.fromJson(r, JsonObject.class);
            return o != null && o.has("openAiApiKey") && !o.get("openAiApiKey").isJsonNull() ? o.get("openAiApiKey").getAsString() : "";
        } catch (Exception e) {
            return "";
        }
    }

    /** A real key an older editor settings file still holds (aiApiKey is no longer written there), or null. */
    private static String oldEditorFileKey() {
        try (Reader r = Files.newBufferedReader(CONFIG_PATH, StandardCharsets.UTF_8)) {
            JsonObject o = GSON.fromJson(r, JsonObject.class);
            JsonObject s = o != null && o.has("settings") ? o.getAsJsonObject("settings") : null;
            String k = s != null && s.has("aiApiKey") && !s.get("aiApiKey").isJsonNull() ? s.get("aiApiKey").getAsString() : "";
            return k.isBlank() || k.startsWith("sk-...") ? null : k;
        } catch (Exception e) {
            return null;
        }
    }

    /**
     * The local server's chat endpoint: a bare host gets its chat path (LM Studio on port 1234
     * speaks the OpenAI API, Ollama its own /api/chat), since the AI module posts to the URL as given.
     */
    public static String localEndpoint(String url) {
        String u = url == null ? "" : url.trim();
        if (u.isEmpty()) return "http://localhost:11434/api/chat";
        try {
            java.net.URI uri = java.net.URI.create(u);
            String path = uri.getPath();
            if (path == null || path.isEmpty() || path.equals("/")) {
                String base = u.endsWith("/") ? u.substring(0, u.length() - 1) : u;
                return base + (uri.getPort() == 1234 ? "/v1/chat/completions" : "/api/chat");
            }
        } catch (IllegalArgumentException ignored) {
            // not a URL: left for the AI module to report
        }
        return u;
    }

    public static void syncWithAiBackend(EditorSettingsState state) {
        if (state == null) return;
        try {
            Path aiPath = AI_CONFIG_PATH;
            JsonObject obj = new JsonObject();
            if (Files.exists(aiPath)) {
                try (Reader r = Files.newBufferedReader(aiPath, StandardCharsets.UTF_8)) {
                    JsonObject existing = GSON.fromJson(r, JsonObject.class);
                    if (existing != null) obj = existing;
                }
            }
            state.useLocalLlm = state.selectedAiModel == 3;
            obj.addProperty("useLocalLlm", state.useLocalLlm);
            obj.addProperty("localLlmUrl", localEndpoint(state.localLlmUrl));
            obj.addProperty("localLlmModel", state.localLlmModel != null ? state.localLlmModel : "qwen2.5-coder:7b");
            // only a key typed in: an empty box must not wipe the saved one
            if (state.aiApiKey != null && !state.aiApiKey.isBlank() && !state.aiApiKey.startsWith("sk-...")) {
                obj.addProperty("openAiApiKey", state.aiApiKey.trim());
            }
            if (state.aiModel != null && !state.aiModel.isBlank()) obj.addProperty("model", state.aiModel.trim());
            obj.addProperty("temperature", state.aiTemperature);
            obj.addProperty("maxTokens", state.aiMaxTokens);
            obj.addProperty("autoExecute", state.aiAutoExecute);
            obj.addProperty("enableChainOfThought", state.aiEnableChainOfThought);
            obj.addProperty("enableFewShot", state.aiEnableFewShot);
            obj.addProperty("baseUrl", state.aiBaseUrl != null ? state.aiBaseUrl : "https://api.openai.com/v1/chat/completions");
            obj.addProperty("localModelsCacheTtlSeconds", state.localModelsCacheTtlSeconds);

            if (aiPath.getParent() != null) Files.createDirectories(aiPath.getParent());
            try (Writer w = Files.newBufferedWriter(aiPath, StandardCharsets.UTF_8)) {
                GSON.toJson(obj, w);
            }
            LOGGER.debug("Synchronized AI settings to {}", aiPath);
        } catch (Throwable t) {
            LOGGER.debug("Could not sync AI settings: {}", t.getMessage());
        }
    }

    /**
     * GUI 모달의 Core 모듈 설정을 buildpali-core.json 파일 및 런타임과 양방향 연동합니다.
     */
    public static void syncWithCoreBackend(EditorSettingsState state) {
        if (state == null) return;
        try {
            Path corePath = Paths.get("config", "buildpali-core.json");
            JsonObject obj = new JsonObject();
            if (Files.exists(corePath)) {
                try (Reader r = Files.newBufferedReader(corePath, StandardCharsets.UTF_8)) {
                    JsonObject existing = GSON.fromJson(r, JsonObject.class);
                    if (existing != null) obj = existing;
                }
            }
            obj.addProperty("wandItemId", state.wandItemId != null ? state.wandItemId : "minecraft:wooden_axe");
            obj.addProperty("rayTraceDistance", state.rayTraceDistance);
            obj.addProperty("includeFluids", state.includeFluids);
            obj.addProperty("tickTimeBudgetMs", state.tickTimeBudgetMs);
            obj.addProperty("historyMaxSize", state.historyMaxSize);
            obj.addProperty("historyMaxUndoCount", state.historyMaxUndoCount);
            obj.addProperty("clipboardMaxBlocks", state.clipboardMaxBlocks);
            obj.addProperty("maxSelectionVolume", state.maxSelectionVolume);
            obj.addProperty("showProgressBar", state.showProgressBar);
            obj.addProperty("showActionBarProgress", state.showActionBarProgress);
            obj.addProperty("playSoundOnComplete", state.playSoundOnComplete);

            String[] policies = {"WARN_AND_FALLBACK", "STRICT_FAIL", "SILENT_FALLBACK"};
            int pIdx = Math.clamp(state.unknownMappingPolicy, 0, 2);
            obj.addProperty("unknownMappingPolicy", policies[pIdx]);
            obj.addProperty("unknownMappingFallback", state.unknownMappingFallback != null ? state.unknownMappingFallback : "minecraft:air");

            String[] modes = {"HYBRID", "MEMORY", "DISK"};
            int mIdx = Math.clamp(state.historyPersistenceMode, 0, 2);
            obj.addProperty("historyPersistenceMode", modes[mIdx]);

            if (corePath.getParent() != null) Files.createDirectories(corePath.getParent());
            try (Writer w = Files.newBufferedWriter(corePath, StandardCharsets.UTF_8)) {
                GSON.toJson(obj, w);
            }
            LOGGER.debug("Synchronized Core settings to {}", corePath);
        } catch (Throwable t) {
            LOGGER.debug("Could not sync Core settings: {}", t.getMessage());
        }
    }
}