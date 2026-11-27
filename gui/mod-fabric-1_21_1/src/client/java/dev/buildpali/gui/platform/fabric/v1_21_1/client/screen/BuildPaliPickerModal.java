package dev.buildpali.gui.platform.fabric.v1_21_1.client.screen;

import dev.buildpali.gui.platform.fabric.v1_21_1.client.ui.AdaptiveContainer;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.ui.EditorStyle;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.ui.EditorStyle.Token;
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
import io.wispforest.owo.ui.core.Sizing;
import io.wispforest.owo.ui.core.VerticalAlignment;
import net.minecraft.client.MinecraftClient;
import net.minecraft.item.ItemStack;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import net.minecraft.util.Identifier;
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

    /**
     * One thing to pick: its id (what {@code onPick} gets), its name, its group, and its icon: an item, or one of the
     * editor's 16 px line icons ({@code lineIcon}, for actions such as brushes, which no block or item shows).
     */
    public record Entry(String id, Text label, String group, ItemStack icon, Identifier lineIcon) {
        public Entry(String id, Text label, String group, ItemStack icon) {
            this(id, label, group, icon, null);
        }
    }

    /** A group down the left: its id (an {@link Entry#group()}) and its name. */
    public record Group(String id, Text label) {}

    private static final int CELL_W = 62, CELL_H = 56, RECENT_MAX = 5;   // 56: an icon and three lines of name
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
    private final List<Entry> displayedOrder = new ArrayList<>();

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
        overlay = ModalChrome.backdrop(this::close);

        FlowLayout card = ModalChrome.styleCard(AdaptiveContainer.autoCard(0.62, 0.74, 300, 600, 220, 400));
        card.padding(Insets.of(8));
        card.keyPress().subscribe((keyCode, scanCode, modifiers) -> handleKey(keyCode));

        // header: the title, the close button
        card.child(ModalChrome.headerBlock(title, null, null, this::close));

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
        hint.color(Color.ofArgb(EditorStyle.get(Token.TEXT_MUTED)));
        hint.horizontalSizing(Sizing.fill(100));
        card.child(w(hint));

        rebuildGroups();
        rebuildGrid();
        overlay.child(card);
        // type at once: the search box takes the keys as soon as the modal is up
        MinecraftClient.getInstance().execute(this::focusSearchBox);
        return overlay;
    }

    private void focusSearchBox() {
        var fh = overlay != null ? overlay.focusHandler() : null;
        if (fh != null && searchBox != null) {
            fh.focus((Component) (Object) searchBox, Component.FocusSource.MOUSE_CLICK);
        }
    }

    private boolean handleKey(int keyCode) {
        if (keyCode == GLFW.GLFW_KEY_ESCAPE) {
            close();
            return true;
        }
        if (keyCode == GLFW.GLFW_KEY_ENTER || keyCode == GLFW.GLFW_KEY_KP_ENTER) {
            if (!displayedOrder.isEmpty()) pick(displayedOrder.get(0).id());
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
        var btn = Components.button(EditorStyle.styledButtonText(label, on), b -> {
            group = id;
            rebuildGroups();
            rebuildGrid();
            focusSearchBox();
        });
        size(btn, Sizing.fixed(70), Sizing.fixed(16));
        btn.renderer(EditorStyle.chip(on));
        btn.textShadow(false);
        UIButtonStyler.markCustomRenderer(btn);
        tooltip(btn, label);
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
        displayedOrder.clear();
        List<Entry> shown = filtered();
        if (shown.isEmpty()) {
            Text msg = entries.isEmpty() && query.isEmpty()
                    ? Text.translatable("gui.picker.loading")
                    : Text.translatable("gui.picker.none", query);
            LabelComponent none = Components.label(msg);
            none.horizontalSizing(Sizing.fill(100));
            none.color(Color.ofArgb(EditorStyle.get(Token.TEXT_MUTED)));
            grid.child(w(none));
            return;
        }
        // all, nothing typed: the recent ones first, then each group under its name
        if (group.isEmpty() && query.isEmpty()) {
            List<Entry> recent = new ArrayList<>();
            for (String id : recent(key)) for (Entry e : entries) if (e.id().equals(id)) recent.add(e);
            if (!recent.isEmpty()) {
                grid.child(sectionLabel(Text.translatable("gui.picker.recent")));
                for (Entry e : recent) {
                    displayedOrder.add(e);
                    grid.child(cell(e));
                }
            }
            for (Group g : groups) {
                boolean any = false;
                for (Entry e : shown) {
                    if (!g.id().equals(e.group())) continue;
                    if (!any) grid.child(sectionLabel(g.label()));
                    any = true;
                    displayedOrder.add(e);
                    grid.child(cell(e));
                }
            }
            return;
        }
        for (Entry e : shown) {
            displayedOrder.add(e);
            grid.child(cell(e));
        }
    }

    /** A group's name across the grid's whole width (so the next cell starts a new row). */
    private Component sectionLabel(Text text) {
        LabelComponent l = Components.label(text);
        l.color(Color.ofArgb(EditorStyle.get(Token.TEXT_MUTED)));
        l.shadow(false);
        FlowLayout row = Containers.horizontalFlow(Sizing.fill(100), Sizing.content());
        row.padding(Insets.of(3, 1, 1, 0));
        row.child(w(l));
        return row;
    }

    private Component cell(Entry e) {
        boolean cur = e.id().equals(current);
        boolean[] hovered = {false};
        FlowLayout c = Containers.verticalFlow(Sizing.fixed(CELL_W), Sizing.fixed(CELL_H));
        c.horizontalAlignment(HorizontalAlignment.CENTER);
        c.verticalAlignment(VerticalAlignment.CENTER);
        c.gap(2);
        c.surface((ctx, comp) -> {
            int bg = cur
                    ? EditorStyle.get(hovered[0] ? Token.CHIP_ARMED_HOVERED : Token.CHIP_ARMED)
                    : EditorStyle.get(hovered[0] ? Token.BUTTON_HOVERED : Token.SECTION_BG);
            int border = cur ? EditorStyle.get(Token.ACCENT)
                    : EditorStyle.get(hovered[0] ? Token.BORDER : Token.SEPARATOR);
            int hi = EditorStyle.blend(bg, EditorStyle.get(Token.TEXT), EditorStyle.isLightTheme() ? 0.16f : 0.06f);
            EditorStyle.drawChamferedFrame(ctx, comp.x(), comp.y(), comp.width(), comp.height(), bg, border, hi);
        });
        if (e.lineIcon() != null) {
            FlowLayout icon = Containers.horizontalFlow(Sizing.fixed(GuiIconResources.SIZE), Sizing.fixed(GuiIconResources.SIZE));
            int tint = cur ? EditorStyle.contrastTextOn(EditorStyle.get(Token.CHIP_ARMED)) : EditorStyle.get(Token.TEXT);
            icon.surface((ctx, comp) -> GuiIconResources.draw(ctx, e.lineIcon(), comp.x(), comp.y(), tint));
            c.child(icon);
        } else {
            c.child(Components.item(e.icon()));
        }
        LabelComponent l = Components.label(e.label());
        l.maxWidth(CELL_W - 4);
        l.horizontalTextAlignment(HorizontalAlignment.CENTER);
        l.color(Color.ofArgb(cur ? EditorStyle.contrastTextOn(EditorStyle.get(Token.CHIP_ARMED)) : EditorStyle.get(Token.TEXT)));
        l.shadow(false);
        c.child(w(l));
        c.mouseEnter().subscribe(() -> hovered[0] = true);
        c.mouseLeave().subscribe(() -> hovered[0] = false);
        c.mouseDown().subscribe((x, y, btn) -> {
            if (btn != 0) return false;
            pick(e.id());
            return true;
        });
        c.id("picker." + e.id());
        tooltip(c, e.id().indexOf(':') >= 0 ? e.label().copy().append(Text.literal("\n" + e.id()).formatted(Formatting.GRAY)) : e.label());
        return c;
    }

    private void pick(String id) {
        remember(key, id);
        close();
        if (onPick != null) onPick.accept(id);
    }

    void clearOpenReference() {
        if (open == this) open = null;
    }

    public void close() {
        clearOpenReference();
        if (overlay != null && overlay.parent() != null) overlay.parent().removeChild(overlay);
        if (onClose != null) onClose.run();
    }
}
