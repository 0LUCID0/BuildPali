package dev.buildpali.gui.platform.fabric.v1_21_1.client.imgui;

import imgui.ImGui;

import java.util.function.Consumer;

/**
 * Ends the editor's ImGui windows, child panes and popups, so one place sees whether their content fit: a control past the
 * right edge is cut or out of reach, one below the bottom without a scrollbar is out of reach. The layout audit listens.
 */
public final class ImGuiFit {

    private static Consumer<String> listener;
    private static int popups;

    private ImGuiFit() {}

    /** Hears each window that is too small for its content, every frame; null for nobody (no cost then). */
    public static void listen(Consumer<String> to) {
        listener = to;
    }

    /** As {@link ImGui#beginPopup(String)}: a popup as wide as its content, so nothing in it wraps. */
    public static boolean beginPopup(String id) {
        return opened(ImGui.beginPopup(id));
    }

    /** As {@link ImGui#beginPopupContextItem(String)}, as wide as its content. */
    public static boolean beginPopupContextItem(String id) {
        return opened(ImGui.beginPopupContextItem(id));
    }

    private static boolean opened(boolean open) {
        if (open) popups++;
        return open;
    }

    /** Whether the window being drawn takes its width from its content. */
    public static boolean growsWithContent() {
        return popups > 0;
    }

    /** Tells the listener of a button or checkbox whose name takes several lines: it wants a shorter name or an icon. */
    public static void tallName(String shown) {
        if (listener != null && shown.indexOf('\n') >= 0) listener.accept("tall name: " + shown.replace('\n', '/'));
    }

    /** As {@link ImGui#end()}. */
    public static void end() {
        check();
        ImGui.end();
    }

    /** As {@link ImGui#endChild()}. */
    public static void endChild() {
        check();
        ImGui.endChild();
    }

    /** As {@link ImGui#endPopup()}. */
    public static void endPopup() {
        popups--;
        check();
        ImGui.endPopup();
    }

    private static void check() {
        if (listener == null) return;
        int right = Math.round(ImGui.getScrollMaxX()), below = Math.round(ImGui.getScrollMaxY());
        boolean unreachable = below > 1 && !imgui.internal.ImGui.getCurrentWindow().getScrollbarY();
        if (right <= 1 && !unreachable) return;
        String where = StackWalker.getInstance().walk(frames -> frames.skip(2).findFirst()
            .map(f -> f.getClassName().substring(f.getClassName().lastIndexOf('.') + 1) + "." + f.getMethodName()).orElse("?"));
        if (right > 1) listener.accept("too wide: " + where + " by " + right + "px in " + Math.round(ImGui.getWindowWidth()));
        if (unreachable) listener.accept("too tall: " + where + " by " + below + "px in " + Math.round(ImGui.getWindowHeight()));
    }
}
