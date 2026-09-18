package dev.buildpali.gui.platform.fabric.v1_21_1.client.screen;

import dev.buildpali.gui.platform.fabric.v1_21_1.client.panel.DockablePanel.PanelType;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.chat.OmniChatManager;
import net.minecraft.client.MinecraftClient;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.view.AiChatView;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.input.GuiInputDispatcher;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.panel.ItemPropertiesPanel;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.settings.KeybindingsSettingsPanel;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.tab.TabManager;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.camera.EditorCameraManager;
import net.minecraft.client.util.InputUtil;
import org.lwjgl.glfw.GLFW;

import java.util.Arrays;
import java.util.function.Supplier;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.input.EditorKeyActions;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.dock.DockZoneManager;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.focus.FocusManager;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.gizmo.SelectionGrabHandler;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.gizmo.SelectionOverlapPolicyManager;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.input.ViewportRaycastManager;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.EditorState;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.config.EditorConfigPersistenceManager;
import net.minecraft.text.Text;
import net.minecraft.client.gui.widget.EditBoxWidget;
import net.minecraft.client.gui.widget.TextFieldWidget;

/**
 * 메인 화면 입력 이벤트 코디네이터.
 * 단일 책임 원칙(SRP)에 따라 BaseOwoScreen의 입력 이벤트(마우스, 키보드)를
 * 전용 서브시스템(모달, 스플리터, 드롭다운, 인풋 디스패처)으로 분기 및 라우팅합니다.
 */
public final class MainScreenInputCoordinator {

    private final BuildPaliOwoMainScreen screen;
    private final BuildPaliModalCoordinator modalCoordinator;
    private final DockSplitterHandler splitterHandler;
    private final BuildPaliCommandDropdownManager dropdownManager;
    private final Supplier<BuildPaliHeaderBar> headerBarSupplier;
    private final Supplier<BuildPaliActivitySidebar> sidebarSupplier;
    private final Supplier<GuiInputDispatcher> inputDispatcherSupplier;
    private final Supplier<TabManager[]> tabManagersSupplier;

    public MainScreenInputCoordinator(BuildPaliOwoMainScreen screen,
                                      BuildPaliModalCoordinator modalCoordinator,
                                      DockSplitterHandler splitterHandler,
                                      BuildPaliCommandDropdownManager dropdownManager,
                                      Supplier<BuildPaliHeaderBar> headerBarSupplier,
                                      Supplier<BuildPaliActivitySidebar> sidebarSupplier,
                                      Supplier<GuiInputDispatcher> inputDispatcherSupplier,
                                      Supplier<TabManager[]> tabManagersSupplier) {
        this.screen = screen;
        this.modalCoordinator = modalCoordinator;
        this.splitterHandler = splitterHandler;
        this.dropdownManager = dropdownManager;
        this.headerBarSupplier = headerBarSupplier;
        this.sidebarSupplier = sidebarSupplier;
        this.inputDispatcherSupplier = inputDispatcherSupplier;
        this.tabManagersSupplier = tabManagersSupplier;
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
            return true;
        }

        if (EditorCameraManager.isActive() && !superResult) {
            long window = MinecraftClient.getInstance().getWindow().getHandle();
            boolean alt = InputUtil.isKeyPressed(window, GLFW.GLFW_KEY_LEFT_ALT) || InputUtil.isKeyPressed(window, GLFW.GLFW_KEY_RIGHT_ALT);
            boolean shift = InputUtil.isKeyPressed(window, GLFW.GLFW_KEY_LEFT_SHIFT) || InputUtil.isKeyPressed(window, GLFW.GLFW_KEY_RIGHT_SHIFT);

            if (button == 1) { // Right Click: Look around
                EditorCameraManager.handleLook(dx, dy);
                return true;
            } else if (button == 0 && alt) { // Alt + Left Click: Orbit
                EditorCameraManager.handleOrbit(dx, dy, null);
                return true;
            } else if (button == 2 && shift) { // Shift + Middle Click: Pan
                EditorCameraManager.handlePan(dx, dy);
                return true;
            }
        }

        if (ItemPropertiesPanel.handleMouseDrag(mouseX, mouseY)) return true;

        GuiInputDispatcher inputDispatcher = inputDispatcherSupplier.get();
        TabManager[] tabManagers = tabManagersSupplier.get();
        var tabList = tabManagers != null ? Arrays.asList(tabManagers) : null;

