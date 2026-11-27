package dev.buildpali.gui.platform.fabric.v1_21_1.client.screen;

import dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.activity.BuildPaliActivitySidebar;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.command.BuildPaliCommandDropdownManager;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.dock.DockSplitterHandler;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.dock.PanelZone;

import dev.buildpali.gui.platform.fabric.v1_21_1.client.camera.EditorCameraManager;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.dock.DockZoneManager;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.input.GuiInputDispatcher;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.panel.ItemPropertiesPanel;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.tab.TabManager;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.util.InputUtil;
import org.lwjgl.glfw.GLFW;

import java.util.Arrays;
import java.util.function.Supplier;

/**
 * Handles mouse events (click, drag, release, scroll) for the main editor screen.
 */
public class MainScreenMouseHandler {

    private final BuildPaliOwoMainScreen screen;
    private final BuildPaliModalCoordinator modalCoordinator;
    private final DockSplitterHandler splitterHandler;
    private final BuildPaliCommandDropdownManager dropdownManager;
    private final Supplier<BuildPaliActivitySidebar> sidebarSupplier;
    private final Supplier<GuiInputDispatcher> inputDispatcherSupplier;
    private final Supplier<TabManager[]> tabManagersSupplier;

    public MainScreenMouseHandler(BuildPaliOwoMainScreen screen,
                                  BuildPaliModalCoordinator modalCoordinator,
                                  DockSplitterHandler splitterHandler,
                                  BuildPaliCommandDropdownManager dropdownManager,
                                  Supplier<BuildPaliActivitySidebar> sidebarSupplier,
                                  Supplier<GuiInputDispatcher> inputDispatcherSupplier,
                                  Supplier<TabManager[]> tabManagersSupplier) {
        this.screen = screen;
        this.modalCoordinator = modalCoordinator;
        this.splitterHandler = splitterHandler;
        this.dropdownManager = dropdownManager;
        this.sidebarSupplier = sidebarSupplier;
        this.inputDispatcherSupplier = inputDispatcherSupplier;
        this.tabManagersSupplier = tabManagersSupplier;
    }

    /** Runs before super.mouseClicked so dock splitter drags and floating title-bar drags never steal focus beneath them. */
    public boolean handleMouseClickedPreSuper(double mouseX, double mouseY, int button, int screenWidth) {
        if (modalCoordinator.isAnyModalOpen()) return false;
        if (dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.dock.DockLayoutState.get()
                .beginFloatingDrag(mouseX, mouseY, button, screenWidth, screen.height)) {
            return true;
        }
        return splitterHandler.handleMouseClick(mouseX, mouseY, button, screenWidth, sidebarSupplier.get());
    }

    /** Runs before super.mouseDragged so dragging a dock splitter or floating panel never drags sliders underneath. */
    public boolean handleMouseDraggedPreSuper(double mouseX, double mouseY, int button, int screenWidth) {
        if (modalCoordinator.isAnyModalOpen()) return false;
        if (dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.dock.DockLayoutState.get()
                .updateFloatingDrag(mouseX, mouseY, screenWidth, screen.height)) {
            dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.dock.BuildPaliFloatingPanelOverlay
                    .updateMountedPosition(screen.getBodyContainer());
            return true;
        }
        if (splitterHandler.handleMouseDrag(mouseX, mouseY, button, screenWidth, sidebarSupplier.get())) {
            screen.updateBodyLayoutWidths();
            return true;
        }
        return false;
    }

    /** Runs before super.mouseReleased so ending a dock splitter or floating drag finishes cleanly. */
    public boolean handleMouseReleasedPreSuper(int button) {
        if (dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.dock.DockLayoutState.get()
                .endFloatingDrag(button)) {
            return true;
        }
        if (splitterHandler.handleMouseRelease(button)) {
            screen.rebuildAllDockTabs();
            return true;
        }
        return false;
    }

    public boolean handleMouseClicked(double mouseX, double mouseY, int button, int screenWidth, boolean superResult) {
        PanelZone zone = DockZoneManager.resolveZoneAt(
            mouseX, mouseY, screenWidth,
            screen.getLeftReservedWidth(),
            screen.getRightReservedWidth(),
            BuildPaliOwoMainScreen.TOOLBAR_H,
            modalCoordinator.isAnyModalOpen()
        );
        screen.setActivePanelZone(zone);
        if (modalCoordinator.isAnyModalOpen()) {
            return superResult;
        }

        if (splitterHandler.handleMouseClick(mouseX, mouseY, button, screenWidth, sidebarSupplier.get())) {
            return true;
        }

        GuiInputDispatcher inputDispatcher = inputDispatcherSupplier.get();
        TabManager[] tabManagers = tabManagersSupplier.get();
        var tabList = tabManagers != null ? Arrays.asList(tabManagers) : null;

        return superResult || (inputDispatcher != null && inputDispatcher.handleMouseClick(mouseX, mouseY, button, tabList));
    }

