package dev.buildpali.gui.platform.fabric.v1_21_1.client.imgui.panels;

import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.ClientPermissionStore;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.imgui.IconSize;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.imgui.ImGuiContextManager;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.imgui.ImGuiFit;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.imgui.ImGuiMinecraftOverlay;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.imgui.ImGuiThemeBridge;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.pattern.BlockPatternModel;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.render.BlockColorHelper;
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
import imgui.flag.ImGuiStyleVar;
import imgui.flag.ImGuiInputTextFlags;
import imgui.type.ImFloat;
import imgui.type.ImInt;
import imgui.type.ImString;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.texture.AbstractTexture;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Shared Dear ImGui widgets so every editor panel draws the same surfaces, borders, accent headers, icon tiles and
 * toggles.
 * <p>Icons are 16x16 white line icons drawn from GPU texture IDs.
 * <p>Parts: icon buttons, toggles and tiles · panel headers, banners and toggle rows · pattern bars · stepper sliders
 * and editable number fields · tooltips and translation helpers
 */
public final class ImGuiWidgets {

    private static String activePatternEditId = null;
    private static ImString patternEditBuf = new ImString("", 256);
    private static boolean focusPatternEditPending = false;
    private static int patternEditOpenedFrame = -1;
    private static String activeNumEditId = null;
    private static ImString numEditBuf = new ImString("", 64);

    private ImGuiWidgets() {}

    /** Cancels any active inline material-bar text edit; returns true if one was open. */
    public static boolean cancelPatternEdit() {
        if (activePatternEditId == null) return false;
        activePatternEditId = null;
        focusPatternEditPending = false;
        return true;
    }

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

    /**
     * Proportional Minecraft block pattern bar matching BuildPali's original {@code PatternBar}:
     * colored block segments, queued 3D Minecraft block icons via {@link ImGuiMinecraftOverlay}, and crisp shares.
     */
    public static boolean patternBar(String id, String pattern, float width, float height) {
        float w = Math.max(40f, width);
        float h = Math.max(16f, height);
        ImVec2 pos = ImGui.getCursorScreenPos();
        boolean clicked = ImGui.invisibleButton(id, w, h);
        boolean hovered = ImGui.isItemHovered();

        ImDrawList dl = ImGui.getWindowDrawList();
        int wellBg = EditorStyle.get(EditorStyle.Token.WINDOW_BG);
        int border = EditorStyle.get(hovered ? EditorStyle.Token.ACCENT : EditorStyle.Token.BORDER);
        dl.addRectFilled(pos.x, pos.y, pos.x + w, pos.y + h, ImGuiThemeBridge.abgr(wellBg), 2.0f);

        BlockPatternModel model = new BlockPatternModel();
        model.loadFromPatternString(pattern == null || pattern.isBlank() ? "stone" : pattern);
        double total = model.getTotalWeight();
        List<BlockPatternModel.PatternEntry> entries = model.getEntries();

        List<double[]> segs = new ArrayList<>();
        if (total > 0) {
            float inner = Math.max(1f, w - 2f);
            double acc = 0.0;
            float lastX = 1f;
            int lastShown = -1;
            for (int i = 0; i < entries.size(); i++) {
                if (entries.get(i).getWeight() > 0) lastShown = i;
            }
            for (int i = 0; i < entries.size(); i++) {
                double wt = entries.get(i).getWeight();
                if (wt <= 0) continue;
                acc += wt;
                float right = (i == lastShown) ? (w - 1f) : (1f + Math.round(inner * acc / total));
                if (right > lastX) {
                    segs.add(new double[]{i, lastX, right});
                }
                lastX = right;
            }
        }

        float textH = ImGui.getTextLineHeight();
        int divCol = ImGuiThemeBridge.abgr(EditorStyle.withAlpha(wellBg, 0xAA));
        for (double[] s : segs) {
            int idx = (int) s[0];
            float sx0 = pos.x + (float) s[1];
            float sx1 = pos.x + (float) s[2];
            var entry = entries.get(idx);
            int color = EditorStyle.withAlpha(BlockColorHelper.getColor(entry.getBlockId()), 0xFF);
            dl.addRectFilled(sx0, pos.y + 1f, sx1, pos.y + h - 1f, ImGuiThemeBridge.abgr(color), 0f);
            if ((float) s[2] < w - 1f) {
                dl.addLine(sx1 - 1f, pos.y + 1f, sx1 - 1f, pos.y + h - 1f, divCol, 1.0f);
            }

            float segW = sx1 - sx0;
            float iconPx = Math.min(14f, Math.max(10f, h - 4f));
            String share = shareText(model, entry.getWeight());
            ImVec2 ts = ImGui.calcTextSize(txt(share));
            boolean showText = segW >= ts.x + 4f;
            boolean showIcon = segW >= iconPx + 4f + (showText ? ts.x + 2f : 0f);
            float used = (showIcon ? iconPx : 0f) + (showIcon && showText ? 2f : 0f) + (showText ? ts.x : 0f);
            float left = sx0 + Math.max(2f, (segW - used) * 0.5f);
            if (showIcon) {
                float iy = pos.y + (float) Math.floor((h - iconPx) * 0.5f);
                ImGuiMinecraftOverlay.submitBlock(entry.getBlockId(), left, iy, iconPx);
                left += iconPx + 2f;
            }
            if (showText) {
                float ty = pos.y + (float) Math.floor((h - textH) * 0.5f);
                int fg = EditorStyle.contrastTextOn(color);
                dl.pushClipRect(sx0 + 1f, pos.y + 1f, sx1 - 1f, pos.y + h - 1f, true);
                dl.addText(left, ty, ImGuiThemeBridge.abgr(fg), txt(share));
                dl.popClipRect();
            }
        }
        dl.addRect(pos.x, pos.y, pos.x + w, pos.y + h, ImGuiThemeBridge.abgr(border), 2.0f);
        if (hovered) {
            tooltip(pattern == null || pattern.isBlank() ? "stone" : pattern, tr("gui.pattern.bar.open_tip"));
        }
        return clicked;
    }

