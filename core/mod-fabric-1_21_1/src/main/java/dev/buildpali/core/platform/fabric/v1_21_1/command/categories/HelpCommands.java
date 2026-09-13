package dev.buildpali.core.platform.fabric.v1_21_1.command.categories;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.suggestion.SuggestionProvider;
import com.mojang.brigadier.suggestion.SuggestionsBuilder;
import com.mojang.brigadier.tree.CommandNode;
import com.mojang.brigadier.tree.LiteralCommandNode;
import dev.buildpali.core.platform.fabric.v1_21_1.BuildPaliCoreFabricMod;
import net.minecraft.server.command.CommandManager;
import net.minecraft.server.command.ServerCommandSource;
import net.minecraft.text.ClickEvent;
import net.minecraft.text.HoverEvent;
import net.minecraft.text.MutableText;
import net.minecraft.text.Style;
import net.minecraft.text.Text;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;

import static dev.buildpali.core.platform.fabric.v1_21_1.command.categories.HelpRegistry.CATEGORY_HELP;
import static dev.buildpali.core.platform.fabric.v1_21_1.command.categories.HelpRegistry.MAIN_CATEGORIES;

import dev.buildpali.core.platform.fabric.v1_21_1.command.categories.HelpRegistry.CategoryHelp;
import dev.buildpali.core.platform.fabric.v1_21_1.command.categories.HelpRegistry.CommandHelp;

/**
 * Help as pages at addresses, the words after /bp help:
 * <ul>
 *   <li>(none): every category, what each holds on hover</li>
 *   <li>{@code edit}: the category — its groups with every command in them, then the commands no entry describes</li>
 *   <li>{@code edit basic}: a group ({@code sys macro recording}: groups nest)</li>
 *   <li>{@code edit set}: a command, at its path in the command tree ({@code sys macro record}) — its usage, the
 *       commands under it, and the ones before and after it</li>
 * </ul>
 * Every page opens with the way back up (BP › EDIT › BASIC › SET) and ends with a link to its parent, and every command
 * listed opens its own page. /bp and /bp &lt;category&gt; are the same pages; a command typed without its arguments
 * shows its page under a warning. What's registered is the truth: the command tree lists every command, and the
 * written entries in {@link HelpRegistry} add their text.
 */
public final class HelpCommands {
    private HelpCommands() {}

    // ==================== The command tree ====================

    /** /bp {@code path...} in the dispatcher ("sys macro" is two steps), or null. */
    private static CommandNode<ServerCommandSource> treeNode(ServerCommandSource source, String... path) {
        if (source.getServer() == null) return null;
        CommandNode<ServerCommandSource> node = source.getServer().getCommandManager().getDispatcher().getRoot().getChild("bp");
        for (String p : path) {
            for (String w : p.split(" ")) {
                if (node == null) return null;
                node = node.getChild(w.toLowerCase(Locale.ROOT));
            }
        }
        return node;
    }

    private static CommandNode<ServerCommandSource> treeNode(ServerCommandSource source, List<String> path) {
        return treeNode(source, path.toArray(new String[0]));
    }

    /**
     * Each child of {@code node} the source may use, by name, with its usage as the dispatcher spells it —
     * its name first, unwrapped: under a node that runs on its own the dispatcher writes a child as
     * optional ("[circle] [&lt;block&gt;]"), which read like a command called [circle].
     */
    private static Map<String, String> usages(ServerCommandSource source, CommandNode<ServerCommandSource> node) {
        Map<String, String> out = new TreeMap<>();
        if (node == null || source.getServer() == null) return out;
        var dispatcher = source.getServer().getCommandManager().getDispatcher();
        for (Map.Entry<CommandNode<ServerCommandSource>, String> e : dispatcher.getSmartUsage(node, source).entrySet()) {
            String name = e.getKey().getName();
            String usage = e.getValue();
            if (e.getKey() instanceof LiteralCommandNode && usage.startsWith("[" + name + "]")) {
                usage = name + usage.substring(name.length() + 2);
            }
            out.put(name, usage);
        }
        return out;
    }

    /** Words that set an option of the command they follow rather than name a command: -a, on, off, all, confirm... */
    private static final Set<String> SWITCHES = Set.of("on", "off", "all", "confirm", "reset", "unlimited");

    /**
     * Whether the word at {@code index} of a /bp path (0: the category) is an option of the command before it — a flag
     * (clip paste -a) or a switch (util fast on, sys job pause all). A category's own commands never are (util confirm).
     */
    public static boolean isOptionWord(int index, String word) {
        return index >= 2 && (word.startsWith("-") || SWITCHES.contains(word));
    }

    /** The commands under the tree node at {@code at} the source may use, with their usage — options aren't commands. */
    private static Map<String, String> namedChildren(ServerCommandSource source, List<String> at) {
        Map<String, String> out = new TreeMap<>();
        CommandNode<ServerCommandSource> node = treeNode(source, at);
        if (node == null) return out;
        for (Map.Entry<String, String> u : usages(source, node).entrySet()) {
            if (node.getChild(u.getKey()) instanceof LiteralCommandNode && !isOptionWord(at.size(), u.getKey())) out.put(u.getKey(), u.getValue());
        }
        return out;
    }

    /** The options right under the command at {@code path}: -a -o -s -n under clip paste. */
    private static List<String> optionChildren(ServerCommandSource source, List<String> path) {
        List<String> out = new ArrayList<>();
        CommandNode<ServerCommandSource> node = treeNode(source, path);
        if (node == null) return out;
        for (String name : usages(source, node).keySet()) {
            if (node.getChild(name) instanceof LiteralCommandNode && isOptionWord(path.size(), name)) out.add(name);
        }
        return out;
    }

    private static String firstWord(String s) {
        int idx = s.indexOf(' ');
        return idx >= 0 ? s.substring(0, idx) : s;
    }

    /** The command a written entry stands for, checked against the tree: "clip list" under history is /bp history clip list. */
    private static String fullCommand(ServerCommandSource source, String name, String category) {
        if (name.startsWith("/bp ")) return name;
        if (category != null && treeNode(source, category, firstWord(name)) != null) return "/bp " + category + " " + name;
        if (name.contains(" ") && CATEGORY_HELP.containsKey(firstWord(name))) return "/bp " + name;
        return category != null ? "/bp " + category + " " + name : "/bp " + name;
    }

