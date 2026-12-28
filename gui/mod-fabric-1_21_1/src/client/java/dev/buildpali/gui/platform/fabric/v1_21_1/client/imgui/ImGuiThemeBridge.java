package dev.buildpali.gui.platform.fabric.v1_21_1.client.imgui;

import dev.buildpali.gui.platform.fabric.v1_21_1.client.ui.EditorStyle;
import imgui.ImGui;
import imgui.ImGuiStyle;
import imgui.flag.ImGuiCol;

/**
 * Synchronizes {@link EditorStyle} tokens and BuildPali IDE framing metrics into {@link ImGuiStyle}.
 */
public final class ImGuiThemeBridge {

    private static boolean dirty = true;
    private static int appliedPreset = -1;
    private static int appliedOpacity = -1;

    private ImGuiThemeBridge() {}

    public static void markDirty() {
        dirty = true;
    }

    /**
     * Every style change repaints ImGui and is saved: the preset, the overridden tokens, the name and the accent go
     * into the editor settings and the settings file, as the owo screen's style handler did (without it a theme set
     * in the settings came back as the default on the next start).
     */
    public static void attachListener() {
        EditorStyle.setOnChange(() -> {
            dirty = true;
            persist();
        });
    }

    private static void persist() {
        var st = dev.buildpali.gui.platform.fabric.v1_21_1.client.state.EditorState.get();
        st.selectedThemePreset = EditorStyle.preset();
        st.styleOverrides = EditorStyle.exportAll();
        st.styleName = EditorStyle.name();
        st.uiAccentColor = EditorStyle.get(EditorStyle.Token.ACCENT);
        dev.buildpali.gui.platform.fabric.v1_21_1.client.config.EditorConfigPersistenceManager.autoSaveSettings();
    }

    public static void syncIfNeeded() {
        int preset = EditorStyle.preset();
        int opacity = EditorStyle.get(EditorStyle.Token.WINDOW_BG) >>> 24;
        ImGuiStyle style = ImGui.getStyle();
        if (!dirty && preset == appliedPreset && opacity == appliedOpacity
            && style.getWindowMinSizeX() <= 2.0f && style.getWindowMinSizeY() <= 2.0f) {
            return;
        }
        apply(style);
        dirty = false;
        appliedPreset = preset;
        appliedOpacity = opacity;
    }