        return superResult || (inputDispatcher != null && inputDispatcher.handleMouseDrag(mouseX, mouseY, button, tabList));
    }

    public boolean handleMouseReleased(double mouseX, double mouseY, int button, boolean superResult) {
        if (splitterHandler.handleMouseRelease(button)) {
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

    public boolean handleMouseScrolled(double mx, double my, double h, double v, boolean superResult) {
        if (modalCoordinator.isAnyModalOpen()) {
            return superResult;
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
            if (bounds != null && mx >= bounds.x && mx < bounds.x + bounds.width && my >= bounds.y && my < bounds.y + bounds.height) {
                EditorCameraManager.handleScrollSpeed(v, MinecraftClient.getInstance());
                return true;
            }
        }

        GuiInputDispatcher inputDispatcher = inputDispatcherSupplier.get();
        TabManager[] tabManagers = tabManagersSupplier.get();
        var tabList = tabManagers != null ? Arrays.asList(tabManagers) : null;

        return superResult || (inputDispatcher != null && inputDispatcher.handleMouseScroll(mx, my, v, tabList));
    }

    public boolean handleKeyPressed(int keyCode, int scanCode, int modifiers, boolean superResult) {
        if (keyCode == GLFW.GLFW_KEY_F4) {
            EditorCameraManager.toggle(MinecraftClient.getInstance());
            return true;
        }

        if (AiChatView.handleChatInputKey(keyCode, scanCode, modifiers)) {
            return true;
        }

        if (modalCoordinator.isSettingsOpen() && KeybindingsSettingsPanel.isListening()) {
            if (KeybindingsSettingsPanel.handleRebindKey(keyCode, modifiers)) {
                return true;
            }
        }

        if (keyCode == GLFW.GLFW_KEY_ESCAPE) {
            if (SelectionGrabHandler.isGrabbing()) {
                SelectionGrabHandler.cancelGrab();
                return true;
            }
            if (closeTransientModals()) return true;
        }

        if (keyCode == GLFW.GLFW_KEY_DOWN && dropdownManager.isOpen()) {
            dropdownManager.navigate(1);
            return true;
        }

        if (keyCode == GLFW.GLFW_KEY_UP && dropdownManager.isOpen()) {
            dropdownManager.navigate(-1);
            return true;
        }

        BuildPaliHeaderBar headerBar = headerBarSupplier.get();
        if (dropdownManager.isOpen() && dropdownManager.getSelectedItem() != null &&
            (keyCode == GLFW.GLFW_KEY_ENTER || keyCode == GLFW.GLFW_KEY_KP_ENTER)) {
            var selected = dropdownManager.getSelectedItem();
            dropdownManager.closeDropdown();
            if (headerBar != null) {
                headerBar.executeCommand(selected.command());
            }
            return true;
        }

        if (modalCoordinator.isCommandPaletteOpen() &&
            (keyCode == GLFW.GLFW_KEY_ENTER || keyCode == GLFW.GLFW_KEY_KP_ENTER)) {
            modalCoordinator.runCommandPaletteQuery();
            return true;
        }

        if (keyCode == GLFW.GLFW_KEY_P && (modifiers & GLFW.GLFW_MOD_CONTROL) != 0) { // Ctrl+P
            screen.openCommandPalette();
            return true;
        }

        if (keyCode == GLFW.GLFW_KEY_K && (modifiers & GLFW.GLFW_MOD_CONTROL) != 0) { // Ctrl+K
            screen.openCommandPalette();
            return true;
        }

        if (keyCode == GLFW.GLFW_KEY_G && (modifiers & GLFW.GLFW_MOD_CONTROL) != 0) { // Ctrl+G: Cycle grid snap
            if (!textInputFocused() && !AiChatView.isChatInputFocused() && !modalCoordinator.isAnyModalOpen()) {
                EditorState s = EditorState.get();
                s.selectedGridSnap = (s.selectedGridSnap + 1) % 4;
                EditorConfigPersistenceManager.autoSaveSettings();
                String[] snapLabels = new String[] { "1.0 Block", "0.5 Block", "2.0 Blocks", "4.0 Blocks" };
                s.showToast(Text.translatable("gui.gizmo.toast.grid_snap", snapLabels[s.selectedGridSnap]).getString(), false);
                return true;
            }
        }

        if (keyCode == GLFW.GLFW_KEY_O && (modifiers & GLFW.GLFW_MOD_CONTROL) != 0) { // Ctrl+O: Cycle overlap policy
            if (!textInputFocused() && !AiChatView.isChatInputFocused() && !modalCoordinator.isAnyModalOpen()) {
                EditorState s = EditorState.get();
                var nextPolicy = SelectionOverlapPolicyManager.next(s.overlapResolutionPolicy);
                SelectionOverlapPolicyManager.persist(nextPolicy);
                s.showToast(Text.translatable("gui.gizmo.toast.overlap_policy", SelectionOverlapPolicyManager.label(nextPolicy)).getString(), false);
                return true;
            }
        }

        if (keyCode == GLFW.GLFW_KEY_F1 || (keyCode == GLFW.GLFW_KEY_SLASH && (modifiers & GLFW.GLFW_MOD_SHIFT) != 0)) {
            if (!textInputFocused() && !AiChatView.isChatInputFocused()) {
                if (modalCoordinator.isKeybindCheatSheetModalOpen()) {
                    modalCoordinator.closeKeybindCheatSheetModal();
                } else {
                    screen.openKeybindCheatSheetModal();
                }
                return true;
            }
        }

        MinecraftClient mc = MinecraftClient.getInstance();
        boolean inputFocused = AiChatView.isChatInputFocused();

        if (!inputFocused) {
            if (modalCoordinator.isAnyModalOpen()) {
                if (keyCode == GLFW.GLFW_KEY_TAB) {
                    var overlay = modalCoordinator.getActiveModalOverlay();
                    if (overlay != null) {
                        boolean shift = (modifiers & GLFW.GLFW_MOD_SHIFT) != 0;
                        if (dev.buildpali.gui.platform.fabric.v1_21_1.client.focus.ChildFocusNavigator.cycleChildFocus(overlay, !shift)) {
                            return true;
                        }
                    }
                    return true;
                }
                if (keyCode == GLFW.GLFW_KEY_ENTER || keyCode == GLFW.GLFW_KEY_KP_ENTER || keyCode == GLFW.GLFW_KEY_SPACE) {
                    var root = screen.getRootComponent();
                    var focus = root != null ? root.focusHandler() : null;
                    var focused = focus != null ? focus.focused() : null;
                    if (focused != null && !(focused instanceof io.wispforest.owo.ui.component.TextBoxComponent)) {
                        if (dev.buildpali.gui.platform.fabric.v1_21_1.client.focus.ChildFocusNavigator.executeFocusedAction(focused)) {
                            return true;
                        }
                    }
                }
            } else {
                if (keyCode == GLFW.GLFW_KEY_TAB) {
                    boolean shift = (modifiers & GLFW.GLFW_MOD_SHIFT) != 0;
                    if (screen.cycleComponentFocusInActiveZone(!shift)) {
                        return true;
                    }
                }
            }
        }

        if (!textInputFocused() && !inputFocused && !modalCoordinator.isAnyModalOpen()) {
            FocusManager focusManager = screen.getFocusManager();
            if (focusManager != null && focusManager.handleFocusShortcut(keyCode, modifiers)) {
                if (screen.getActivePanelZone() == PanelZone.LEFT_DOCK && screen.isLeftSidebarCollapsed()) {
                    screen.toggleLeftDock();
                } else if (screen.getActivePanelZone() == PanelZone.RIGHT_DOCK && screen.isRightSidebarCollapsed()) {
                    screen.toggleRightDock();
                }
                return true;
            }

            var root = screen.getRootComponent();
            var focus = root != null ? root.focusHandler() : null;
            var focused = focus != null ? focus.focused() : null;

            if (focused != null && (keyCode == GLFW.GLFW_KEY_ENTER || keyCode == GLFW.GLFW_KEY_KP_ENTER || keyCode == GLFW.GLFW_KEY_SPACE)) {
                if (dev.buildpali.gui.platform.fabric.v1_21_1.client.focus.ChildFocusNavigator.executeFocusedAction(focused)) {
                    return true;
                }
            }

            if (screen.getActivePanelZone() == PanelZone.HEADER_BAR && focused == null &&
                (keyCode == GLFW.GLFW_KEY_ENTER || keyCode == GLFW.GLFW_KEY_KP_ENTER || keyCode == GLFW.GLFW_KEY_SPACE)) {
                screen.openCommandPalette();
                return true;
            }
        }

        if (keyCode == GLFW.GLFW_KEY_V && modifiers == 0) {
            if (!textInputFocused() && !inputFocused && !modalCoordinator.isAnyModalOpen()) {
                screen.openRadialMenuModal();
                return true;
            }
        }

        if (EditorCameraManager.isActive() && !inputFocused && !modalCoordinator.isAnyModalOpen()) {
            if (keyCode == GLFW.GLFW_KEY_T && (modifiers & GLFW.GLFW_MOD_CONTROL) == 0) { // T: Teleport player to camera
                EditorCameraManager.teleportPlayerToCamera(mc);
                return true;
            }
            if (keyCode == GLFW.GLFW_KEY_BACKSPACE || keyCode == GLFW.GLFW_KEY_HOME) { // Backspace or Home: Return camera to player
                EditorCameraManager.returnCameraToPlayer(mc);
                return true;
            }
        }

        if (mc != null && mc.options != null && !inputFocused && !modalCoordinator.isAnyModalOpen()) {
            if (mc.options.chatKey.matchesKey(keyCode, scanCode)) {
                screen.activateRightPanel(PanelType.AI);
                OmniChatManager.getInstance().requestFocus();
                return true;
            }
            if (mc.options.commandKey.matchesKey(keyCode, scanCode)) {
                screen.activateRightPanel(PanelType.AI);
                OmniChatManager.getInstance().setPrefilledText("/");
                return true;
            }
        }


        // ── 3D Viewport Gizmo Shortcuts (Blender-style G, E, X/Y/Z) ──
        if (!textInputFocused() && !inputFocused && !modalCoordinator.isAnyModalOpen()) {
            if (SelectionGrabHandler.isGrabbing()) {
                if (keyCode == GLFW.GLFW_KEY_ENTER || keyCode == GLFW.GLFW_KEY_KP_ENTER || keyCode == GLFW.GLFW_KEY_SPACE) {
                    SelectionGrabHandler.endGrab();
                    return true;
                }
                if (keyCode == GLFW.GLFW_KEY_X && (modifiers == 0 || (modifiers & GLFW.GLFW_MOD_SHIFT) != 0)) {
                    SelectionGrabHandler.setAxisConstraint(SelectionGrabHandler.Axis.X);
                    return true;
                }
                if (keyCode == GLFW.GLFW_KEY_Y && (modifiers == 0 || (modifiers & GLFW.GLFW_MOD_SHIFT) != 0)) {
                    SelectionGrabHandler.setAxisConstraint(SelectionGrabHandler.Axis.Y);
                    return true;
                }
                if (keyCode == GLFW.GLFW_KEY_Z && (modifiers == 0 || (modifiers & GLFW.GLFW_MOD_SHIFT) != 0)) {
                    SelectionGrabHandler.setAxisConstraint(SelectionGrabHandler.Axis.Z);
                    return true;
                }
            }

            boolean inViewportZone = (screen.getActivePanelZone() == PanelZone.VIEWPORT)
                    || ViewportRaycastManager.isCursorInViewport();

            if (inViewportZone) {
                if (keyCode == GLFW.GLFW_KEY_G && (modifiers == 0 || (modifiers & GLFW.GLFW_MOD_SHIFT) != 0)) {
                    if (SelectionGrabHandler.isGrabbing()) {
                        SelectionGrabHandler.endGrab();
                    } else {
                        SelectionGrabHandler.startGrabFromKeyboard(false);
                    }
                    return true;
                }
                if (keyCode == GLFW.GLFW_KEY_E && modifiers == 0) {
                    if (SelectionGrabHandler.isGrabbing()) {
                        SelectionGrabHandler.endGrab();
                    } else {
                        SelectionGrabHandler.startGrabFromKeyboard(true);
                    }
                    return true;
                }
                if (keyCode == GLFW.GLFW_KEY_X && modifiers == 0) {
                    SelectionGrabHandler.setAxisConstraint(SelectionGrabHandler.Axis.X);
                    return true;
                }
                if (keyCode == GLFW.GLFW_KEY_Y && modifiers == 0) {
                    SelectionGrabHandler.setAxisConstraint(SelectionGrabHandler.Axis.Y);
                    return true;
                }
                if (keyCode == GLFW.GLFW_KEY_Z && modifiers == 0) {
                    SelectionGrabHandler.setAxisConstraint(SelectionGrabHandler.Axis.Z);
                    return true;
                }
            }
        }

        // Editor keymap (undo/redo/rotate/flip/deselect). Not while typing: a focused text
        // box or the chat input gets its letters, and modals keep their own keys.
        if (!superResult && !inputFocused && !modalCoordinator.isAnyModalOpen() && !textInputFocused()) {
            String action = EditorKeyActions.match(keyCode, modifiers);
            if (action != null && EditorKeyActions.run(action)) {
                return true;
            }
        }

        GuiInputDispatcher inputDispatcher = inputDispatcherSupplier.get();
        return superResult || (inputDispatcher != null && inputDispatcher.handleKeyPress(keyCode, scanCode, modifiers));
    }

    /** A text field or text area inside the editor has keyboard focus. */
    public boolean textInputFocused() {
        var root = screen.getRootComponent();
        var focus = root != null ? root.focusHandler() : null;
        var focused = focus != null ? focus.focused() : null;
        return focused instanceof TextFieldWidget
            || focused instanceof EditBoxWidget;
    }

    public boolean handleCharTyped(char chr, int modifiers, boolean superResult) {
        GuiInputDispatcher inputDispatcher = inputDispatcherSupplier.get();
        return superResult || (inputDispatcher != null && inputDispatcher.handleCharType(chr, modifiers));
    }

    public boolean closeTransientModals() {
        if (dropdownManager.isOpen()) {
            dropdownManager.closeDropdown();
            return true;
        }
        boolean closed = modalCoordinator.closeTransientModals();
        if (closed) {
            screen.setActivePanelZone(PanelZone.VIEWPORT);
        }
        return closed;
    }
}
