package dev.buildpali.gui.platform.fabric.v1_21_1.client.screen;

import dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.activity.BuildPaliActivitySidebar;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.camera.EditorCameraManager;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.input.GuiInputDispatcher;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.input.InventoryClickHandler;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.input.ViewportRaycastManager;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.inventory.InventorySyncManager;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.layout.PanelLayoutManager;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.lifecycle.GuiLifecycleManager;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.panel.DockablePanel;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.panel.PanelConfig;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.render.GuiRenderDispatcher;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.GuiStateManager;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.TabStateManager;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.tab.TabManager;
import net.minecraft.client.MinecraftClient;
import org.slf4j.Logger;
import net.minecraft.client.font.TextRenderer;

/**
 * 메인 화면 라이프사이클 및 정리(Teardown) 코디네이터.
 * 단일 책임 원칙(SRP)에 따라 화면 종료 시 상태 저장, 시점 복원, 메모리 리소스 해제를 전담합니다.
 */
public final class MainScreenLifecycleCoordinator {

    private boolean cleanedUp = false;

    public void cleanupAndRestore(MinecraftClient client,
                                  TabStateManager tabStateManager,
                                  GuiLifecycleManager lifecycleManager,
                                  BuildPaliActivitySidebar activitySidebarManager,
                                  PanelLayoutManager panelLayoutManager,
                                  GuiStateManager guiStateManager,
                                  ScreenDimRenderer screenDimRenderer,
                                  Logger logger) {
        if (cleanedUp) return;
        cleanedUp = true;
        try {
            InventoryClickHandler.clearFocus();
            ViewportRaycastManager.clear();
            if (tabStateManager != null && lifecycleManager != null) {
                tabStateManager.saveTabStates(lifecycleManager.getConfig());
            }
            if (lifecycleManager != null && activitySidebarManager != null) {
                lifecycleManager.setSidebarCollapsedState(
                    activitySidebarManager.isLeftSidebarCollapsed(),
                    activitySidebarManager.isRightSidebarCollapsed());
            }
            if (panelLayoutManager != null) {
                panelLayoutManager.savePanelStates();
            }
            if (lifecycleManager != null) {
                lifecycleManager.shutdown();
            } else {
                new GuiLifecycleManager(client).restoreHudState();
            }
            if (screenDimRenderer != null) {
                screenDimRenderer.dispose();
            }
            if (EditorCameraManager.isActive()) {
                EditorCameraManager.teleportPlayerToCamera(client);
                if (client != null && client.player != null) {
                    boolean canFly = client.player.isCreative() || client.player.isSpectator() || client.player.getAbilities().allowFlying;
                    if (canFly) {
                        client.player.getAbilities().flying = true;
                    }
                    client.player.setVelocity(0, 0, 0);
                }
            }
            EditorCameraManager.disable(client, true);
            restorePerspective(client, guiStateManager);
            logger.debug("BuildPaliOwoMainScreen cleanup OK");
        } catch (Exception e) {
            logger.error("GUI cleanup error", e);
        }
    }

    public void restorePerspective(MinecraftClient client, GuiStateManager guiStateManager) {
        if (client == null || client.options == null || guiStateManager == null) return;
        int cur = client.options.getPerspective().ordinal();
        int tgt = guiStateManager.savedCameraPerspective;
        while (cur != tgt) {
            client.options.getPerspective().next();
            cur = client.options.getPerspective().ordinal();
        }
    }

    public record InitResult(
            GuiLifecycleManager lifecycleManager,
            GuiStateManager guiStateManager,
            PanelLayoutManager panelLayoutManager,
            DockablePanel inventoryPanel,
            TabStateManager tabStateManager,
            TabManager[] allTabManagers,
            GuiRenderDispatcher renderDispatcher,
            GuiInputDispatcher inputDispatcher,
            boolean restored
    ) {}

    public InitResult initializeManagers(
            MinecraftClient client,
            TextRenderer textRenderer,
            int width,
            int height,
            BuildPaliActivitySidebar activitySidebarManager
    ) {
        GuiLifecycleManager lifecycle = new GuiLifecycleManager(client);
        lifecycle.initialize(width, height);
        GuiStateManager state = lifecycle.getStateManager();
        PanelConfig.Config config = lifecycle.getConfig();

        if (activitySidebarManager != null) {
            activitySidebarManager.setCollapsedState(
                    lifecycle.isLeftSidebarCollapsed(),
                    lifecycle.isRightSidebarCollapsed()
            );
        }

        PanelLayoutManager panelLayout = new PanelLayoutManager(width, height, config, state);
        panelLayout.initialize();
        DockablePanel invPanel = panelLayout.getPanel("inventory");

        TabStateManager tabState = new TabStateManager();
        boolean restored = tabState.restoreTabsFromConfig(config);
        if (!restored) {
            tabState.setupDefaultTabs(
                    panelLayout.getPanel("creative"),
                    invPanel,
                    width, height
            );
        } else {
            tabState.ensureIntegratedEditorTabs(
                    panelLayout.getPanel("creative"),
                    invPanel,
                    width, height
            );
        }
        TabManager[] tabManagers = tabState.getAllTabManagers();

        GuiRenderDispatcher renderDisp = new GuiRenderDispatcher(client, textRenderer, width, height);
        GuiInputDispatcher inputDisp = new GuiInputDispatcher(client, state, tabState, panelLayout);

        if (client != null && client.options != null) {
            state.savedCameraPerspective = client.options.getPerspective().ordinal();
        }

        if (client != null && client.player != null) {
            InventorySyncManager.initializeSync(client.player);
        }

        return new InitResult(lifecycle, state, panelLayout, invPanel, tabState, tabManagers, renderDisp, inputDisp, restored);
    }
}