    /** The words of {@code full} ("/bp sys macro record &lt;name&gt;") that walk the tree's named nodes: [sys, macro, record]. */
    private static List<String> literalPath(ServerCommandSource source, String full) {
        List<String> out = new ArrayList<>();
        CommandNode<ServerCommandSource> node = treeNode(source);
        for (String w : (full.startsWith("/bp ") ? full.substring(4) : full).split(" ")) {
            String word = w.toLowerCase(Locale.ROOT);
            node = node == null ? null : node.getChild(word);
            if (!(node instanceof LiteralCommandNode)) break;
            out.add(word);
        }
        return out;
    }

    /** What {@code full} takes after its first {@code literalWords} words: "/bp edit set &lt;pattern&gt;", 2 → "&lt;pattern&gt;". */
    private static String argsAfter(String full, int literalWords) {
        String[] w = (full.startsWith("/bp ") ? full.substring(4) : full).split(" ");
        return String.join(" ", Arrays.copyOfRange(w, Math.min(literalWords, w.length), w.length));
    }

    /** Categories registered under /bp that have no written help (shape, object, schem...), not the alias router's argument. */
    private static List<String> treeOnlyCategories(ServerCommandSource source) {
        var bp = treeNode(source);
        List<String> out = new ArrayList<>();
        if (bp == null) return out;
        for (String name : usages(source, bp).keySet()) {
            var node = bp.getChild(name);
            if (!CATEGORY_HELP.containsKey(name) && node instanceof LiteralCommandNode && !node.getChildren().isEmpty()) out.add(name);
        }
        return out;
    }

    /** Every category the source may use, in the order /bp lists them: the main ones first, then the rest. */
    private static List<String> categories(ServerCommandSource source) {
        LinkedHashSet<String> order = new LinkedHashSet<>(MAIN_CATEGORIES);
        order.addAll(CATEGORY_HELP.keySet());
        order.addAll(treeOnlyCategories(source));
        order.remove("help");
        if (source.getServer() == null) return new ArrayList<>(order);
        Set<String> usable = usages(source, treeNode(source)).keySet();
        List<String> out = new ArrayList<>();
        for (String c : order) if (usable.contains(c)) out.add(c);
        return out;
    }

    /** A category's description key, or the generic one when it has none. */
    private static String categoryDesc(String category) {
        String key = "help.category." + category + ".desc";
        return BuildPaliCoreFabricMod.getLocalizedString(key).equals(key) ? "help.category.auto.desc" : key;
    }

    /** alias, args, macro, job: written help under sys (their commands are /bp sys ...), or null. */
    private static CategoryHelp underSys(String category) {
        CategoryHelp sys = CATEGORY_HELP.get("sys");
        String c = category.toLowerCase(Locale.ROOT);
        return CATEGORY_HELP.containsKey(c) || sys == null || sys.subCategories() == null ? null : sys.subCategories().get(c);
    }

    /** The category a group also is (tool's brush is the brush category), or null. */
    private static String ownCategory(String category, CategoryHelp group) {
        synchronized (CATEGORY_HELP) {
            for (Map.Entry<String, CategoryHelp> e : CATEGORY_HELP.entrySet()) {
                if (e.getValue() == group && !e.getKey().equals(category)) return e.getKey();
            }
        }
        return null;
    }

    // ==================== Addresses ====================

    private enum Kind { ROOT, SYNTAX, CATEGORY, GROUP, COMMAND }

    /** What an address points at: the category, the groups walked and the last one's help, and the tree path. */
    private record Target(Kind kind, String category, List<String> groups, CategoryHelp help, List<String> path) {}

    /** One step of the way back up: what it says, and the address it opens (null: the page itself). */
    private record Crumb(String label, String address) {}

    private static List<String> words(String s) {
        List<String> out = new ArrayList<>();
        for (String w : s.trim().toLowerCase(Locale.ROOT).split("\\s+")) if (!w.isEmpty()) out.add(w);
        return out;
    }

    private static String helpCommand(String address) {
        return address.isEmpty() ? "/bp help" : "/bp help " + address;
    }

    /**
     * Where /bp help {@code address} points, or null. After the category, groups come first — none is named after a
     * command other than its own family (see {@link HelpRegistry.CategoryHelp.Builder#sub}); what's left is a command,
     * at the tree path of the category, the groups that are commands too, and those words.
     */
    private static Target resolve(ServerCommandSource source, List<String> address) {
        if (address.isEmpty()) return new Target(Kind.ROOT, "", List.of(), null, List.of());
        List<String> w = new ArrayList<>(address);
        if (w.size() == 1 && (w.get(0).equals("mask") || w.get(0).equals("pattern"))) {
            return new Target(Kind.SYNTAX, w.get(0), List.of(), null, List.of());
        }
        if (underSys(w.get(0)) != null) w.add(0, "sys");   // /bp help macro: it lives under sys
        String cat = w.get(0);
        CommandNode<ServerCommandSource> catNode = treeNode(source, cat);
        if (!(catNode instanceof LiteralCommandNode) || !catNode.canUse(source)) return null;
        CategoryHelp node = CATEGORY_HELP.get(cat);
        List<String> groups = new ArrayList<>();
        int i = 1;
        while (i < w.size() && node != null && node.subCategories() != null && node.subCategories().containsKey(w.get(i))) {
            node = node.subCategories().get(w.get(i));
            groups.add(w.get(i));
            i++;
        }
        if (i == w.size()) return new Target(groups.isEmpty() ? Kind.CATEGORY : Kind.GROUP, cat, groups, node, treePath(source, cat, groups));
        List<String> path = treePath(source, cat, groups);
        path.addAll(w.subList(i, w.size()));
        CommandNode<ServerCommandSource> n = treeNode(source);
        for (String s : path) {
            n = n == null ? null : n.getChild(s);
            if (!(n instanceof LiteralCommandNode) || !n.canUse(source)) return null;
        }
        // an option has no page: clip paste -a is clip paste's
        while (path.size() > 2 && isOptionWord(path.size() - 1, path.get(path.size() - 1))) path.remove(path.size() - 1);
        return new Target(Kind.COMMAND, cat, List.of(), CATEGORY_HELP.get(cat), path);
    }

