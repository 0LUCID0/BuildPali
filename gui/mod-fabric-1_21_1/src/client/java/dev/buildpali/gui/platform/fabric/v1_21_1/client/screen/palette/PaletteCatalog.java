package dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.palette;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.tree.CommandNode;
import com.mojang.brigadier.tree.LiteralCommandNode;
import dev.buildpali.gui.common.search.FuzzyMatcher;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.EditorScreenId;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.EditorUiSurface;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.GuiIconResources;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.command.CommandCenterRouter;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.AliasListStore;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.EditorState;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.tool.QuickToolRegistry;
import net.minecraft.client.MinecraftClient;
import net.minecraft.command.CommandSource;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;
import net.minecraft.util.Language;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.TreeSet;

/**
 * Everything the command palette can find: quick tools, selection work sections, right panels,
 * popups/modals/windows (by screen ID, translated label, Hangul chosung, and keywords), user aliases,
 * and server {@code /bp} commands.
 */
public final class PaletteCatalog {

    private PaletteCatalog() {}

    public static List<PaletteEntry> entries(EditorUiSurface screen) {
        List<PaletteEntry> out = new ArrayList<>();
        addScreens(out, screen);
        addCommands(out);
        addAliases(out);
        return out;
    }

    private static void addAliases(List<PaletteEntry> out) {
        for (var a : AliasListStore.get()) {
            out.add(new PaletteEntry(PaletteEntry.Kind.COMMAND, "alias:" + a.name(), a.usage(), a.name() + " alias",
                Text.translatable("gui.palette.alias_owner", a.owner()).getString(), GuiIconResources.icon16("command"),
                "/bp " + a.name() + " ", null));
        }
    }

    private static String localizedKeywords(String id) {
        if (id == null || id.isEmpty()) return "";
        String key = "gui.palette.kw." + id.toLowerCase(Locale.ROOT);
        Language lang = Language.getInstance();
        return lang != null && lang.hasTranslation(key) ? " " + lang.get(key) : "";
    }

