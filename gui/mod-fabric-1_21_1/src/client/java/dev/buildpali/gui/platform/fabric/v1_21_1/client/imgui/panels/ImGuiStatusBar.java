package dev.buildpali.gui.platform.fabric.v1_21_1.client.imgui.panels;

import dev.buildpali.core.logic.network.ProtectionPreviewLimit;
import dev.buildpali.gui.common.toast.ToastQueue;
import dev.buildpali.gui.integration.GuiEditorPackets;
import dev.buildpali.gui.common.camera.ViewportBindings;
import dev.buildpali.gui.common.camera.ViewportBindings.Action;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.gizmo.SelectionGrabHandler;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.config.EditorConfigPersistenceManager;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.imgui.ImGuiFit;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.imgui.ImGuiLayoutState;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.imgui.ImGuiMinecraftOverlay;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.imgui.ImGuiThemeBridge;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.render.GhostStats;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.EditorScreenId;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.GuiIconResources;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.ClientProtectionStore;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.ClipboardGhostStore;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.CurrentMaterial;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.EditorState;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.JobListStore;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.RegistryIdStore;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.tool.BrushToolLogic;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.tool.LeftToolCatalog;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.tool.QuickToolRegistry;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.ui.EditorFixedColors;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.ui.EditorStyle;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.ui.ToastNotificationManager;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.util.LargeNumberFormatter;
import imgui.ImDrawList;
import imgui.ImGui;
import imgui.flag.ImGuiCol;
import imgui.flag.ImGuiCond;
import imgui.flag.ImGuiStyleVar;
import imgui.flag.ImGuiWindowFlags;
import net.minecraft.client.MinecraftClient;
import net.minecraft.util.math.BlockPos;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Consumer;

import static dev.buildpali.gui.platform.fabric.v1_21_1.client.imgui.panels.ImGuiWidgets.tr;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.imgui.panels.ImGuiWidgets.txt;

/**
 * The bar under the viewport: what is being done, what the mouse does, and the state the next edit will meet.
 * Parts:
 * - left: the path of the tool or selection, then the last command
 * - middle: the mouse guide, fixed to the middle of the window
 * - right: widgets, each opening where its value is changed; those that do not fit go under one button
 * - right click: which of them to show
 */
public final class ImGuiStatusBar {

    /** The right side from the inner to the outer end: what comes and goes inside, what is always there outside. */
    enum Widget {
        SYMMETRY("gui.symmetry.header", "flip"),
        MASK("gui.status.widget.mask", "mask"),
        JOBS("gui.panel.monitoring.title", "monitoring"),
        MATERIAL("gui.status.widget.material", "block"),
        PLACE("gui.status.widget.place", "pin"),
        FPS("gui.status.widget.fps", "fps"),
        NOTICES("gui.status.widget.notices", "info");

        final String langKey, icon;

        Widget(String langKey, String icon) {
            this.langKey = langKey;
            this.icon = icon;
        }

        String id() {
            return name().toLowerCase(java.util.Locale.ROOT);
        }
    }

    /** What goes under the button first when the bar is narrow; the running jobs are not here, so they stay. */
    static final List<Widget> LEAST_FIRST = List.of(Widget.FPS, Widget.PLACE, Widget.NOTICES, Widget.MATERIAL, Widget.MASK, Widget.SYMMETRY);

    /** A widget as it stands now: its words, how wide, and whether it asks for attention. */
    private record Shown(Widget widget, String text, float width, boolean warns) {}

    private static final float ICON = 18f, GAP = 8f;
    private static final String GUIDE = "guide";
    private static final long ASK_IDLE_MS = 3000, ASK_BUSY_MS = 1000;

    private long maskAsked, noticesSeen;
    private String commandWas = "";