    /** The address a target is shown at: what /bp help takes for it, in full ("sys macro" for "macro"). */
    private static String address(Target t) {
        return switch (t.kind()) {
            case ROOT -> "";
            case SYNTAX, CATEGORY -> t.category();
            case GROUP -> t.category() + " " + String.join(" ", t.groups());
            case COMMAND -> String.join(" ", t.path());
        };
    }

    /** Whether the command at {@code path} is a single command: nothing but options under it. */
    private static boolean isSingle(ServerCommandSource source, List<String> path) {
        CommandNode<ServerCommandSource> node = treeNode(source, path);
        if (node == null) return true;
        for (CommandNode<ServerCommandSource> c : node.getChildren()) {
            if (c instanceof LiteralCommandNode && c.canUse(source) && !isOptionWord(path.size(), c.getName())) return false;
        }
        return true;
    }

    /** What a page sits in, nearest first: the commands above it (util sp for util sp single), its groups, its category. */
    private static Set<String> above(ServerCommandSource source, Target t) {
        Set<String> out = new LinkedHashSet<>();
        if (t.kind() == Kind.COMMAND) {
            List<String> path = t.path();
            for (int i = path.size() - 1; i >= 2; i--) out.add(String.join(" ", path.subList(0, i)));
            Entry e = entryAt(source, t.category(), path);
            List<String> groups = e != null ? e.groups() : familyGroups(source, t.category(), path);
            for (int i = groups.size(); i >= 1; i--) out.add(t.category() + " " + String.join(" ", groups.subList(0, i)));
        } else if (t.kind() == Kind.GROUP) {
            for (int i = t.groups().size() - 1; i >= 1; i--) out.add(t.category() + " " + String.join(" ", t.groups().subList(0, i)));
        }
        if (t.kind() == Kind.COMMAND || t.kind() == Kind.GROUP) out.add(t.category());
        return out;
    }

    /** The tree path a category and its groups stand for: the groups that are commands too (history sel, sys macro) are words of it. */
    private static List<String> treePath(ServerCommandSource source, String category, List<String> groups) {
        List<String> path = new ArrayList<>(List.of(category));
        for (String g : groups) {
            List<String> next = new ArrayList<>(path);
            next.add(g);
            if (treeNode(source, next) instanceof LiteralCommandNode) path = next;
        }
        return path;
    }

    /** Whether the last of {@code groups} is a command's family: it describes /bp history sel's subcommands. */
    private static boolean isFamily(ServerCommandSource source, String category, List<String> groups) {
        return !groups.isEmpty() && treePath(source, category, groups).size() > treePath(source, category, groups.subList(0, groups.size() - 1)).size();
    }

    /** What may follow {@code address}: the tab suggestions, and what a mistyped one could have been. */
    private static List<String> nextWords(ServerCommandSource source, List<String> address) {
        Set<String> out = new LinkedHashSet<>();
        Target t = resolve(source, address);
        if (t == null || t.kind() == Kind.SYNTAX) return List.of();
        if (t.kind() == Kind.ROOT) {
            out.addAll(categories(source));
            CategoryHelp sys = CATEGORY_HELP.get("sys");
            if (sys != null && sys.subCategories() != null) out.addAll(sys.subCategories().keySet());
            out.add("mask");
            out.add("pattern");
            return new ArrayList<>(out);
        }
        if (t.kind() != Kind.COMMAND && t.help() != null && t.help().subCategories() != null) out.addAll(t.help().subCategories().keySet());
        out.addAll(namedChildren(source, t.path()).keySet());
        return new ArrayList<>(out);
    }

    // ==================== Written entries ====================

    /** A written entry, with the groups it sits in. */
    private record Entry(List<String> groups, CommandHelp cmd) {}

    private static List<Entry> entries(CategoryHelp ch) {
        List<Entry> out = new ArrayList<>();
        collect(ch, List.of(), out);
        return out;
    }

    private static void collect(CategoryHelp ch, List<String> groups, List<Entry> out) {
        if (ch == null) return;
        if (ch.commands() != null) for (CommandHelp c : ch.commands()) out.add(new Entry(groups, c));
        if (ch.subCategories() != null) {
            for (Map.Entry<String, CategoryHelp> e : ch.subCategories().entrySet()) {
                List<String> g = new ArrayList<>(groups);
                g.add(e.getKey());
                collect(e.getValue(), g, out);
            }
        }
    }

    /** The written entry for the command at {@code path}, or null. */
    private static Entry entryAt(ServerCommandSource source, String category, List<String> path) {
        for (Entry e : entries(CATEGORY_HELP.get(category))) {
            if (literalPath(source, fullCommand(source, e.cmd().name(), category)).equals(path)) return e;
        }
        return null;
    }

    /** The named children of the tree node at {@code at} that no written entry of the category begins with, with their usage. */
    private static Map<String, String> unwritten(ServerCommandSource source, String category, List<String> at) {
        Set<String> written = new HashSet<>();
        for (Entry e : entries(CATEGORY_HELP.get(category))) {
            List<String> p = literalPath(source, fullCommand(source, e.cmd().name(), category));
            if (p.size() > at.size() && p.subList(0, at.size()).equals(at)) written.add(p.get(at.size()));
        }
        Map<String, String> out = new TreeMap<>();
        for (Map.Entry<String, String> c : namedChildren(source, at).entrySet()) {
            if (!written.contains(c.getKey())) out.put(c.getKey(), c.getValue());
        }
        return out;
    }

    /**
     * The groups a command no entry describes sits in: the family groups its path runs through (history sel for
     * history sel clear, sys macro for sys macro root).
     */
    private static List<String> familyGroups(ServerCommandSource source, String category, List<String> path) {
        List<String> groups = new ArrayList<>();
        CategoryHelp node = CATEGORY_HELP.get(category);
        while (node != null && node.subCategories() != null) {
            String found = null;
            int walked = treePath(source, category, groups).size();
            for (String g : node.subCategories().keySet()) {
                List<String> chain = new ArrayList<>(groups);
                chain.add(g);
                List<String> tp = treePath(source, category, chain);
                if (tp.size() > walked && tp.size() < path.size() && path.subList(0, tp.size()).equals(tp)) {
                    found = g;
                    break;
                }
            }
            if (found == null) break;
            groups.add(found);
            node = node.subCategories().get(found);
        }
        return groups;
    }

