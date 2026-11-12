package dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.command;

import dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.BuildPaliOwoMainScreen;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.GuiIconResources;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.MainScreenGlobalKeyHandler;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.ScreenDimRenderer;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.color.PaletteHistoryStore;

import dev.buildpali.gui.platform.fabric.v1_21_1.client.chat.CommandAutoCompleteHelper;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.palette.CommandAssist;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.palette.PaletteCatalog;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.palette.PaletteEntry;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.ui.AdaptiveContainer;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.ui.EditorFixedColors.Semantic;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.ui.EditorStyle;
import io.wispforest.owo.ui.component.ButtonComponent;
import io.wispforest.owo.ui.component.Components;
import io.wispforest.owo.ui.component.LabelComponent;
import io.wispforest.owo.ui.component.TextBoxComponent;
import io.wispforest.owo.ui.container.Containers;
import io.wispforest.owo.ui.container.FlowLayout;
import io.wispforest.owo.ui.core.Color;
import io.wispforest.owo.ui.core.Component;
import io.wispforest.owo.ui.core.HorizontalAlignment;
import io.wispforest.owo.ui.core.Insets;
import io.wispforest.owo.ui.core.Sizing;
import io.wispforest.owo.ui.core.Surface;
import io.wispforest.owo.ui.core.VerticalAlignment;
import net.minecraft.client.MinecraftClient;
import net.minecraft.text.Text;
import org.lwjgl.glfw.GLFW;

import java.util.ArrayList;
import java.util.List;

import static dev.buildpali.gui.platform.fabric.v1_21_1.client.owo.OwoCompat.size;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.owo.OwoCompat.w;

/**
 * The command palette (Ctrl+P, the search box at the top): the way to everything that isn't a tool in hand. Typing
 * lists what matches at once - operations on the selection (each opens its small window), selection work, tools
 * (switched on), panels, /bp commands - by kind, best match first; ↑↓ picks, Enter runs, Esc closes. Empty, it shows
 * the recent ones and the kinds (a kind shows only its own). A command ("/..." or "> ...") shows its arguments still
 * to come with the next one marked, what's wrong with it so far, and the completions for the word being typed (Tab
 * takes the picked one); Enter runs it.
 */
public final class BuildPaliCommandPaletteModal {

    private static final int TOOLBAR_HEIGHT = 28;
    private static final int ROW_HEIGHT = 17;
    private static final double CARD_RATIO = 0.55;
    private static final int CARD_MIN = 240, CARD_MAX = 580;

    private final BuildPaliOwoMainScreen mainScreen;
    private final Runnable onClose;
    private FlowLayout overlay;
    private boolean ignoreFirstBackdropClick;
    private String query;
    private TextBoxComponent queryBox;
    private LabelComponent hintLabel, errorLabel;
    private FlowLayout list, chips;
    private List<PaletteEntry> entries = List.of();
    private PaletteEntry.Kind kindFilter;

    /** What the list holds now: entries, or completions of the command being typed. */
    private final List<Runnable> rowActions = new ArrayList<>();
    private final List<FlowLayout> rows = new ArrayList<>();
    private final List<CommandAutoCompleteHelper.SuggestionItem> completions = new ArrayList<>();
    private int selected;
    private int refreshSerial;

    public BuildPaliCommandPaletteModal(BuildPaliOwoMainScreen mainScreen, String initialQuery, Runnable onClose) {
        this.mainScreen = mainScreen;
        this.onClose = onClose;
        this.query = initialQuery == null ? "" : initialQuery;
    }