    /**
     * The widgets that keep their place in {@code room}: the least important leave first until the rest and the button
     * for those that left ({@code more} wide) fit.
     */
    static Set<Widget> fitting(Map<Widget, Float> widths, float room, float more) {
        Set<Widget> kept = new HashSet<>(widths.keySet());
        float total = 0f;
        for (float w : widths.values()) total += w;
        for (Widget w : LEAST_FIRST) {
            boolean none = kept.size() == widths.size();
            if (total + (none ? 0f : more) <= room) break;
            if (kept.remove(w)) total -= widths.get(w);
        }
        return kept;
    }

    /** {@code symmetry} draws the switches of the symmetry; {@code texts} and {@code visible} tell what is shown. */
    public void draw(ImGuiLayoutState.Rect r, EditorState st, Runnable symmetry, Consumer<String> openScreen,
                     Set<String> visible, Map<String, String> texts) {
        ImGui.setNextWindowPos(r.x(), r.y(), ImGuiCond.Always);
        ImGui.setNextWindowSize(r.width(), r.height(), ImGuiCond.Always);
        int flags = ImGuiWindowFlags.NoTitleBar | ImGuiWindowFlags.NoResize | ImGuiWindowFlags.NoMove
            | ImGuiWindowFlags.NoCollapse | ImGuiWindowFlags.NoScrollbar | ImGuiWindowFlags.NoSavedSettings;
        ImGui.pushStyleColor(ImGuiCol.WindowBg, ImGuiThemeBridge.abgr(EditorStyle.get(EditorStyle.Token.STATUS_BAR_BG)));
        ImGui.pushStyleVar(ImGuiStyleVar.WindowPadding, 5f, 2f);
        boolean open = ImGui.begin("##BPStatusBar", flags);
        // the popups are windows of their own and take the padding every other one has
        ImGui.popStyleVar();
        if (open) {
            ImDrawList dl = ImGui.getWindowDrawList();
            float cy = r.y() + (float) Math.floor((r.height() - ImGui.getTextLineHeight()) * 0.5f);
            float iy = r.y() + (r.height() - ICON) * 0.5f;
            float left = r.x() + 5f, end = r.x() + r.width() - 6f;

            List<Shown> shown = widgets(st);
            Map<Widget, Float> widths = new java.util.EnumMap<>(Widget.class);
            for (Shown w : shown) widths.put(w.widget, w.width + GAP);
            // the tool's own name has the first claim on the bar
            List<String> path = path(st);
            float least = ICON + 2f + ImGui.calcTextSize(path.get(path.size() - 1)).x + GAP;
            Set<Widget> kept = fitting(widths, end - left - least, ICON + GAP);
            List<Shown> under = new ArrayList<>(shown);
            under.removeIf(w -> kept.contains(w.widget));
            float right = under.isEmpty() ? 0f : ICON + GAP;
            for (Shown w : shown) if (kept.contains(w.widget)) right += w.width + GAP;
            float rightStart = end - right + GAP;

            float curX = drawPath(dl, st, path, left, rightStart - GAP, iy, cy, texts);
            curX = drawUnchecked(dl, r, st, curX, rightStart, cy, texts);
            curX = drawSimplified(dl, r, curX, rightStart, cy);
            curX = drawLastCommand(dl, r, st, curX, rightStart, cy);
            if (on(st, GUIDE)) drawGuide(dl, r, st, curX, rightStart, iy, cy);

            float x = rightStart;
            if (!under.isEmpty()) {
                hit("more", x, r, ICON, texts);
                if (ImGui.isItemClicked(0)) ImGui.openPopup("##sb_more");
                if (ImGui.isItemHovered()) ImGuiWidgets.tooltip(tr("gui.status.more"), null);
                ImGuiWidgets.drawIcon(dl, GuiIconResources.icon16("list_view"), x, iy, ICON, ICON, EditorStyle.get(EditorStyle.Token.TEXT));
                x += ICON + GAP;
            }
            Widget pressed = null;
            for (Shown w : shown) {
                if (!kept.contains(w.widget)) continue;
                hit(w.widget.id(), x, r, w.width, texts);
                texts.put("status." + w.widget.id(), w.text);
                if (ImGui.isItemClicked(0)) pressed = w.widget;
                if (ImGui.isItemHovered()) ImGuiWidgets.tooltip(tr(w.widget.langKey), detail(w, st));
                drawWidget(dl, w, st, x, iy, cy);
                x += w.width + GAP;
            }
            if (ImGuiFit.beginPopup("##sb_more")) {
                visible.add("status.more");
                for (Shown w : under) {
                    if (ImGui.menuItem(tr(w.widget.langKey) + "##sbm_" + w.widget.id(), w.text)) pressed = w.widget;
                }
                ImGuiFit.endPopup();
            }
            if (pressed != null) press(pressed, st, openScreen);
            if (ImGui.isWindowHovered() && ImGui.isMouseClicked(1)) ImGui.openPopup("##sb_choose");
            if (ImGuiFit.beginPopup("##sb_choose")) {
                visible.add("status.choose");
                drawChoice(st);
                ImGuiFit.endPopup();
            }
            if (ImGuiFit.beginPopup("##sb_symmetry")) {
                visible.add("status.symmetry");
                symmetry.run();
                ImGuiFit.endPopup();
            }
            if (ImGuiFit.beginPopup("##sb_notices")) {
                visible.add("status.notices");
                drawNotices();
                ImGuiFit.endPopup();
            }
        }
        ImGuiFit.end();
        ImGui.popStyleColor();
    }