    // ==================== Flows ====================

    /** The flows a page shows: before it, after it, beside it — addresses, each once. */
    private record Links(Set<String> prev, Set<String> next, Set<String> related) {
        static Links empty() { return new Links(new LinkedHashSet<>(), new LinkedHashSet<>(), new LinkedHashSet<>()); }
        void add(HelpRegistry.Flow f) {
            if (f == null) return;
            prev.addAll(f.prev());
            next.addAll(f.next());
            related.addAll(f.related());
        }
        boolean isEmpty() { return prev.isEmpty() && next.isEmpty() && related.isEmpty(); }
    }

    /**
     * The other side of every single command's own links, by the address they point at: clip copy's after is clip
     * paste's before. (A group's flows go down to its commands, not back.)
     */
    private static Map<String, Links> backLinks(ServerCommandSource source) {
        Map<String, Links> out = new java.util.HashMap<>();
        Map<String, HelpRegistry.Flow> flows;
        synchronized (HelpRegistry.FLOWS) {
            flows = new java.util.LinkedHashMap<>(HelpRegistry.FLOWS);
        }
        for (Map.Entry<String, HelpRegistry.Flow> e : flows.entrySet()) {
            Target t = resolve(source, words(e.getKey()));
            if (t == null || t.kind() != Kind.COMMAND || !isSingle(source, t.path())) continue;
            for (String a : e.getValue().next()) out.computeIfAbsent(a, k -> Links.empty()).prev().add(e.getKey());
            for (String a : e.getValue().prev()) out.computeIfAbsent(a, k -> Links.empty()).next().add(e.getKey());
            for (String a : e.getValue().related()) out.computeIfAbsent(a, k -> Links.empty()).related().add(e.getKey());
        }
        return out;
    }

    /**
     * A single command's flows: its own, then those of what it sits in — the commands above it, its groups, nearest
     * first, and its category — then the other side of the single commands' links to it. The page itself and what it
     * sits in are left out: the way up has them.
     */
    private static Links flowsOf(ServerCommandSource source, Target command, Map<String, Links> back) {
        String self = address(command);
        Set<String> above = above(source, command);
        Links links = Links.empty();
        links.add(HelpRegistry.FLOWS.get(self));
        for (String a : above) links.add(HelpRegistry.FLOWS.get(a));
        Links other = back.get(self);
        if (other != null) {
            links.prev().addAll(other.prev());
            links.next().addAll(other.next());
            links.related().addAll(other.related());
        }
        for (Set<String> s : List.of(links.prev(), links.next(), links.related())) {
            s.remove(self);
            s.removeAll(above);
        }
        links.related().removeAll(links.prev());
        links.related().removeAll(links.next());
        return links;
    }

    /** A page's flow lines: before, after, beside. */
    private static void showFlows(ServerCommandSource source, Links links) {
        if (links.isEmpty()) return;
        blank(source);
        say(source, BuildPaliCoreFabricMod.msg("help.single.workflow"));
        if (!links.prev().isEmpty()) say(source, flowLine(source, "help.single.prev", links.prev()));
        if (!links.next().isEmpty()) say(source, flowLine(source, "help.single.next", links.next()));
        if (!links.related().isEmpty()) say(source, flowLine(source, "help.single.related", links.related()));
    }

    private static MutableText flowLine(ServerCommandSource source, String labelKey, Set<String> addresses) {
        MutableText line = BuildPaliCoreFabricMod.msg(labelKey);
        boolean first = true;
        for (String a : addresses) {
            if (!first) line.append(Text.literal("§8 · "));
            first = false;
            line.append(flowTarget(source, a));
        }
        return line;
    }

    /** One flow step: a command opens its page; a group or category ("any command in it") opens its page too, in gold. */
    private static MutableText flowTarget(ServerCommandSource source, String address) {
        Target t = resolve(source, words(address));
        if (t == null) return Text.literal("§7" + address);   // help.covers_every_command reports it
        boolean any = t.kind() != Kind.COMMAND || !isSingle(source, t.path());
        String desc = describe(source, t);
        MutableText hover = any
            ? BuildPaliCoreFabricMod.msg("help.flow.any", "name", address).append(Text.literal(desc.isEmpty() ? "" : "\n§7" + desc))
            : Text.literal("§f/bp " + address + (desc.isEmpty() ? "" : "\n§7" + desc));
        hover.append(Text.literal("\n\n")).append(BuildPaliCoreFabricMod.msg("help.click.details"));
        return Text.literal(address).setStyle(Style.EMPTY
            .withColor(any ? 0xFFAA00 : 0x55FFFF)
            .withClickEvent(new ClickEvent(ClickEvent.Action.RUN_COMMAND, helpCommand(address(t))))
            .withHoverEvent(new HoverEvent(HoverEvent.Action.SHOW_TEXT, hover)));
    }

    /** What a page is about, in a line: the written description of the command, group or category, or nothing. */
    private static String describe(ServerCommandSource source, Target t) {
        String key = switch (t.kind()) {
            case ROOT -> null;
            case SYNTAX -> "help.syntax." + t.category() + ".desc";
            case CATEGORY -> t.help() != null ? t.help().description() : categoryDesc(t.category());
            case GROUP -> t.help().description();
            case COMMAND -> descKey(source, t.category(), t.path());
        };
        return key == null ? "" : BuildPaliCoreFabricMod.getLocalizedString(key);
    }

