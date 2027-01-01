package dev.buildpali.gui.platform.fabric.v1_21_1.client.imgui.panels;

import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.ClientPermissionStore;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.imgui.IconSize;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.imgui.ImGuiContextManager;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.imgui.ImGuiFit;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.imgui.ImGuiThemeBridge;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.GuiIconResources;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.ControlDensity;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.EditorState;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.ui.EditorStyle;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.util.BuildPaliKeybindingManager;
import imgui.type.ImBoolean;
import imgui.ImDrawList;
import imgui.ImGui;
import imgui.ImVec2;
import imgui.flag.ImGuiCol;
import imgui.type.ImInt;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.texture.AbstractTexture;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;

/**
 * Shared Dear ImGui widgets so every editor panel draws the same surfaces, borders, accent headers, icon tiles and
 * toggles.
 * <p>Icons are 16x16 white line icons drawn from GPU texture IDs.
 * <p>Parts: icon buttons, toggles and tiles · panel headers, banners and toggle rows · action and card buttons ·
 * tooltips, text wrapping and translation helpers
 */
public final class ImGuiWidgets {

    private ImGuiWidgets() {}

    public static float[] argbFloats(int argb) {
        return new float[] {
            ((argb >>> 16) & 0xFF) / 255.0f,
            ((argb >>> 8) & 0xFF) / 255.0f,
            (argb & 0xFF) / 255.0f,
            ((argb >>> 24) & 0xFF) / 255.0f
        };
    }

    /** Returns the OpenGL texture ID for a bundled Minecraft texture, or {@code 0L} when unavailable. */
    public static long iconGlId(Identifier iconId) {
        if (iconId == null) return 0L;
        MinecraftClient mc = MinecraftClient.getInstance();
        if (mc == null || mc.getTextureManager() == null) return 0L;
        AbstractTexture tex = mc.getTextureManager().getTexture(iconId);
        if (tex == null) return 0L;
        return tex.getGlId();
    }

    /**
     * Draws an icon in the middle of a box, as big as {@link IconSize} says the screen's resolution allows. Every icon of
     * the editor goes through here, so equal boxes always show equally big and equally sharp icons.
     */
    public static void drawIcon(ImDrawList dl, Identifier icon, float x, float y, float w, float h, int argb) {
        long glId = iconGlId(icon);
        if (glId <= 0L) return;
        double scale = MinecraftClient.getInstance().getWindow().getScaleFactor();
        float side = IconSize.fit(Math.min(w, h), scale);
        float ix = IconSize.centred(x, w, side, scale), iy = IconSize.centred(y, h, side, scale);
        dl.addImage(glId, ix, iy, ix + side, iy + side, 0f, 0f, 1f, 1f, ImGuiThemeBridge.abgr(argb));
    }

    /** What is written or drawn on a chosen (filled) control: dark on a light accent, light on a dark one. */
    public static int armedText() {
        return EditorStyle.contrastTextOn(EditorStyle.get(EditorStyle.Token.CHIP_ARMED));
    }

    static final float ROUND = 3f;

    /**
     * The ground of a control: none for a picture until it is pointed at, neutral when it is chosen. An outline is drawn
     * only by the preset that wants one, so the accent is left for what the user holds.
     */
    static void ground(ImDrawList dl, float x, float y, float w, float h, boolean chosen, boolean hovered, boolean bare) {
        if (chosen || hovered || !bare) {
            int fill = EditorStyle.get(chosen ? EditorStyle.Token.SELECTED
                : hovered ? EditorStyle.Token.BUTTON_HOVERED : EditorStyle.Token.BUTTON);
            dl.addRectFilled(x, y, x + w, y + h, ImGuiThemeBridge.abgr(fill), ROUND);
        }
        if (EditorStyle.outlined()) {
            int line = EditorStyle.get(chosen ? EditorStyle.Token.ACCENT : EditorStyle.Token.BORDER);
            dl.addRect(x, y, x + w, y + h, ImGuiThemeBridge.abgr(line), ROUND);
        }
    }

    /** The colour of the picture on a control: the accent marks the chosen one. */
    static int iconTint(boolean chosen) {
        return EditorStyle.get(chosen ? EditorStyle.Token.ACCENT : EditorStyle.Token.TEXT);
    }

    public static boolean iconButton(String id, Identifier icon, String tooltipTitle, String tooltipDetail, boolean active) {
        return iconButtonSized(id, icon, 16.0f, tooltipTitle, tooltipDetail, active);
    }