    /** An invisible button over a widget, and where it is for the harness. */
    private static void hit(String id, float x, ImGuiLayoutState.Rect r, float width, Map<String, String> texts) {
        ImGui.setCursorScreenPos(x, r.y() + 1f);
        ImGui.invisibleButton("##sb_" + id, width, r.height() - 2f);
        texts.put("status.at." + id, (x + width * 0.5f) + " " + (r.y() + r.height() * 0.5f));
    }

    private static boolean on(EditorState st, String id) {
        return !List.of(st.hiddenStatusWidgets.split(",")).contains(id);
    }

    private static boolean on(EditorState st, Widget w) {
        return w == Widget.FPS ? st.showFps : on(st, w.id());
    }

    private List<Shown> widgets(EditorState st) {
        List<Shown> out = new ArrayList<>();
        if (on(st, Widget.SYMMETRY) && st.anyMirror()) out.add(shown(Widget.SYMMETRY, st.mirrorSummary().trim(), false));
        if (on(st, Widget.MASK)) {
            long now = System.currentTimeMillis();
            // at once after a command of the editor, which may have set it; now and then for one typed in chat
            String command = GuiEditorPackets.lastExecutedCommand();
            if (now - maskAsked >= ASK_IDLE_MS || !command.equals(commandWas)) {
                commandWas = command;
                maskAsked = now;
                RegistryIdStore.request("global_mask");
            }
            if (!globalMask().isEmpty() || brushMask(st)) out.add(new Shown(Widget.MASK, mask(st), ICON, false));
        }
        if (on(st, Widget.JOBS)) {
            List<JobListStore.Job> jobs = JobListStore.jobs();
            boolean busy = !jobs.isEmpty() || JobListStore.waiting() > 0;
            JobListStore.requestIfStale(busy ? ASK_BUSY_MS : ASK_IDLE_MS);
            if (busy) {
                String text = (jobs.isEmpty() ? 0 : jobs.get(0).percent()) + "%";
                int others = Math.max(0, jobs.size() - 1) + JobListStore.waiting();
                if (others > 0) text += " +" + others;
                // as wide as it will get, so that counting up does not shift what stands beside it
                float width = Math.max(ImGui.calcTextSize("100%").x, ImGui.calcTextSize(text).x);
                out.add(new Shown(Widget.JOBS, text, ICON + 2f + width, false));
            }
        }
        if (on(st, Widget.MATERIAL)) {
            String raw = CurrentMaterial.get();
            String label = txt(materialLabel(raw));
            float width = 5f + 16f + 4f + ImGui.calcTextSize(label).x + 6f;
            out.add(new Shown(Widget.MATERIAL, raw, width, false));
        }
        MinecraftClient mc = MinecraftClient.getInstance();
        if (on(st, Widget.PLACE) && mc.player != null) {
            BlockPos p = mc.player.getBlockPos();
            String text = txt(p.getX() + ", " + p.getY() + ", " + p.getZ());
            // one width, so that walking does not shift what stands beside it
            float width = Math.max(ImGui.calcTextSize("-00000, -00, -00000").x, ImGui.calcTextSize(text).x);
            out.add(new Shown(Widget.PLACE, text, ICON + 2f + width, false));
        }
        if (on(st, Widget.FPS)) {
            out.add(new Shown(Widget.FPS, String.valueOf(mc.getCurrentFps()), ICON + 2f + ImGui.calcTextSize("0000").x, false));
        }
        if (on(st, Widget.NOTICES)) {
            long unseen = ToastNotificationManager.getInstance().getToastQueue().recent().stream()
                .filter(n -> n.id() > noticesSeen && n.level().compareTo(ToastQueue.Level.WARNING) >= 0).count();
            out.add(new Shown(Widget.NOTICES, unseen > 0 ? String.valueOf(unseen) : "", ICON, unseen > 0));
        }
        return out;
    }

