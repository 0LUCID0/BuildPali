package dev.buildpali.gui.platform.fabric.v1_21_1.client.screen;

import dev.buildpali.gui.fabric.GuiEventHandler;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.command.BuildPaliCommandDropdownManager;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.dock.PanelZone;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.util.BuildPaliKeybindingManager;

import dev.buildpali.gui.platform.fabric.v1_21_1.client.camera.EditorCameraManager;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.chat.OmniChatManager;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.focus.ChildFocusNavigator;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.focus.FocusManager;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.panel.DockablePanel.PanelType;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.settings.KeybindingsSettingsPanel;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.view.AiChatView;
import io.wispforest.owo.ui.component.TextBoxComponent;
import net.minecraft.client.MinecraftClient;
import org.lwjgl.glfw.GLFW;

import java.util.function.Supplier;

/**
 * Handles global shortcuts (camera, radial menu, modals, chat keys, and focus navigation).
 */
public class MainScreenGlobalKeyHandler {

    private final BuildPaliOwoMainScreen screen;
    private final BuildPaliModalCoordinator modalCoordinator;
    private final BuildPaliCommandDropdownManager dropdownManager;
    private final Supplier<BuildPaliHeaderBar> headerBarSupplier;
    private final MainScreenInputCoordinator coordinator;

    public MainScreenGlobalKeyHandler(BuildPaliOwoMainScreen screen,
                                      BuildPaliModalCoordinator modalCoordinator,
                                      BuildPaliCommandDropdownManager dropdownManager,
                                      Supplier<BuildPaliHeaderBar> headerBarSupplier,
                                      MainScreenInputCoordinator coordinator) {
        this.screen = screen;
        this.modalCoordinator = modalCoordinator;
        this.dropdownManager = dropdownManager;
        this.headerBarSupplier = headerBarSupplier;
        this.coordinator = coordinator;
    }

    public boolean handleGlobalKey(int keyCode, int scanCode, int modifiers) {
        return handleGlobalKey(keyCode, scanCode, modifiers, false);
    }

    public boolean handleGlobalKey(int keyCode, int scanCode, int modifiers, boolean superResult) {
        if (GuiEventHandler.matchesEditorCameraKey(keyCode, scanCode)) {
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

        // the palette's own keys (picking a row, taking a completion, running, closing) come before the screen's
        if (modalCoordinator.isCommandPaletteOpen() && modalCoordinator.commandPaletteKey(keyCode)) {
            return true;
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

        if (BuildPaliKeybindingManager.get().matches("command_palette", keyCode, modifiers)
                || (keyCode == GLFW.GLFW_KEY_K && (modifiers & GLFW.GLFW_MOD_CONTROL) != 0)) {
            if (modalCoordinator.isCommandPaletteOpen()) {
                modalCoordinator.closeCommandPaletteModal();
            } else {
                screen.modals().openCommandPalette();
            }
            return true;
        }

        if (BuildPaliKeybindingManager.get().matches("cheat_sheet", keyCode, modifiers)
                || (keyCode == GLFW.GLFW_KEY_SLASH && (modifiers & GLFW.GLFW_MOD_SHIFT) != 0)) {
            if (!coordinator.textInputFocused() && !AiChatView.isChatInputFocused()) {
                if (modalCoordinator.dialogs().isKeybindCheatSheetModalOpen()) {
                    modalCoordinator.dialogs().closeKeybindCheatSheetModal();
                } else {
                    screen.modals().openKeybindCheatSheetModal();
                }
                return true;
            }
        }

        boolean inputFocused = AiChatView.isChatInputFocused();
        if (!inputFocused) {
            if (modalCoordinator.isAnyModalOpen()) {
                if (keyCode == GLFW.GLFW_KEY_TAB) {
                    var overlay = modalCoordinator.getActiveModalOverlay();
                    if (overlay != null) {
                        boolean shift = (modifiers & GLFW.GLFW_MOD_SHIFT) != 0;
                        if (ChildFocusNavigator.cycleChildFocus(overlay, !shift)) {
                            return true;
                        }
                    }
                    return true;
                }
                if (!superResult && (keyCode == GLFW.GLFW_KEY_ENTER || keyCode == GLFW.GLFW_KEY_KP_ENTER || keyCode == GLFW.GLFW_KEY_SPACE)) {
                    var root = screen.getRootComponent();
                    var focus = root != null ? root.focusHandler() : null;
                    var focused = focus != null ? focus.focused() : null;
                    if (focused != null && !(focused instanceof TextBoxComponent)) {
                        if (ChildFocusNavigator.executeFocusedAction(focused)) {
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

        if (!coordinator.textInputFocused() && !inputFocused && !modalCoordinator.isAnyModalOpen()) {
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

            if (!superResult && focused != null && (keyCode == GLFW.GLFW_KEY_ENTER || keyCode == GLFW.GLFW_KEY_KP_ENTER || keyCode == GLFW.GLFW_KEY_SPACE)) {
                if (ChildFocusNavigator.executeFocusedAction(focused)) {
                    return true;
                }
            }

            if (screen.getActivePanelZone() == PanelZone.HEADER_BAR && focused == null &&
                (keyCode == GLFW.GLFW_KEY_ENTER || keyCode == GLFW.GLFW_KEY_KP_ENTER || keyCode == GLFW.GLFW_KEY_SPACE)) {
                screen.modals().openCommandPalette();
                return true;
            }
        }

        MinecraftClient mc = MinecraftClient.getInstance();
        if (EditorCameraManager.isActive() && !inputFocused && !modalCoordinator.isAnyModalOpen()) {
            if (BuildPaliKeybindingManager.get().matches("camera_teleport", keyCode, modifiers)) {
                EditorCameraManager.teleportPlayerToCamera(mc);
                return true;
            }
            if (BuildPaliKeybindingManager.get().matches("camera_return", keyCode, modifiers)
                    || keyCode == GLFW.GLFW_KEY_HOME) {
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

        return false;
    }
}
