package dev.buildpali.gui.platform.fabric.v1_21_1.client.imgui.panels;

import dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.GuiIconResources;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.ui.EditorStyle;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.ui.ToastNotificationManager;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.util.GuiText;
import imgui.ImGui;
import imgui.flag.ImGuiCol;
import imgui.flag.ImGuiInputTextFlags;
import imgui.flag.ImGuiStyleVar;
import imgui.type.ImFloat;
import imgui.type.ImInt;
import imgui.type.ImString;
import net.minecraft.util.Identifier;

import java.util.Locale;
import java.util.concurrent.ThreadLocalRandom;

import static dev.buildpali.gui.platform.fabric.v1_21_1.client.imgui.panels.ImGuiWidgets.argbFloats;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.imgui.panels.ImGuiWidgets.iconGlId;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.imgui.panels.ImGuiWidgets.iconTile;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.imgui.panels.ImGuiWidgets.smallButton;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.imgui.panels.ImGuiWidgets.textWidthOf;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.imgui.panels.ImGuiWidgets.tooltip;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.imgui.panels.ImGuiWidgets.txt;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.imgui.panels.ImGuiWidgets.wrapped;

/**
 * Provides directly typeable integer, float, 3-axis vector boxes, and labeled stepper sliders with limit clamping.
 */
public final class ImGuiNumberInputs {

    private static String activeNumEditId = null;
    private static ImString numEditBuf = new ImString("", 64);

    private ImGuiNumberInputs() {}

    /** A name and, at the right end of its row, a box to type its number in; a long name has its lines to itself. */
    public static boolean numberRow(String id, String label, ImInt value, int min, int max) {
        float availW = Math.max(90f, ImGui.getContentRegionAvail().x);
        float boxW = Math.min(54f, Math.max(40f, availW * 0.34f));
        float rowStartX = ImGui.getCursorPosX();
        ImGui.alignTextToFramePadding();
        boolean boxBeside = ImGui.calcTextSize(txt(label)).x + ImGui.getStyle().getItemSpacingX() + boxW <= availW;
        ImGui.textUnformatted(wrapped(txt(label), availW));
        if (boxBeside) ImGui.sameLine();
        ImGui.setCursorPosX(Math.max(ImGui.getCursorPosX(), rowStartX + availW - boxW));
        return editableIntBox(id, value, min, max, boxW);
    }

    /** Labeled integer control with right-aligned directly typeable box + slider and {@code [-]} / {@code [+]} steppers. */
    public static boolean stepperSliderInt(String id, String label, ImInt value, int min, int max, double... marks) {
        boolean changed = false;
        float availW = Math.max(90f, ImGui.getContentRegionAvail().x);
        if (numberRow("st_" + id, label, value, min, max)) changed = true;

        ImGui.alignTextToFramePadding();
        if (smallButton("-##dec_" + id)) {
            if (value.get() > min) {
                value.set(value.get() - 1);
                changed = true;
            }
        }
        ImGui.sameLine(0, 4f);
        float steppers = textWidthOf("-") + textWidthOf("+") + 4f * ImGui.getStyle().getFramePaddingX() + 2f * 4f;
        ImGui.setNextItemWidth(Math.max(50f, availW - steppers));
        if (SliderRest.sliderInt("##sl_" + id, value.getData(), min, max, marks)) {
            changed = true;
        }
        ImGui.sameLine(0, 4f);
        if (smallButton("+##inc_" + id)) {
            if (value.get() < max) {
                value.set(value.get() + 1);
                changed = true;
            }
        }
        return changed;
    }

    /** Labeled float control with right-aligned directly typeable text box and full-width slider. */
    public static boolean stepperSliderFloat(String id, String label, ImFloat value, float min, float max, String fmt, double... marks) {
        boolean changed = floatRow(id, label, value, min, max, fmt);
        ImGui.setNextItemWidth(Math.max(90f, ImGui.getContentRegionAvail().x));
        if (SliderRest.sliderFloat("##sl_" + id, value.getData(), min, max, marks)) {
            changed = true;
        }
        return changed;
    }

    /** {@link #numberRow} for a decimal number. */
    public static boolean floatRow(String id, String label, ImFloat value, float min, float max, String fmt) {
        float availW = Math.max(90f, ImGui.getContentRegionAvail().x);
        float boxW = Math.min(60f, Math.max(44f, availW * 0.36f));
        float rowStartX = ImGui.getCursorPosX();

        ImGui.alignTextToFramePadding();
        // a long name has its lines to itself; the box then stands under it, still at the right
        boolean boxBeside = ImGui.calcTextSize(txt(label)).x + ImGui.getStyle().getItemSpacingX() + boxW <= availW;
        ImGui.textUnformatted(wrapped(txt(label), availW));
        if (boxBeside) ImGui.sameLine();
        float targetX = rowStartX + availW - boxW;
        if (targetX > ImGui.getCursorPosX()) {
            ImGui.setCursorPosX(targetX);
        }
        return editableFloatBox(id, value, min, max, fmt, boxW);
    }