    private static Shown shown(Widget w, String text, boolean warns) {
        String t = txt(text);
        return new Shown(w, t, ICON + 2f + ImGui.calcTextSize(t).x, warns);
    }

    private static String globalMask() {
        List<String> mask = RegistryIdStore.get("global_mask");
        return mask.isEmpty() ? "" : mask.get(0);
    }

    /** The brush's own mask counts only while a brush is in the hand. */
    private static boolean brushMask(EditorState st) {
        return "left_brush".equals(st.activeTool) && st.brushMask != null && !st.brushMask.isBlank();
    }

    private static String mask(EditorState st) {
        return brushMask(st) ? st.brushMask : globalMask();
    }

    private static String detail(Shown w, EditorState st) {
        return switch (w.widget) {
            case MASK -> (globalMask().isEmpty() ? "" : tr("gui.status.mask_global", globalMask()))
                + (brushMask(st) ? (globalMask().isEmpty() ? "" : "\n") + tr("gui.status.mask_brush", st.brushMask) : "");
            case JOBS -> {
                List<JobListStore.Job> jobs = JobListStore.jobs();
                yield jobs.isEmpty() ? w.text : jobs.get(0).name() + " " + w.text;
            }
            case NOTICES -> w.warns ? tr("gui.status.notices_unseen", w.text) : null;
            default -> w.text;
        };
    }

    /** Short readable label for the bottom bar material chip. */
    static String materialLabel(String raw) {
        if (raw == null || raw.isBlank()) return "air";
        String s = raw.trim();
        int paren = s.indexOf('(');
        if (paren > 0 && s.indexOf(',') > paren) {
            return shorten(s.substring(0, paren).trim() + "(\u2026)", 16);
        }
        String[] parts = s.split(",");
        String first = parts[0].trim();
        int pct = first.indexOf('%');
        if (pct >= 0 && pct + 1 < first.length()) first = first.substring(pct + 1).trim();
        if (first.startsWith("minecraft:")) first = first.substring("minecraft:".length());
        int br = first.indexOf('[');
        if (br > 0) first = first.substring(0, br);
        String base = shorten(first, 14);
        return parts.length > 1 ? base + " +" + (parts.length - 1) : base;
    }

    private static String shorten(String text, int maxChars) {
        return text.length() <= maxChars ? text : text.substring(0, Math.max(1, maxChars - 1)) + "\u2026";
    }

