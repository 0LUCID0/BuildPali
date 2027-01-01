package dev.buildpali.gui.platform.fabric.v1_21_1.client.imgui.panels;

import dev.buildpali.gui.platform.fabric.v1_21_1.client.config.EditorConfigPersistenceManager;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.imgui.ImGuiThemeBridge;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.GuiIconResources;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.ui.EditorStyle;
import imgui.ImDrawList;
import imgui.ImGui;
import imgui.ImVec2;
import imgui.type.ImFloat;
import imgui.type.ImInt;
import imgui.type.ImString;

import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.function.Consumer;
import java.util.function.DoubleConsumer;
import java.util.function.IntConsumer;
import java.util.function.UnaryOperator;

import static dev.buildpali.gui.platform.fabric.v1_21_1.client.imgui.panels.ImGuiWidgets.tr;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.imgui.panels.ImGuiWidgets.txt;

/**
 * One row per setting: its name and help at the left, its control at the right, a mark and a way back when it was changed.
 * Rows the search or "changed only" leaves out are not drawn, nor is a heading without rows. A change is saved at once.
 */
final class SettingRows {

    /** A button of a row that does something instead of holding a value. */
    record Act(String label, Runnable run) {}

    private static final float EDGE = 8f, GAP = 4f, CONTROL_H = 20f, RESET = 18f, LEAST_TEXT = 120f;
    private static final float SLIDER_W = 112f, BOX_W = 54f, FIELD_W = 170f;

    private final Map<String, ImString> typed = new HashMap<>();
    private String query = "";
    private boolean changedOnly;
    private String page = "", heading = "";
    private boolean headed;
    private int shown;

    void begin(String search, boolean onlyChanged) {
        query = search.trim().toLowerCase(Locale.ROOT);
        changedOnly = onlyChanged;
        shown = 0;
        page = "";
    }

    boolean filtering() {
        return changedOnly || !query.isEmpty();
    }

    int shown() {
        return shown;
    }

    /** The page the next rows are from; its name stands in the headings while several pages are searched at once. */
    void page(String name) {
        page = name;
        group("");
    }

    void group(String title) {
        heading = title;
        headed = title.isEmpty() && !filtering();
    }

    void toggle(String id, String name, String help, boolean value, boolean standard, Consumer<Boolean> set) {
        Runnable flip = () -> change(() -> set.accept(!value));
        row(id, name, help, value != standard, () -> set.accept(standard), ImGuiWidgets.SWITCH_W, flip, () -> {
            ImVec2 p = ImGui.getCursorScreenPos();
            if (ImGui.invisibleButton("##sw_" + id, ImGuiWidgets.SWITCH_W, CONTROL_H)) flip.run();
            ImGuiWidgets.drawSwitch(ImGui.getWindowDrawList(), p.x, p.y + (CONTROL_H - ImGuiWidgets.SWITCH_H) * 0.5f, value);
        });
    }

    void number(String id, String name, String help, int value, int standard, int min, int max, IntConsumer set) {
        row(id, name, help, value != standard, () -> set.accept(standard), SLIDER_W + GAP + BOX_W, null, () -> {
            ImInt v = new ImInt(value);
            centreFrame();
            ImGui.setNextItemWidth(SLIDER_W);
            boolean changed = SliderRest.sliderInt("##sl_" + id, v.getData(), min, max, standard);
            ImGui.sameLine(0, GAP);
            changed |= ImGuiNumberInputs.editableIntBox("set_" + id, v, min, max, BOX_W);
            if (changed) change(() -> set.accept(v.get()));
        });
    }

    /** A number too wide-ranging for a slider: typed only. */
    void typedNumber(String id, String name, String help, int value, int standard, int min, int max, IntConsumer set) {
        row(id, name, help, value != standard, () -> set.accept(standard), BOX_W + 20f, null, () -> {
            ImInt v = new ImInt(value);
            centreFrame();
            if (ImGuiNumberInputs.editableIntBox("set_" + id, v, min, max, BOX_W + 20f)) change(() -> set.accept(v.get()));
        });
    }

