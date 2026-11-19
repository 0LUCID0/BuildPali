package dev.buildpali.gui.platform.fabric.v1_21_1.client.screen;

import dev.buildpali.gui.platform.fabric.v1_21_1.client.ui.AdaptiveContainer;
import io.wispforest.owo.ui.component.ButtonComponent;
import io.wispforest.owo.ui.component.Components;
import io.wispforest.owo.ui.component.LabelComponent;
import io.wispforest.owo.ui.component.TextBoxComponent;
import io.wispforest.owo.ui.container.Containers;
import io.wispforest.owo.ui.container.FlowLayout;
import io.wispforest.owo.ui.container.ScrollContainer;
import io.wispforest.owo.ui.core.Color;
import io.wispforest.owo.ui.core.Component;
import io.wispforest.owo.ui.core.HorizontalAlignment;
import io.wispforest.owo.ui.core.Insets;
import io.wispforest.owo.ui.core.Positioning;
import io.wispforest.owo.ui.core.Sizing;
import io.wispforest.owo.ui.core.Surface;
import io.wispforest.owo.ui.core.VerticalAlignment;
import net.minecraft.client.MinecraftClient;
import net.minecraft.item.ItemStack;
import net.minecraft.text.Text;
import org.lwjgl.glfw.GLFW;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.Consumer;

import static dev.buildpali.gui.platform.fabric.v1_21_1.client.owo.OwoCompat.size;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.owo.OwoCompat.tooltip;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.owo.OwoCompat.w;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.ui.UIButtonStyler;

/**
 * Picking one thing out of a long list - a brush (37), a shape, a tree or feature, a structure, a biome: a search box,
 * the groups down the left, the things as a grid of icons with their names. Typing filters at once, Enter takes the
 * first match, Esc closes. The panels keep only the current choice and the last few picked ({@link #recent}), so a
 * list this long never sits in a dock.
 */
public final class BuildPaliPickerModal {

    /** One thing to pick: its id (what {@code onPick} gets), its name, its group, its icon. */
    public record Entry(String id, Text label, String group, ItemStack icon) {}

    /** A group down the left: its id (an {@link Entry#group()}) and its name. */
    public record Group(String id, Text label) {}

    private static final int CELL_W = 62, CELL_H = 42, RECENT_MAX = 5;
    private static final Map<String, Deque<String>> RECENT = new HashMap<>();

    /** The last ids picked in the picker {@code key}, newest first. */
    public static List<String> recent(String key) {
        Deque<String> d = RECENT.get(key);
        return d == null ? List.of() : new ArrayList<>(d);
    }

    /** Puts {@code id} first in {@code key}'s recent list (a panel's own pick counts too). */
    public static void remember(String key, String id) {
        if (key == null || id == null || id.isBlank()) return;
        Deque<String> d = RECENT.computeIfAbsent(key, k -> new ArrayDeque<>());
        d.remove(id);
        d.addFirst(id);
        while (d.size() > RECENT_MAX) d.removeLast();
    }

    private final String key;
    private final Text title;
    private final List<Group> groups;
    private List<Entry> entries;
    /** The picker on screen, for {@link #refresh}. */
    private static BuildPaliPickerModal open;
    private final String current;
    private final Consumer<String> onPick;
    private final Runnable onClose;

    private FlowLayout overlay;
    private FlowLayout groupColumn;
    private FlowLayout grid;
    private TextBoxComponent searchBox;
    private String query = "";
    private String group = "";   // "" = all
    private boolean ignoreFirstBackdropClick = true;

    public BuildPaliPickerModal(String key, Text title, List<Group> groups, List<Entry> entries, String current,
                                Consumer<String> onPick, Runnable onClose) {
        this.key = key;
        this.title = title;
        this.groups = groups;
        this.entries = entries;
        this.current = current == null ? "" : current;
        this.onPick = onPick;
        this.onClose = onClose;
    }

    /** New entries for the open picker {@code key} (a list that came from the server after it opened). */
    public static void refresh(String key, List<Entry> entries) {
        BuildPaliPickerModal p = open;
        if (p == null || !p.key.equals(key) || p.grid == null) return;
        p.entries = entries;
        p.rebuildGrid();
    }

