package dev.buildpali.gui.platform.fabric.v1_21_1.client.imgui.panels;

import com.mojang.brigadier.arguments.StringArgumentType;
import dev.buildpali.core.logic.command.macro.MacroStep;
import dev.buildpali.gui.integration.GuiEditorPackets;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.imgui.ImGuiFit;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.GuiIconResources;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.MacroListStore;
import imgui.ImGui;
import imgui.flag.ImGuiCond;
import imgui.type.ImBoolean;
import imgui.type.ImString;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static dev.buildpali.gui.platform.fabric.v1_21_1.client.imgui.panels.ImGuiWidgets.sameLineIfFits;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.imgui.panels.ImGuiWidgets.smallButton;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.imgui.panels.ImGuiWidgets.tr;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.imgui.panels.ImGuiWidgets.txt;

/**
 * The window for the player's macros: record, play, and change the steps, dragging one to another place. Every change is
 * the {@code /bp custom macro} command for it, so the window shows what the server saved.
 */
public final class MacroWindow {

    private static final String STEP_PAYLOAD = "BP_MACRO_STEP";
    private static final float LIST_HEIGHT = 170f;

    /** The middle of each step's text as drawn last, for tests. */
    private static final Map<Integer, float[]> ROWS = new HashMap<>();

    private final ImString newName = new ImString("", 48);
    private final ImString command = new ImString("", 4000);
    private static String asked;
    private String shown;
    /** The step whose command is in the box, from 0; -1: the box adds one. */
    private int picked = -1;

    /** The middle of step {@code index} (from 0) as drawn last; null when it was not drawn. */
    public static float[] stepAt(int index) {
        return ROWS.get(index);
    }

    /** Shows {@code macro} the next time the window is drawn. */
    public static void open(String macro) {
        asked = macro;
    }

    private void show(String macro) {
        shown = macro;
        pick(-1, List.of());
    }

    private static void send(String line) {
        GuiEditorPackets.bpCommand("custom macro " + line);
    }

    private static String quoted(String name) {
        return StringArgumentType.escapeIfRequired(name);
    }

    void draw() {
        String recording = MacroListStore.recording();
        List<MacroListStore.Macro> macros = MacroListStore.macros();
        if (asked != null && macros.stream().anyMatch(m -> m.name().equals(asked))) {
            show(asked);
            asked = null;
        }
        if (macros.stream().noneMatch(m -> m.name().equals(shown))) show(macros.isEmpty() ? null : macros.get(0).name());

        for (int i = 0; i < macros.size(); i++) {
            MacroListStore.Macro m = macros.get(i);
            String label = txt(m.name());
            if (i > 0) sameLineIfFits(ImGui.calcTextSize(label).x + 16f, 4f);
            if (ImGuiWidgets.pill(m.name(), "##macro_" + i, m.name().equals(shown))) show(m.name());
            if (!m.own() && ImGui.isItemHovered()) ImGuiWidgets.tooltip(m.name(), tr("gui.macro.shared_tip"));
        }

        if (recording == null) {
            ImGui.setNextItemWidth(140f);
            ImGui.inputTextWithHint("##macro_name", tr("gui.macro.name_hint"), newName);
            ImGui.sameLine(0, 4f);
            if (ImGuiWidgets.actionTile("##macro_rec", GuiIconResources.icon16("record"), tr("gui.macro.record"), null, false)) {
                send("record " + quoted(nameFor(macros)));
                newName.set("");
            }
        } else {
            ImGuiWidgets.note(tr("gui.macro.recording", recording, MacroListStore.steps("").size()));
            if (ImGuiWidgets.actionTile("##macro_stop", GuiIconResources.icon16("stop"), tr("gui.macro.stop"), null, true)) {
                send("stop");
                open(recording);
            }
            ImGui.sameLine(0, 4f);
            if (smallButton(tr("gui.macro.cancel") + "##macro_cancel")) send("cancel");
        }
        ImGui.separator();
        if (recording != null) drawRecorded(MacroListStore.steps(""));
        else if (shown == null) ImGuiWidgets.note(tr("gui.macro.none"));
        else drawSteps(shown, MacroListStore.steps(shown), macros.stream().anyMatch(m -> m.own() && m.name().equals(shown)));
    }

    /** The name typed, or the first free number. */
    private String nameFor(List<MacroListStore.Macro> macros) {
        String typed = newName.get().trim();
        if (!typed.isEmpty()) return typed;
        for (int n = 1; ; n++) {
            String name = "macro" + n;
            if (macros.stream().noneMatch(m -> m.name().equals(name))) return name;
        }
    }