    private static void drawWidget(ImDrawList dl, Shown w, EditorState st, float x, float iy, float cy) {
        if (w.widget == Widget.MATERIAL) {
            String label = txt(materialLabel(w.text));
            float y0 = iy - 1f, y1 = iy + ICON + 1f;
            dl.addRectFilled(x, y0, x + w.width, y1,
                ImGuiThemeBridge.abgr(EditorStyle.get(EditorStyle.Token.PILL_BG)), 3f);
            dl.addRect(x, y0, x + w.width, y1,
                ImGuiThemeBridge.abgr(EditorStyle.get(EditorStyle.Token.BORDER)), 3f);
            ImGuiMinecraftOverlay.submitBlock(w.text, x + 5f, iy + 1f, 16f);
            dl.addText(x + 5f + 16f + 4f, cy, ImGuiThemeBridge.abgr(EditorStyle.get(EditorStyle.Token.TEXT)), label);
            return;
        }
        int color = EditorStyle.get(EditorStyle.Token.TEXT);
        String icon = w.widget.icon;
        if (w.widget == Widget.FPS) {
            int fps = MinecraftClient.getInstance().getCurrentFps();
            color = fps >= 45 ? EditorStyle.get(EditorStyle.Token.TEXT_MUTED)
                : fps >= 25 ? EditorStyle.semanticWarningText() : EditorStyle.semanticDangerText();
        } else if (w.widget == Widget.NOTICES) {
            color = w.warns ? EditorStyle.semanticWarningText() : EditorStyle.get(EditorStyle.Token.TEXT_MUTED);
            if (w.warns) icon = "warning";
        }
        ImGuiWidgets.drawIcon(dl, GuiIconResources.icon16(icon), x, iy, ICON, ICON, color);
        if (w.width > ICON) dl.addText(x + ICON + 2f, cy, ImGuiThemeBridge.abgr(color), w.text);
    }

    private void press(Widget w, EditorState st, Consumer<String> openScreen) {
        switch (w) {
            case SYMMETRY -> ImGui.openPopup("##sb_symmetry");
            case MASK -> openScreen.accept(brushMask(st) ? "mask_builder.brush" : EditorScreenId.MASK_BUILDER.id);
            case JOBS -> openScreen.accept(EditorScreenId.MONITORING.id);
            case MATERIAL -> openScreen.accept(EditorScreenId.PATTERN.id);
            case NOTICES -> ImGui.openPopup("##sb_notices");
            case PLACE, FPS -> { }
        }
    }

    /** What the right click lists: everything the bar can show, ticked when it does. */
    private static void drawChoice(EditorState st) {
        for (Widget w : Widget.values()) {
            if (w == Widget.FPS) continue;
            choice(st, w.id(), tr(w.langKey));
        }
        choice(st, GUIDE, tr("gui.status.widget.guide"));
        if (ImGui.menuItem(tr("gui.status.widget.command") + "##sbc_command", "", st.showCommandInStatusBar)) {
            st.showCommandInStatusBar = !st.showCommandInStatusBar;
            EditorConfigPersistenceManager.autoSaveSettings();
        }
        if (ImGui.menuItem(tr("gui.status.widget.fps") + "##sbc_fps", "", st.showFps)) {
            st.showFps = !st.showFps;
            EditorConfigPersistenceManager.autoSaveSettings();
        }
    }

    private static void choice(EditorState st, String id, String name) {
        if (ImGui.menuItem(name + "##sbc_" + id, "", on(st, id))) toggle(st, id);
    }

    /** Hides a part of the bar, or shows it again. */
    public static void toggle(EditorState st, String id) {
        List<String> hidden = new ArrayList<>(List.of(st.hiddenStatusWidgets.split(",")));
        hidden.remove("");
        if (!hidden.remove(id)) hidden.add(id);
        st.hiddenStatusWidgets = String.join(",", hidden);
        EditorConfigPersistenceManager.autoSaveSettings();
    }

    private void drawNotices() {
        List<ToastQueue.ToastItem> recent = ToastNotificationManager.getInstance().getToastQueue().recent();
        if (recent.isEmpty()) {
            ImGuiWidgets.note(tr("gui.status.notices_none"));
            return;
        }
        noticesSeen = recent.get(0).id();
        for (ToastQueue.ToastItem n : recent) {
            int color = switch (n.level()) {
                case ERROR -> EditorStyle.semanticDangerText();
                case WARNING -> EditorStyle.semanticWarningText();
                default -> EditorStyle.get(EditorStyle.Token.TEXT);
            };
            ImGui.pushStyleColor(ImGuiCol.Text, ImGuiThemeBridge.abgr(color));
            ImGui.textUnformatted(WrappedText.wrap(txt(n.message()), 240f, s -> ImGui.calcTextSize(s).x));
            ImGui.popStyleColor();
        }
    }