    public FlowLayout buildModal() {
        // the whole window, placed at its corner: a fill(100) child of the root flow went below the editor's
        // header and ran off the bottom of the screen
        overlay = AdaptiveContainer.screenOverlay();
        overlay.positioning(io.wispforest.owo.ui.core.Positioning.absolute(0, 0));
        overlay.surface(Surface.BLANK);   // the editor behind is dimmed already (ScreenDimRenderer)
        overlay.horizontalAlignment(HorizontalAlignment.CENTER);
        overlay.verticalAlignment(VerticalAlignment.TOP);
        overlay.padding(Insets.of(TOOLBAR_HEIGHT + 10, 0, 0, 0));
        ignoreFirstBackdropClick = true;
        overlay.mouseDown().subscribe((x, y, btn) -> {
            if (ignoreFirstBackdropClick) {
                ignoreFirstBackdropClick = false;
                return true;
            }
            closeModal();
            return true;
        });

        try {
            entries = mainScreen == null ? List.of() : PaletteCatalog.entries(mainScreen);
        } catch (Throwable t) {
            entries = List.of();
        }

        FlowLayout card = AdaptiveContainer.fluidCard(CARD_RATIO, CARD_MIN, CARD_MAX);
        card.surface(Surface.flat(0xFA1E1E22));
        card.padding(Insets.of(8));
        card.gap(4);
        card.mouseDown().subscribe((x, y, btn) -> true);

        FlowLayout inputRow = Containers.horizontalFlow(Sizing.fill(100), Sizing.content());
        inputRow.verticalAlignment(VerticalAlignment.CENTER);
        inputRow.gap(6);
        queryBox = Components.textBox(Sizing.expand(), this.query);
        size(queryBox, Sizing.expand(), Sizing.fixed(18));
        queryBox.setMaxLength(256);
        queryBox.setSuggestion(this.query.isEmpty() ? Text.translatable("gui.palette.search_hint").getString() : "");
        queryBox.onChanged().subscribe(value -> {
            this.query = value == null ? "" : value;
            queryBox.setSuggestion(this.query.isEmpty() ? Text.translatable("gui.palette.search_hint").getString() : "");
            selected = 0;
            refresh();
        });
        ((Component) (Object) queryBox).id("palette.input");
        inputRow.child(w(queryBox));
        var closeBtn = dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.GuiIconResources.styleCloseButton(
            Components.button(Text.empty(), b -> closeModal())
        );
        size(closeBtn, Sizing.fixed(18), Sizing.fixed(18));
        inputRow.child(w(closeBtn));
        card.child(inputRow);

        hintLabel = Components.label(Text.empty());
        hintLabel.color(Color.ofArgb(0xFFA1A1AA));
        hintLabel.id("palette.hint");
        hintLabel.horizontalSizing(Sizing.fill(100));
        card.child(w(hintLabel));
        errorLabel = Components.label(Text.empty());
        errorLabel.color(Color.ofArgb(0xFFF87171));
        errorLabel.id("palette.error");
        errorLabel.horizontalSizing(Sizing.fill(100));
        card.child(w(errorLabel));

        list = Containers.verticalFlow(Sizing.fill(100), Sizing.content());
        list.gap(1);
        list.id("palette.list");
        card.child(list);

        chips = Containers.ltrTextFlow(Sizing.fill(100), Sizing.content());
        chips.gap(3);
        card.child(chips);

        LabelComponent keys = Components.label(Text.translatable("gui.palette.keys"));
        keys.color(Color.ofArgb(0xFF71717A));
        keys.horizontalSizing(Sizing.fill(100));
        card.child(w(keys));

        refresh();
        overlay.child(card);
        MinecraftClient.getInstance().execute(() -> {
            var fh = overlay.focusHandler();
            if (fh != null) fh.focus((Component) (Object) queryBox, Component.FocusSource.MOUSE_CLICK);
            queryBox.setCursorToEnd(false);
        });
        return overlay;
    }

    // ── what the list shows ──

    /** The command text the query stands for ("/bp edit set" for "> edit set"), or null when it isn't a command. */
    private String commandText() {
        String q = query.stripLeading();
        if (q.startsWith(">")) return "/bp " + q.substring(1).stripLeading();
        if (q.startsWith("/")) return q;
        return null;
    }

