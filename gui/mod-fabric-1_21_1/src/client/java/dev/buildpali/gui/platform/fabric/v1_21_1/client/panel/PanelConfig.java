package dev.buildpali.gui.platform.fabric.v1_21_1.client.panel;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.layout.GuiLayoutConstants;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.*;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * 패널 및 탭 설정 영속성 관리
 */
public class PanelConfig {
    private static final Logger LOGGER = LoggerFactory.getLogger("buildpali-gui-config");
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static final String CONFIG_FILE = "buildpali-gui-panels.json";
    private static final int CURRENT_SCHEMA_VERSION = 2;

    public static class PanelData {
        public int x;
        public int y;
        public int width;
        public int height;
        public int dockMode;
        public float splitRatio = 0.5f; // 상하 분할 비율
        public String panelType; // 패널 타입 (INVENTORY, CREATIVE, PROPERTIES 등)

        public PanelData() {}

        public PanelData(int x, int y, int width, int height, int dockMode) {
            this.x = x;
            this.y = y;
            this.width = width;
            this.height = height;
            this.dockMode = dockMode;
        }

        public PanelData(int x, int y, int width, int height, int dockMode, float splitRatio) {
            this.x = x;
            this.y = y;
            this.width = width;
            this.height = height;
            this.dockMode = dockMode;
            this.splitRatio = splitRatio;
        }
    }

    public static class TabData {
        public String name;
        public String panelType; // INVENTORY, CREATIVE, PROPERTIES 등
        public boolean canClose;
        public PanelData panelData;

        public TabData() {}

        public TabData(String name, String panelType, boolean canClose, PanelData panelData) {
            this.name = name;
            this.panelType = panelType;
            this.canClose = canClose;
            this.panelData = panelData;
        }
    }

    public static class TabManagerData {
        public List<TabData> tabs = new ArrayList<>();
        public int activeTabIndex = 0;

        public TabManagerData() {}
    }

    public static class SettingsData {
        public String theme = "DARK";
        public boolean previewEnabled = true;
        public boolean autoSave = true;
        public int speedTenths = 10;
        public String gizmoRenderStyle = "ARROW";
        public boolean mirrorX = false;
        public boolean mirrorY = false;
        public boolean mirrorZ = false;
        public String overlapResolutionPolicy = "ASK";
        public boolean leftSidebarCollapsed = false;
        public boolean rightSidebarCollapsed = false;
        public float uiScale = 1.0f; // Axiom globalScale 대응 사용자 UI 배율 (0.5~2.0)
    }

    public static class Config {
        public int schemaVersion = CURRENT_SCHEMA_VERSION;
        public Map<String, PanelData> panels = new HashMap<>();

        // 탭 매니저별 상태
        public TabManagerData leftTabs = new TabManagerData();
        public TabManagerData rightTabs = new TabManagerData();
        public SettingsData settings = new SettingsData();

        // 마네킹 회전 상태
        public float playerMannequinYaw = 0.0f;
    }

    /**
     * 설정 파일 경로 가져오기
     */
    private static Path getConfigPath() {
        return Paths.get("config", CONFIG_FILE);
    }

    /**
     * 설정 로드
     */
    public static Config load() {
        Path configPath = getConfigPath();

        if (!Files.exists(configPath)) {
            LOGGER.debug("Config file not found, using defaults");
            return new Config();
        }

        try {
            String rawJson = Files.readString(configPath);

            Config config = GSON.fromJson(rawJson, Config.class);
            if (config == null) {
                config = new Config();
            }
            normalizeConfig(config);
            config.schemaVersion = CURRENT_SCHEMA_VERSION;

            LOGGER.debug("Loaded panel config: {} panels, {} left tabs",
                config.panels.size(), config.leftTabs.tabs.size());
            return config;
        } catch (Exception e) {
            LOGGER.error("Failed to load config", e);
            return new Config();
        }
    }

    /**
     * 설정 저장
     */
    public static void save(Config config) {
        Path configPath = getConfigPath();

        try {
            if (config == null) {
                config = new Config();
            }
            normalizeConfig(config);
            config.schemaVersion = CURRENT_SCHEMA_VERSION;

            // config 디렉토리 생성
            Files.createDirectories(configPath.getParent());

            // JSON 저장
            try (Writer writer = Files.newBufferedWriter(configPath)) {
                GSON.toJson(config, writer);
                LOGGER.debug("Saved panel config: {} panels, {} left tabs",
                    config.panels.size(), config.leftTabs.tabs.size());
            }
        } catch (Exception e) {
            LOGGER.error("Failed to save config", e);
        }
    }

    public static SettingsData loadSettings() {
        Config config = load();
        if (config.settings == null) {
            config.settings = new SettingsData();
        }
        return config.settings;
    }

    public static void saveSettings(SettingsData settings) {
        Config config = load();
        config.settings = settings != null ? settings : new SettingsData();
        if (config.settings.theme == null || config.settings.theme.isBlank()) {
            config.settings.theme = "DARK";
        }
        if (config.settings.speedTenths < 1 || config.settings.speedTenths > 30) {
            config.settings.speedTenths = 10;
        }
        if (config.settings.gizmoRenderStyle == null || config.settings.gizmoRenderStyle.isBlank()) {
            config.settings.gizmoRenderStyle = "ARROW";
        }
        if (config.settings.overlapResolutionPolicy == null || config.settings.overlapResolutionPolicy.isBlank()) {
            config.settings.overlapResolutionPolicy = "ASK";
        }
        save(config);
    }

    private static void normalizeConfig(Config config) {
        if (config.panels == null) config.panels = new HashMap<>();
        if (config.leftTabs == null) config.leftTabs = new TabManagerData();
        if (config.rightTabs == null) config.rightTabs = new TabManagerData();
        if (config.settings == null) config.settings = new SettingsData();
        if (config.settings.theme == null || config.settings.theme.isBlank()) {
            config.settings.theme = "DARK";
        }
        if (config.settings.speedTenths < 1 || config.settings.speedTenths > 30) {
            config.settings.speedTenths = 10;
        }
        if (config.settings.gizmoRenderStyle == null || config.settings.gizmoRenderStyle.isBlank()) {
            config.settings.gizmoRenderStyle = "ARROW";
        }
        if (config.settings.overlapResolutionPolicy == null || config.settings.overlapResolutionPolicy.isBlank()) {
            config.settings.overlapResolutionPolicy = "ASK";
        }
    }
}