    /** The tool's group, the tool and its size or the selection's; without a tool the selection alone. */
    static List<String> path(EditorState st) {
        List<String> out = new ArrayList<>();
        if (st.entityWorkspace) {
            out.add(txt(st.entityPlacing ? tr("gui.entity.workspace.status_place", ImGuiEntityPanels.kindName(st.displayKind))
                : tr("gui.entity.workspace.status_pick")));
            return out;
        }
        String tool = st.activeTool == null ? "" : st.activeTool;
        LeftToolCatalog.ToolItem item = LeftToolCatalog.ITEMS.stream()
            .filter(i -> LeftToolCatalog.isItemActive(i, st)).findFirst().orElse(null);
        QuickToolRegistry.QuickTool quick = QuickToolRegistry.activeTool(st);
        if (item != null) {
            out.add(tr(item.category().langKey));
            out.add(tr(item.labelKey()));
        } else if ("left_brush".equals(tool)) {   // a brush that is only in the full list
            String family = BrushToolLogic.familyOf(st.brushType);
            boolean paints = "paint".equals(family) || "scatter".equals(family);
            out.add(tr((paints ? LeftToolCatalog.Category.PAINT : LeftToolCatalog.Category.SCULPT).langKey));
            out.add(tr("gui.panel.brush.mode." + st.brushType));
        } else if ("shape".equals(tool)) {
            out.add(tr(LeftToolCatalog.Category.SHAPE.langKey));
            // a hollow shape is its solid one's name with an h before it
            String type = st.shapePreviewType;
            out.add(tr("gui.panel.shape." + (type.startsWith("h") ? type.substring(1) : type)));
        } else if (quick != null) {
            out.add(tr(quick.langKey()));
        }
        if ("left_brush".equals(tool)) out.add(txt(String.valueOf(st.brushRadius)));
        else if ("shape".equals(tool)) out.add(txt(String.valueOf(st.shapePreviewRadius)));
        boolean selects = QuickToolRegistry.isSelectionTool(tool);
        if (out.isEmpty()) out.add(tr("gui.cat.select"));
        else if (!selects) return out;
        String size = selectionSize(st);
        out.add(size.isEmpty() ? tr("gui.status.no_selection") : size);
        return out;
    }

    private static String selectionSize(EditorState st) {
        BlockPos a = st.selectionPos1, b = st.selectionPos2;
        if (a == null || b == null) return "";
        int w = Math.abs(b.getX() - a.getX()) + 1, h = Math.abs(b.getY() - a.getY()) + 1, d = Math.abs(b.getZ() - a.getZ()) + 1;
        return txt(w + "×" + h + "×" + d + " (" + LargeNumberFormatter.format((long) w * h * d) + ")");
    }

    /** The path, and the selection beside a tool that does not select; when short of room the group goes, then the tool. */
    private static float drawPath(ImDrawList dl, EditorState st, List<String> path, float x, float end, float iy, float cy,
                                  Map<String, String> texts) {
        int text = ImGuiThemeBridge.abgr(EditorStyle.get(EditorStyle.Token.TEXT));
        String tool = st.activeTool == null ? "" : st.activeTool;
        String icon = st.entityWorkspace ? "armor_stand" : tool.isBlank() || QuickToolRegistry.isSelectionTool(tool) ? "selection"
            : "left_brush".equals(tool) ? "brush" : "shape".equals(tool) ? "shapes" : "tools";
        ImGuiWidgets.drawIcon(dl, GuiIconResources.icon16(icon), x, iy, ICON, ICON, EditorStyle.get(EditorStyle.Token.TEXT));
        x += ICON + 2f;
        List<String> parts = new ArrayList<>(path);
        String words = String.join(" > ", parts);
        while (parts.size() > 1 && x + ImGui.calcTextSize(words).x > end) {
            parts.remove(0);
            words = String.join(" > ", parts);
        }
        dl.addText(x, cy, text, words);
        texts.put("status.path", words);
        x += ImGui.calcTextSize(words).x + GAP;
        String size = selectionSize(st);
        boolean told = tool.isBlank() && !st.entityWorkspace || QuickToolRegistry.isSelectionTool(tool);
        if (told || size.isEmpty() || x + ICON + 2f + ImGui.calcTextSize(size).x > end) return x;
        ImGuiWidgets.drawIcon(dl, GuiIconResources.icon16("selection"), x, iy, ICON, ICON, EditorStyle.get(EditorStyle.Token.TEXT_MUTED));
        dl.addText(x + ICON + 2f, cy, text, size);
        return x + ICON + 2f + ImGui.calcTextSize(size).x + GAP;
    }