    public static boolean iconToggle(String id, Identifier icon, String tooltipTitle, boolean state) {
        return iconButtonSized(id, icon, 16.0f, tooltipTitle, null, state);
    }

    public static boolean iconButtonSized(String id, Identifier icon, float size, String tooltipTitle, String tooltipDetail, boolean active) {
        return iconTile(id, icon, size > 15f ? 20f : 18f, tooltipTitle, tooltipDetail, active);
    }

    /** Crisp BuildPali square bordered icon tile (20..28px) with centered 16x16 white line icon. */
    public static boolean iconTile(String id, Identifier icon, float tileSize, String tooltipTitle, String tooltipDetail, boolean active) {
        return iconTileWithEdge(id, icon, tileSize, tooltipTitle, tooltipDetail, active, -1);
    }

    /**
     * Bordered icon tile with optional outer-rail edge accent bar ({@code edgeSide}: {@code -1} none,
     * {@code 0} left edge, {@code 1} right edge).
     */
    public static boolean iconTileWithEdge(String id, Identifier icon, float tileSize,
                                           String tooltipTitle, String tooltipDetail, boolean active, int edgeSide) {
        wrapFor(tileSize);
        ImVec2 pos = ImGui.getCursorScreenPos();
        boolean clicked = ImGui.invisibleButton(id, tileSize, tileSize);
        boolean hovered = ImGui.isItemHovered();

        ImDrawList dl = ImGui.getWindowDrawList();
        ground(dl, pos.x, pos.y, tileSize, tileSize, active, hovered, true);
        if (active && (edgeSide == 0 || edgeSide == 1)) {
            int accent = ImGuiThemeBridge.abgr(EditorStyle.get(EditorStyle.Token.ACCENT));
            float ix0 = edgeSide == 1 ? pos.x + tileSize - 2.0f : pos.x;
            dl.addRectFilled(ix0, pos.y + 2.0f, ix0 + 2.0f, pos.y + tileSize - 2.0f, accent, 0.0f);
        }

        drawIcon(dl, icon, pos.x, pos.y, tileSize, tileSize, iconTint(active));

        if (hovered) {
            tooltip(tooltipTitle, tooltipDetail);
        }
        return clicked;
    }

    /**
     * Bordered icon tile that dims and renders a small lock badge when {@code locked} is true (§9.5).
     */
    public static boolean iconTileLocked(String id, Identifier icon, float tileSize,
                                         String tooltipTitle, String tooltipDetail,
                                         boolean active, boolean locked, String requiredNode) {
        if (!locked) {
            return iconTile(id, icon, tileSize, tooltipTitle, tooltipDetail, active);
        }
        ImVec2 pos = ImGui.getCursorScreenPos();
        boolean clicked = ImGui.invisibleButton(id, tileSize, tileSize);
        boolean hovered = ImGui.isItemHovered();

        ImDrawList dl = ImGui.getWindowDrawList();
        ground(dl, pos.x, pos.y, tileSize, tileSize, false, hovered, true);

        drawIcon(dl, icon, pos.x, pos.y, tileSize, tileSize, (EditorStyle.get(EditorStyle.Token.TEXT) & 0x00FFFFFF) | 0x70000000);
        long lockGlId = iconGlId(GuiIconResources.LOCK);
        if (lockGlId > 0L) {
            float lockSize = Math.min(9.0f, Math.max(7.0f, tileSize * 0.4f));
            float lx = pos.x + tileSize - lockSize - 1.0f;
            float ly = pos.y + tileSize - lockSize - 1.0f;
            int lockColor = EditorStyle.get(EditorStyle.Token.TEXT_MUTED);
            dl.addImage(lockGlId, lx, ly, lx + lockSize, ly + lockSize, 0f, 0f, 1f, 1f,
                ImGuiThemeBridge.abgr(lockColor));
        }
        if (hovered) {
            String lockNote = ClientPermissionStore.lockedText("gui.permission.locked_hint", requiredNode);
            String combined = tooltipDetail == null || tooltipDetail.isBlank()
                ? lockNote : tooltipDetail + "\n" + lockNote;
            tooltip(tooltipTitle, combined);
        }
        return clicked;
    }

    /** Dock header strip matching {@code PANEL_HEADER_BG} with localized title and right-aligned gear/close icons. */
    public static void panelHeaderBar(String title, Runnable onSettings, Runnable onClose) {
        panelHeaderBar(title, null, onSettings, onClose);
    }