    /** Three side-by-side directly typeable float text boxes for 3-axis vectors (e.g., Euler joint rotations). */
    public static boolean editableFloat3(String id, float[] values, float min, float max, String fmt) {
        boolean changed = false;
        float availW = Math.max(120f, ImGui.getContentRegionAvail().x);
        float eachW = Math.max(36f, (availW - 8f) / 3.0f);
        for (int k = 0; k < 3; k++) {
            if (k > 0) ImGui.sameLine(0, 4f);
            ImGui.setNextItemWidth(eachW);
            ImString committed = new ImString("", 64);
            if (editableNumberText("##ef3_" + k + "_" + id, decimal(fmt, values[k]), committed)) {
                Float parsed = parseFiniteFloat(committed.get());
                if (parsed != null) {
                    values[k] = Math.max(min, Math.min(max, parsed));
                    changed = true;
                }
            }
        }
        return changed;
    }

    /** Directly typeable compact decimal box (commits on Enter or focus leave, clamped to {@code [min, max]}). */
    public static boolean editableFloatBox(String id, ImFloat value, float min, float max, String fmt, float width) {
        ImGui.setNextItemWidth(width);
        ImString committed = new ImString("", 64);
        if (!editableNumberText("##num_" + id, decimal(fmt, value.get()), committed)) return false;
        Float parsed = parseFiniteFloat(committed.get());
        if (parsed == null) return false;
        value.set(Math.max(min, Math.min(max, parsed)));
        return true;
    }

    /** Directly typeable compact integer box (commits on Enter or focus leave, clamped to {@code [min, max]}). */
    public static boolean editableIntBox(String id, ImInt value, int min, int max, float width) {
        ImGui.setNextItemWidth(width);
        ImString committed = new ImString("", 64);
        if (editableNumberText("##num_" + id, String.valueOf(value.get()), committed)) {
            String raw = committed.get().trim();
            if (!raw.isEmpty()) {
                try {
                    long parsed = Long.parseLong(raw);
                    if (parsed > max) {
                        notifyClampedToLimit(max);
                    }
                    value.set((int) Math.max(min, Math.min(max, parsed)));
                    return true;
                } catch (NumberFormatException ignored) {
                    try {
                        double asDouble = Double.parseDouble(raw);
                        if (Double.isFinite(asDouble)) {
                            long rounded = Math.round(asDouble);
                            if (rounded > max) {
                                notifyClampedToLimit(max);
                            }
                            value.set((int) Math.max(min, Math.min(max, rounded)));
                            return true;
                        }
                    } catch (NumberFormatException ignored2) {
                        // Invalid text restores the current value next frame.
                    }
                }
            }
        }
        return false;
    }

    private static void notifyClampedToLimit(int limit) {
        ToastNotificationManager.getInstance().showToast(
            GuiText.tr("gui.limits.clamped_hint", limit).getString(),
            ToastNotificationManager.ToastType.WARNING
        );
    }

    private static boolean editableNumberText(String id, String currentFormatted, ImString outCommitted) {
        if (numEditBuf == null) numEditBuf = new ImString("", 64);
        boolean editing = id.equals(activeNumEditId);
        ImString buf = editing ? numEditBuf : new ImString(currentFormatted, 64);
        int flags = ImGuiInputTextFlags.CharsDecimal
            | ImGuiInputTextFlags.EnterReturnsTrue
            | ImGuiInputTextFlags.AutoSelectAll;
        // digits end at the box's right edge, so sizes compare at a glance; while typing they start at the left as any text
        float padX = ImGui.getStyle().getFramePaddingX();
        if (!editing) padX = Math.max(padX, ImGui.calcItemWidth() - ImGui.calcTextSize(currentFormatted).x - padX);
        ImGui.pushStyleVar(ImGuiStyleVar.FramePadding, padX, ImGui.getStyle().getFramePaddingY());
        boolean enter = ImGui.inputText(id, buf, flags);
        ImGui.popStyleVar();
        if (ImGui.isItemActivated()) {
            activeNumEditId = id;
            numEditBuf.set(buf.get());
        }
        if (enter || ImGui.isItemDeactivatedAfterEdit()) {
            activeNumEditId = null;
            outCommitted.set(buf.get());
            return true;
        }
        if (editing && !ImGui.isItemActive()) {
            activeNumEditId = null;
        }
        return false;
    }