    /** That a part of the selection was not asked of the claim mod: without it, no hatching would read as free land. */
    private static float drawUnchecked(ImDrawList dl, ImGuiLayoutState.Rect r, EditorState st, float x, float end, float cy,
                                       Map<String, String> texts) {
        if (!ClientProtectionStore.unchecked(st.selectionPos1, st.selectionPos2)) return x;
        String whole = txt(tr("gui.status.land_unchecked"));
        String text = ImGui.calcTextSize(whole).x + 12f + GAP <= end - x ? whole : "?";   // a narrow bar still says something
        float width = ImGui.calcTextSize(text).x + 12f;
        texts.put("status.land_unchecked", text);
        ImGui.setCursorScreenPos(x, r.y() + 2f);
        ImGui.invisibleButton("##sb_land_unchecked", width, Math.max(14f, r.height() - 4f));
        if (ImGui.isItemHovered()) {
            ImGuiWidgets.tooltip(whole, tr("gui.status.land_unchecked_tip", ProtectionPreviewLimit.MAX_SIDE));
        }
        dl.addRectFilled(x, r.y() + 2f, x + width, r.y() + r.height() - 2f, ImGuiThemeBridge.abgr(EditorFixedColors.Semantic.WARNING_BG), 2.5f);
        dl.addText(x + 6f, cy, ImGuiThemeBridge.abgr(EditorFixedColors.Semantic.WARNING_TEXT), text);
        return x + width + GAP;
    }

    /** One line while a large ghost is drawn as its outer surface only, or a dragged one lacks blocks. */
    private static float drawSimplified(ImDrawList dl, ImGuiLayoutState.Rect r, float x, float end, float cy) {
        boolean partial = ClipboardGhostStore.isDragPartial() && SelectionGrabHandler.isGrabbing();
        if (!partial && !GhostStats.isSimplifiedActive() || end - x < 110f) return x;
        String text = txt(partial ? tr("gui.status.ghost_partial")
            : tr("gui.status.ghost_simplified", GhostStats.simplifiedBlocks(), GhostStats.simplifiedThreshold()));
        float width = Math.min(200f, ImGui.calcTextSize(text).x + 12f);
        if (end - x < width + GAP) return x;
        dl.addRectFilled(x, r.y() + 2f, x + width, r.y() + r.height() - 2f, ImGuiThemeBridge.abgr(EditorFixedColors.Semantic.WARNING_BG), 2.5f);
        dl.pushClipRect(x + 4f, r.y() + 2f, x + width - 4f, r.y() + r.height() - 2f, true);
        dl.addText(x + 6f, cy, ImGuiThemeBridge.abgr(EditorFixedColors.Semantic.WARNING_TEXT), text);
        dl.popClipRect();
        return x + width + GAP;
    }

