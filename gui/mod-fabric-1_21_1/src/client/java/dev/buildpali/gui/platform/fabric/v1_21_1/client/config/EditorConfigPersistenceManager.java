package dev.buildpali.gui.platform.fabric.v1_21_1.client.config;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import dev.buildpali.core.logic.edit.pattern.WorldEditPatterns;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.EditorSettingsState;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.EditorState;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.ui.EditorStyle;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.util.BuildPaliKeybindingManager;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.util.KeymapPresetManager;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.Reader;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.StandardCopyOption;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.Arrays;

/**
 * 에디터 환경 설정 및 단축키 디스크 영속성 매니저 (JSON 기반).
 * 게임 재시작 시에도 변경된 설정과 단축키를 온전히 유지하며, 백엔드 AI 및 Core 모듈과의 동기화를 수행합니다.
 */
public final class EditorConfigPersistenceManager {

    private static final Logger LOGGER = LoggerFactory.getLogger("BuildPali-SettingsConfig");
    // A reload can move settings fields. Keep reflective adapters local to one operation.
    private static Gson settingsJson() {
        return new GsonBuilder().setPrettyPrinting().create();
    }

    public static final Path CONFIG_PATH = Paths.get("config", "buildpali-editor-settings.json");
    private static boolean initialized = false;

    private static final ScheduledExecutorService AUTO_SAVE_EXECUTOR =
            Executors.newSingleThreadScheduledExecutor(r -> {
                Thread t = new Thread(r, "buildpali-settings-autosave");
                t.setDaemon(true);
                return t;
            });
    private static final AtomicInteger AUTO_SAVE_SEQ = new AtomicInteger();

    private static String[] USER_PATTERN_PRESETS = new String[6];

    /** 단축키 직렬화용 DTO (하위 호환성 유지) */
    public static class KeyConfigDto extends EditorSettingsDtoMapper.KeyConfigDto {
        public KeyConfigDto() {
            super();
        }

        public KeyConfigDto(boolean useCtrl, boolean useShift, boolean useAlt, int keyCode) {
            super(useCtrl, useShift, useAlt, keyCode);
        }
    }

    /** 최상위 설정 파일 구조 DTO (하위 호환성 유지) */
    public static class EditorSettingsFileDto extends EditorSettingsDtoMapper.EditorSettingsFileDto {}

    public static final String[] PROVIDER_URLS = EditorBackendSyncManager.PROVIDER_URLS;
    public static final String[] PROVIDER_MODELS = EditorBackendSyncManager.PROVIDER_MODELS;

    public static synchronized String[] getUserPatternPresets() {
        return USER_PATTERN_PRESETS.clone();
    }