    /** {@code pinned}: whether the panel is held (its pin button runs {@code onAction}); null: the button is the settings gear. */
    public static void panelHeaderBar(String title, Boolean pinned, Runnable onAction, Runnable onClose) {
        float w = Math.max(80f, ImGui.getContentRegionAvail().x);
        float h = 17f;
        float textH = ImGui.getTextLineHeight();
        float btnSize = 14f;
        int btnCount = (onAction != null ? 1 : 0) + (onClose != null ? 1 : 0);
        float btnsW = btnCount > 0 ? btnCount * btnSize + (btnCount - 1) * 2f + 4f : 0f;

        ImVec2 pos = ImGui.getCursorScreenPos();
        ImDrawList dl = ImGui.getWindowDrawList();
        dl.addRectFilled(pos.x - 4f, pos.y - 3f, pos.x + w + 4f, pos.y + h,
            ImGuiThemeBridge.abgr(EditorStyle.get(EditorStyle.Token.PANEL_HEADER_BG)), 0f);
        dl.addLine(pos.x - 4f, pos.y + h, pos.x + w + 4f, pos.y + h,
            ImGuiThemeBridge.abgr(EditorStyle.get(EditorStyle.Token.SEPARATOR)), 1.0f);

        float ty = pos.y + (float) Math.floor((h - 3f - textH) * 0.5f);
        dl.pushClipRect(pos.x, pos.y - 2f, Math.max(pos.x + 8f, pos.x + w - btnsW), pos.y + h, true);
        dl.addText(pos.x + 1f, ty, ImGuiThemeBridge.abgr(EditorStyle.get(EditorStyle.Token.TEXT)), txt(title));
        dl.popClipRect();

        float rightX = pos.x + w - (btnCount * btnSize + Math.max(0, btnCount - 1) * 2f);
        float btnY = pos.y + (float) Math.floor((h - 3f - btnSize) * 0.5f);
        ImGui.setCursorScreenPos(Math.max(pos.x, rightX), btnY);
        if (onAction != null) {
            if (iconTile(pinned == null ? "##ph_set_" + title : "##ph_pin", GuiIconResources.icon16(pinned == null ? "settings" : "pin"), btnSize,
                tr(pinned == null ? "gui.menu.settings" : "gui.inspector.pin"), null, pinned != null && pinned)) {
                onAction.run();
            }
            if (onClose != null) ImGui.sameLine(0, 2f);
        }
        if (onClose != null) {
            if (iconTile("##ph_cls_" + title, GuiIconResources.icon16("close"), btnSize,
                tr("gui.common.close", "Close"), null, false)) {
                onClose.run();
            }
        }
        ImGui.setCursorScreenPos(pos.x, pos.y + h + 1f);
    }

    /** The title of the tool options: the tool in hand; its tile above already carries the filled accent. */
    public static void activeToolBanner(Identifier icon, String title) {
        float w = Math.max(80f, ImGui.getContentRegionAvail().x);
        float textH = ImGui.getTextLineHeight();
        float h = Math.max(20f, textH + 4f);
        ImVec2 pos = ImGui.getCursorScreenPos();
        ImDrawList dl = ImGui.getWindowDrawList();
        drawIcon(dl, icon, pos.x, pos.y, h, h, iconTint(true));
        float textOffset = h + 4f;
        float ty = pos.y + (float) Math.floor((h - textH) * 0.5f);
        dl.pushClipRect(pos.x + textOffset, pos.y + 1f, pos.x + w - 4f, pos.y + h - 1f, true);
        dl.addText(pos.x + textOffset, ty, ImGuiThemeBridge.abgr(EditorStyle.get(EditorStyle.Token.TEXT)), txt(title));
        dl.popClipRect();
        ImGui.dummy(w, h);
    }

    /** Signature BuildPali accent section bar ({@code SECTION_BG} strip + {@code ACCENT} title text). */
    public static void sectionAccentHeader(String title) {
        float w = Math.max(80f, ImGui.getContentRegionAvail().x);
        float textH = ImGui.getTextLineHeight();
        float h = Math.max(15f, textH + 3f);
        ImVec2 pos = ImGui.getCursorScreenPos();
        ImDrawList dl = ImGui.getWindowDrawList();
        float ty = pos.y + (float) Math.floor((h - textH) * 0.5f);
        dl.pushClipRect(pos.x, pos.y + 1f, pos.x + w - 4f, pos.y + h - 1f, true);
        dl.addText(pos.x, ty, ImGuiThemeBridge.abgr(EditorStyle.get(EditorStyle.Token.TEXT_MUTED)), txt(title));
        dl.popClipRect();
        ImGui.dummy(w, h);
    }