    private void refresh() {
        int serial = ++refreshSerial;
        list.clearChildren();
        rows.clear();
        rowActions.clear();
        completions.clear();
        hintLabel.text(Text.empty());
        errorLabel.text(Text.empty());
        String cmd = commandText();
        if (cmd != null) {
            showCommand(cmd, serial);
            chips.clearChildren();
            return;
        }
        String q = query.trim();
        PaletteEntry.Kind only = kindFilter;
        if (q.startsWith("@")) {
            only = PaletteEntry.Kind.PANEL;
            q = q.substring(1).trim();
        }
        if (q.isEmpty() && only == null) {
            showRecent();
        } else {
            List<PaletteEntry> hits = PaletteCatalog.search(entries, q, only, 40);
            PaletteEntry.Kind last = null;
            int shown = 0;
            for (PaletteEntry e : hits) {
                if (shown >= maxRows()) break;
                if (e.kind() != last) {
                    list.child(groupLabel(Text.translatable(e.kind().labelKey).getString()));
                    last = e.kind();
                }
                addEntryRow(e, false);
                shown++;
            }
            if (hits.isEmpty()) {
                list.child(groupLabel(Text.translatable("gui.palette.no_match").getString()));
                // a bare line still runs as a /bp command, as the palette did before
                String asCommand = "/bp " + q;
                if (!q.isEmpty()) addRow(dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.GuiIconResources.icon16("command"),
                    asCommand, Text.translatable("gui.palette.run_as_command").getString(), () -> runCommand(asCommand));
            }
        }
        rebuildChips();
        highlight();
    }

    private void showRecent() {
        List<String> recent = PaletteHistoryStore.getRecent();
        int shown = 0;
        for (String r : recent) {
            if (shown >= 5) break;
            if (shown == 0) list.child(groupLabel(Text.translatable("gui.palette.recent").getString()));
            if (r.startsWith("entry:")) {
                PaletteEntry e = PaletteCatalog.byId(entries, r.substring(6));
                if (e == null) continue;
                addEntryRow(e, true);
            } else {
                String c = r.startsWith("/") ? r : "/" + r;
                addRow(dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.GuiIconResources.icon16("command"), c,
                    Text.translatable("gui.palette.kind.command").getString(), () -> setQuery(c.endsWith(" ") ? c : c + " "));
            }
            shown++;
        }
        if (shown == 0) list.child(groupLabel(Text.translatable("gui.palette.empty_hint").getString()));
    }

    /** A command being typed: its arguments to come, what's wrong, and the completions for the word at the end. */
    private void showCommand(String cmd, int serial) {
        CommandAssist.Hint found = null;
        try {
            found = CommandAssist.of(cmd);
        } catch (Throwable ignored) { }
        final CommandAssist.Hint hint = found;
        if (hint != null) {
            net.minecraft.text.MutableText ht = Text.literal(hint.typed().trim());
            if (!hint.next().isEmpty()) {
                ht.append(Text.literal(" " + hint.next()).styled(s -> s.withColor(EditorStyle.get(EditorStyle.Token.ACCENT))));
            }
            if (!hint.rest().isEmpty()) {
                ht.append(Text.literal(" " + hint.rest()));
            }
            hintLabel.text(ht);
            if (hint.error() != null) errorLabel.text(Text.literal(hint.error()));
        }
        list.child(groupLabel(Text.translatable("gui.palette.completions").getString()));
        try {
            CommandAutoCompleteHelper.getSuggestions(cmd, cmd.length()).thenAccept(items ->
                MinecraftClient.getInstance().execute(() -> {
                    if (serial != refreshSerial) return;   // typed on since
                    int shown = 0;
                    for (var item : items) {
                        if (shown >= maxRows()) break;
                        if (!matchesTyped(cmd, item)) continue;   // a provider that offers all it has, typed or not
                        completions.add(item);
                        String text = item.displayText.startsWith("/") ? item.displayText.substring(1) : item.displayText;
                        // on the right: what the subcommand takes after its name, else what the completion says of itself
                        String takes = hint == null ? null : hint.choices().get(item.insertText);
                        String right = takes != null && !takes.isEmpty() ? takes : item.tooltip == null ? "" : item.tooltip;
                        addRow(null, text, right, () -> accept(item));
                        rows.get(rows.size() - 1).id("palette.completion");
                        shown++;
                    }
                    if (shown == 0) list.child(groupLabel(Text.translatable("gui.palette.no_completions").getString()));
                    highlight();
                }));
        } catch (Throwable ignored) { }
    }

