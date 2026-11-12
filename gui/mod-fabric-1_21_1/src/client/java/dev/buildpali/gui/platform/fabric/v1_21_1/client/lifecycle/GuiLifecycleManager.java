package dev.buildpali.gui.platform.fabric.v1_21_1.client.lifecycle;

import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.EditorState;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.gizmo.SelectionGizmoStyleManager;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.gizmo.SelectionOverlapPolicyManager;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.panel.PanelConfig;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.GuiStateManager;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.ui.UIThemeManager;
import net.minecraft.client.MinecraftClient;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.ui.UiScale;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.util.MirrorModeManager;

/**
 * GUI 생명주기 관리자
 * 책임: init(), close() 관련 초기화 및 종료 로직만
 */
public class GuiLifecycleManager {

    private final MinecraftClient client;
    private GuiStateManager stateManager;
    private PanelConfig.Config config;
    private static boolean wasHudHidden = false;
    private static boolean hudStateCaptured = false;
    private boolean leftSidebarCollapsed = false;
    private boolean rightSidebarCollapsed = false;

    public GuiLifecycleManager(MinecraftClient client) {
        this.client = client;
    }

    /**
     * GUI 초기화
     */
    public void initialize(int screenWidth, int screenHeight) {
        initializeStateManager();
        loadConfiguration();
        setupHudState();
    }

    /**
     * 상태 관리자 초기화
     */
    private void initializeStateManager() {
        this.stateManager = new GuiStateManager();
    }

    /**
     * 설정 로드
     */
    private void loadConfiguration() {
        this.config = PanelConfig.load();
        if (config != null) {
            stateManager.playerMannequinYaw = config.playerMannequinYaw;
            if (config.settings != null) {
                try {
                    UIThemeManager.setTheme(UIThemeManager.Theme.valueOf(config.settings.theme));
                } catch (Exception ignored) {
                    UIThemeManager.setTheme(UIThemeManager.Theme.DARK);
                }

                EditorState editorState = EditorState.get();
                editorState.previewEnabled = config.settings.previewEnabled;
                editorState.autoSave = config.settings.autoSave;
                editorState.speedTenths = Math.max(1, Math.min(30, config.settings.speedTenths));
                editorState.gizmoRenderStyle = SelectionGizmoStyleManager.normalize(config.settings.gizmoRenderStyle);
                editorState.mirrorX = config.settings.mirrorX;
                editorState.mirrorY = config.settings.mirrorY;
                editorState.mirrorZ = config.settings.mirrorZ;
                // restored axes mean nothing until the server hears them
                MirrorModeManager.sync();
                editorState.overlapResolutionPolicy =
                        SelectionOverlapPolicyManager.normalize(config.settings.overlapResolutionPolicy);
                leftSidebarCollapsed = config.settings.leftSidebarCollapsed;
                rightSidebarCollapsed = config.settings.rightSidebarCollapsed;
                float savedScale = config.settings.uiScale;
                UiScale.setUser(
                        savedScale > 0 ? savedScale : UiScale.DEFAULT);
            }
        }
    }

    /**
     * HUD 상태 설정 (F1 효과)
     * GUI를 열 때: 원래 상태를 저장하고 HUD를 숨김 (리사이즈 등 재초기화 시 덮어쓰기 방지)
     */
    private void setupHudState() {
        if (client != null && client.options != null) {
            if (!hudStateCaptured) {
                wasHudHidden = client.options.hudHidden;
                hudStateCaptured = true;
            }
            client.options.hudHidden = true;
        }
    }

    /**
     * GUI 종료
     */
    public void shutdown() {
        restoreHudState();
        saveConfiguration();
    }

    /**
     * HUD 상태 복원
     * GUI를 닫을 때: GUI를 열기 전의 원래 상태로 복원
     */
    public void restoreHudState() {
        if (client != null && client.options != null) {
            if (hudStateCaptured) {
                client.options.hudHidden = wasHudHidden;
                hudStateCaptured = false;
            }
        }
    }


    /**
     * 설정 저장
     */
    private void saveConfiguration() {
        if (config != null) {
            config.playerMannequinYaw = stateManager.playerMannequinYaw;
            if (config.settings == null) {
                config.settings = new PanelConfig.SettingsData();
            }
            EditorState editorState = EditorState.get();
            config.settings.theme = UIThemeManager.getTheme().name();
            config.settings.previewEnabled = editorState.previewEnabled;
            config.settings.autoSave = editorState.autoSave;
            config.settings.speedTenths = Math.max(1, Math.min(30, editorState.speedTenths));
            config.settings.gizmoRenderStyle = editorState.gizmoRenderStyle.name();
            config.settings.mirrorX = editorState.mirrorX;
            config.settings.mirrorY = editorState.mirrorY;
            config.settings.mirrorZ = editorState.mirrorZ;
            config.settings.overlapResolutionPolicy = editorState.overlapResolutionPolicy.name();
            config.settings.leftSidebarCollapsed = leftSidebarCollapsed;
            config.settings.rightSidebarCollapsed = rightSidebarCollapsed;
            config.settings.uiScale = UiScale.user();
            PanelConfig.save(config);
        }
    }

    public void setSidebarCollapsedState(boolean leftCollapsed, boolean rightCollapsed) {
        this.leftSidebarCollapsed = leftCollapsed;
        this.rightSidebarCollapsed = rightCollapsed;
    }

    public boolean isLeftSidebarCollapsed() {
        return leftSidebarCollapsed;
    }

    public boolean isRightSidebarCollapsed() {
        return rightSidebarCollapsed;
    }

    public GuiStateManager getStateManager() {
        return stateManager;
    }

    public PanelConfig.Config getConfig() {
        return config;
    }
}