    private static void addScreens(List<PaletteEntry> out, EditorUiSurface screen) {
        for (QuickToolRegistry.QuickTool qt : QuickToolRegistry.TOOLS) {
            String label = Text.translatable(qt.langKey()).getString();
            out.add(new PaletteEntry(PaletteEntry.Kind.TOOL, "tool:" + qt.id(), label,
                qt.id().replace('.', ' ') + " " + qt.icon() + localizedKeywords(qt.id()), "",
                GuiIconResources.icon16(qt.icon()), null, () -> {
                    EditorState st = EditorState.get();
                    qt.activate().accept(st);
                    if (screen != null) screen.openScreen(qt.id());
                }));
        }
        String[][] selTools = {
            {"region_select", "gui.sel.mode.box", "marquee"},
            {"magic_select", "gui.sel.mode.magic", "magic"},
            {"freehand_select", "gui.sel.mode.free", "freehand"},
            {"lasso_select", "gui.sel.mode.lasso", "lasso"},
            {"ruler", "gui.sel.mode.ruler", "ruler"}
        };
        for (String[] tool : selTools) {
            String toolId = tool[0];
            String label = Text.translatable(tool[1]).getString();
            out.add(new PaletteEntry(PaletteEntry.Kind.SELECTION, "sel_tool:" + toolId, label,
                toolId.replace('_', ' ') + localizedKeywords(toolId),
                Text.translatable("gui.palette.kind.selection").getString(),
                GuiIconResources.icon16(tool[2]), null, () -> {
                    EditorState st = EditorState.get();
                    QuickToolRegistry.rememberSelectionTool(toolId);
                    switch (toolId) {
                        case "magic_select" -> st.activateMagicSelectTool();
                        case "freehand_select" -> st.activateFreehandSelectTool();
                        case "lasso_select" -> st.activateLassoTool();
                        case "ruler" -> st.activateRulerTool();
                        default -> st.activateBoxSelectTool();
                    }
                    if (screen != null) screen.openScreen(EditorScreenId.QUICK_SELECT.id);
                }));
        }
        for (EditorScreenId s : EditorScreenId.values()) {
            if (s.presentation == EditorScreenId.Presentation.TOOL) continue;
            if (s == EditorScreenId.COMMAND_PALETTE || s == EditorScreenId.DECISION || s == EditorScreenId.SECTION_POPUP) continue;
            PaletteEntry.Kind kind = switch (s.presentation) {
                case SECTION -> (s == EditorScreenId.SELECTION || s == EditorScreenId.MASK || s == EditorScreenId.COLOR_FILTER || s == EditorScreenId.PROPERTY_FILTER)
                    ? PaletteEntry.Kind.SELECTION : PaletteEntry.Kind.OPERATION;
                default -> PaletteEntry.Kind.PANEL;
            };
            String label = Text.translatable(s.langKey).getString();
            String desc = s.rightGroup != null ? Text.translatable(s.rightGroup.langKey).getString() : s.presentation.name().toLowerCase(Locale.ROOT);
            out.add(new PaletteEntry(kind, "screen:" + s.id, label,
                s.id.replace('_', ' ') + localizedKeywords(s.id), desc,
                GuiIconResources.icon16(iconForScreen(s)), null,
                () -> {
                    if (screen != null) screen.openScreen(s.id);
                }));
        }
        out.add(new PaletteEntry(
            PaletteEntry.Kind.OPERATION,
            "section:gui.panel.edit.replace",
            Text.translatable("gui.panel.edit.replace").getString(),
            "replace block_replace edit 바꾸기 치환",
            Text.translatable("gui.work.fill").getString(),
            GuiIconResources.icon16("replace"),
            null,
            () -> {
                if (screen != null) screen.openScreen(EditorScreenId.OPERATIONS.id);
            }));
        String[][] extras = {{"tool:sculpt", "gui.palette.action.sculpt", "tool:sculpt", "sculpt"}};
        for (String[] x : extras) {
            String label = Text.translatable(x[1]).getString().replaceFirst("^[^\\p{L}\\p{N}]+", "");
            var route = CommandCenterRouter.route(x[2]);
            out.add(new PaletteEntry(PaletteEntry.Kind.TOOL, x[0], label,
                x[2].substring(x[2].indexOf(':') + 1), "", GuiIconResources.icon16(x[3]), null,
                () -> CommandCenterRouter.run(screen, route)));
        }
        out.add(new PaletteEntry(
            PaletteEntry.Kind.PANEL,
            "action:tutorial",
            Text.translatable("gui.tutorial.title").getString(),
            "tutorial guide onboarding 튜토리얼 가이드 안내",
            "",
            GuiIconResources.icon16("help"),
            "/bp system gui tutorial",
            () -> {
                if (screen != null) screen.openScreen("tutorial");
            }));
    }

    private static String iconForScreen(EditorScreenId s) {
        return switch (s) {
            case SETTINGS -> "settings";
            case PATTERN -> "palette";
            case IO, SCHEMATIC_BROWSER, EXPORT -> "schematic";
            case CLIPBOARD, CLIPBOARD_HISTORY -> "clipboard";
            case HISTORY -> "history";
            case WORLD -> "world";
            case MONITORING -> "jobs";
            case AI -> "ai";
            case SELECTION -> "marquee";
            case MASK, MASK_BUILDER -> "mask";
            case OPERATIONS -> "fill";
            default -> "command";
        };
    }

    public static Set<String> toolIconNames() {
        Set<String> out = new TreeSet<>();
        for (QuickToolRegistry.QuickTool qt : QuickToolRegistry.TOOLS) out.add(qt.icon());
        return out;
    }

    private static void addCommands(List<PaletteEntry> out) {
        var handler = MinecraftClient.getInstance().getNetworkHandler();
        if (handler == null) return;
        CommandDispatcher<CommandSource> dispatcher = handler.getCommandDispatcher();
        CommandSource source = handler.getCommandSource();
        CommandNode<CommandSource> bp = dispatcher.getRoot().getChild("bp");
        if (bp == null) return;
        walk(dispatcher, source, bp, "bp", 1, out);
        out.sort(Comparator.comparing(PaletteEntry::label));
    }