    /**
     * What's wrong with the flows: an address that isn't a page or isn't written in full, a step to the command itself or
     * to what it sits in (never shown). Empty when all is well; help.covers_every_command runs it.
     */
    public static List<String> flowProblems(ServerCommandSource source) {
        List<String> out = new ArrayList<>();
        Map<String, HelpRegistry.Flow> flows;
        synchronized (HelpRegistry.FLOWS) {
            flows = new java.util.LinkedHashMap<>(HelpRegistry.FLOWS);
        }
        for (Map.Entry<String, HelpRegistry.Flow> e : flows.entrySet()) {
            String key = e.getKey();
            Target k = resolve(source, words(key));
            if (k == null || !address(k).equals(key)) {
                out.add(key + ": no such page" + (k == null ? "" : " (it is " + address(k) + ")"));
                continue;
            }
            Set<String> above = above(source, k);
            List<String> all = new ArrayList<>(e.getValue().prev());
            all.addAll(e.getValue().next());
            all.addAll(e.getValue().related());
            for (String a : all) {
                Target t = resolve(source, words(a));
                if (t == null || !address(t).equals(a)) out.add(key + " -> " + a + ": no such page" + (t == null ? "" : " (it is " + address(t) + ")"));
                else if (a.equals(key) || above.contains(a)) out.add(key + " -> " + a + ": itself or what it sits in");
            }
        }
        return out;
    }

    /**
     * How many single commands (not options, not /bp tool brush, which is /bp brush again) have a flow step: {with, all},
     * and the addresses of those without, after the counts.
     */
    public static List<String> flowCoverage(ServerCommandSource source) {
        List<String> without = new ArrayList<>();
        int[] count = {0};
        Map<String, Links> back = backLinks(source);
        for (String cat : categories(source)) countFlows(source, cat, new ArrayList<>(List.of(cat)), back, count, without);
        List<String> out = new ArrayList<>();
        out.add(String.valueOf(count[0] - without.size()));
        out.add(String.valueOf(count[0]));
        out.addAll(without);
        return out;
    }

    private static void countFlows(ServerCommandSource source, String category, List<String> at, Map<String, Links> back,
                                   int[] count, List<String> without) {
        for (String child : namedChildren(source, at).keySet()) {
            List<String> path = new ArrayList<>(at);
            path.add(child);
            if (String.join(" ", path).equals("tool brush")) continue;
            if (!isSingle(source, path)) {
                countFlows(source, category, path, back, count, without);
                continue;
            }
            count[0]++;
            if (flowsOf(source, new Target(Kind.COMMAND, category, List.of(), CATEGORY_HELP.get(category), path), back).isEmpty()) {
                without.add(String.join(" ", path));
            }
        }
    }

    // ==================== Pieces of a page ====================

    private static void say(ServerCommandSource source, Text text) {
        source.sendFeedback(() -> text, false);
    }

    private static void blank(ServerCommandSource source) {
        say(source, Text.literal(""));
    }

    /** The top line, the way back up: BP › EDIT › BASIC › SET, each step but the page itself opening its page. */
    private static void header(ServerCommandSource source, List<Crumb> crumbs) {
        MutableText line = Text.literal("§6§l━━━ ").append(crumbLink("BP", ""));
        for (Crumb c : crumbs) {
            line.append(Text.literal(" §8› "));
            String label = c.label().toUpperCase(Locale.ROOT);
            line.append(c.address() == null ? Text.literal("§6§l" + label) : crumbLink(label, c.address()));
        }
        say(source, line.append(Text.literal(" §6§l━━━")));
    }

    private static MutableText crumbLink(String label, String address) {
        return Text.literal(label).setStyle(Style.EMPTY
            .withColor(0xFFFF55)
            .withClickEvent(new ClickEvent(ClickEvent.Action.RUN_COMMAND, helpCommand(address)))
            .withHoverEvent(new HoverEvent(HoverEvent.Action.SHOW_TEXT,
                BuildPaliCoreFabricMod.msg("help.click.help", "name", helpCommand(address)))));
    }

    /** The last line: back to the page above. */
    private static void footer(ServerCommandSource source, String parent) {
        blank(source);
        say(source, BuildPaliCoreFabricMod.msg("help.back", "category", parent)
            .setStyle(Style.EMPTY
                .withClickEvent(new ClickEvent(ClickEvent.Action.RUN_COMMAND, helpCommand(parent)))
                .withHoverEvent(new HoverEvent(HoverEvent.Action.SHOW_TEXT,
                    BuildPaliCoreFabricMod.msg("help.click.help", "name", helpCommand(parent))))));
    }

    private static void description(ServerCommandSource source, String key) {
        say(source, Text.literal("§7" + BuildPaliCoreFabricMod.getLocalizedString(key)));
    }

    /**
     * A command in a list: its name (the words from {@code from} on) opens its page, shift-click puts it in the chat
     * box; its arguments put it in the chat box; then what it does.
     */
    private static MutableText commandItem(List<String> path, int from, String args, String desc) {
        String literal = "/bp " + String.join(" ", path);
        // an option has no page: util sp off opens util sp
        int page = path.size();
        while (page > 2 && isOptionWord(page - 1, path.get(page - 1))) page--;
        String opens = String.join(" ", path.subList(0, page));
        MutableText hover = Text.literal("§f" + literal + (args.isEmpty() ? "" : " " + args));
        if (desc != null && !desc.isEmpty()) hover.append(Text.literal("\n§7" + desc));
        hover.append(Text.literal("\n\n")).append(BuildPaliCoreFabricMod.msg("help.click.details"))
            .append(Text.literal("\n")).append(BuildPaliCoreFabricMod.msg("help.click.insert"));
        MutableText line = Text.literal(" §8▸ ").append(Text.literal(String.join(" ", path.subList(from, path.size())))
            .setStyle(Style.EMPTY
                .withColor(0x55FFFF)
                .withClickEvent(new ClickEvent(ClickEvent.Action.RUN_COMMAND, helpCommand(opens)))
                .withHoverEvent(new HoverEvent(HoverEvent.Action.SHOW_TEXT, hover))
                .withInsertion(literal + " ")));
        if (!args.isEmpty()) {
            line.append(Text.literal(" ")).append(Text.literal(args).setStyle(Style.EMPTY
                .withColor(0xAAAAAA)
                .withClickEvent(new ClickEvent(ClickEvent.Action.SUGGEST_COMMAND, literal + " "))
                .withHoverEvent(new HoverEvent(HoverEvent.Action.SHOW_TEXT, BuildPaliCoreFabricMod.msg("help.click.input")))));
        }
        if (desc != null && !desc.isEmpty()) line.append(Text.literal(" §8— §7" + desc));
        return line;
    }