    /** Whether a completion fits the word it replaces: it starts with it, or a part after ':' or '_' does (as chat matches). */
    private static boolean matchesTyped(String cmd, CommandAutoCompleteHelper.SuggestionItem item) {
        int start = Math.max(0, Math.min(item.start, cmd.length())), end = Math.max(start, Math.min(item.end, cmd.length()));
        String word = cmd.substring(start, end).toLowerCase(java.util.Locale.ROOT);
        if (word.isEmpty()) return true;
        String text = item.insertText.toLowerCase(java.util.Locale.ROOT);
        return text.startsWith(word) || text.contains(":" + word) || text.contains("_" + word);
    }

    private Component groupLabel(String text) {
        LabelComponent l = Components.label(Text.literal(text));
        l.color(Color.ofArgb(0xFF71717A));
        FlowLayout row = Containers.horizontalFlow(Sizing.fill(100), Sizing.content());
        row.padding(Insets.of(3, 1, 2, 0));
        row.child(w(l));
        return row;
    }

    private void addEntryRow(PaletteEntry e, boolean withKind) {
        String right = withKind ? Text.translatable(e.kind().labelKey).getString() : e.description();
        addRow(e.icon(), e.label(), right, () -> runEntry(e));
        rows.get(rows.size() - 1).id("palette.row." + e.id());
    }

    private void addRow(net.minecraft.util.Identifier icon, String label, String right, Runnable action) {
        FlowLayout row = Containers.horizontalFlow(Sizing.fill(100), Sizing.fixed(16));
        row.verticalAlignment(VerticalAlignment.CENTER);
        row.gap(5);
        row.padding(Insets.of(0, 4, 0, 4));
        if (icon != null) {
            FlowLayout ic = Containers.horizontalFlow(Sizing.fixed(12), Sizing.fixed(12));
            ic.surface((ctx, c) -> {
                ctx.getMatrices().push();
                ctx.getMatrices().translate(c.x(), c.y(), 0);
                ctx.getMatrices().scale(0.75f, 0.75f, 1f);
                dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.GuiIconResources.draw(ctx, icon, 0, 0, 0xFFCDD4E6);
                ctx.getMatrices().pop();
            });
            row.child(ic);
        }
        // the text fits the card's width: the name first, what's on the right in what is left
        var font = MinecraftClient.getInstance().textRenderer;
        int room = rowWidth() - 8 - (icon != null ? 17 : 0);
        String nameText = font.trimToWidth(label, room);
        int left = room - font.getWidth(nameText) - 10;
        LabelComponent name = Components.label(Text.literal(nameText));
        name.color(Color.ofArgb(0xFFF4F4F5));
        name.shadow(false);
        row.child(w(name));
        row.child(Containers.horizontalFlow(Sizing.expand(), Sizing.fixed(1)));
        if (right != null && !right.isEmpty() && left > 24) {
            String r = font.trimToWidth(right, left);
            if (r.length() < right.length()) r = font.trimToWidth(right, left - font.getWidth("…")) + "…";
            LabelComponent desc = Components.label(Text.literal(r));
            desc.color(Color.ofArgb(0xFF8B8B95));
            desc.shadow(false);
            row.child(w(desc));
        }
        int index = rows.size();
        row.mouseDown().subscribe((x, y, b) -> {
            selected = index;
            action.run();
            return true;
        });
        rows.add(row);
        rowActions.add(action);
        list.child(row);
    }

    /** As many rows as fit under the input, the hint lines and the kinds (at least 4). */
    private static int maxRows() {
        var scr = MinecraftClient.getInstance().currentScreen;
        int h = scr == null ? 480 : scr.height;
        return Math.max(4, Math.min(12, (h - TOOLBAR_HEIGHT - 10 - 110) / ROW_HEIGHT));
    }

    /** The list's width: the card's less its padding. */
    private static int rowWidth() {
        return AdaptiveContainer.resolveResponsiveWidth(CARD_RATIO, CARD_MIN, CARD_MAX) - 16;
    }

    private void highlight() {
        if (rows.isEmpty()) return;
        selected = Math.max(0, Math.min(selected, rows.size() - 1));
        for (int i = 0; i < rows.size(); i++) rows.get(i).surface(i == selected ? Surface.flat(0xFF1D4ED8) : Surface.BLANK);
    }

