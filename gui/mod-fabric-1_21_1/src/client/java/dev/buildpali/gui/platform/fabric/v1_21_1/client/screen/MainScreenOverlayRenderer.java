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
        GuiIconResources.frameDone();
        if (screen.getStatusBarManager() != null) {
            screen.getStatusBarManager().tick();
        }

        boolean modalDimActive = modalCoordinator.isModalDimActive();
        double cmx = mouseX, cmy = mouseY;
        if (!modalDimActive) {
            // the cursor in GUI units without the int truncation of mouseX/mouseY: at GUI scale 3-4 that dropped up
            // to a unit (3-4 pixels) and always toward the top left, and the ghost preview sat there
            var mc = screen.getClientInstance();
            double mx = mouseX, my = mouseY;
            if (mc != null && mc.getWindow().getWidth() > 0 && mc.getWindow().getHeight() > 0) {
                mx = mc.mouse.getX() * screen.width / mc.getWindow().getWidth();
                my = mc.mouse.getY() * screen.height / mc.getWindow().getHeight();
            }
            ViewportRaycastManager.update(mc, mx, my, screen.width, screen.height, screen.getViewportBounds());
            cmx = mx;
            cmy = my;

            EditorCameraFlightHandler.handleFlight(screen.getClientInstance(), screen, modalCoordinator, screen.getInputDispatcher(), delta);
        }

        var renderDispatcher = screen.getRenderDispatcher();
        var sidebar = screen.getActivitySidebarManager();
        if (renderDispatcher != null && !modalDimActive && sidebar != null
                && screen.getClientInstance() != null && screen.getClientInstance().player != null) {
            InventorySyncManager.checkForExternalChanges(screen.getClientInstance().player);
        }

        if (modalDimActive) {
            try {
                context.disableScissor();
            } catch (Exception ignored) {}
            UiFrameCache.markDirty();   // the editor as it is once the modal shuts
            screenDimRenderer.renderEditorDimmedThenModal(
                    screen, context, mouseX, mouseY, delta,
                    modalCoordinator, renderDispatcher, screen.getGuiStateManager(),
                    screen.getAllTabManagers(), screen.getInventoryPanel(), sidebar);
            if (screen.getRootComponent() instanceof EditorRootLayout root) root.drawHeldTooltip(context);   // over everything
        } else {
            // the UI from its buffer, drawn anew only when it can have changed (UiFrameCache)
            if (UiFrameCache.bypass) {
                if (renderDispatcher != null && sidebar != null) {
                    renderDispatcher.dispatch(context, mouseX, mouseY, delta,
                            screen.getGuiStateManager(), screen.getAllTabManagers(), screen.getInventoryPanel(),
                            sidebar.getLeftActivityWidth(), sidebar.getLeftDockWidth(),
                            sidebar.getRightDockWidth(), sidebar.getRightActivityWidth());
                }
                try {
                    context.disableScissor();
                } catch (Exception ignored) {}
                screen.renderRootComponentDirect(context, mouseX, mouseY, delta);
                if (screen.getRootComponent() instanceof EditorRootLayout root) root.drawHeldTooltip(context);
                dev.buildpali.gui.platform.fabric.v1_21_1.client.input.ScreenLasso.render(context);
            } else if (UiFrameCache.shouldRedraw(cmx, cmy, ViewportRaycastManager.isCursorInViewport())) {
                UiFrameCache.redraw(context, () -> {
                    if (renderDispatcher != null && sidebar != null) {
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
                    screen.renderRootComponentDirect(context, mouseX, mouseY, delta);
                    if (screen.getRootComponent() instanceof EditorRootLayout root) root.drawHeldTooltip(context);
                });
            } else if (screen.getRootComponent() != null) {
                // not drawn this frame, but its animations and layout move on with the frame's time
                screen.getRootComponent().update(screen.getClientInstance().getRenderTickCounter().getLastFrameDuration(), mouseX, mouseY);
            }
            if (!UiFrameCache.bypass) {
                UiFrameCache.blit(context, screen.width, screen.height);
                dev.buildpali.gui.platform.fabric.v1_21_1.client.input.ScreenLasso.render(context);   // the loop being drawn
            }
        }

        WidgetTooltipManager.renderFloatingTooltip(context, screen.getTextRenderer(), screen.width, screen.height);
        ToastNotificationManager.getInstance().render(
                context, screen.getTextRenderer(), screen.width, screen.height, screen.getViewportBounds());
    }
}