    private static void drawRecorded(List<MacroStep> steps) {
        if (steps.isEmpty()) {
            ImGuiWidgets.note(tr("gui.macro.recording_empty"));
            return;
        }
        if (ImGui.beginChild("##macro_recorded", 0f, LIST_HEIGHT, true)) {
            for (int i = 0; i < steps.size(); i++) ImGui.textUnformatted(txt((i + 1) + ". " + steps.get(i).command()));
        }
        ImGuiFit.endChild();
    }

    private void drawSteps(String macro, List<MacroStep> steps, boolean own) {
        if (picked >= steps.size()) pick(-1, steps);
        if (!steps.isEmpty()) {
            if (ImGuiWidgets.actionTile("##macro_play", GuiIconResources.icon16("play"), tr("gui.macro.play"), null, false)) {
                send("play " + quoted(macro));
            }
            ImGui.sameLine(0, 4f);
            if (smallButton(tr("gui.macro.play_step", Math.max(picked, 0) + 1) + "##macro_step")) {
                int step = Math.max(picked, 0);
                send("play " + quoted(macro) + " " + (step + 1));
                pick((step + 1) % steps.size(), steps);
            }
            ImGui.sameLine(0, 4f);
        }
        if (own && ImGuiWidgets.iconButtonSized("##macro_delete", GuiIconResources.icon16("trash"), 14f, tr("gui.macro.delete"), macro, false)) {
            send("delete " + quoted(macro));
        }

        ROWS.clear();
        if (steps.isEmpty()) {
            ImGuiWidgets.note(tr("gui.macro.empty"));
        } else {
            if (ImGui.beginChild("##macro_steps", 0f, LIST_HEIGHT, true)) {
                for (int i = 0; i < steps.size(); i++) drawStep(macro, steps, i);
            }
            ImGuiFit.endChild();
        }

        ImGui.setNextItemWidth(Math.max(140f, ImGui.getContentRegionAvail().x - 120f));
        ImGui.inputTextWithHint("##macro_command", tr("gui.macro.command_hint"), command);
        String line = command.get().trim();
        ImGui.sameLine(0, 4f);
        if (smallButton(tr(picked < 0 ? "gui.macro.add" : "gui.macro.change") + "##macro_put") && !line.isEmpty()) {
            send(picked < 0 ? "step add " + quoted(macro) + " " + line : "step set " + quoted(macro) + " " + (picked + 1) + " " + line);
            pick(-1, steps);
        }
    }

    private void drawStep(String macro, List<MacroStep> steps, int i) {
        MacroStep step = steps.get(i);
        String called = quoted(macro) + " " + (i + 1);
        ImBoolean on = new ImBoolean(step.enabled());
        if (ImGuiWidgets.checkbox("##macro_on_" + i, on)) send("step " + (on.get() ? "on " : "off ") + called);
        ImGui.sameLine(0, 4f);
        float width = ImGui.getContentRegionAvail().x - 28f;
        String text = txt((i + 1) + ". " + step.command());
        if (ImGui.selectable(text + "##macro_row_" + i, picked == i, 0, width, 0f)) pick(picked == i ? -1 : i, steps);
        ROWS.put(i, new float[]{ImGui.getItemRectMinX() + width / 2, (ImGui.getItemRectMinY() + ImGui.getItemRectMaxY()) / 2});
        if (ImGui.beginDragDropSource()) {
            ImGui.setDragDropPayload(STEP_PAYLOAD, Integer.valueOf(i), ImGuiCond.Once);
            ImGui.textUnformatted(text);
            ImGui.endDragDropSource();
        } else if (ImGui.isItemHovered()) {
            ImGuiWidgets.tooltip(step.command(), tr("gui.macro.step_tip"));
        }
        if (ImGui.beginDragDropTarget()) {
            Integer from = ImGui.acceptDragDropPayload(STEP_PAYLOAD, Integer.class);
            if (from != null && from != i) {
                send("step move " + quoted(macro) + " " + (from + 1) + " " + (i + 1));
                pick(-1, steps);
            }
            ImGui.endDragDropTarget();
        }
        ImGui.sameLine(0, 4f);
        if (ImGuiWidgets.iconButtonSized("##macro_drop_" + i, GuiIconResources.icon16("trash"), 12f, tr("gui.macro.step_delete"), null, false)) {
            send("step delete " + called);
            pick(-1, steps);
        }
    }

    private void pick(int step, List<MacroStep> steps) {
        picked = step;
        command.set(step < 0 || step >= steps.size() ? "" : steps.get(step).command());
    }
}
