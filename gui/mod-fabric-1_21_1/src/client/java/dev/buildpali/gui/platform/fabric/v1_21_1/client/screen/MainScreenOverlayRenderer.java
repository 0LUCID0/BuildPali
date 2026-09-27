package dev.buildpali.gui.platform.fabric.v1_21_1.client.screen;

import dev.buildpali.gui.platform.fabric.v1_21_1.client.input.ViewportRaycastManager;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.inventory.InventorySyncManager;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.ui.ToastNotificationManager;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.ui.WidgetTooltipManager;
import net.minecraft.client.gui.DrawContext;

/**
 * Orchestrates viewport raycasting, camera flight, render dispatching, and overlay HUDs.
 */
public class MainScreenOverlayRenderer {

    public static void render(
            BuildPaliOwoMainScreen screen,
            DrawContext context,
            int mouseX,
            int mouseY,
            float delta,
            BuildPaliModalCoordinator modalCoordinator,
            ScreenDimRenderer screenDimRenderer
    ) {
        if (screen.getStatusBarManager() != null) {
            screen.getStatusBarManager().tick();
        }

        boolean modalDimActive = modalCoordinator.isModalDimActive();
        if (!modalDimActive) {
            ViewportRaycastManager.update(
                screen.getClientInstance(), mouseX, mouseY, screen.width, screen.height, screen.getViewportBounds());

            EditorCameraFlightHandler.handleFlight(screen.getClientInstance(), screen, modalCoordinator, screen.getInputDispatcher(), delta);
        }

        var renderDispatcher = screen.getRenderDispatcher();
        var sidebar = screen.getActivitySidebarManager();
        if (renderDispatcher != null && !modalDimActive && sidebar != null) {
            if (screen.getClientInstance() != null && screen.getClientInstance().player != null) {
                InventorySyncManager.checkForExternalChanges(screen.getClientInstance().player);
            }
            renderDispatcher.dispatch(context, mouseX, mouseY, delta,
                    screen.getGuiStateManager(), screen.getAllTabManagers(), screen.getInventoryPanel(),
                    sidebar.getLeftActivityWidth(),
                    sidebar.getLeftDockWidth(),
                    sidebar.getRightDockWidth(),
                    sidebar.getRightActivityWidth());
        }

        try {
            context.disableScissor();
        } catch (Exception ignored) {}

        if (modalDimActive) {
            screenDimRenderer.renderEditorDimmedThenModal(
                    screen, context, mouseX, mouseY, delta,
                    modalCoordinator, renderDispatcher, screen.getGuiStateManager(),
                    screen.getAllTabManagers(), screen.getInventoryPanel(), sidebar);
        } else {
            screen.renderRootComponentDirect(context, mouseX, mouseY, delta);
        }

        WidgetTooltipManager.renderFloatingTooltip(context, screen.getTextRenderer(), screen.width, screen.height);
        ToastNotificationManager.getInstance().render(context, screen.getTextRenderer(), screen.width, screen.height);
    }
}