    /** Renders a compact icon + directly typeable integer box (top bar & compact strips). */
    public static boolean iconDragInt(String id, Identifier icon, String tooltipTitle, ImInt value, int min, int max, float width) {
        long glId = iconGlId(icon);
        if (glId > 0L) {
            float[] tint = argbFloats(EditorStyle.get(EditorStyle.Token.TEXT_MUTED));
            ImGui.pushStyleColor(ImGuiCol.Button, 0f, 0f, 0f, 0f);
            ImGui.pushStyleColor(ImGuiCol.ButtonHovered, 0f, 0f, 0f, 0f);
            ImGui.pushStyleColor(ImGuiCol.ButtonActive, 0f, 0f, 0f, 0f);
            ImGui.imageButton("##lbl_" + id, glId, 14f, 14f, 0f, 0f, 1f, 1f,
                0f, 0f, 0f, 0f, tint[0], tint[1], tint[2], tint[3]);
            ImGui.popStyleColor(3);
            if (ImGui.isItemHovered()) {
                tooltip(tooltipTitle, min + ".." + max);
            }
            ImGui.sameLine(0, 4f);
        }
        boolean changed = editableIntBox(id, value, min, max, width);
        if (ImGui.isItemHovered()) {
            tooltip(tooltipTitle, min + ".." + max);
        }
        return changed;
    }

    /**
     * Directly typeable optional integer seed selector with random-reroll and clear-to-auto buttons.
     * Blank text means auto/random on each run; non-blank commits valid integer seeds ({@code -?\\d{1,18}}).
     */
    public static boolean seedPicker(
        String id,
        String label,
        ImString value,
        String autoHint,
        String rerollTip,
        String clearTip
    ) {
        String current = value.get() == null ? "" : value.get().trim();
        float availW = Math.max(120f, ImGui.getContentRegionAvail().x);
        float btnSz = Math.max(18f, ImGui.getFrameHeight());
        float buttonsW = btnSz * 2f + 6f;
        float labelW = ImGui.calcTextSize(txt(label)).x;
        float gap = 4f;
        boolean sameRow = labelW + gap + 64f + gap + buttonsW <= availW;

        ImGui.alignTextToFramePadding();
        ImGui.textUnformatted(txt(label));
        float inputW;
        if (sameRow) {
            ImGui.sameLine(0, gap);
            inputW = Math.max(54f, availW - labelW - gap - buttonsW - gap);
        } else {
            inputW = Math.max(64f, availW - buttonsW - gap);
        }

        boolean changed = false;
        String fieldId = "##seed_" + id;
        if (numEditBuf == null) numEditBuf = new ImString("", 64);
        boolean editing = fieldId.equals(activeNumEditId);
        ImString buf = editing ? numEditBuf : new ImString(current, 24);
        ImGui.setNextItemWidth(inputW);
        int flags = ImGuiInputTextFlags.CharsDecimal
            | ImGuiInputTextFlags.EnterReturnsTrue
            | ImGuiInputTextFlags.AutoSelectAll;
        boolean enter = ImGui.inputTextWithHint(fieldId, txt(autoHint), buf, flags);
        if (ImGui.isItemActivated()) {
            activeNumEditId = fieldId;
            numEditBuf.set(buf.get());
        }
        if (enter || ImGui.isItemDeactivatedAfterEdit()) {
            activeNumEditId = null;
            String raw = buf.get().trim();
            if (raw.isEmpty()) {
                if (!current.isEmpty()) {
                    value.set("");
                    changed = true;
                }
            } else if (raw.matches("-?\\d{1,18}")) {
                if (!raw.equals(current)) {
                    value.set(raw);
                    changed = true;
                }
            }
        } else if (editing && !ImGui.isItemActive()) {
            activeNumEditId = null;
        }

        ImGui.sameLine(0, 3f);
        if (iconTile("##seed_rr_" + id, GuiIconResources.icon16("refresh"), btnSz, rerollTip, null, false)) {
            activeNumEditId = null;
            value.set(String.valueOf(ThreadLocalRandom.current().nextInt(1, 1_000_000)));
            changed = true;
        }
        ImGui.sameLine(0, 3f);
        ImGui.beginDisabled(current.isEmpty());
        if (iconTile("##seed_cl_" + id, GuiIconResources.icon16("close"), btnSz, clearTip, null, false)) {
            activeNumEditId = null;
            value.set("");
            changed = true;
        }
        ImGui.endDisabled();
        return changed;
    }

    /** {@code value} as {@code fmt} writes it, without the sign of a zero. */
    public static String decimal(String fmt, float value) {
        String s = String.format(Locale.ROOT, fmt, value);
        return s.matches("-0(\\.0*)?") ? s.substring(1) : s;
    }

    private static Float parseFiniteFloat(String text) {
        if (text == null) return null;
        String raw = text.trim();
        if (raw.isEmpty()) return null;
        try {
            float parsed = Float.parseFloat(raw);
            return Float.isFinite(parsed) ? parsed : null;
        } catch (NumberFormatException e) {
            return null;
        }
    }
}
