package dev.buildpali.gui.platform.fabric.v1_21_1.client.screen;

import dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.activity.BuildPaliActivitySidebar;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.command.BuildPaliCommandDropdownManager;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.dock.DockSplitterHandler;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.dock.PanelZone;

import dev.buildpali.gui.platform.fabric.v1_21_1.client.gizmo.SelectionGrabHandler;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.input.EditorKeyActions;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.input.GuiInputDispatcher;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.tab.TabManager;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.view.AiChatView;
import net.minecraft.client.gui.widget.EditBoxWidget;
import net.minecraft.client.gui.widget.TextFieldWidget;
import org.lwjgl.glfw.GLFW;

import java.util.function.Supplier;
import io.wispforest.owo.ui.core.Component;

/**
 * 메인 화면 입력 이벤트 코디네이터.
 * 단일 책임 원칙(SRP)에 따라 BaseOwoScreen의 입력 이벤트(마우스, 키보드)를
 * 전용 서브시스템(MouseHandler, GizmoKeyHandler, GlobalKeyHandler, GuiInputDispatcher)으로 분기 및 라우팅합니다.
 */
public final class MainScreenInputCoordinator {

    private final BuildPaliOwoMainScreen screen;
    private final BuildPaliModalCoordinator modalCoordinator;
    private final BuildPaliCommandDropdownManager dropdownManager;
    private final Supplier<GuiInputDispatcher> inputDispatcherSupplier;

    private final MainScreenMouseHandler mouseHandler;
    private final MainScreenGizmoKeyHandler gizmoKeyHandler;
    private final MainScreenGlobalKeyHandler globalKeyHandler;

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
        this.dropdownManager = dropdownManager;
        this.inputDispatcherSupplier = inputDispatcherSupplier;

        this.mouseHandler = new MainScreenMouseHandler(
                screen, modalCoordinator, splitterHandler, dropdownManager,
                sidebarSupplier, inputDispatcherSupplier, tabManagersSupplier
        );
        this.gizmoKeyHandler = new MainScreenGizmoKeyHandler(screen, modalCoordinator, this);
        this.globalKeyHandler = new MainScreenGlobalKeyHandler(
                screen, modalCoordinator, dropdownManager, headerBarSupplier, this
        );
    }

    public boolean handleMouseClickedPreSuper(double mouseX, double mouseY, int button, int screenWidth) {
        return mouseHandler.handleMouseClickedPreSuper(mouseX, mouseY, button, screenWidth);
    }

    public boolean handleMouseClicked(double mouseX, double mouseY, int button, int screenWidth, boolean superResult) {
        return mouseHandler.handleMouseClicked(mouseX, mouseY, button, screenWidth, superResult);
    }

    public boolean handleMouseDraggedPreSuper(double mouseX, double mouseY, int button, int screenWidth) {
        return mouseHandler.handleMouseDraggedPreSuper(mouseX, mouseY, button, screenWidth);
    }

    public boolean handleMouseDragged(double mouseX, double mouseY, int button, double dx, double dy, int screenWidth, boolean superResult) {
        return mouseHandler.handleMouseDragged(mouseX, mouseY, button, dx, dy, screenWidth, superResult);
    }

    public boolean handleMouseReleasedPreSuper(int button) {
        return mouseHandler.handleMouseReleasedPreSuper(button);
    }

    public boolean handleMouseReleased(double mouseX, double mouseY, int button, boolean superResult) {
        return mouseHandler.handleMouseReleased(mouseX, mouseY, button, superResult);
    }

    public boolean handleMouseScrolledPreSuper(double mx, double my, double h, double v) {
        return mouseHandler.handleMouseScrolledPreSuper(mx, my, h, v);
    }

    public boolean handleMouseScrolled(double mx, double my, double h, double v, boolean superResult) {
        return mouseHandler.handleMouseScrolled(mx, my, h, v, superResult);
    }

    public boolean handleKeyPressed(int keyCode, int scanCode, int modifiers, boolean superResult) {
        if (keyCode == GLFW.GLFW_KEY_ESCAPE) {
            if (SelectionGrabHandler.isGrabbing()) {
                SelectionGrabHandler.cancelGrab();
                return true;
            }
            if (handleInteractiveEscape()) return true;
        }

        if (globalKeyHandler.handleGlobalKey(keyCode, scanCode, modifiers, superResult)) {
            return true;
        }

        if (gizmoKeyHandler.handleGizmoShortcut(keyCode, modifiers)) {
            return true;
        }

        // Editor keymap (undo/redo/rotate/flip/deselect)
        boolean inputFocused = AiChatView.isChatInputFocused();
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
        if (!(focused instanceof TextFieldWidget || focused instanceof EditBoxWidget)) return false;
        // a box that was rebuilt away is no longer on the screen: it doesn't hold the keyboard
        for (Component c = (Component) (Object) focused; c != null; c = c.parent()) {
            if (c == root) return true;
        }
        focus.focus(null, Component.FocusSource.MOUSE_CLICK);
        return false;
    }

    public boolean handleCharTyped(char chr, int modifiers, boolean superResult) {
        GuiInputDispatcher inputDispatcher = inputDispatcherSupplier.get();
        return superResult || (inputDispatcher != null && inputDispatcher.handleCharType(chr, modifiers));
    }

    public boolean handleInteractiveEscape() {
        if (dropdownManager.isOpen()) {
            dropdownManager.closeDropdown();
            return true;
        }
        boolean closed = modalCoordinator.handleEscape(screen.getRootComponent());
        if (closed && !modalCoordinator.isAnyModalOpen()) {
            screen.setActivePanelZone(PanelZone.VIEWPORT);
        }
        return closed;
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
