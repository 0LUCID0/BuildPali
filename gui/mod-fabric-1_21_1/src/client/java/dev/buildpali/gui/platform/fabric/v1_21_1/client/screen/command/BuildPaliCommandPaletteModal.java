package dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.command;

import dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.BuildPaliOwoMainScreen;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.GuiIconResources;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.ModalChrome;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.color.PaletteHistoryStore;

import dev.buildpali.gui.platform.fabric.v1_21_1.client.chat.CommandAutoCompleteHelper;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.palette.CommandAssist;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.palette.PaletteCatalog;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.palette.PaletteEntry;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.ui.AdaptiveContainer;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.ui.EditorStyle;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.ui.EditorStyle.Token;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.ui.UIButtonStyler;
import io.wispforest.owo.ui.component.ButtonComponent;
import io.wispforest.owo.ui.component.Components;
import io.wispforest.owo.ui.component.LabelComponent;
import io.wispforest.owo.ui.component.TextBoxComponent;
import io.wispforest.owo.ui.container.Containers;
import io.wispforest.owo.ui.container.FlowLayout;
import io.wispforest.owo.ui.core.Color;
import io.wispforest.owo.ui.core.Component;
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
import java.util.Locale;
import net.minecraft.text.MutableText;
import net.minecraft.util.Identifier;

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
    private String query;
    private TextBoxComponent queryBox;
    private LabelComponent hintLabel, errorLabel;
    private FlowLayout list, chips;
    private List<PaletteEntry> entries = List.of();
    private PaletteEntry.Kind kindFilter;

    /** What the list holds now: entries, or completions of the command being typed. */
    private final List<Runnable> rowActions = new ArrayList<>();
    private final List<CommandPaletteRowHelper.PaletteRow> rows = new ArrayList<>();
    private final List<CommandAutoCompleteHelper.SuggestionItem> completions = new ArrayList<>();
    private int selected;
    private int refreshSerial;

    public BuildPaliCommandPaletteModal(BuildPaliOwoMainScreen mainScreen, String initialQuery, Runnable onClose) {
        this.mainScreen = mainScreen;
        this.onClose = onClose;
        this.query = initialQuery == null ? "" : initialQuery;
    }

    public FlowLayout buildModal() {
        overlay = ModalChrome.backdropTop(TOOLBAR_HEIGHT + 10, this::closeModal);

        try {
            entries = mainScreen == null ? List.of() : PaletteCatalog.entries(mainScreen);
        } catch (Throwable t) {
            entries = List.of();
        }

        FlowLayout card = ModalChrome.styleCard(AdaptiveContainer.fluidCard(CARD_RATIO, CARD_MIN, CARD_MAX));
        card.padding(Insets.of(8));
        card.gap(4);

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
        var closeBtn = GuiIconResources.styleCloseButton(Components.button(Text.empty(), b -> closeModal()));
        size(closeBtn, Sizing.fixed(ModalChrome.CLOSE_SIZE), Sizing.fixed(ModalChrome.CLOSE_SIZE));
        inputRow.child(w(closeBtn));
        card.child(inputRow);

        hintLabel = Components.label(Text.empty());
        hintLabel.color(Color.ofArgb(EditorStyle.get(Token.TEXT_MUTED)));
        hintLabel.id("palette.hint");
        hintLabel.horizontalSizing(Sizing.fill(100));
        card.child(w(hintLabel));
        errorLabel = Components.label(Text.empty());
        errorLabel.color(Color.ofArgb(EditorStyle.semanticDangerText()));
        errorLabel.id("palette.error");
        errorLabel.horizontalSizing(Sizing.fill(100));
        card.child(w(errorLabel));
        card.child(ModalChrome.separator());

        list = Containers.verticalFlow(Sizing.fill(100), Sizing.content());
        list.gap(1);
        list.id("palette.list");
        card.child(list);

        chips = Containers.ltrTextFlow(Sizing.fill(100), Sizing.content());
        chips.gap(3);
        card.child(chips);

        LabelComponent keys = Components.label(Text.translatable("gui.palette.keys"));
        keys.color(Color.ofArgb(EditorStyle.get(Token.TEXT_MUTED)));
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
            int budget = maxRows();
            for (PaletteEntry e : hits) {
                if (shown >= budget) break;
                if (e.kind() != last) {
                    list.child(CommandPaletteRowHelper.groupLabel(Text.translatable(e.kind().labelKey).getString()));
                    last = e.kind();
                    if (budget > 2) budget--;
                    if (shown >= budget) break;
                }
                addEntryRow(e, false);
                shown++;
            }
            if (hits.isEmpty()) {
                list.child(CommandPaletteRowHelper.groupLabel(Text.translatable("gui.palette.no_match").getString()));
                String asCommand = "/bp " + q;
                if (!q.isEmpty()) addRow(GuiIconResources.icon16("command"),
                    asCommand, Text.translatable("gui.palette.run_as_command").getString(), () -> runCommand(asCommand));
            }
        }
        rebuildChips();
        highlight();
    }

    private void showRecent() {
        List<PaletteCatalog.RecentItem> items = PaletteCatalog.resolveRecent(PaletteHistoryStore.getRecent(), entries, 5);
        if (items.isEmpty()) {
            list.child(CommandPaletteRowHelper.groupLabel(Text.translatable("gui.palette.empty_hint").getString()));
            return;
        }
        list.child(CommandPaletteRowHelper.groupLabel(Text.translatable("gui.palette.recent").getString()));
        for (PaletteCatalog.RecentItem item : items) {
            if (item.entry() != null) {
                addEntryRow(item.entry(), true);
            } else {
                String c = item.command();
                addRow(GuiIconResources.icon16("command"), c,
                    Text.translatable("gui.palette.kind.command").getString(), () -> setQuery(c.endsWith(" ") ? c : c + " "));
            }
        }
    }

    /** A command being typed: its arguments to come, what's wrong, and the completions for the word at the end. */
    private void showCommand(String cmd, int serial) {
        CommandAssist.Hint found = null;
        try {
            found = CommandAssist.of(cmd);
        } catch (Throwable ignored) { }
        final CommandAssist.Hint hint = found;
        if (hint != null) {
            MutableText ht = Text.literal(hint.typed().trim());
            if (!hint.next().isEmpty()) {
                ht.append(Text.literal(" " + hint.next()).styled(s -> s.withColor(EditorStyle.get(Token.ACCENT))));
            }
            if (!hint.rest().isEmpty()) {
                ht.append(Text.literal(" " + hint.rest()));
            }
            hintLabel.text(ht);
            if (hint.error() != null) errorLabel.text(Text.literal(hint.error()));
        }
        list.child(CommandPaletteRowHelper.groupLabel(Text.translatable("gui.palette.completions").getString()));
        try {
            CommandAutoCompleteHelper.getSuggestions(cmd, cmd.length()).thenAccept(items ->
                MinecraftClient.getInstance().execute(() -> {
                    if (serial != refreshSerial) return;
                    int shown = 0;
                    for (var item : items) {
                        if (shown >= maxRows()) break;
                        if (!matchesTyped(cmd, item)) continue;
                        completions.add(item);
                        String text = item.displayText.startsWith("/") ? item.displayText.substring(1) : item.displayText;
                        String takes = hint == null ? null : hint.choices().get(item.insertText);
                        String right = takes != null && !takes.isEmpty() ? takes : item.tooltip == null ? "" : item.tooltip;
                        addRow(null, text, right, () -> accept(item));
                        rows.get(rows.size() - 1).root().id("palette.completion");
                        shown++;
                    }
                    if (shown == 0) list.child(CommandPaletteRowHelper.groupLabel(Text.translatable("gui.palette.no_completions").getString()));
                    highlight();
                }));
        } catch (Throwable ignored) { }
    }

    /** Whether a completion fits the word it replaces: it starts with it, or a part after ':' or '_' does (as chat matches). */
    private static boolean matchesTyped(String cmd, CommandAutoCompleteHelper.SuggestionItem item) {
        int start = Math.max(0, Math.min(item.start, cmd.length())), end = Math.max(start, Math.min(item.end, cmd.length()));
        String word = cmd.substring(start, end).toLowerCase(Locale.ROOT);
        if (word.isEmpty()) return true;
        String text = item.insertText.toLowerCase(Locale.ROOT);
        return text.startsWith(word) || text.contains(":" + word) || text.contains("_" + word);
    }

    private void addEntryRow(PaletteEntry e, boolean withKind) {
        String right = withKind ? Text.translatable(e.kind().labelKey).getString() : e.description();
        addRow(e.icon(), e.label(), right, () -> runEntry(e));
        rows.get(rows.size() - 1).root().id("palette.row." + e.id());
    }

    private void addRow(Identifier icon, String label, String right, Runnable action) {
        int index = rows.size();
        var built = CommandPaletteRowHelper.buildRow(index, () -> selected, rowWidth(), icon, label, right, () -> {
            selected = index;
            action.run();
        });
        rows.add(built);
        rowActions.add(action);
        list.child(built.root());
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
        CommandPaletteRowHelper.highlightRows(rows, selected);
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
        return CommandPaletteRowHelper.chip(label, on, () -> {
            pick.run();
            selected = 0;
            refresh();
            focusQueryBox();
        });
    }

    private void focusQueryBox() {
        var fh = overlay != null ? overlay.focusHandler() : null;
        if (fh != null && queryBox != null) {
            fh.focus((Component) (Object) queryBox, Component.FocusSource.MOUSE_CLICK);
            queryBox.setCursorToEnd(false);
        }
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
                if (commandText() != null && selected < completions.size()) {
                    accept(completions.get(selected));
                } else if (!rows.isEmpty()) {
                    selected = (selected + 1) % rows.size();
                    highlight();
                }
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
        focusQueryBox();
    }

    public void closeModal() {
        if (overlay != null && overlay.parent() != null) overlay.parent().removeChild(overlay);
        if (onClose != null) onClose.run();
    }
}