    public FlowLayout buildModal() {
        open = this;
        overlay = AdaptiveContainer.screenOverlay();
        overlay.positioning(Positioning.absolute(0, 0));
        overlay.surface(Surface.flat(0x99000000));
        overlay.horizontalAlignment(HorizontalAlignment.CENTER);
        overlay.verticalAlignment(VerticalAlignment.CENTER);
        overlay.mouseDown().subscribe((x, y, btn) -> {
            if (ignoreFirstBackdropClick) {
                ignoreFirstBackdropClick = false;
                return true;
            }
            close();
            return true;
        });

        FlowLayout card = AdaptiveContainer.autoCard(0.62, 0.74, 300, 600, 220, 400);
        card.surface(Surface.flat(0xFA1E1E22).and(Surface.outline(0xFF3A3A44)));
        card.padding(Insets.of(8));
        card.gap(6);
        card.mouseDown().subscribe((x, y, btn) -> {
            ignoreFirstBackdropClick = false;
            return true;
        });
        card.keyPress().subscribe((keyCode, scanCode, modifiers) -> handleKey(keyCode));

        // header: the title, the close button
        FlowLayout header = Containers.horizontalFlow(Sizing.fill(100), Sizing.content());
        header.verticalAlignment(VerticalAlignment.CENTER);
        LabelComponent titleLabel = Components.label(title);
        titleLabel.color(Color.ofArgb(0xFFF4F4F5));
        header.child(w(titleLabel));
        header.child(Components.label(Text.empty()).sizing(Sizing.expand(), Sizing.content()));
        var closeBtn = GuiIconResources.styleCloseButton(Components.button(Text.empty(), b -> close()));
        size(closeBtn, Sizing.fixed(16), Sizing.fixed(16));
        header.child(w(closeBtn));
        card.child(header);

        // the search box: typing filters the grid at once
        searchBox = Components.textBox(Sizing.fill(100), "");
        ((Component) (Object) searchBox).id("picker.search");
        size(searchBox, Sizing.fill(100), Sizing.fixed(18));
        searchBox.setSuggestion(Text.translatable("gui.picker.search").getString());
        searchBox.onChanged().subscribe(v -> {
            query = v == null ? "" : v.trim().toLowerCase(Locale.ROOT);
            searchBox.setSuggestion(query.isEmpty() ? Text.translatable("gui.picker.search").getString() : "");
            rebuildGrid();
        });
        ((Component) (Object) searchBox).keyPress().subscribe((keyCode, scanCode, modifiers) -> handleKey(keyCode));
        card.child(w(searchBox));

        // the groups down the left, the grid beside them
        FlowLayout body = Containers.horizontalFlow(Sizing.fill(100), Sizing.expand());
        body.gap(6);
        groupColumn = Containers.verticalFlow(Sizing.fixed(70), Sizing.content());
        groupColumn.gap(2);
        var groupScroll = Containers.verticalScroll(Sizing.fixed(72), Sizing.fill(100), groupColumn);
        groupScroll.scrollbarThiccness(2);
        body.child(groupScroll);
        grid = Containers.ltrTextFlow(Sizing.fill(100), Sizing.content());
        grid.gap(3);
        var gridScroll = Containers.verticalScroll(Sizing.expand(), Sizing.fill(100), grid);
        gridScroll.scrollbar(ScrollContainer.Scrollbar.vanilla());
        gridScroll.scrollbarThiccness(4);
        body.child(gridScroll);
        card.child(body);

        LabelComponent hint = Components.label(Text.translatable("gui.picker.hint"));
        hint.color(Color.ofArgb(0xFF71717A));
        card.child(w(hint));

        rebuildGroups();
        rebuildGrid();
        overlay.child(card);
        // type at once: the search box takes the keys as soon as the modal is up
        MinecraftClient.getInstance().execute(() -> {
            var fh = overlay.focusHandler();
            if (fh != null) fh.focus((Component) (Object) searchBox, Component.FocusSource.MOUSE_CLICK);
        });
        return overlay;
    }

    private boolean handleKey(int keyCode) {
        if (keyCode == GLFW.GLFW_KEY_ESCAPE) {
            close();
            return true;
        }
        if (keyCode == GLFW.GLFW_KEY_ENTER || keyCode == GLFW.GLFW_KEY_KP_ENTER) {
            List<Entry> shown = filtered();
            if (!shown.isEmpty()) pick(shown.get(0).id());
            return true;
        }
        return false;
    }

    private void rebuildGroups() {
        groupColumn.clearChildren();
        groupColumn.child(groupButton("", Text.translatable("gui.picker.all")));
        for (Group g : groups) groupColumn.child(groupButton(g.id(), g.label()));
    }

