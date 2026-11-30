package dev.buildpali.gui.platform.fabric.v1_21_1.client.screen;

import dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.dock.DockNavigationCoordinator;

import dev.buildpali.gui.platform.fabric.v1_21_1.client.panel.DockablePanel;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.ui.AdaptiveContainer;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.ui.EditorStyle;

/**
 * Coordinates screen initialization, manager binding, layout alignment,
 * and startup modal/camera state for BuildPaliOwoMainScreen.
 */
public final class MainScreenInitCoordinator {

    private MainScreenInitCoordinator() {}

    public static void initializeScreen(
            BuildPaliOwoMainScreen screen,
            MainScreenLifecycleCoordinator lifecycleCoordinator,
            DockNavigationCoordinator navigationCoordinator,
            BuildPaliModalCoordinator modalCoordinator,
            boolean openSettingsOnInit,
            Runnable clearOpenSettingsOnInit
    ) {
        EditorStyle.setOnChange(screen::onStyleChanged);

        MainScreenLifecycleCoordinator.InitResult initResult = lifecycleCoordinator.initializeManagers(
                screen.getClientInstance(),
                screen.getTextRenderer(),
                screen.width,
                screen.height,
                screen.getActivitySidebarManager()
        );
        screen.applyInitResult(initResult);

        screen.updateBodyLayoutWidths();
        if (screen.getHeaderBarManager() != null) {
            screen.getHeaderBarManager().rebuild();
        }

        navigationCoordinator.syncActiveRightPanelTypeFromTabState(screen.getTabStateManager());
        screen.rebuildAllDockTabs();
        screen.selectLeftToolMenu(navigationCoordinator.getLeftToolMenu());
        // Re-activate the right panel on every init (symmetric with the left tool menu above). On a resize the screen
        // re-inits with restored==true; without this the right dock keeps its type but never re-shows its content.
        screen.activateRightPanel(initResult.restored()
                ? navigationCoordinator.getActiveRightPanelType()
                : DockablePanel.PanelType.PROPERTIES);

        AdaptiveContainer.relayoutAll();

        if (openSettingsOnInit) {
            clearOpenSettingsOnInit.run();
            screen.modals().openSettingsModal();
        } else if (modalCoordinator.isSettingsOpen()) {
            modalCoordinator.relayoutSettingsModal(screen.getRootComponent());
            screen.inflateAndMountRoot();
        }

        EditorCameraFlightHandler.engageEditorCameraMode(screen.getClientInstance());
        dev.buildpali.gui.platform.fabric.v1_21_1.client.state.ServerLimits.request();   // the sliders stop where the server does
    }
}