    /** A written entry in a list; one that names no command ($rainbow, a built-in argument) as a plain note. */
    private static MutableText writtenItem(ServerCommandSource source, String category, CommandHelp cmd) {
        String full = fullCommand(source, cmd.name(), category);
        List<String> path = literalPath(source, full);
        String desc = BuildPaliCoreFabricMod.getLocalizedString(cmd.description());
        if (path.size() < 2) return Text.literal(" §8· §7" + cmd.name() + " §8— §7" + desc);
        return commandItem(path, 1, argsAfter(full, path.size()), desc);
    }

    /** A command no entry describes, under the tree node at {@code at}, with the arguments it takes. */
    private static MutableText treeItem(List<String> at, String name, String usage) {
        List<String> path = new ArrayList<>(at);
        path.add(name);
        String key = pathDescKey(path);
        return commandItem(path, 1, usage.length() > name.length() ? usage.substring(name.length()).trim() : "",
            key == null ? null : BuildPaliCoreFabricMod.getLocalizedString(key));
    }

    /** help.cmd.&lt;path&gt; ("help.cmd.edit.regen"): the description of a command no entry describes, when the lang has it. */
    private static String pathDescKey(List<String> path) {
        String key = "help.cmd." + String.join(".", path);
        return BuildPaliCoreFabricMod.getLocalizedString(key).equals(key) ? null : key;
    }

    /** A command's description key: its written entry's, else its help.cmd.&lt;path&gt;; null when it has none. */
    private static String descKey(ServerCommandSource source, String category, List<String> path) {
        Entry e = entryAt(source, category, path);
        return e != null ? e.cmd().description() : pathDescKey(path);
    }

    /**
     * The commands whose page has no description — no written entry and no help.cmd.&lt;path&gt; — by address (not
     * /bp tool brush, which is /bp brush again). Empty when all is well; help.covers_every_command runs it.
     */
    public static List<String> undescribed(ServerCommandSource source) {
        List<String> out = new ArrayList<>();
        for (String cat : categories(source)) listUndescribed(source, cat, new ArrayList<>(List.of(cat)), out);
        return out;
    }

    private static void listUndescribed(ServerCommandSource source, String category, List<String> at, List<String> out) {
        for (String child : namedChildren(source, at).keySet()) {
            List<String> path = new ArrayList<>(at);
            path.add(child);
            if (String.join(" ", path).equals("tool brush")) continue;
            // a family group (history sel) is described by its group; its page is the group's
            Target t = resolve(source, path);
            if (t != null && t.kind() == Kind.COMMAND && descKey(source, category, path) == null) out.add(String.join(" ", path));
            listUndescribed(source, category, path, out);
        }
    }

    /** A command to type: click to put it in the chat box, without its placeholders. */
    private static MutableText usageLine(String command) {
        return Text.literal("  ").append(Text.literal(command)
            .setStyle(Style.EMPTY
                .withColor(0x55FFFF)
                .withClickEvent(new ClickEvent(ClickEvent.Action.SUGGEST_COMMAND, command.replaceAll("[<\\[(].*$", "").trim() + " "))
                .withHoverEvent(new HoverEvent(HoverEvent.Action.SHOW_TEXT, BuildPaliCoreFabricMod.msg("help.click.input")))));
    }

    private static void examples(ServerCommandSource source, CategoryHelp ch) {
        if (ch == null || ch.examples() == null || ch.examples().length == 0) return;
        blank(source);
        say(source, BuildPaliCoreFabricMod.msg("help.examples"));
        for (String ex : ch.examples()) say(source, usageLine(ex));
    }

    /** A group's written commands, the ones the tree adds when it's a command's family, then its own groups. */
    private static void groupBody(ServerCommandSource source, String category, List<String> groups, CategoryHelp group) {
        if (group.commands() != null) for (CommandHelp c : group.commands()) say(source, writtenItem(source, category, c));
        if (isFamily(source, category, groups)) {
            List<String> at = treePath(source, category, groups);
            for (Map.Entry<String, String> e : unwritten(source, category, at).entrySet()) say(source, treeItem(at, e.getKey(), e.getValue()));
        }
        if (group.subCategories() != null) {
            for (Map.Entry<String, CategoryHelp> n : group.subCategories().entrySet()) {
                List<String> nested = new ArrayList<>(groups);
                nested.add(n.getKey());
                section(source, category, nested, n.getValue());
            }
        }
    }

    /** A group inside a page: its heading (which opens the group's page), then its body. */
    private static void section(ServerCommandSource source, String category, List<String> groups, CategoryHelp group) {
        String desc = BuildPaliCoreFabricMod.getLocalizedString(group.description());
        String elsewhere = ownCategory(category, group);   // tool's brush group: the brush category, a page of its own
        String address = elsewhere != null ? elsewhere : category + " " + String.join(" ", groups);
        blank(source);
        MutableText heading = Text.literal("").append(Text.literal(String.join(" › ", groups))
                .setStyle(Style.EMPTY
                    .withColor(0xFFAA00)
                    .withClickEvent(new ClickEvent(ClickEvent.Action.RUN_COMMAND, helpCommand(address)))
                    .withHoverEvent(new HoverEvent(HoverEvent.Action.SHOW_TEXT,
                        Text.literal("§7" + desc + "\n\n").append(BuildPaliCoreFabricMod.msg("help.click.details"))))))
            .append(Text.literal(" §8— §7" + desc));
        if (elsewhere != null) heading.append(Text.literal(" ")).append(BuildPaliCoreFabricMod.msg("help.group.elsewhere", "name", elsewhere));
        say(source, heading);
        if (elsewhere == null) groupBody(source, category, groups, group);
    }

    // ==================== Pages ====================

    /**
     * /bp and /bp help, one page: every category (/bp showed ten, /bp help all of them, each its own way),
     * then the mask and pattern syntax.
     */
    public static int showRootHelp(ServerCommandSource source) {
        say(source, BuildPaliCoreFabricMod.msg("help.title"));
        say(source, BuildPaliCoreFabricMod.msg("help.usage"));
        blank(source);
        say(source, BuildPaliCoreFabricMod.msg("help.main_categories"));
        for (String cat : categories(source)) {
            CategoryHelp ch = CATEGORY_HELP.get(cat);
            say(source, categoryLine(source, cat, ch != null ? ch.description() : categoryDesc(cat)));
        }
        blank(source);
        say(source, BuildPaliCoreFabricMod.msg("help.syntax.header"));
        for (String kind : new String[]{"mask", "pattern"}) say(source, categoryLine(source, kind, "help.syntax." + kind + ".desc"));
        blank(source);
        say(source, BuildPaliCoreFabricMod.msg("help.category.click_hint"));
        return 1;
    }

