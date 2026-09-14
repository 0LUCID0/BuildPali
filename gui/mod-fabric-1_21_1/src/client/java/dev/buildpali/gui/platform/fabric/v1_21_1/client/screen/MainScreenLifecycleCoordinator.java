package dev.buildpali.gui.platform.fabric.v1_21_1.client.screen;

import dev.buildpali.gui.platform.fabric.v1_21_1.client.input.InventoryClickHandler;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.layout.PanelLayoutManager;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.lifecycle.GuiLifecycleManager;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.GuiStateManager;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.TabStateManager;
import net.minecraft.client.MinecraftClient;
import org.slf4j.Logger;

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
            }
            if (screenDimRenderer != null) {
                screenDimRenderer.dispose();
            }
            dev.buildpali.gui.platform.fabric.v1_21_1.client.camera.EditorCameraManager.disable(client, true);
            restorePerspective(client, guiStateManager);
            logger.info("BuildPaliOwoMainScreen cleanup OK");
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
}