    static final float SWITCH_W = 22f, SWITCH_H = 10f;

    /** The pill of an on/off setting: filled with its knob at the right when on. */
    static void drawSwitch(ImDrawList dl, float x, float y, boolean on) {
        int track = EditorStyle.get(on ? EditorStyle.Token.CHIP_ARMED : EditorStyle.Token.ACTIVITY_BAR);
        int border = EditorStyle.get(on ? EditorStyle.Token.ACCENT : EditorStyle.Token.TEXT_MUTED);
        dl.addRectFilled(x, y, x + SWITCH_W, y + SWITCH_H, ImGuiThemeBridge.abgr(track), 5f);
        dl.addRect(x, y, x + SWITCH_W, y + SWITCH_H, ImGuiThemeBridge.abgr(border), 5f);
        int knob = on ? armedText() : EditorStyle.get(EditorStyle.Token.TEXT_MUTED);
        dl.addCircleFilled(on ? x + SWITCH_W - 5f : x + 5f, y + SWITCH_H * 0.5f, 3.5f, ImGuiThemeBridge.abgr(knob));
    }

    /** A row to switch on or off: its name, over several lines when it is long, and a pill switch at the right. */
    public static boolean toggleSwitchRow(String id, String label, boolean value) {
        float gap = 8f;
        wrapFor(Math.max(90f, ImGui.calcTextSize(txt(label)).x + SWITCH_W + gap));
        float w = Math.max(90f, ImGui.getContentRegionAvail().x);
        String shown = wrapped(txt(label), w - SWITCH_W - gap);
        float textH = ImGui.calcTextSize(shown).y;
        float h = Math.max(16f, textH + 4f);
        ImVec2 pos = ImGui.getCursorScreenPos();
        boolean clicked = ImGui.invisibleButton(id, w, h);
        boolean hovered = ImGui.isItemHovered();

        ImDrawList dl = ImGui.getWindowDrawList();
        if (hovered) {
            dl.addRectFilled(pos.x, pos.y, pos.x + w, pos.y + h, ImGuiThemeBridge.abgr(EditorStyle.get(EditorStyle.Token.BUTTON_HOVERED)), ROUND);
        }
        // the name starts and the switch ends where the names and the boxes of the other rows do
        dl.addText(pos.x, pos.y + (float) Math.floor((h - textH) * 0.5f),
            ImGuiThemeBridge.abgr(EditorStyle.get(EditorStyle.Token.TEXT)), shown);

        drawSwitch(dl, pos.x + w - SWITCH_W, pos.y + (float) Math.floor((h - SWITCH_H) * 0.5f), value);
        return clicked;
    }

    /** What shows or hides more of a panel: a small button with a triangle, pointing down while the rest is shown. */
    public static boolean disclosure(String id, String label, boolean open) {
        float arrow = 9f;
        float avail = Math.max(arrow + 20f, ImGui.getContentRegionAvail().x);
        String shown = firstLine(txt(label), avail - arrow);
        float w = Math.min(avail, arrow + ImGui.calcTextSize(shown).x);
        float h = Math.max(15f, ImGui.getTextLineHeight() + 3f);
        wrapFor(w);
        ImVec2 pos = ImGui.getCursorScreenPos();
        boolean clicked = ImGui.invisibleButton(id, w, h);
        ImDrawList dl = ImGui.getWindowDrawList();
        if (ImGui.isItemHovered()) {
            dl.addRectFilled(pos.x, pos.y, pos.x + w, pos.y + h, ImGui.getColorU32(ImGuiCol.ButtonHovered), 2f);
        }
        float cx = pos.x + 3f, cy = pos.y + h * 0.5f;
        int quiet = ImGui.getColorU32(ImGuiCol.TextDisabled);
        if (open) dl.addTriangleFilled(cx - 3f, cy - 1.5f, cx + 3f, cy - 1.5f, cx, cy + 2.5f, quiet);
        else dl.addTriangleFilled(cx - 1.5f, cy - 3f, cx + 2.5f, cy, cx - 1.5f, cy + 3f, quiet);
        dl.addText(pos.x + arrow, pos.y + (float) Math.floor((h - ImGui.getTextLineHeight()) * 0.5f),
            ImGui.getColorU32(ImGuiCol.Text), shown);
        return clicked;
    }