    private Component groupButton(String id, Text label) {
        boolean on = id.equals(group);
        var btn = Components.button(label, b -> {
            group = id;
            rebuildGroups();
            rebuildGrid();
        });
        size(btn, Sizing.fixed(70), Sizing.fixed(16));
        btn.renderer(on ? ButtonComponent.Renderer.flat(0xFF1D4ED8, 0xFF2563EB, 0xFF1E40AF)
            : ButtonComponent.Renderer.flat(0xFF26262B, 0xFF34343B, 0xFF1C1C20));
        btn.textShadow(false);
        UIButtonStyler.markCustomRenderer(btn);
        return w(btn);
    }

    /** What the grid shows: the group picked (all: every group in order), narrowed by the search. */
    private List<Entry> filtered() {
        List<Entry> out = new ArrayList<>();
        for (Entry e : entries) {
            if (!group.isEmpty() && !group.equals(e.group())) continue;
            if (!query.isEmpty() && !e.label().getString().toLowerCase(Locale.ROOT).contains(query)
                && !e.id().toLowerCase(Locale.ROOT).contains(query)) continue;
            out.add(e);
        }
        return out;
    }

    private void rebuildGrid() {
        grid.clearChildren();
        List<Entry> shown = filtered();
        if (shown.isEmpty()) {
            LabelComponent none = Components.label(Text.translatable("gui.picker.none", query));
            none.color(Color.ofArgb(0xFF71717A));
            grid.child(w(none));
            return;
        }
        // all, nothing typed: the recent ones first, then each group under its name
        if (group.isEmpty() && query.isEmpty()) {
            List<Entry> recent = new ArrayList<>();
            for (String id : recent(key)) for (Entry e : entries) if (e.id().equals(id)) recent.add(e);
            if (!recent.isEmpty()) {
                grid.child(sectionLabel(Text.translatable("gui.picker.recent")));
                for (Entry e : recent) grid.child(cell(e));
            }
            for (Group g : groups) {
                boolean any = false;
                for (Entry e : shown) {
                    if (!g.id().equals(e.group())) continue;
                    if (!any) grid.child(sectionLabel(g.label()));
                    any = true;
                    grid.child(cell(e));
                }
            }
            return;
        }
        for (Entry e : shown) grid.child(cell(e));
    }

    /** A group's name across the grid's whole width (so the next cell starts a new row). */
    private Component sectionLabel(Text text) {
        LabelComponent l = Components.label(text);
        l.color(Color.ofArgb(0xFF93C5FD));
        l.shadow(false);
        FlowLayout row = Containers.horizontalFlow(Sizing.fill(100), Sizing.content());
        row.padding(Insets.of(3, 1, 1, 0));
        row.child(w(l));
        return row;
    }

    private Component cell(Entry e) {
        boolean cur = e.id().equals(current);
        int bg = cur ? 0xFF1D4ED8 : 0xFF26262B, hover = cur ? 0xFF2563EB : 0xFF35353D;
        FlowLayout c = Containers.verticalFlow(Sizing.fixed(CELL_W), Sizing.fixed(CELL_H));
        c.horizontalAlignment(HorizontalAlignment.CENTER);
        c.verticalAlignment(VerticalAlignment.CENTER);
        c.gap(2);
        c.surface(Surface.flat(bg));
        c.child(Components.item(e.icon()));
        LabelComponent l = Components.label(e.label());
        l.maxWidth(CELL_W - 4);
        l.horizontalTextAlignment(HorizontalAlignment.CENTER);
        l.color(Color.ofArgb(cur ? 0xFFFFFFFF : 0xFFD4D4D8));
        l.shadow(false);
        c.child(w(l));
        c.mouseEnter().subscribe(() -> c.surface(Surface.flat(hover)));
        c.mouseLeave().subscribe(() -> c.surface(Surface.flat(bg)));
        c.mouseDown().subscribe((x, y, btn) -> {
            pick(e.id());
            return true;
        });
        c.id("picker." + e.id());
        tooltip(c, e.label());
        return c;
    }

    private void pick(String id) {
        remember(key, id);
        close();
        if (onPick != null) onPick.accept(id);
    }

    public void close() {
        if (open == this) open = null;
        if (overlay != null && overlay.parent() != null) overlay.parent().removeChild(overlay);
        if (onClose != null) onClose.run();
    }
}