    /** A category in the root list: its description beside it, and on hover how many commands and which groups it holds. */
    private static MutableText categoryLine(ServerCommandSource source, String category, String descriptionKey) {
        String description = BuildPaliCoreFabricMod.getLocalizedString(descriptionKey);
        MutableText hover = Text.literal("§f" + category.toUpperCase(Locale.ROOT) + "\n§7" + description);
        int count = usages(source, treeNode(source, category)).size();
        if (count > 0) {
            hover.append("\n").append(BuildPaliCoreFabricMod.msg("help.category.hover.count", "count", String.valueOf(count)));
        }
        CategoryHelp ch = CATEGORY_HELP.get(category);
        if (ch != null && ch.subCategories() != null && !ch.subCategories().isEmpty()) {
            hover.append("\n").append(BuildPaliCoreFabricMod.msg("help.category.hover.subs",
                "subs", String.join(", ", ch.subCategories().keySet())));
        }
        hover.append("\n\n").append(BuildPaliCoreFabricMod.msg("help.click.details"));
        return Text.literal(" §8▸ ")
            .append(Text.literal(category)
                .setStyle(Style.EMPTY
                    .withColor(0xFFFF55)
                    .withClickEvent(new ClickEvent(ClickEvent.Action.RUN_COMMAND, helpCommand(category)))
                    .withHoverEvent(new HoverEvent(HoverEvent.Action.SHOW_TEXT, hover))))
            .append(Text.literal(" §7- " + description));
    }

    /** The mask or pattern syntax: each token and what it does (help.syntax.&lt;kind&gt;.&lt;n&gt; = "token|text"). */
    private static void showSyntax(ServerCommandSource source, String kind) {
        header(source, List.of(new Crumb(kind, null)));
        description(source, "help.syntax." + kind + ".desc");
        blank(source);
        for (int i = 1; ; i++) {
            String key = "help.syntax." + kind + "." + i;
            String line = BuildPaliCoreFabricMod.getLocalizedString(key);
            if (line.equals(key)) break;
            int bar = line.indexOf('|');
            String token = bar < 0 ? line : line.substring(0, bar);
            String text = bar < 0 ? "" : line.substring(bar + 1);
            say(source, Text.literal(" §8· §b" + token + " §7— " + text));
        }
        footer(source, "");
    }

    /** A category: its groups with every command in them, then the commands no written entry describes. */
    private static void showCategory(ServerCommandSource source, String category) {
        CategoryHelp ch = CATEGORY_HELP.get(category);
        header(source, List.of(new Crumb(category, null)));
        description(source, ch != null ? ch.description() : categoryDesc(category));
        examples(source, ch);
        showFlows(source, ownFlows(category));
        if (ch != null && ch.commands() != null && !ch.commands().isEmpty()) {
            blank(source);
            say(source, BuildPaliCoreFabricMod.msg("help.commands"));
            for (CommandHelp c : ch.commands()) say(source, writtenItem(source, category, c));
        }
        if (ch != null && ch.subCategories() != null) {
            for (Map.Entry<String, CategoryHelp> g : ch.subCategories().entrySet()) section(source, category, List.of(g.getKey()), g.getValue());
        }
        List<String> at = List.of(category);
        Map<String, String> rest = unwritten(source, category, at);
        if (!rest.isEmpty()) {
            blank(source);
            say(source, BuildPaliCoreFabricMod.msg(ch == null ? "help.auto.commands" : "help.other_commands"));
            for (Map.Entry<String, String> e : rest.entrySet()) say(source, treeItem(at, e.getKey(), e.getValue()));
        }
        footer(source, "");
    }

    /** A group: the way up through its category and the groups above it, then its body. */
    private static void showGroup(ServerCommandSource source, String category, List<String> groups, CategoryHelp group) {
        List<Crumb> crumbs = new ArrayList<>();
        crumbs.add(new Crumb(category, category));
        for (int i = 0; i < groups.size(); i++) {
            crumbs.add(new Crumb(groups.get(i), i == groups.size() - 1 ? null : category + " " + String.join(" ", groups.subList(0, i + 1))));
        }
        header(source, crumbs);
        description(source, group.description());
        examples(source, group);
        showFlows(source, ownFlows(category + " " + String.join(" ", groups)));
        blank(source);
        groupBody(source, category, groups, group);
        footer(source, crumbs.get(crumbs.size() - 2).address());
    }