    /** One of a few values, side by side with the current one filled; returns the one clicked, or null. */
    public static String choice(String id, String[] values, String current, java.util.function.UnaryOperator<String> name) {
        String picked = null;
        for (int i = 0; i < values.length; i++) {
            if (i > 0) ImGui.sameLine(0, 4f);
            boolean on = values[i].equals(current);
            if (on) ImGui.pushStyleColor(ImGuiCol.Button, ImGui.getColorU32(ImGuiCol.ButtonActive));
            if (smallButton(name.apply(values[i]) + "##" + id + "_" + values[i])) picked = values[i];
            if (on) ImGui.popStyleColor();
        }
        return picked;
    }

    /** The height of an {@link #actionTile} and the side of its icon. */
    private static final float ACTION_TILE = 22.0f;

    /**
     * A panel's action: its icon and its name, and its command when the display density asks for it. A panel's actions are
     * used too seldom to be known by picture; icons alone are for the tool list and for bars one line high.
     * One that no longer fits on the line goes to the next, so the caller only puts {@code sameLine} between tiles.
     */
    public static boolean actionTile(String id, Identifier icon, String title, String detail, boolean active) {
        ControlDensity density = EditorState.get().controlDensity;
        String label = txt(title);
        String command = density.showsCommand() ? txt(ControlDensity.keywords(ControlDensity.commandIn(detail))) : "";
        float labelW = ImGui.calcTextSize(label).x + 5f;
        float commandW = command.isEmpty() ? 0f : ImGui.calcTextSize(command).x + 6f;
        float width = ACTION_TILE + labelW + commandW;
        wrapFor(width);
        if (!ImGuiFit.growsWithContent()) width = Math.max(ACTION_TILE, Math.min(width, ImGui.getContentRegionAvailX()));

        ImVec2 pos = ImGui.getCursorScreenPos();
        boolean clicked = ImGui.invisibleButton(id, width, ACTION_TILE);
        boolean hovered = ImGui.isItemHovered();
        ImDrawList dl = ImGui.getWindowDrawList();
        int text = EditorStyle.get(EditorStyle.Token.TEXT);
        ground(dl, pos.x, pos.y, width, ACTION_TILE, active, hovered, false);
        drawIcon(dl, icon, pos.x, pos.y, ACTION_TILE, ACTION_TILE, iconTint(active));
        float textY = pos.y + (float) Math.floor((ACTION_TILE - ImGui.getTextLineHeight()) * 0.5f);
        command = ControlDensity.keywordsThatFit(command, width - ACTION_TILE - labelW, s -> ImGui.calcTextSize(s).x);
        dl.pushClipRect(pos.x + ACTION_TILE, pos.y, pos.x + width - 2f, pos.y + ACTION_TILE, true);
        dl.addText(pos.x + ACTION_TILE, textY, ImGuiThemeBridge.abgr(text), label);
        if (!command.isEmpty()) {
            dl.addText(pos.x + ACTION_TILE + labelW, textY,
                ImGuiThemeBridge.abgr(EditorStyle.get(EditorStyle.Token.TEXT_MUTED)), command);
        }
        dl.popClipRect();
        if (hovered) tooltip(title, detail);
        return clicked;
    }

    /** Bordered vertical icon+label card matching BuildPali's Brush Picker cards. */
    public static boolean iconCardButton(String id, Identifier icon, String label, float w, float h, boolean active) {
        ImVec2 pos = ImGui.getCursorScreenPos();
        boolean clicked = ImGui.invisibleButton(id, w, h);
        boolean hovered = ImGui.isItemHovered();

        ImDrawList dl = ImGui.getWindowDrawList();
        ground(dl, pos.x, pos.y, w, h, active, hovered, false);

        drawIcon(dl, icon, pos.x, pos.y + 6f, w, 20f, iconTint(active));
        String lbl = txt(label);
        ImVec2 ts = ImGui.calcTextSize(lbl);
        float tx = pos.x + Math.max(4f, (w - ts.x) * 0.5f);
        dl.addText(tx, pos.y + h - ts.y - 6f, ImGuiThemeBridge.abgr(EditorStyle.get(EditorStyle.Token.TEXT)), lbl);
        return clicked;
    }

    /** A name with its key after it, as every tooltip's first line has them. */
    public static String withKey(String title, String key) {
        return key == null || key.isEmpty() ? title : title + " · " + key;
    }