    public boolean handleMouseDragged(double mouseX, double mouseY, int button, double dx, double dy, int screenWidth, boolean superResult) {
        if (modalCoordinator.isAnyModalOpen()) {
            return superResult;
        }

        if (splitterHandler.handleMouseDrag(mouseX, mouseY, button, screenWidth, sidebarSupplier.get())) {
            // the viewport takes what the dock gives up (or gives what it takes): left at its old width, it pushed
            // the right dock and its activity bar along with the drag
            screen.updateBodyLayoutWidths();
            return true;
        }

        if (EditorCameraManager.isActive() && !superResult) {
            long window = MinecraftClient.getInstance().getWindow().getHandle();
            boolean alt = InputUtil.isKeyPressed(window, GLFW.GLFW_KEY_LEFT_ALT) || InputUtil.isKeyPressed(window, GLFW.GLFW_KEY_RIGHT_ALT);

            // The editor camera is on whenever the editor is open; a drag the camera did not take went on to the
            // viewport's player camera (CameraController), which turned and moved the player behind the view: a left
            // drag with no tool and a middle drag without Shift moved nothing on screen.
            String tool = dev.buildpali.gui.platform.fabric.v1_21_1.client.state.EditorState.get().activeTool;
            boolean noTool = tool == null || tool.isEmpty();
            boolean grabbing = dev.buildpali.gui.platform.fabric.v1_21_1.client.gizmo.SelectionGrabHandler.isGrabbing();
            boolean shift = InputUtil.isKeyPressed(window, GLFW.GLFW_KEY_LEFT_SHIFT) || InputUtil.isKeyPressed(window, GLFW.GLFW_KEY_RIGHT_SHIFT);
            boolean ctrl = InputUtil.isKeyPressed(window, GLFW.GLFW_KEY_LEFT_CONTROL) || InputUtil.isKeyPressed(window, GLFW.GLFW_KEY_RIGHT_CONTROL);
            // what the drag does and which way: the mouse setting (camera.MouseScheme), not the key preset
            var st = dev.buildpali.gui.platform.fabric.v1_21_1.client.state.EditorState.get();
            var action = button == 0 && grabbing ? dev.buildpali.gui.platform.fabric.v1_21_1.client.camera.MouseScheme.Action.NONE
                : dev.buildpali.gui.platform.fabric.v1_21_1.client.camera.MouseScheme.drag(st.mouseScheme, button, alt, shift, ctrl, noTool);
            switch (action) {
                case LOOK, ORBIT -> {
                    double[] t = dev.buildpali.gui.platform.fabric.v1_21_1.client.camera.MouseScheme.look(dx, dy, st.mouseInvertX, st.mouseInvertY);
                    if (action == dev.buildpali.gui.platform.fabric.v1_21_1.client.camera.MouseScheme.Action.LOOK) EditorCameraManager.handleLook(t[0], t[1]);
                    else {
                        if (!orbitDragging) {   // the drag's first move: its pivot, then it orbits round that
                            orbitDragging = true;
                            EditorCameraManager.beginOrbit(orbitPivot());
                        }
                        EditorCameraManager.handleOrbit(t[0], t[1], null);
                    }
                    return true;
                }
                case PAN -> {
                    double[] p = dev.buildpali.gui.platform.fabric.v1_21_1.client.camera.MouseScheme.pan(dx, dy, st.mousePanInvert);
                    EditorCameraManager.handlePan(p[0], p[1]);
                    return true;
                }
                case DOLLY -> {
                    EditorCameraManager.handleDolly(dev.buildpali.gui.platform.fabric.v1_21_1.client.camera.MouseScheme.dolly(dy, st.mouseDollyInvert));
                    return true;
                }
                default -> {
                    // a left drag in the Blender scheme with no tool: nothing (not the player's camera behind the view)
                    if (button == 0 && noTool && !grabbing) return true;
                }
            }
        }

        if (ItemPropertiesPanel.handleMouseDrag(mouseX, mouseY)) return true;

        GuiInputDispatcher inputDispatcher = inputDispatcherSupplier.get();
        TabManager[] tabManagers = tabManagersSupplier.get();
        var tabList = tabManagers != null ? Arrays.asList(tabManagers) : null;

        return superResult || (inputDispatcher != null && inputDispatcher.handleMouseDrag(mouseX, mouseY, button, tabList));
    }

    /** An orbit drag is under way (its pivot picked on its first move, let go on release). */
    private static boolean orbitDragging;

