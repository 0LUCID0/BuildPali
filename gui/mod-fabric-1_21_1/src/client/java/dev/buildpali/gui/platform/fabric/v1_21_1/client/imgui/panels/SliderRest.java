package dev.buildpali.gui.platform.fabric.v1_21_1.client.imgui.panels;

import imgui.ImGui;
import imgui.ImVec2;

import java.util.Arrays;
import java.util.HashMap;
import java.util.Map;
import java.util.function.BooleanSupplier;

/**
 * Lets whatever is dragged rest a little where people aim: a slider at its marks and where it was, a dock at its usual width.
 */
public final class SliderRest {

    /** Pixels either side of a mark over which a drag rests on it, and after which it is back at the mouse. */
    static final double HOLD = 4, FREE = 11;

    private static final double[] QUARTERS = {25, 50, 75};
    private static String dragged;
    private static double from;
    private static final Map<String, float[]> drawn = new HashMap<>();

    private SliderRest() {}

    static boolean sliderInt(String id, int[] value, int min, int max, double... marks) {
        return slider(id, value[0], min, max, max - min + 1, marks, () -> ImGui.sliderInt(id, value, min, max, ""));
    }

    static boolean sliderFloat(String id, float[] value, float min, float max, double... marks) {
        return slider(id, value[0], min, max, 0, marks, () -> ImGui.sliderFloat(id, value, min, max, ""));
    }

    /** The mouse is handed to the slider where the drag rests, so its knob and its value rest together. */
    private static boolean slider(String id, double value, double min, double max, int values, double[] marks, BooleanSupplier draw) {
        ImVec2 mouse = ImGui.getMousePos();
        boolean resting = id.equals(dragged) && max > min;
        if (resting) {
            double inside = ImGui.calcItemWidth() - 4, grab = ImGui.getStyle().getGrabMinSize();
            if (values > 0) grab = Math.max(grab, inside / values);
            double left = ImGui.getCursorScreenPosX() + 2 + grab / 2, run = inside - grab;
            double[] own = marks.length == 0 && min >= 0 && max == 100 ? QUARTERS : marks;
            double[] all = Arrays.copyOf(own, own.length + 1);
            all[own.length] = from;
            for (int i = 0; i < all.length; i++) all[i] = left + (all[i] - min) / (max - min) * run;
            ImGui.getIO().setMousePos((float) rest(mouse.x, all), mouse.y);
        }
        boolean changed = draw.getAsBoolean();
        if (resting) ImGui.getIO().setMousePos(mouse.x, mouse.y);
        drawn.put(id, new float[]{ImGui.getItemRectMinX(), ImGui.getItemRectMinY(), ImGui.getItemRectMaxX(), ImGui.getItemRectMaxY()});
        if (ImGui.isItemActivated()) {
            dragged = id;
            from = value;
        } else if (id.equals(dragged) && !ImGui.isItemActive()) {
            dragged = null;
        }
        return changed;
    }

    /** Where a slider was drawn last (left, top, right, bottom), for tests; null when it never was. */
    public static float[] drawnAt(String id) {
        return drawn.get("##sl_" + id);
    }

    /** {@code at} resting on the nearest of {@code marks}, all in pixels; no jump where it lets go or changes marks. */
    public static double rest(double at, double... marks) {
        double mark = Double.NaN, reach = FREE;
        for (double m : marks) if (Double.isNaN(mark) || Math.abs(at - m) < Math.abs(at - mark)) mark = m;
        if (Double.isNaN(mark)) return at;
        for (double m : marks) if (Math.abs(m - mark) > 1e-6) reach = Math.min(reach, Math.abs(m - mark) / 2);
        double hold = Math.min(HOLD, reach * 0.4), off = Math.abs(at - mark);
        if (off >= reach) return at;
        return mark + Math.copySign(Math.max(0, off - hold) / (reach - hold) * reach, at - mark);
    }
}