    public static synchronized void setUserPatternPreset(int index, String pattern) {
        if (USER_PATTERN_PRESETS.length < 6) USER_PATTERN_PRESETS = Arrays.copyOf(USER_PATTERN_PRESETS, 6);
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
     * EditorState.get() is still null.
     */
    public static synchronized void ensureLoaded(EditorSettingsState target) {
        if (!initialized) {
            loadSettings(target);
            syncStyle(target);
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
            LOGGER.debug("Editor settings config not found, using defaults: {}", CONFIG_PATH);
            target.aiApiKey = readAiApiKey();
            return;
        }

        try (Reader reader = Files.newBufferedReader(CONFIG_PATH, StandardCharsets.UTF_8)) {
            EditorSettingsDtoMapper.EditorSettingsFileDto dto =
                    settingsJson().fromJson(reader, EditorSettingsDtoMapper.EditorSettingsFileDto.class);
            if (dto == null || dto.settings == null) {
                LOGGER.warn("Invalid editor settings file, skipping load.");
                return;
            }

            // 1. EditorSettingsState 복원 (기존 설정 파일에 onboardingCompleted가 없으면 이미 사용 중인 사용자로 간주하여 건너뜀)
            if (dto.settings.onboardingCompleted == null) {
                dto.settings.onboardingCompleted = Boolean.TRUE;
            }
            EditorSettingsDtoMapper.copySettings(dto.settings, target);
            String oldKey = EditorBackendSyncManager.oldEditorFileKey();
            target.aiApiKey = oldKey != null ? oldKey : readAiApiKey();
            if (target.useLocalLlm) target.selectedAiModel = 3;
            if (target.selectionBoxColor == 0xFF00E5FF) target.selectionBoxColor = 0xFF4A9EFF;
            if (target.hologramColor == 0xFF55FF55) target.hologramColor = 0xFF4A9EFF;
            syncStyle(target);

            // 2. 단축키 및 사용자 프리셋 복원
            EditorSettingsDtoMapper.restoreKeybindings(dto, BuildPaliKeybindingManager.get());
            EditorSettingsDtoMapper.restoreUserKeymapPreset(dto);

            // 3. 백엔드 AI 설정 동기화
            syncWithAiBackend(target);

            // 4. 커스텀 패턴 프리셋 복원 (구버전 식은 메모리에서 정규형으로 변환)
            EditorSettingsDtoMapper.restorePatternPresets(dto, USER_PATTERN_PRESETS);
            for (int i = 0; i < USER_PATTERN_PRESETS.length; i++) {
                if (USER_PATTERN_PRESETS[i] != null && !USER_PATTERN_PRESETS[i].isBlank()) {
                    USER_PATTERN_PRESETS[i] = WorldEditPatterns.migrate(USER_PATTERN_PRESETS[i]);
                }
            }

            LOGGER.debug("Successfully loaded editor settings from {}", CONFIG_PATH);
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

            EditorSettingsDtoMapper.EditorSettingsFileDto dto =
                    EditorSettingsDtoMapper.buildDto(EditorState.get(), USER_PATTERN_PRESETS, BuildPaliKeybindingManager.get());

            String json = settingsJson().toJson(dto);
            Path staging = Files.createTempFile(parent, "buildpali-editor-settings-", ".tmp");
            try {
                Files.writeString(staging, json, StandardCharsets.UTF_8);
                try {
                    Files.move(staging, CONFIG_PATH, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
                } catch (AtomicMoveNotSupportedException ignored) {
                    Files.move(staging, CONFIG_PATH, StandardCopyOption.REPLACE_EXISTING);
                }
            } finally {
                Files.deleteIfExists(staging);
            }

            // 백엔드 AI 및 Core 모듈 설정 동기화
            syncWithAiBackend(EditorState.get());
            syncWithCoreBackend(EditorState.get());
            applyPendingReloads();

            LOGGER.debug("Successfully saved editor settings to {}", CONFIG_PATH);
        } catch (Exception e) {
            LOGGER.error("Failed to save editor settings config", e);
        }
    }

    /**
     * 일반 환경설정(슬라이더, 체크박스 등) 변경 시 호출되어 디스크에 350ms 디바운스 후 안전하게 비동기 자동 저장합니다.
     */
    public static void autoSaveSettings() {
        int seq = AUTO_SAVE_SEQ.incrementAndGet();
        AUTO_SAVE_EXECUTOR.schedule(() -> {
            if (AUTO_SAVE_SEQ.get() == seq) {
                saveSettings();
            }
        }, 350, TimeUnit.MILLISECONDS);
    }

    /** Puts the theme settings into the editor's palette (EditorStyle). */
    public static void syncStyle() {
        syncStyle(EditorState.get());
    }

    public static void syncStyle(EditorSettingsState s) {
        if (s == null) return;
        EditorStyle.load(
                s.selectedThemePreset, s.styleOverrides, s.uiAccentColor, s.panelGlassOpacity, s.styleName);
        s.selectedThemePreset = EditorStyle.preset();   // an old index (four presets) or the line's preset name
    }

    /**
     * 기본값 복원 후 즉시 디스크에 저장합니다.
     */
    public static synchronized void resetSettings() {
        EditorState.get().resetDefaults();
        syncStyle();
        BuildPaliKeybindingManager.get().resetAllDefaults();
        KeymapPresetManager.loadUserSlot(null);
        Arrays.fill(USER_PATTERN_PRESETS, null);
        saveSettings();
        LOGGER.debug("Editor settings reset to defaults and saved.");
    }

    public static String readAiApiKey() {
        return EditorBackendSyncManager.readAiApiKey();
    }

    public static String localEndpoint(String url) {
        return EditorBackendSyncManager.localEndpoint(url);
    }

    public static void syncWithAiBackend(EditorSettingsState state) {
        EditorBackendSyncManager.syncWithAiBackend(state);
    }

    public static void syncWithCoreBackend(EditorSettingsState state) {
        EditorBackendSyncManager.syncWithCoreBackend(state);
    }

    public static void applyPendingReloads() {
        EditorBackendSyncManager.applyPendingReloads();
    }
}