    /** The orbit's pivot: the block under the cursor, else the selection's centre, else 16 blocks ahead. */
    private static net.minecraft.util.math.Vec3d orbitPivot() {
        var hit = dev.buildpali.gui.platform.fabric.v1_21_1.client.input.ViewportRaycastManager.getCurrentHit();
        if (hit != null && hit.getType() != net.minecraft.util.hit.HitResult.Type.MISS) return net.minecraft.util.math.Vec3d.ofCenter(hit.getBlockPos());
        var st = dev.buildpali.gui.platform.fabric.v1_21_1.client.state.EditorState.get();
        if (st.selectionPos1 != null && st.selectionPos2 != null)
            return net.minecraft.util.math.Vec3d.ofCenter(st.selectionPos1).add(net.minecraft.util.math.Vec3d.ofCenter(st.selectionPos2)).multiply(0.5);
        return EditorCameraManager.position().add(EditorCameraManager.forward().multiply(16));
    }

    public boolean handleMouseReleased(double mouseX, double mouseY, int button, boolean superResult) {
        if (orbitDragging) {
            orbitDragging = false;
            EditorCameraManager.endOrbit();
        }
        if (splitterHandler.handleMouseRelease(button)) {
            // Re-evaluate width-adaptive tool picker, subtab strip, and label layout after splitter drag
            screen.rebuildAllDockTabs();
            return true;
        }

        if (modalCoordinator.isAnyModalOpen()) {
            return superResult;
        }

        if (ItemPropertiesPanel.handleMouseRelease(mouseX, mouseY, button)) return true;

        GuiInputDispatcher inputDispatcher = inputDispatcherSupplier.get();
        TabManager[] tabManagers = tabManagersSupplier.get();
        var tabList = tabManagers != null ? Arrays.asList(tabManagers) : null;

        return superResult || (inputDispatcher != null && inputDispatcher.handleMouseRelease(mouseX, mouseY, button, tabList));
    }

    /**
     * Runs before owo's {@code super.mouseScrolled} so open dropdowns and active viewport scroll modes
     * do not double-scroll underlying dock scroll containers.
     */
    public boolean handleMouseScrolledPreSuper(double mx, double my, double h, double v) {
        if (modalCoordinator.isAnyModalOpen()) {
            return false;
        }

        if (dropdownManager.isOpen()) {
            if (v < 0) {
                dropdownManager.navigate(1);
                return true;
            } else if (v > 0) {
                dropdownManager.navigate(-1);
                return true;
            }
        }

        if (EditorCameraManager.isActive()) {
            var bounds = screen.getViewportBounds();
            if (bounds != null && mx >= bounds.x && mx < bounds.x + bounds.width && my >= bounds.y && my < bounds.y + bounds.height
                    && !dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.dock.DockLayoutState.get()
                            .isFloatingHit(mx, my, screen.width, screen.height)) {
                var est = dev.buildpali.gui.platform.fabric.v1_21_1.client.state.EditorState.get();
                // Yield scroll to catenary slack adjustment or Ctrl+wheel radius when active
                if (("catenary".equals(est.activeTool) && est.catenaryStart != null)
                        || (net.minecraft.client.gui.screen.Screen.hasControlDown()
                            && ("left_brush".equals(est.activeTool) || "shape".equals(est.activeTool)))) {
                    return false;
                }
                // the wheel moves forward / back in the Blender scheme (wheel up comes closer), else sets the speed
                boolean altWheel = net.minecraft.client.gui.screen.Screen.hasAltDown()
                    && dev.buildpali.gui.platform.fabric.v1_21_1.client.camera.MouseScheme.altWheelDollies(est.mouseScheme);
                if (altWheel) {   // Alt + wheel: forward / back in small steps (the wheel alone keeps the flight speed)
                    EditorCameraManager.handleDolly(v * 3.0);
                } else if (dev.buildpali.gui.platform.fabric.v1_21_1.client.camera.MouseScheme.wheelDollies(est.mouseScheme)) {
                    EditorCameraManager.handleDolly(v * 10.0);
                } else {
                    EditorCameraManager.handleScrollSpeed(v, MinecraftClient.getInstance());
                }
                return true;
            }
        }

        return false;
    }

    public boolean handleMouseScrolled(double mx, double my, double h, double v, boolean superResult) {
        if (modalCoordinator.isAnyModalOpen()) {
            return superResult;
        }

        GuiInputDispatcher inputDispatcher = inputDispatcherSupplier.get();
        TabManager[] tabManagers = tabManagersSupplier.get();
        var tabList = tabManagers != null ? Arrays.asList(tabManagers) : null;

        return superResult || (inputDispatcher != null && inputDispatcher.handleMouseScroll(mx, my, v, tabList));
    }
}