    /**
     * Click-to-edit material bar: renders {@link #patternBar} until clicked, then swaps inline to a focused
     * text box. Returns the edited non-blank pattern string on Enter or blur commit, else {@code null}.
     */
    public static String editablePatternBar(String id, String pattern, float width, float height) {
        if (patternEditBuf == null) patternEditBuf = new ImString("", 256);
        if (!id.equals(activePatternEditId)) {
            if (patternBar(id, pattern, width, height)) {
                activePatternEditId = id;
                patternEditBuf.set(pattern == null ? "" : pattern);
                focusPatternEditPending = true;
                patternEditOpenedFrame = ImGui.getFrameCount();
            }
            return null;
        }

        if (focusPatternEditPending) {
            ImGui.setKeyboardFocusHere();
            focusPatternEditPending = false;
        }
        ImGui.setNextItemWidth(Math.max(40f, width));
        int flags = ImGuiInputTextFlags.EnterReturnsTrue | ImGuiInputTextFlags.AutoSelectAll;
        boolean enter = ImGui.inputText("##pat_txt_" + id, patternEditBuf, flags);
        boolean committed = enter || ImGui.isItemDeactivatedAfterEdit();
        if (committed) {
            activePatternEditId = null;
            String next = patternEditBuf.get().trim();
            return next.isEmpty() ? null : next;
        }
        if (!ImGui.isItemActive() && ImGui.getFrameCount() > patternEditOpenedFrame + 2) {
            activePatternEditId = null;
        }
        return null;
    }

    private static String shareText(BlockPatternModel m, double weight) {
        if (BlockPatternModel.integerMode) return String.valueOf(Math.round(weight));
        double pct = m.getTotalWeight() > 0 ? weight / m.getTotalWeight() * 100.0 : 0.0;
        return Math.abs(pct - Math.round(pct)) < 0.05 ? Math.round(pct) + "%" : String.format(Locale.ROOT, "%.1f%%", pct);
    }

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
        dev.buildpali.gui.platform.fabric.v1_21_1.client.ui.ToastNotificationManager.getInstance().showToast(
            dev.buildpali.gui.platform.fabric.v1_21_1.client.util.GuiText.tr("gui.limits.clamped_hint", limit).getString(),
            dev.buildpali.gui.platform.fabric.v1_21_1.client.ui.ToastNotificationManager.ToastType.WARNING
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

    /** {@code value} as {@code fmt} writes it, without the sign of a zero. */
    static String decimal(String fmt, float value) {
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

    /** The editor's font has no long dashes and would draw a question mark; a hyphen says the same. */
    public static String drawable(String s) {
        return s.replace('\u2014', '-').replace('\u2013', '-');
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

    private static float textWidthOf(String label) {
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