    private static void walk(CommandDispatcher<CommandSource> dispatcher, CommandSource source, CommandNode<CommandSource> node,
                             String path, int depth, List<PaletteEntry> out) {
        boolean hasArgs = false;
        for (CommandNode<CommandSource> child : node.getChildren()) if (!(child instanceof LiteralCommandNode)) hasArgs = true;
        if (depth > 1 && (node.getCommand() != null || hasArgs)) {
            String[] usage = dispatcher.getAllUsage(node, source, true);
            String args = "";
            for (String u : usage) if (!u.isBlank() && (args.isEmpty() || u.length() < args.length())) args = u;
            out.add(new PaletteEntry(PaletteEntry.Kind.COMMAND, "cmd:" + path, "/" + path + (args.isEmpty() ? "" : " " + args), path,
                "", GuiIconResources.icon16("command"), "/" + path + " ", null));
        }
        if (depth >= 4) return;
        for (CommandNode<CommandSource> child : node.getChildren()) {
            if (child instanceof LiteralCommandNode<CommandSource> lit && child.canUse(source)) {
                walk(dispatcher, source, child, path + " " + lit.getLiteral(), depth + 1, out);
            }
        }
    }

    /** Searches entries using FuzzyMatcher + Hangul chosung matching. */
    public static List<PaletteEntry> search(List<PaletteEntry> all, String query, PaletteEntry.Kind onlyKind, int limit) {
        String q = query == null ? "" : query.trim().toLowerCase(Locale.ROOT);
        record Scored(PaletteEntry entry, int score) {}
        List<Scored> hits = new ArrayList<>();
        for (PaletteEntry e : all) {
            if (onlyKind != null && e.kind() != onlyKind) continue;
            if (q.isEmpty()) {
                hits.add(new Scored(e, 0));
            } else {
                int s = FuzzyMatcher.scoreAny(q, e.label(), e.alias(), e.description(), e.id(), extractChosung(e.label()));
                if (s > Integer.MIN_VALUE) hits.add(new Scored(e, s));
            }
        }
        hits.sort((a, b) -> {
            int cmp = Integer.compare(b.score(), a.score());
            return cmp != 0 ? cmp : Integer.compare(a.entry().kind().ordinal(), b.entry().kind().ordinal());
        });
        List<PaletteEntry> out = new ArrayList<>(Math.min(limit, hits.size()));
        for (int i = 0; i < hits.size() && i < limit; i++) out.add(hits.get(i).entry());
        return out;
    }

    /** Extracts Hangul initial consonants (초성) for chosung search (e.g., "선택" -> "ㅅㅌ"). */
    private static String extractChosung(String text) {
        if (text == null || text.isEmpty()) return "";
        final char[] CHO = {'ㄱ','ㄲ','ㄴ','ㄷ','ㄸ','ㄹ','ㅁ','ㅂ','ㅃ','ㅅ','ㅆ','ㅇ','ㅈ','ㅉ','ㅊ','ㅋ','ㅌ','ㅍ','ㅎ'};
        StringBuilder sb = new StringBuilder(text.length());
        for (int i = 0; i < text.length(); i++) {
            char c = text.charAt(i);
            if (c >= 0xAC00 && c <= 0xD7A3) {
                sb.append(CHO[(c - 0xAC00) / 588]);
            }
        }
        return sb.toString();
    }

    public record RecentItem(PaletteEntry entry, String command) {}

    public static List<RecentItem> resolveRecent(List<String> rawRecent, List<PaletteEntry> entries, int maxItems) {
        if (rawRecent == null || rawRecent.isEmpty() || maxItems <= 0) {
            return List.of();
        }
        List<RecentItem> out = new ArrayList<>();
        for (String r : rawRecent) {
            if (out.size() >= maxItems) break;
            if (r == null || r.isBlank()) continue;
            if (r.startsWith("entry:")) {
                PaletteEntry e = byId(entries, r.substring(6));
                if (e == null) continue;
                out.add(new RecentItem(e, null));
            } else {
                String c = r.startsWith("/") ? r : "/" + r;
                out.add(new RecentItem(null, c));
            }
        }
        return out;
    }

    public static PaletteEntry byId(List<PaletteEntry> all, String id) {
        if (all == null || id == null) return null;
        for (PaletteEntry e : all) if (e.id().equals(id)) return e;
        return null;
    }

    static Identifier icon(String name) {
        return GuiIconResources.icon16(name);
    }
}