    private void rebuildChips() {
        chips.clearChildren();
        if (!query.trim().isEmpty() && kindFilter == null) return;
        chips.child(chip(Text.translatable("gui.palette.kind.all").getString(), kindFilter == null, () -> kindFilter = null));
        for (PaletteEntry.Kind k : PaletteEntry.Kind.values()) {
            int n = 0;
            for (PaletteEntry e : entries) if (e.kind() == k) n++;
            if (n == 0) continue;
            chips.child(chip(Text.translatable(k.labelKey).getString() + " · " + n, kindFilter == k, () -> kindFilter = k));
        }
    }

    private Component chip(String label, boolean on, Runnable pick) {
        var b = Components.button(Text.literal(label), btn -> {
            pick.run();
            selected = 0;
            refresh();
        });
        size(b, Sizing.content(), Sizing.fixed(14));
        b.renderer(ButtonComponent.Renderer.flat(on ? 0xFF1D4ED8 : 0xFF282830, on ? 0xFF2563EB : 0xFF3A3A42, 0xFF1A1A1E));
        b.textShadow(false);
        return w(b);
    }

    // ── keys and running (the screen hands the palette its keys first: MainScreenGlobalKeyHandler) ──

    public boolean handleKey(int keyCode) {
        switch (keyCode) {
            case GLFW.GLFW_KEY_ESCAPE -> closeModal();
            case GLFW.GLFW_KEY_DOWN -> {
                selected = rows.isEmpty() ? 0 : (selected + 1) % rows.size();
                highlight();
            }
            case GLFW.GLFW_KEY_UP -> {
                selected = rows.isEmpty() ? 0 : (selected - 1 + rows.size()) % rows.size();
                highlight();
            }
            case GLFW.GLFW_KEY_TAB -> {
                if (commandText() != null && selected < completions.size()) accept(completions.get(selected));
                else if (selected < rowActions.size()) rowActions.get(selected).run();
            }
            case GLFW.GLFW_KEY_ENTER, GLFW.GLFW_KEY_KP_ENTER -> runQuery();
            default -> {
                return false;
            }
        }
        return true;
    }

    /** Enter: a command runs as typed; otherwise the picked row runs. */
    public void runQuery() {
        String cmd = commandText();
        if (cmd != null) {
            runCommand(cmd);
            return;
        }
        String q = query.trim();
        if (q.startsWith(":")) {   // coordinates: as before
            closeModal();
            CommandCenterRouter.run(mainScreen, CommandCenterRouter.route(q));
            return;
        }
        if (selected < rowActions.size()) {
            rowActions.get(selected).run();
            return;
        }
        if (!q.isEmpty()) runCommand("/bp " + q);
    }

    private void runEntry(PaletteEntry e) {
        PaletteHistoryStore.push("entry:" + e.id());
        if (e.command() != null) {
            setQuery(e.command());   // a command takes its arguments in the input
            return;
        }
        closeModal();
        if (e.run() != null) e.run().run();
    }

    private void runCommand(String cmd) {
        String c = cmd.trim();
        if (c.isEmpty() || c.equals("/")) return;
        PaletteHistoryStore.push(c);
        closeModal();
        if (mainScreen != null) CommandCenterRouter.run(mainScreen, CommandCenterRouter.route(c));
    }

    /** The picked completion in place of the word it completes. */
    private void accept(CommandAutoCompleteHelper.SuggestionItem item) {
        String cmd = commandText();
        if (cmd == null) return;
        int start = Math.max(0, Math.min(item.start, cmd.length())), end = Math.max(start, Math.min(item.end, cmd.length()));
        String next = cmd.substring(0, start) + item.insertText + cmd.substring(end);
        setQuery(next.endsWith(" ") ? next : next + " ");
    }

    private void setQuery(String text) {
        query = text;
        queryBox.setText(text);
        queryBox.setCursorToEnd(false);
        selected = 0;
        refresh();
    }

    public void closeModal() {
        if (overlay != null && overlay.parent() != null) overlay.parent().removeChild(overlay);
        if (onClose != null) onClose.run();
    }
}