    /** The last /bp command, which a click copies: all of it when the bar has room, else its first words. */
    private static float drawLastCommand(ImDrawList dl, ImGuiLayoutState.Rect r, EditorState st, float x, float end, float cy) {
        String command = st.showCommandInStatusBar ? GuiEditorPackets.lastExecutedCommand() : "";
        if (command.isEmpty() || end - x < 90f) return x;
        String words = ImGuiWidgets.firstLine(txt(command), Math.min(end - x - 20f, 160f));
        float width = ImGui.calcTextSize(words).x + 12f;
        ImGui.setCursorScreenPos(x, r.y() + 2f);
        if (ImGui.invisibleButton("##sb_last_cmd", width, Math.max(14f, r.height() - 4f))) {
            MinecraftClient.getInstance().keyboard.setClipboard(command);
            st.showToast(tr("gui.toast.copied", command), false);
        }
        boolean hovered = ImGui.isItemHovered();
        if (hovered) ImGuiWidgets.tooltip(command, tr("gui.status.cmd_copy_tip"));
        int ground = EditorStyle.get(hovered ? EditorStyle.Token.BUTTON_HOVERED : EditorStyle.Token.ACTIVITY_BAR);
        dl.addRectFilled(x, r.y() + 2f, x + width, r.y() + r.height() - 2f, ImGuiThemeBridge.abgr(ground), 2.5f);
        dl.addText(x + 6f, cy, ImGuiThemeBridge.abgr(EditorStyle.get(EditorStyle.Token.TEXT)), words);
        return x + width + GAP;
    }

    /** Sorts mouse actions by button order (left, right, middle, wheel) and then modifier bits. */
    static Action[] sortedGuide(Action[] actions, java.util.function.ToIntFunction<Action> chordOf) {
        Action[] sorted = actions.clone();
        java.util.Arrays.sort(sorted, java.util.Comparator
            .comparingInt((Action a) -> chordOf.applyAsInt(a) & 3)
            .thenComparingInt(a -> chordOf.applyAsInt(a) & ~3));
        return sorted;
    }

    /** What the mouse does, fixed to the middle of the window so that it never moves while editing. */
    private static void drawGuide(ImDrawList dl, ImGuiLayoutState.Rect r, EditorState st, float from, float to, float iy, float cy) {
        Action[] guide = sortedGuide(new Action[]{Action.USE, Action.LOOK, Action.PAN, Action.ZOOM},
            a -> ViewportBindings.get(st.controlScheme, st.viewportBindings, a));
        for (int shown = guide.length; shown >= 2; shown -= 2) {
            float total = 0f;
            for (int i = 0; i < shown; i++) total += mouseGuide(dl, st, guide[i], 0f, 0f, 0f, false);
            float x = r.x() + (float) Math.floor((r.width() - total) * 0.5f);
            if (x < from + GAP || x + total > to - GAP) continue;
            for (int i = 0; i < shown; i++) x += mouseGuide(dl, st, guide[i], x, iy, cy, true);
            return;
        }
    }

    /** One mouse action with the button and keys it is on; returns the width it takes, drawn or only measured. */
    private static float mouseGuide(ImDrawList dl, EditorState st, Action action, float x, float iy, float cy, boolean draw) {
        int chord = ViewportBindings.get(st.controlScheme, st.viewportBindings, action);
        String keys = ((chord & 8) != 0 ? "Ctrl+" : "") + ((chord & 16) != 0 ? "Alt+" : "") + ((chord & 4) != 0 ? "Shift+" : "");
        String label = tr(action.langKey);
        float keysW = ImGui.calcTextSize(keys).x;
        if (draw) {
            String icon = switch (chord & 3) {
                case 0 -> "mouse_left";
                case 1 -> "mouse_right";
                case 2 -> "mouse_middle";
                default -> "mouse_wheel";
            };
            int muted = EditorStyle.get(EditorStyle.Token.TEXT_MUTED);
            dl.addText(x, cy, ImGuiThemeBridge.abgr(muted), keys);
            ImGuiWidgets.drawIcon(dl, GuiIconResources.icon16(icon), x + keysW, iy, ICON, ICON, muted);
            dl.addText(x + keysW + ICON + 2f, cy, ImGuiThemeBridge.abgr(muted), label);
        }
        return keysW + ICON + 2f + ImGui.calcTextSize(label).x + GAP;
    }
}