    void decimal(String id, String name, String help, double value, double standard, float min, float max, String format,
                 DoubleConsumer set) {
        row(id, name, help, Math.abs(value - standard) > 1e-4, () -> set.accept(standard), SLIDER_W + GAP + BOX_W, null, () -> {
            ImFloat v = new ImFloat((float) value);
            centreFrame();
            ImGui.setNextItemWidth(SLIDER_W);
            boolean changed = SliderRest.sliderFloat("##sl_" + id, v.getData(), min, max, standard);
            ImGui.sameLine(0, GAP);
            changed |= ImGuiNumberInputs.editableFloatBox("set_" + id, v, min, max, format, BOX_W);
            if (changed) change(() -> set.accept(v.get()));
        });
    }

    /** A few values, all in sight. */
    void choice(String id, String name, String help, String[] values, String value, String standard,
                UnaryOperator<String> label, Consumer<String> set) {
        float w = GAP * (values.length - 1);
        for (String v : values) w += ImGui.calcTextSize(label.apply(v)).x + 2f * ImGui.getStyle().getFramePaddingX();
        row(id, name, help, !value.equals(standard), () -> set.accept(standard), w, null, () -> {
            centre(ImGui.getTextLineHeight());
            String picked = ImGuiWidgets.choice("set_" + id, values, value, label);
            if (picked != null) change(() -> set.accept(picked));
        });
    }

    /** More values than fit side by side. */
    void list(String id, String name, String help, String[] values, String value, String standard,
              UnaryOperator<String> label, Consumer<String> set) {
        row(id, name, help, !value.equals(standard), () -> set.accept(standard), FIELD_W, null, () -> {
            centreFrame();
            ImGui.setNextItemWidth(FIELD_W);
            if (!ImGui.beginCombo("##cb_" + id, label.apply(value))) return;
            for (String v : values) {
                if (ImGui.selectable(label.apply(v) + "##" + v, v.equals(value))) change(() -> set.accept(v));
            }
            ImGui.endCombo();
        });
    }

    void text(String id, String name, String help, String value, String standard, Consumer<String> set) {
        String now = value == null ? "" : value;
        row(id, name, help, !now.equals(standard), () -> set.accept(standard), FIELD_W, null, () -> {
            ImString buffer = typed.computeIfAbsent(id, k -> new ImString("", 256));
            if (!buffer.get().equals(now)) buffer.set(now);
            centreFrame();
            ImGui.setNextItemWidth(FIELD_W);
            if (ImGui.inputText("##tx_" + id, buffer)) change(() -> set.accept(buffer.get()));
        });
    }

    void color(String id, String name, int argb, int standard, IntConsumer set, Runnable reset) {
        row(id, name, null, ((argb ^ standard) & 0xFFFFFF) != 0, reset, CONTROL_H, null, () -> {
            float[] rgba = ImGuiWidgets.argbFloats(argb);
            centreFrame();
            int flags = imgui.flag.ImGuiColorEditFlags.NoInputs | imgui.flag.ImGuiColorEditFlags.NoLabel
                | imgui.flag.ImGuiColorEditFlags.AlphaPreview;
            if (ImGui.colorEdit4("##co_" + id, rgba, flags)) {
                int picked = (Math.round(rgba[3] * 255f) << 24) | (Math.round(rgba[0] * 255f) << 16)
                    | (Math.round(rgba[1] * 255f) << 8) | Math.round(rgba[2] * 255f);
                change(() -> set.accept(picked));
            }
        });
    }

    /** Something to do; there is nothing to change back, so "changed only" leaves it out. */
    void actions(String id, String name, String help, Act... acts) {
        float w = GAP * (acts.length - 1);
        for (Act act : acts) w += ImGui.calcTextSize(act.label()).x + 2f * ImGui.getStyle().getFramePaddingX();
        row(id, name, help, false, null, w, null, () -> {
            centre(ImGui.getTextLineHeight());
            for (int i = 0; i < acts.length; i++) {
                if (i > 0) ImGui.sameLine(0, GAP);
                if (ImGuiWidgets.smallButton(acts[i].label() + "##ac_" + id + "_" + i)) acts[i].run().run();
            }
        });
    }