    /**
     * A command: the way up through the groups its entry sits in (and the commands above it: /bp help util sp for
     * util sp single), what it does, how to type it and its options. A single command then shows what comes before
     * it, after it and beside it; one with commands under it lists them — it's a group that may also run on its own
     * (clip history: the list).
     */
    private static void showCommand(ServerCommandSource source, String category, List<String> path) {
        Entry entry = entryAt(source, category, path);
        List<String> groups = entry != null ? entry.groups() : familyGroups(source, category, path);
        List<Crumb> crumbs = new ArrayList<>();
        crumbs.add(new Crumb(category, category));
        for (int i = 0; i < groups.size(); i++) crumbs.add(new Crumb(groups.get(i), category + " " + String.join(" ", groups.subList(0, i + 1))));
        for (int i = treePath(source, category, groups).size(); i < path.size() - 1; i++) {
            crumbs.add(new Crumb(path.get(i), String.join(" ", path.subList(0, i + 1))));
        }
        crumbs.add(new Crumb(path.get(path.size() - 1), null));
        header(source, crumbs);
        String desc = descKey(source, category, path);
        if (desc != null) description(source, desc);
        CommandNode<ServerCommandSource> node = treeNode(source, path);
        Map<String, String> under = namedChildren(source, path);
        String address = String.join(" ", path);
        if (under.isEmpty() || (node != null && node.getCommand() != null)) {
            blank(source);
            say(source, BuildPaliCoreFabricMod.msg(under.isEmpty() ? "help.single.usage" : "help.on_its_own"));
            if (entry != null) {
                say(source, usageLine(fullCommand(source, entry.cmd().name(), category)));
            } else if (under.isEmpty()) {
                List<String> parent = path.subList(0, path.size() - 1);
                String own = usages(source, treeNode(source, parent)).get(path.get(path.size() - 1));
                say(source, usageLine("/bp " + String.join(" ", parent) + " " + (own != null ? own : path.get(path.size() - 1))));
            } else {
                say(source, usageLine("/bp " + address));
            }
        }
        List<String> options = optionChildren(source, path);
        if (!options.isEmpty()) {
            MutableText line = BuildPaliCoreFabricMod.msg("help.options");
            for (String o : options) {
                line.append(Text.literal(" ")).append(Text.literal(o).setStyle(Style.EMPTY
                    .withColor(0xAAAAAA)
                    .withClickEvent(new ClickEvent(ClickEvent.Action.SUGGEST_COMMAND, "/bp " + address + " " + o + " "))
                    .withHoverEvent(new HoverEvent(HoverEvent.Action.SHOW_TEXT, Text.literal("§f/bp " + address + " " + o + "\n")
                        .append(BuildPaliCoreFabricMod.msg("help.click.input"))))));
            }
            say(source, line);
        }
        if (under.isEmpty()) {
            showFlows(source, flowsOf(source, new Target(Kind.COMMAND, category, List.of(), CATEGORY_HELP.get(category), path), backLinks(source)));
        } else {
            showFlows(source, ownFlows(address));
            blank(source);
            say(source, BuildPaliCoreFabricMod.msg("help.branches"));
            for (Map.Entry<String, String> b : under.entrySet()) {
                List<String> at = new ArrayList<>(path);
                at.add(b.getKey());
                Entry written = entryAt(source, category, at);
                say(source, written != null ? writtenItem(source, category, written.cmd()) : treeItem(path, b.getKey(), b.getValue()));
            }
        }
        footer(source, crumbs.get(crumbs.size() - 2).address());
    }

    /** A group's or category's own flows, as written: every command inside takes them too. */
    private static Links ownFlows(String address) {
        Links links = Links.empty();
        links.add(HelpRegistry.FLOWS.get(address));
        return links;
    }

    private static int notFound(ServerCommandSource source, List<String> address) {
        // what could follow the longest part that is there
        int known = address.size() - 1;
        while (known > 0 && resolve(source, address.subList(0, known)) == null) known--;
        if (known == 0) {
            source.sendFeedback(() -> BuildPaliCoreFabricMod.msg("help.unknown_category", "topic", address.get(0)), false);
        } else {
            source.sendFeedback(() -> BuildPaliCoreFabricMod.msg("help.not_found", "name", String.join(" ", address)), false);
        }
        List<String> options = nextWords(source, address.subList(0, known));
        if (!options.isEmpty()) {
            source.sendFeedback(() -> BuildPaliCoreFabricMod.msg("help.available", "list", String.join(", ", options)), false);
        }
        return 0;
    }

    private static int render(ServerCommandSource source, Target t) {
        switch (t.kind()) {
            case ROOT -> showRootHelp(source);
            case SYNTAX -> showSyntax(source, t.category());
            case CATEGORY -> showCategory(source, t.category());
            case GROUP -> showGroup(source, t.category(), t.groups(), t.help());
            case COMMAND -> showCommand(source, t.category(), t.path());
        }
        return 1;
    }

    private static int showPath(ServerCommandSource source, List<String> address) {
        Target t = resolve(source, address);
        return t == null ? notFound(source, address) : render(source, t);
    }

    // ==================== Entry points ====================

    /**
     * /bp {@code category} typed on its own: the page /bp help {@code category} shows. It used to be five
     * commands under an "incomplete" warning, and history, object and schem each answered something else.
     */
    public static int showCategoryPage(ServerCommandSource source, String category) {
        return showPath(source, List.of(category.toLowerCase(Locale.ROOT)));
    }

    /**
     * /bp {@code category} {@code sub} typed without its arguments: the page /bp help {@code category} {@code sub}
     * shows, under the "needs more arguments" warning (/bp brush size used to show the whole category, or "unknown
     * category" when it had no written help). A group of commands (/bp history sel) is a page, not a mistake: no warning.
     */
    public static int showIncompleteSubCommandHelp(ServerCommandSource source, String category, String subCategory) {
        Target t = resolve(source, List.of(category.toLowerCase(Locale.ROOT), subCategory.toLowerCase(Locale.ROOT)));
        if (t == null || t.kind() != Kind.GROUP) source.sendFeedback(() -> BuildPaliCoreFabricMod.msg("help.incomplete.warning"), false);
        return t == null ? showCategoryPage(source, category) : render(source, t);
    }

    /** Tab completion for /bp help's words: what may follow the ones typed so far. */
    private static final SuggestionProvider<ServerCommandSource> PATH_SUGGESTIONS = (ctx, builder) -> {
        String typed = builder.getRemaining().toLowerCase(Locale.ROOT);
        int cut = typed.lastIndexOf(' ') + 1;
        String partial = typed.substring(cut);
        SuggestionsBuilder next = builder.createOffset(builder.getStart() + cut);
        for (String w : nextWords(ctx.getSource(), words(typed.substring(0, cut)))) {
            if (w.startsWith(partial)) next.suggest(w);
        }
        return next.buildFuture();
    };

    @SuppressWarnings("unused") // dispatcher reserved for future use
    public static void register(LiteralArgumentBuilder<ServerCommandSource> parent, CommandDispatcher<ServerCommandSource> dispatcher) {
        // /bp and /bp help: the same category list
        parent.executes(ctx -> showRootHelp(ctx.getSource()));
        // /bp help <address>: as many words as the page is deep (sys macro recording, util sp single)
        parent.then(CommandManager.literal("help")
            .executes(ctx -> showRootHelp(ctx.getSource()))
            .then(CommandManager.argument("path", StringArgumentType.greedyString())
                .suggests(PATH_SUGGESTIONS)
                .executes(ctx -> showPath(ctx.getSource(), words(StringArgumentType.getString(ctx, "path"))))));
    }
}