    /** The editor's hover text: the name and its key on the first line, the {@code /bp} command or a note under it. */
    public static void tooltip(String title, String detail) {
        if ((title == null || title.isBlank()) && (detail == null || detail.isBlank())) return;
        ImGui.beginTooltip();
        if (title != null && !title.isBlank()) {
            ImGui.textUnformatted(txt(withKey(title,
                BuildPaliKeybindingManager.get().hintForCommand(ControlDensity.commandIn(detail)))));
        }
        if (detail != null && !detail.isBlank()) {
            ImGui.pushStyleColor(ImGuiCol.Text, ImGui.getColorU32(ImGuiCol.TextDisabled));
            ImGui.textUnformatted(txt(detail));
            ImGui.popStyleColor();
        }
        ImGui.endTooltip();
    }

    private static final java.util.regex.Pattern MC_COLOR_CODE = java.util.regex.Pattern.compile("§[0-9a-fk-orA-FK-OR]?");

    /** The editor's font has no long dashes or Minecraft section codes and would draw question marks. */
    public static String drawable(String s) {
        if (s == null || s.isEmpty()) return "";
        String cleaned = s.indexOf('§') >= 0 ? MC_COLOR_CODE.matcher(s).replaceAll("") : s;
        return cleaned.replace('\u2014', '-').replace('\u2013', '-');
    }

    public static String txt(String s) {
        String r = s == null ? "" : drawable(s);
        ImGuiContextManager.ensureText(r);
        return r;
    }

    public static String tr(String key) {
        String s = drawable(Text.translatable(key).getString());
        ImGuiContextManager.ensureText(s);
        return s;
    }

    public static String tr(String key, Object... args) {
        if (args != null && args.length == 0) {
            return tr(key);
        }
        String s = drawable(dev.buildpali.gui.platform.fabric.v1_21_1.client.util.GuiText.tr(key, args).getString());
        ImGuiContextManager.ensureText(s);
        return s;
    }

    /**
     * Starts a new line when the next control, {@code width} wide, no longer fits after the one before it, so callers put
     * {@code sameLine} between controls whatever the width of the dock. Bars one line high are left alone.
     */
    public static void wrapFor(float width) {
        if (ImGuiFit.growsWithContent()) return;
        boolean afterAnother = ImGui.getItemRectMaxY() > ImGui.getCursorScreenPosY() + 1f;
        if (!afterAnother || ImGui.getContentRegionAvailX() + 1f >= width) return;
        if (ImGui.getWindowHeight() < 3f * ImGui.getTextLineHeight()) return;
        ImGui.newLine();
    }

    /** {@code text} over as many lines as it needs to be no wider than {@code width}. */
    public static String wrapped(String text, float width) {
        return ImGuiFit.growsWithContent() ? text : WrappedText.wrap(text, width, s -> ImGui.calcTextSize(s).x);
    }

    /** A button as high as a line of text: on the next line when it no longer fits, with its name over several lines when one is too narrow. */
    public static boolean smallButton(String label) {
        ImGuiContextManager.ensureText(label);
        int idAt = label.indexOf("##");
        String name = idAt < 0 ? label : label.substring(0, idAt);
        float padding = 2f * ImGui.getStyle().getFramePaddingX();
        wrapFor(ImGui.calcTextSize(name).x + padding);
        String shown = wrapped(name, Math.max(12f, ImGui.getContentRegionAvailX() - padding));
        ImGuiFit.tallName(shown);
        return ImGui.smallButton(shown + (idAt < 0 ? "##" + label : label.substring(idAt)));
    }

    /** One of several names of which one or more are on: filled while it is. */
    static boolean pill(String label, String id, boolean on) {
        if (on) ImGui.pushStyleColor(ImGuiCol.Button, ImGui.getColorU32(ImGuiCol.ButtonActive));
        boolean clicked = smallButton(txt(label) + id);
        if (on) ImGui.popStyleColor();
        return clicked;
    }

    /** Keeps the next control, {@code width} wide, on this line when it fits; also in a window as wide as its content. */
    static void sameLineIfFits(float width, float spacing) {
        float right = ImGui.getWindowPosX() + ImGui.getWindowContentRegionMaxX();
        if (ImGui.getItemRectMaxX() + spacing + width < right) ImGui.sameLine(0, spacing);
    }