    private static void change(Runnable set) {
        set.run();
        EditorConfigPersistenceManager.autoSaveSettings();
    }

    private static void centreFrame() {
        centre(ImGui.getFrameHeight());
    }

    private static void centre(float height) {
        ImGui.setCursorPosY(ImGui.getCursorPosY() + (float) Math.floor((CONTROL_H - height) * 0.5f));
    }

    private boolean wanted(String name, String help, boolean changed) {
        if (changedOnly && !changed) return false;
        return query.isEmpty() || (page + " " + heading + " " + name + " " + (help == null ? "" : help)).toLowerCase(Locale.ROOT).contains(query);
    }

    private void row(String id, String name, String help, boolean changed, Runnable reset, float controlW, Runnable onName, Runnable control) {
        if (!wanted(name, help, changed)) return;
        if (!headed) {
            if (shown > 0) ImGui.dummy(0f, GAP);
            ImGuiWidgets.sectionAccentHeader(!filtering() ? heading : heading.isEmpty() ? page : page + " / " + heading);
            headed = true;
        }
        shown++;

        float avail = ImGui.getContentRegionAvailX();
        ImVec2 p = ImGui.getCursorScreenPos();
        float besideW = avail - EDGE - GAP - RESET - GAP - controlW;
        boolean beside = besideW >= LEAST_TEXT;
        float textW = beside ? besideW : avail - EDGE - GAP - RESET;
        String nameLines = ImGuiWidgets.wrapped(txt(name), textW);
        String helpLines = help == null ? "" : ImGuiWidgets.wrapped(txt(help), textW);
        float nameH = ImGui.calcTextSize(nameLines).y;
        float textH = nameH + (helpLines.isEmpty() ? 0f : 2f + ImGui.calcTextSize(helpLines).y);
        float textY = p.y + (float) Math.floor(Math.max(0f, CONTROL_H - textH) * 0.5f);
        float controlY = beside ? p.y : p.y + Math.max(CONTROL_H, textH) + GAP;

        if (onName != null && ImGui.invisibleButton("##nm_" + id, textW + EDGE, Math.max(CONTROL_H, textH))) onName.run();
        ImDrawList dl = ImGui.getWindowDrawList();
        dl.addText(p.x + EDGE, textY, color(EditorStyle.Token.TEXT), nameLines);
        if (!helpLines.isEmpty()) dl.addText(p.x + EDGE, textY + nameH + 2f, color(EditorStyle.Token.TEXT_MUTED), helpLines);

        if (changed) {
            ImGui.setCursorScreenPos(beside ? p.x + avail - controlW - GAP - RESET : p.x + avail - RESET, p.y + 1f);
            if (ImGuiWidgets.iconTile("##rs_" + id, GuiIconResources.icon16("undo"), RESET, tr("gui.settings.reset_one"), null, false)) change(reset);
        }
        ImGui.setCursorScreenPos(beside ? p.x + avail - controlW : p.x + EDGE, controlY);
        control.run();

        float bottom = Math.max(Math.max(p.y + textH, controlY + CONTROL_H), ImGui.getItemRectMaxY());
        if (changed) dl.addRectFilled(p.x, p.y + 1f, p.x + 2f, bottom - 1f, color(EditorStyle.Token.ACCENT));
        dl.addLine(p.x + EDGE, bottom + GAP, p.x + avail, bottom + GAP, color(EditorStyle.Token.SEPARATOR));
        ImGui.setCursorScreenPos(p.x, bottom + GAP);
        ImGui.dummy(avail, 1f);
    }

    private static int color(EditorStyle.Token token) {
        return ImGuiThemeBridge.abgr(EditorStyle.get(token));
    }
}