    public static void apply(ImGuiStyle style) {
        if (style == null) return;

        style.setWindowRounding(0.0f);
        style.setChildRounding(3.0f);
        style.setFrameRounding(3.0f);
        style.setPopupRounding(3.0f);
        style.setScrollbarRounding(3.0f);
        style.setGrabRounding(3.0f);
        style.setTabRounding(3.0f);
        style.setWindowBorderSize(1.0f);
        style.setChildBorderSize(1.0f);
        style.setFrameBorderSize(EditorStyle.outlined() ? 1.0f : 0.0f);
        style.setPopupBorderSize(1.0f);
        style.setWindowMinSize(1.0f, 1.0f);
        style.setWindowPadding(4.0f, 4.0f);
        style.setFramePadding(4.0f, 2.0f);
        style.setItemSpacing(4.0f, 4.0f);
        style.setItemInnerSpacing(4.0f, 2.0f);
        style.setScrollbarSize(4.0f);
        style.setFontScaleMain(1.0f);
        style.setFontScaleDpi(1.0f);

        setArgb(style, ImGuiCol.Text, EditorStyle.get(EditorStyle.Token.TEXT));
        setArgb(style, ImGuiCol.TextDisabled, EditorStyle.get(EditorStyle.Token.TEXT_MUTED));
        setArgb(style, ImGuiCol.WindowBg, EditorStyle.get(EditorStyle.Token.WINDOW_BG));
        setArgb(style, ImGuiCol.ChildBg, EditorStyle.get(EditorStyle.Token.SECTION_BG));
        setArgb(style, ImGuiCol.PopupBg, EditorStyle.get(EditorStyle.Token.POPUP_BG));
        setArgb(style, ImGuiCol.Border, EditorStyle.get(EditorStyle.outlined() ? EditorStyle.Token.BORDER : EditorStyle.Token.SEPARATOR));
        setArgb(style, ImGuiCol.FrameBg, EditorStyle.get(EditorStyle.Token.ACTIVITY_BAR));
        setArgb(style, ImGuiCol.FrameBgHovered, EditorStyle.get(EditorStyle.Token.BUTTON_HOVERED));
        setArgb(style, ImGuiCol.FrameBgActive, EditorStyle.get(EditorStyle.Token.PILL_BG));
        setArgb(style, ImGuiCol.TitleBg, EditorStyle.get(EditorStyle.Token.PANEL_HEADER_BG));
        setArgb(style, ImGuiCol.TitleBgActive, EditorStyle.get(EditorStyle.Token.PANEL_HEADER_BG));
        setArgb(style, ImGuiCol.MenuBarBg, EditorStyle.get(EditorStyle.Token.TOOLBAR_BG));
        setArgb(style, ImGuiCol.ScrollbarBg, EditorStyle.get(EditorStyle.Token.STATUS_BAR_BG));
        setArgb(style, ImGuiCol.ScrollbarGrab, EditorStyle.get(EditorStyle.Token.BUTTON));
        setArgb(style, ImGuiCol.ScrollbarGrabHovered, EditorStyle.get(EditorStyle.Token.BUTTON_HOVERED));
        setArgb(style, ImGuiCol.ScrollbarGrabActive, EditorStyle.get(EditorStyle.Token.ACCENT));
        setArgb(style, ImGuiCol.CheckMark, EditorStyle.get(EditorStyle.Token.ACCENT));
        setArgb(style, ImGuiCol.SliderGrab, EditorStyle.get(EditorStyle.Token.ACCENT));
        setArgb(style, ImGuiCol.SliderGrabActive, EditorStyle.get(EditorStyle.Token.CHIP_ARMED_HOVERED));
        setArgb(style, ImGuiCol.PlotHistogram, EditorStyle.get(EditorStyle.Token.ACCENT));
        setArgb(style, ImGuiCol.Button, EditorStyle.get(EditorStyle.Token.BUTTON));
        setArgb(style, ImGuiCol.ButtonHovered, EditorStyle.get(EditorStyle.Token.BUTTON_HOVERED));
        setArgb(style, ImGuiCol.ButtonActive, EditorStyle.get(EditorStyle.Token.SELECTED));
        setArgb(style, ImGuiCol.Header, EditorStyle.get(EditorStyle.Token.SELECTED));
        setArgb(style, ImGuiCol.HeaderHovered, EditorStyle.get(EditorStyle.Token.BUTTON_HOVERED));
        setArgb(style, ImGuiCol.HeaderActive, EditorStyle.get(EditorStyle.Token.SELECTED));
        setArgb(style, ImGuiCol.Separator, EditorStyle.get(EditorStyle.Token.SEPARATOR));
        setArgb(style, ImGuiCol.Tab, EditorStyle.get(EditorStyle.Token.PILL_BG));
        setArgb(style, ImGuiCol.TabHovered, EditorStyle.get(EditorStyle.Token.BUTTON_HOVERED));
        setArgb(style, ImGuiCol.TabSelected, EditorStyle.get(EditorStyle.Token.SELECTED));
        setArgb(style, ImGuiCol.ModalWindowDimBg, 0x70000000);
    }

    public static void setArgb(ImGuiStyle style, int imCol, int argb) {
        int a = (argb >>> 24) & 0xFF;
        int r = (argb >>> 16) & 0xFF;
        int g = (argb >>> 8) & 0xFF;
        int b = argb & 0xFF;
        style.setColor(imCol, r, g, b, a);
    }

    public static int abgr(int argb) {
        int a = (argb >>> 24) & 0xFF;
        int r = (argb >>> 16) & 0xFF;
        int g = (argb >>> 8) & 0xFF;
        int b = argb & 0xFF;
        return (a << 24) | (b << 16) | (g << 8) | r;
    }
}