    /** The one button a window is there for, filled with the accent; its other buttons are plain. */
    public static boolean primaryButton(String label) {
        ImGuiContextManager.ensureText(label);
        wrapFor(Math.max(BUTTON_W, textWidthOf(label) + 16f));
        ImGui.pushStyleColor(ImGuiCol.Button, ImGuiThemeBridge.abgr(EditorStyle.get(EditorStyle.Token.CHIP_ARMED)));
        ImGui.pushStyleColor(ImGuiCol.ButtonHovered, ImGuiThemeBridge.abgr(EditorStyle.get(EditorStyle.Token.CHIP_ARMED_HOVERED)));
        ImGui.pushStyleColor(ImGuiCol.Text, ImGuiThemeBridge.abgr(armedText()));
        boolean clicked = ImGui.button(label, Math.max(BUTTON_W, textWidthOf(label) + 16f), BUTTON_H);
        ImGui.popStyleColor(3);
        return clicked;
    }

    /** Moves to where these buttons, side by side, end at the right edge: the last row of a dialog. */
    public static void endButtons(String... labels) {
        float width = 8f * (labels.length - 1);
        for (String label : labels) width += Math.max(BUTTON_W, textWidthOf(label) + 16f);
        float spare = ImGui.getContentRegionAvailX() - width;
        if (spare > 0f && !ImGuiFit.growsWithContent()) ImGui.setCursorPosX(ImGui.getCursorPosX() + spare);
    }

    /** As {@link #primaryButton(String)}, with the command it runs in its tooltip. */
    public static boolean primaryButton(String label, String command) {
        boolean clicked = primaryButton(label);
        if (ImGui.isItemHovered()) tooltip(null, command);
        return clicked;
    }

    /** A plain button as big as {@link #primaryButton}, for the other choices of a window. */
    public static boolean secondaryButton(String label) {
        ImGuiContextManager.ensureText(label);
        wrapFor(Math.max(BUTTON_W, textWidthOf(label) + 16f));
        return ImGui.button(label, Math.max(BUTTON_W, textWidthOf(label) + 16f), BUTTON_H);
    }

    private static final float BUTTON_W = 64f, BUTTON_H = 20f;

    static float textWidthOf(String label) {
        int idAt = label.indexOf("##");
        return ImGui.calcTextSize(idAt < 0 ? label : label.substring(0, idAt)).x;
    }

    /** A checkbox and its name: on the next line when it no longer fits, the name over several lines when one is too narrow. */
    public static boolean checkbox(String label, ImBoolean value) {
        return named(label, shown -> ImGui.checkbox(shown, value));
    }

    /** As {@link #checkbox(String, ImBoolean)}, for a caller that flips the value itself. */
    public static boolean checkbox(String label, boolean value) {
        return checkbox(label, new ImBoolean(value));
    }

    /** A round choice button and its name, as {@link #checkbox(String, ImBoolean)}. */
    public static boolean radioButton(String label, boolean selected) {
        return named(label, shown -> ImGui.radioButton(shown, selected));
    }

    /** A box one line high followed by its name. */
    private static boolean named(String label, java.util.function.Predicate<String> draw) {
        ImGuiContextManager.ensureText(label);
        int idAt = label.indexOf("##");
        String name = idAt < 0 ? label : label.substring(0, idAt);
        float box = ImGui.getFrameHeight() + ImGui.getStyle().getItemInnerSpacingX();
        wrapFor(box + ImGui.calcTextSize(name).x);
        String shown = name.isEmpty() ? name : wrapped(name, Math.max(12f, ImGui.getContentRegionAvailX() - box));
        ImGuiFit.tallName(shown);
        ImGui.pushStyleVar(imgui.flag.ImGuiStyleVar.FrameBorderSize, 1f);
        ImGui.pushStyleColor(ImGuiCol.Border, ImGuiThemeBridge.abgr(EditorStyle.get(EditorStyle.Token.TEXT_MUTED)));
        boolean clicked = draw.test(shown + (idAt < 0 ? "##" + label : label.substring(idAt)));
        ImGui.popStyleColor();
        ImGui.popStyleVar();
        return clicked;
    }

    /** Plain text over as many lines as it needs; a percent sign in it is only a percent sign. */
    public static void paragraph(String text) {
        ImGui.pushTextWrapPos(0f);
        ImGui.textUnformatted(text);
        ImGui.popTextWrapPos();
    }

