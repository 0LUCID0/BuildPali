package dev.buildpali.gui.platform.fabric.v1_21_1.client.screen;

import dev.buildpali.gui.fabric.GuiEventHandler;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.focus.FocusManager;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.gizmo.EntityGizmoController;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.gizmo.SelectionGrabHandler;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.imgui.ImGuiWindowManager;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.imgui.panels.ImGuiWidgets;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.input.EditorKeyActions;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.palette.CommandAssist;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.palette.PaletteEntry;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.EditorSettingsState.CloseKeyMode;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.EditorState;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.tutorial.EditorTutorialManager;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.util.BuildPaliKeybindingManager;
import imgui.type.ImString;
import net.minecraft.client.MinecraftClient;
import org.lwjgl.glfw.GLFW;

import java.util.List;
import java.util.Locale;

/**
 * Dispatches editor keyboard shortcuts, escape priority chain, command-palette enter/tab completion, and dev reload.
 */
final class EditorKeyDispatcher {

    interface Host {
        boolean isTextInputActive();
        void close();
        boolean isScreenOpen(String screenId);
        boolean openScreen(String screenId);
        boolean closeOverlay(String screenId);
        boolean isDevEnvironment();
        void triggerDevReload();
        ImGuiWindowManager windowManager();
        FocusManager focusManager();
        MinecraftClient client();
        ImString paletteSearch();
        List<PaletteEntry> searchPalette(String query);
        void executePaletteEntry(PaletteEntry entry);
        void applyPaletteCompletion(String completedText);
    }

    private EditorKeyDispatcher() {}

    static boolean dispatch(int keyCode, int scanCode, int modifiers, Host host) {
        EditorState settings = EditorState.get();
        ImGuiWindowManager windowManager = host.windowManager();
        FocusManager focusManager = host.focusManager();

        if (keyCode != GLFW.GLFW_KEY_ESCAPE && !host.isTextInputActive()
                && ((settings.closeKeyMode == CloseKeyMode.OPEN && GuiEventHandler.matchesOpenKey(keyCode, scanCode))
                || (settings.closeKeyMode == CloseKeyMode.CUSTOM && keyCode == settings.customCloseKey))) {
            host.close();
            return true;
        }
        var keys = BuildPaliKeybindingManager.get();
        // Per GS-KEY-04 / GS-KEYMAP-14: palette (Ctrl+P), key sheet (F1), and zone focus cycling (F6/Shift+F6)
        // work even while a text input has focus.
        if (keys.matches("command_palette", keyCode, modifiers)) {
            if (windowManager.activePopup() == EditorScreenId.COMMAND_PALETTE) {
                windowManager.closePopup();
            } else {
                host.openScreen(EditorScreenId.COMMAND_PALETTE.id);
            }
            return true;
        }
        if (keys.matches("cheat_sheet", keyCode, modifiers)) {
            if (host.isScreenOpen(EditorScreenId.KEYBIND_SHEET.id)) host.closeOverlay(EditorScreenId.KEYBIND_SHEET.id);
            else host.openScreen(EditorScreenId.KEYBIND_SHEET.id);
            return true;
        }
        if (keys.matches("focus_next_zone", keyCode, modifiers)) {
            focusManager.cycleZone(true);
            return true;
        }
        if (keys.matches("focus_prev_zone", keyCode, modifiers)) {
            focusManager.cycleZone(false);
            return true;
        }
        if (keyCode == GLFW.GLFW_KEY_F9 && modifiers == 0 && host.isDevEnvironment()) {
            host.triggerDevReload();
            return true;
        }
        if (keyCode == GLFW.GLFW_KEY_ESCAPE) {
            if (EntityGizmoController.isGrabbing()) {
                EntityGizmoController.cancelGrab();
                return true;
            }
            if (SelectionGrabHandler.isGrabbing()) {
                SelectionGrabHandler.cancelGrab();
                return true;
            }
            if (ImGuiWidgets.cancelPatternEdit()) return true;
            if (windowManager.activePopup() == EditorScreenId.COMMAND_PALETTE) {
                windowManager.closePopup();
                return true;
            }
            if (host.isTextInputActive()) return true;
            if (windowManager.handleEscape()) return true;
            if (EditorTutorialManager.isOpen()) {
                EditorTutorialManager.close();
                return true;
            }
            EditorState st = EditorState.get();
            if (st.entityPlacing) {
                st.entityPlacing = false;
                return true;
            }
            if (EntityGizmoController.hasSelection()) {
                EntityGizmoController.deselect();
                return true;
            }
            if (st.entityWorkspace) {
                st.setEntityWorkspace(false);
                return true;
            }
            if (st.activeTool != null && !st.activeTool.isBlank()) {
                st.deactivateActiveTool();
                return true;
            }
            if (settings.closeKeyMode != CloseKeyMode.CUSTOM) host.close();
            return true;
        }
        if (windowManager.activePopup() == EditorScreenId.COMMAND_PALETTE) {
            ImString paletteSearch = host.paletteSearch();
            if (keyCode == GLFW.GLFW_KEY_ENTER || keyCode == GLFW.GLFW_KEY_KP_ENTER) {
                String q = paletteSearch.get();
                if (q.startsWith("/")) {
                    MainScreenCommandRouter.sendPaletteCommand(host.client(), q);
                    windowManager.closePopup();
                } else {
                    List<PaletteEntry> hits = host.searchPalette(q);
                    if (!hits.isEmpty()) {
                        host.executePaletteEntry(hits.get(0));
                    }
                }
                return true;
            }
            if (keyCode == GLFW.GLFW_KEY_TAB && paletteSearch.get().startsWith("/")) {
                CommandAssist.Hint h = CommandAssist.of(paletteSearch.get());
                if (h != null && !h.choices().isEmpty()) {
                    String raw = paletteSearch.get();
                    int sp = raw.lastIndexOf(' ');
                    String prefix = sp >= 0 ? raw.substring(sp + 1).toLowerCase(Locale.ROOT) : "";
                    String match = null;
                    for (String choice : h.choices().keySet()) {
                        if (prefix.isEmpty() || choice.toLowerCase(Locale.ROOT).startsWith(prefix)) {
                            match = choice;
                            break;
                        }
                    }
                    if (match == null) match = h.choices().keySet().iterator().next();
                    String base = sp >= 0 ? raw.substring(0, sp + 1) : "/";
                    host.applyPaletteCompletion(base + match + " ");
                    return true;
                }
            }
        }

        // Gate viewport shortcuts strictly on WantTextInput per GUI_SCREEN_SPEC §9.4.
        if (host.isTextInputActive()) {
            return false;
        }
        if (keyCode == GLFW.GLFW_KEY_DELETE
                && EntityGizmoController.hasSelection()) {
            EntityGizmoController.deleteSelected();
            return true;
        }
        if (focusManager.handleFocusShortcut(keyCode, modifiers)) {
            return true;
        }
        return EditorKeyActions.handle(keyCode, scanCode, modifiers);
    }
}
