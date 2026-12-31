package dev.buildpali.gui.platform.fabric.v1_21_1.client.imgui.panels;

import dev.buildpali.gui.fabric.GuiEventHandler;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.config.EditorConfigPersistenceManager;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.EditorSettingsState.CloseKeyMode;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.EditorState;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.tutorial.EditorTutorialManager;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.util.BuildPaliKeybindingManager;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.util.KeymapPresetManager;
import imgui.ImGui;
import imgui.flag.ImGuiCol;
import imgui.flag.ImGuiTableColumnFlags;
import imgui.flag.ImGuiTableFlags;
import imgui.flag.ImGuiStyleVar;
import imgui.type.ImString;
import net.minecraft.client.util.InputUtil;
import org.lwjgl.glfw.GLFW;

import java.util.Locale;

import static dev.buildpali.gui.platform.fabric.v1_21_1.client.imgui.panels.ImGuiWidgets.smallButton;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.imgui.panels.ImGuiWidgets.tr;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.imgui.panels.ImGuiWidgets.txt;

/**
 * Renders the keybind cheat sheet / editor table and handles interactive key rebind capture.
 */
final class ImGuiKeybindSheetPanel {

    private final ImString keybindSearch = new ImString("", 64);
    private String capturingKeyId = null;
    private int capturingKeySlot = 0;

    boolean isCapturingKeybind() {
        return capturingKeyId != null;
    }

    void cancelKeybindCapture() {
        capturingKeyId = null;
    }

    void searchKeybinds(String sought) {
        keybindSearch.set(sought);
    }

    /** Captures the next non-modifier keypress when rebinding a shortcut in Settings -> Keybinds. */
    boolean handleKeybindCapture(int keyCode, int modifiers) {
        if (capturingKeyId == null) return false;
        if ("editor_close".equals(capturingKeyId)) {
            capturingKeyId = null;
            if (keyCode != GLFW.GLFW_KEY_ESCAPE && keyCode != GLFW.GLFW_KEY_UNKNOWN) {
                EditorState.get().customCloseKey = keyCode;
                EditorState.get().closeKeyMode = CloseKeyMode.CUSTOM;
                EditorConfigPersistenceManager.autoSaveSettings();
            }
            return true;
        }
        if (keyCode == GLFW.GLFW_KEY_LEFT_CONTROL || keyCode == GLFW.GLFW_KEY_RIGHT_CONTROL
            || keyCode == GLFW.GLFW_KEY_LEFT_SHIFT || keyCode == GLFW.GLFW_KEY_RIGHT_SHIFT
            || keyCode == GLFW.GLFW_KEY_LEFT_ALT || keyCode == GLFW.GLFW_KEY_RIGHT_ALT
            || keyCode == GLFW.GLFW_KEY_LEFT_SUPER || keyCode == GLFW.GLFW_KEY_RIGHT_SUPER) {
            return true;
        }
        BuildPaliKeybindingManager km = BuildPaliKeybindingManager.get();
        if (keyCode == GLFW.GLFW_KEY_ESCAPE) {
            capturingKeyId = null;
            return true;
        }
        if (keyCode == GLFW.GLFW_KEY_BACKSPACE || keyCode == GLFW.GLFW_KEY_DELETE) {
            km.unbindSlot(capturingKeyId, capturingKeySlot);
            EditorConfigPersistenceManager.autoSaveSettings();
            capturingKeyId = null;
            return true;
        }
        boolean ctrl = (modifiers & GLFW.GLFW_MOD_CONTROL) != 0;
        boolean shift = (modifiers & GLFW.GLFW_MOD_SHIFT) != 0;
        boolean alt = (modifiers & GLFW.GLFW_MOD_ALT) != 0;
        km.rebindSlot(capturingKeyId, capturingKeySlot, ctrl, shift, alt, keyCode);
        EditorConfigPersistenceManager.autoSaveSettings();
        capturingKeyId = null;
        return true;
    }