    /** One line of text in its own colour, such as a warning. */
    public static void colored(float r, float g, float b, float a, String text) {
        ImGui.pushStyleColor(ImGuiCol.Text, r, g, b, a);
        ImGui.textUnformatted(text);
        ImGui.popStyleColor();
    }

    /**
     * One tab of a panel's row: its name, underlined with the accent while it is the open one, dimmed when locked.
     * Names, not icons, tell it apart from the row of icon switches above it.
     */
    public static boolean textTab(String label, boolean open, boolean locked, String requiredNode) {
        ImGui.pushStyleColor(ImGuiCol.Button, 0);
        ImGui.pushStyleColor(ImGuiCol.Text, ImGuiThemeBridge.abgr(EditorStyle.get(
            open ? EditorStyle.Token.TEXT : EditorStyle.Token.TEXT_MUTED)));
        boolean clicked = smallButton(label);
        ImGui.popStyleColor(2);
        if (open) {
            float y = ImGui.getItemRectMaxY() + 1f;
            ImGui.getWindowDrawList().addRectFilled(ImGui.getItemRectMinX(), y, ImGui.getItemRectMaxX(), y + 2f,
                ImGuiThemeBridge.abgr(EditorStyle.get(EditorStyle.Token.ACCENT)));
        }
        if (locked && ImGui.isItemHovered()) {
            tooltip(ClientPermissionStore.lockedText("gui.permission.locked_hint", requiredNode), null);
        }
        return clicked;
    }

    /** Muted text beside or under a control, over several lines when it is long. */
    public static void note(String text) {
        wrapFor(Math.min(ImGui.calcTextSize(text).x, ImGui.getWindowWidth() - 2f * ImGui.getStyle().getWindowPaddingX()));
        ImGui.pushTextWrapPos(ImGuiFit.growsWithContent() ? -1f : 0f);
        ImGui.pushStyleColor(ImGuiCol.Text, ImGui.getColorU32(ImGuiCol.TextDisabled));
        ImGui.textUnformatted(text);
        ImGui.popStyleColor();
        ImGui.popTextWrapPos();
    }

    /** The whole words of {@code text} that fit one line {@code width} wide, for a bar or a closed list entry. */
    public static String firstLine(String text, float width) {
        String lines = wrapped(text, width);
        int end = lines.indexOf('\n');
        return end < 0 ? lines : lines.substring(0, end);
    }

    /** An entry of a list to click: one line of it, and all of it once it is the selected one. */
    public static boolean listRow(String text, String id, boolean selected) {
        return listRow(text, "", id, selected);
    }

    /** The same with what to compare it by (a size, a distance) dimmed at the right end. */
    public static boolean listRow(String text, String value, String id, boolean selected) {
        float avail = ImGui.getContentRegionAvailX(), valueW = value.isEmpty() ? 0f : ImGui.calcTextSize(txt(value)).x;
        float room = value.isEmpty() ? avail : Math.max(40f, avail - valueW - 8f);
        ImVec2 at = ImGui.getCursorScreenPos();
        boolean clicked = ImGui.selectable((selected ? wrapped(txt(text), room) : firstLine(txt(text), room)) + id, selected);
        if (!value.isEmpty()) ImGui.getWindowDrawList().addText(at.x + avail - valueW, at.y, ImGui.getColorU32(ImGuiCol.TextDisabled), txt(value));
        return clicked;
    }

    /** A name at the left and its value ending {@code after} short of the right end (room for a button there). */
    public static void valueRow(String name, String value, float after) {
        float x = ImGui.getCursorPosX(), avail = ImGui.getContentRegionAvailX(), valueW = ImGui.calcTextSize(txt(value)).x;
        boolean beside = ImGui.calcTextSize(txt(name)).x + 8f + valueW + after <= avail;
        note(txt(name));
        if (beside) ImGui.sameLine();
        ImGui.setCursorPosX(Math.max(x, x + avail - after - valueW));
        ImGui.textUnformatted(txt(value));
    }

    /** A thin upright line between two groups of a one-line bar. */
    public static void barDivider() {
        ImGui.sameLine(0, 5f);
        ImVec2 at = ImGui.getCursorScreenPos();
        ImGui.getWindowDrawList().addRectFilled(at.x, at.y + 3f, at.x + 1f, at.y + 17f,
            ImGuiThemeBridge.abgr(EditorStyle.get(EditorStyle.Token.SEPARATOR)));
        ImGui.dummy(1f, 20f);
        ImGui.sameLine(0, 5f);
    }
}