    private static String keySection(String id) {
        if (id.startsWith("focus_")) return "panels";
        if (id.startsWith("tool_")) return "tools";
        return switch (id) {
            case "command_palette", "cheat_sheet" -> "editor";
            case "undo", "redo", "copy", "cut", "paste" -> "edit";
            case "camera_teleport", "camera_return", "precision_zoom", "pivot_focus" -> "camera";
            default -> "transform";
        };
    }

    void draw(boolean editable) {
        BuildPaliKeybindingManager km = BuildPaliKeybindingManager.get();
        if (!editable) {
            var settings = EditorState.get();
            String close = settings.closeKeyMode == CloseKeyMode.OPEN ? GuiEventHandler.getOpenGuiKeyName()
                : settings.closeKeyMode == CloseKeyMode.CUSTOM ? InputUtil.fromKeyCode(settings.customCloseKey, 0).getLocalizedText().getString() : "Esc";
            ImGui.textUnformatted(tr("gui.setup.open_close", GuiEventHandler.getOpenGuiKeyName(), close));
            if (smallButton(tr("gui.tutorial.open_btn") + "##kb_tut")) {
                EditorTutorialManager.openPartList();
            }
            ImGui.separator();
        }
        if (editable) {
            var settings = EditorState.get();
            ImGui.textUnformatted(tr("gui.setup.open_key", GuiEventHandler.getOpenGuiKeyName()));
            KeymapPresetManager.Preset scheme = KeymapPresetManager.Preset.of(settings.controlScheme);
            if (KeymapPresetManager.controlsModified(settings)) {
                ImGuiWidgets.note(tr("gui.setup.modified", tr(scheme.titleKey)));
            }
            String open = tr("gui.close.open") + " (" + GuiEventHandler.getOpenGuiKeyName() + ")";
            String current = settings.closeKeyMode == CloseKeyMode.OPEN ? open : "Esc";
            if (settings.closeKeyMode == CloseKeyMode.CUSTOM) {
                current = InputUtil.fromKeyCode(settings.customCloseKey, 0).getLocalizedText().getString();
            }
            if (ImGui.beginCombo(tr("gui.close.key"), current)) {
                if (ImGui.selectable("Esc")) {
                    settings.closeKeyMode = CloseKeyMode.ESCAPE;
                    capturingKeyId = null;
                    EditorConfigPersistenceManager.autoSaveSettings();
                }
                if (ImGui.selectable(open)) {
                    settings.closeKeyMode = CloseKeyMode.OPEN;
                    capturingKeyId = null;
                    EditorConfigPersistenceManager.autoSaveSettings();
                }
                if (ImGui.selectable(tr("gui.close.custom"))) capturingKeyId = "editor_close";
                ImGui.endCombo();
            }
            KeymapPresetManager.Preset[] presets = KeymapPresetManager.Preset.values();
            for (int i = 0; i < presets.length; i++) {
                KeymapPresetManager.Preset p = presets[i];
                if (i > 0) ImGui.sameLine(0, 4f);
                boolean active = p == scheme;
                if (active) ImGui.pushStyleColor(ImGuiCol.Button, ImGui.getColorU32(ImGuiCol.ButtonActive));
                if (smallButton(txt(p.getTitleText().getString()) + "##kb_pre_" + p.id)) {
                    capturingKeyId = null;
                    KeymapPresetManager.applyControls(settings, p);
                    EditorConfigPersistenceManager.autoSaveSettings();
                }
                if (active) ImGui.popStyleColor();
                if (ImGui.isItemHovered()) ImGuiWidgets.tooltip(tr(p.descKey) + "\n" + tr("gui.controls.replaces"), null);
            }
            ImGui.sameLine(0, 8f);
            if (smallButton(tr("gui.settings.keybinds.reset_all") + "##kb_reset_all")) {
                capturingKeyId = null;
                settings.closeKeyMode = CloseKeyMode.OPEN;
                settings.customCloseKey = -1;
                KeymapPresetManager.applyPreset(scheme);
                EditorConfigPersistenceManager.autoSaveSettings();
            }
            if (capturingKeyId != null) {
                ImGuiWidgets.colored(0.95f, 0.80f, 0.30f, 1.0f, tr("editor_close".equals(capturingKeyId) ? "gui.close.capture" : "gui.settings.keybinds.press_key"));
            }
            ImGui.separator();
        }

        ImGui.setNextItemWidth(Math.max(120f, ImGui.getContentRegionAvail().x));
        ImGui.inputTextWithHint("##kb_search", tr("gui.settings.keybinds.filter"), keybindSearch);
        String q = keybindSearch.get().toLowerCase(Locale.ROOT);
        ImGui.separator();
        int flags = ImGuiTableFlags.SizingFixedFit | ImGuiTableFlags.ScrollY | ImGuiTableFlags.NoSavedSettings;
        ImGui.pushStyleVar(ImGuiStyleVar.CellPadding, 4f, 1f);
        // as wide as the widest key: a button in a column that fits its content would fold into it instead
        float primary = 0f, secondary = 0f, reset = 1f;
        boolean stacked = false;   // both keys in one column, when beside them the action would be cut inside a word
        if (editable) {
            float padding = 2f * ImGui.getStyle().getFramePaddingX() + 2f, word = 0f;
            float capture = ImGui.calcTextSize(tr("gui.settings.keys.press_key")).x;
            primary = Math.max(capture, ImGui.calcTextSize(tr("gui.settings.keys.col.primary")).x);
            secondary = Math.max(capture, ImGui.calcTextSize(tr("gui.settings.keys.col.secondary")).x);
            for (var binding : km.getKeybindings().values()) {
                primary = Math.max(primary, ImGui.calcTextSize(binding.getPrimaryDisplay()).x);
                secondary = Math.max(secondary, ImGui.calcTextSize(binding.getSecondaryDisplay()).x);
                for (String part : txt(binding.getName()).split(" ")) word = Math.max(word, ImGui.calcTextSize(part).x);
                if (km.isModified(binding)) reset = ImGui.calcTextSize(tr("gui.common.reset")).x + padding;
            }
            primary += padding;
            secondary += padding;
            float gaps = 8f * 4 + ImGui.getStyle().getScrollbarSize();   // four columns' cell padding
            stacked = ImGui.getContentRegionAvail().x - primary - secondary - reset - gaps < word;
            if (stacked) primary = Math.max(primary + 4f + ImGui.calcTextSize("+").x + padding, secondary);
        }
        if (ImGui.beginTable(stacked ? "##keybindings_stacked" : "##keybindings", stacked ? 3 : editable ? 4 : 2, flags)) {
            ImGui.tableSetupScrollFreeze(0, 1);
            ImGui.tableSetupColumn(txt(tr("gui.settings.keys.col.action")), ImGuiTableColumnFlags.WidthStretch);
            if (editable) {
                ImGui.tableSetupColumn(txt(tr(stacked ? "gui.settings.keys.col.keys" : "gui.settings.keys.col.primary")),
                    ImGuiTableColumnFlags.WidthFixed, primary);
                if (!stacked) ImGui.tableSetupColumn(txt(tr("gui.settings.keys.col.secondary")), ImGuiTableColumnFlags.WidthFixed, secondary);
                ImGui.tableSetupColumn("##reset", ImGuiTableColumnFlags.WidthFixed, reset);
            } else {
                ImGui.tableSetupColumn(txt(tr("gui.settings.keys.col.keys")));
            }
            ImGui.tableHeadersRow();
            boolean compactSlots = !editable && q.isEmpty();
            for (int slot = 1; compactSlots && slot <= 5; slot++)
                compactSlots = !km.isModified(km.getEntry("tool_preset_" + slot));
            for (String section : new String[]{"editor", "edit", "transform", "camera", "tools", "panels"}) {
                boolean sectionStarted = false;
                for (var entry : km.getKeybindings().entrySet()) {
                    String keyName = entry.getKey();
                    if (!keySection(keyName).equals(section)) continue;
                    boolean slots = compactSlots && keyName.startsWith("tool_preset_");
                    if (slots && !keyName.equals("tool_preset_1")) continue;
                    var b = entry.getValue();
                    String label = slots ? tr("gui.setup.slots") : b.getName();
                    String pDisp = slots ? "Alt+1-5" : b.getPrimaryDisplay();
                    String sDisp = b.getSecondaryDisplay();
                    String chord = BuildPaliKeybindingManager.KeyChord.formatPairDisplay(b.primaryChord(), b.secondaryChord());
                    if (!q.isEmpty()
                        && !keyName.toLowerCase(Locale.ROOT).contains(q)
                        && !tr("gui.keysection." + section).toLowerCase(Locale.ROOT).contains(q)
                        && !label.toLowerCase(Locale.ROOT).contains(q)
                        && !chord.toLowerCase(Locale.ROOT).contains(q)) {
                        continue;
                    }
                    if (!sectionStarted) {
                        ImGui.tableNextRow();
                        ImGui.tableNextColumn();
                        ImGuiWidgets.note(tr("gui.keysection." + section));
                        sectionStarted = true;
                    }
                    ImGui.tableNextRow();
                    ImGui.tableNextColumn();
                    ImGui.pushTextWrapPos(0f);
                    ImGui.textUnformatted(txt(label));
                    ImGui.popTextWrapPos();
                    if (ImGui.isItemHovered()) ImGuiWidgets.tooltip(b.scope.getDisplay(), null);
                    if (km.hasConflict(b)) {
                        ImGui.sameLine(0, 4f);
                        ImGuiWidgets.colored(0.95f, 0.45f, 0.40f, 1.0f, txt("!"));
                        if (ImGui.isItemHovered()) {
                            ImGuiWidgets.tooltip(tr("gui.settings.keybinds.conflict"), null);
                        }
                    }
                    ImGui.tableNextColumn();
                    if (!editable) {
                        // both on one line that sets the column's width: a wrapped chord cannot be read at a glance
                        boolean first = !"NONE".equals(pDisp), second = !"NONE".equals(sDisp);
                        String keys = first && second ? pDisp + "  /  " + sDisp : first ? pDisp : second ? sDisp : "-";
                        ImGui.pushStyleColor(ImGuiCol.Text, ImGui.getColorU32(ImGuiCol.TextDisabled));
                        ImGui.textUnformatted(txt(keys));
                        ImGui.popStyleColor();
                    } else {
                        boolean cap0 = keyName.equals(capturingKeyId) && capturingKeySlot == 0;
                        if (cap0) ImGui.pushStyleColor(ImGuiCol.Button, ImGui.getColorU32(ImGuiCol.ButtonActive));
                        String b0Txt = cap0 ? tr("gui.settings.keys.press_key") : ("NONE".equals(pDisp) ? "-" : pDisp);
                        if (smallButton(txt(b0Txt) + "##kb0_" + keyName)) {
                            capturingKeyId = keyName;
                            capturingKeySlot = 0;
                        }
                        if (cap0) ImGui.popStyleColor();

                        if (!stacked) ImGui.tableNextColumn();
                        else if ("NONE".equals(sDisp)) ImGui.sameLine(0, 4f);
                        boolean cap1 = keyName.equals(capturingKeyId) && capturingKeySlot == 1;
                        if (cap1) ImGui.pushStyleColor(ImGuiCol.Button, ImGui.getColorU32(ImGuiCol.ButtonActive));
                        String b1Txt = cap1 ? tr("gui.settings.keys.press_key") : ("NONE".equals(sDisp) ? "+" : sDisp);
                        if (smallButton(txt(b1Txt) + "##kb1_" + keyName)) {
                            capturingKeyId = keyName;
                            capturingKeySlot = 1;
                        }
                        if (cap1) ImGui.popStyleColor();

                        if (km.isModified(b)) {
                            ImGui.tableNextColumn();
                            if (smallButton(tr("gui.common.reset") + "##kbr_" + keyName)) {
                                capturingKeyId = null;
                                km.resetEntry(keyName);
                                EditorConfigPersistenceManager.autoSaveSettings();
                            }
                        }
                    }
                }
            }
            ImGui.endTable();
        }
        ImGui.popStyleVar();
    }
}
