package dev.buildpali.core.platform.fabric.v1_21_1.command.categories;

import com.mojang.brigadier.tree.CommandNode;
import com.mojang.brigadier.tree.LiteralCommandNode;
import dev.buildpali.core.platform.fabric.v1_21_1.BuildPaliCoreFabricMod;
import dev.buildpali.core.platform.fabric.v1_21_1.command.categories.HelpRegistry.CategoryHelp;
import dev.buildpali.core.platform.fabric.v1_21_1.command.categories.HelpRegistry.CommandHelp;
import net.minecraft.server.command.ServerCommandSource;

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
import java.util.HashMap;
import java.util.LinkedHashMap;

/**
 * Maps a help address to its place in the live command tree, so help pages list the commands and usages that really exist.
 */
final class HelpTreeResolver {

    private HelpTreeResolver() {}

    enum Kind { ROOT, SYNTAX, CATEGORY, GROUP, COMMAND }

    record Target(Kind kind, String category, List<String> groups, CategoryHelp help, List<String> path) {}

    record Entry(List<String> groups, CommandHelp cmd) {}

    record Links(Set<String> prev, Set<String> next, Set<String> related) {
        static Links empty() { return new Links(new LinkedHashSet<>(), new LinkedHashSet<>(), new LinkedHashSet<>()); }
        void add(HelpRegistry.Flow f) {
            if (f == null) return;
            prev.addAll(f.prev());
            next.addAll(f.next());
            related.addAll(f.related());
        }
        boolean isEmpty() { return prev.isEmpty() && next.isEmpty() && related.isEmpty(); }
    }

    private static final Set<String> SWITCHES = Set.of("on", "off", "all", "confirm", "reset", "unlimited");

    private static CommandNode<ServerCommandSource> childIgnoreCase(CommandNode<ServerCommandSource> node, String word) {
        if (node == null || word == null) return null;
        CommandNode<ServerCommandSource> exact = node.getChild(word);
        if (exact != null) return exact;
        for (CommandNode<ServerCommandSource> child : node.getChildren()) {
            if (child.getName().equalsIgnoreCase(word)) return child;
        }
        return null;
    }

    static CommandNode<ServerCommandSource> treeNode(ServerCommandSource source, String... path) {
        if (source.getServer() == null) return null;
        CommandNode<ServerCommandSource> node = source.getServer().getCommandManager().getDispatcher().getRoot().getChild("bp");
        for (String p : path) {
            for (String w : p.split(" ")) {
                if (node == null) return null;
                node = childIgnoreCase(node, w);
            }
        }
        return node;
    }

    static CommandNode<ServerCommandSource> treeNode(ServerCommandSource source, List<String> path) {
        return treeNode(source, path.toArray(new String[0]));
    }

    static Map<String, String> usages(ServerCommandSource source, CommandNode<ServerCommandSource> node) {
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

    static boolean isOptionWord(int index, String word) {
        return index >= 2 && (word.startsWith("-") || SWITCHES.contains(word));
    }

    static Map<String, String> namedChildren(ServerCommandSource source, List<String> at) {
        Map<String, String> out = new TreeMap<>();
        CommandNode<ServerCommandSource> node = treeNode(source, at);
        if (node == null) return out;
        for (Map.Entry<String, String> u : usages(source, node).entrySet()) {
            if (node.getChild(u.getKey()) instanceof LiteralCommandNode && !isOptionWord(at.size(), u.getKey())) out.put(u.getKey(), u.getValue());
        }
        return out;
    }

    static List<String> optionChildren(ServerCommandSource source, List<String> path) {
        List<String> out = new ArrayList<>();
        CommandNode<ServerCommandSource> node = treeNode(source, path);
        if (node == null) return out;
        for (String name : usages(source, node).keySet()) {
            if (node.getChild(name) instanceof LiteralCommandNode && isOptionWord(path.size(), name)) out.add(name);
        }
        return out;
    }

    static String firstWord(String s) {
        int idx = s.indexOf(' ');
        return idx >= 0 ? s.substring(0, idx) : s;
    }

    static String fullCommand(ServerCommandSource source, String name, String category) {
        if (name.startsWith("/bp ")) return name;
        if (category != null && treeNode(source, category, firstWord(name)) != null) return "/bp " + category + " " + name;
        if (name.contains(" ") && CATEGORY_HELP.containsKey(firstWord(name))) return "/bp " + name;
        return category != null ? "/bp " + category + " " + name : "/bp " + name;
    }

    static List<String> literalPath(ServerCommandSource source, String full) {
        List<String> out = new ArrayList<>();
        CommandNode<ServerCommandSource> node = treeNode(source);
        for (String w : (full.startsWith("/bp ") ? full.substring(4) : full).split(" ")) {
            node = childIgnoreCase(node, w);
            if (!(node instanceof LiteralCommandNode)) break;
            out.add(node.getName());
        }
        return out;
    }

    static String argsAfter(String full, int literalWords) {
        String[] w = (full.startsWith("/bp ") ? full.substring(4) : full).split(" ");
        return String.join(" ", Arrays.copyOfRange(w, Math.min(literalWords, w.length), w.length));
    }

    static List<String> treeOnlyCategories(ServerCommandSource source) {
        var bp = treeNode(source);
        List<String> out = new ArrayList<>();
        if (bp == null) return out;
        for (String name : usages(source, bp).keySet()) {
            var node = bp.getChild(name);
            if (!CATEGORY_HELP.containsKey(name) && node instanceof LiteralCommandNode && !node.getChildren().isEmpty()) out.add(name);
        }
        return out;
    }

    static List<String> categories(ServerCommandSource source) {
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

    static String categoryDesc(String category) {
        String key = "help.category." + category + ".desc";
        return BuildPaliCoreFabricMod.getLocalizedString(key).equals(key) ? "help.category.auto.desc" : key;
    }

    static String shortcutParent(String category) {
        String c = category.toLowerCase(Locale.ROOT);
        if (CATEGORY_HELP.containsKey(c)) return null;
        for (String parent : new String[]{"system", "custom"}) {
            CategoryHelp holder = CATEGORY_HELP.get(parent);
            if (holder != null && holder.subCategories() != null && holder.subCategories().containsKey(c)
                    && !("custom".equals(parent) && "brush".equals(c))) {
                return parent;
            }
        }
        return null;
    }

    static String ownCategory(String category, CategoryHelp group) {
        synchronized (CATEGORY_HELP) {
            for (Map.Entry<String, CategoryHelp> e : CATEGORY_HELP.entrySet()) {
                if (e.getValue() == group && !e.getKey().equals(category)) return e.getKey();
            }
        }
        return null;
    }

    static List<String> words(String s) {
        List<String> out = new ArrayList<>();
        if (s == null) return out;
        for (String w : s.trim().toLowerCase(Locale.ROOT).split("\\s+")) if (!w.isEmpty()) out.add(w);
        return out;
    }

    static String helpCommand(String address) {
        return address.isEmpty() ? "/bp help" : "/bp help " + address;
    }

    static Target resolve(ServerCommandSource source, List<String> address) {
        if (address.isEmpty()) return new Target(Kind.ROOT, "", List.of(), null, List.of());
        List<String> w = new ArrayList<>(address);
        // the syntax pages: "pattern" alone, and "mask syntax" (bare "mask" is the global-mask category)
        if (w.equals(List.of("pattern")) || w.equals(List.of("mask", "syntax"))) {
            return new Target(Kind.SYNTAX, w.get(0), List.of(), null, List.of());
        }
        String shortcut = shortcutParent(w.get(0));
        if (shortcut != null) w.add(0, shortcut);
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
        List<String> resolvedPath = new ArrayList<>(path.size());
        CommandNode<ServerCommandSource> n = treeNode(source);
        for (String s : path) {
            n = childIgnoreCase(n, s);
            if (!(n instanceof LiteralCommandNode) || !n.canUse(source)) return null;
            resolvedPath.add(n.getName());
        }
        while (resolvedPath.size() > 2 && isOptionWord(resolvedPath.size() - 1, resolvedPath.get(resolvedPath.size() - 1))) {
            resolvedPath.remove(resolvedPath.size() - 1);
        }
        return new Target(Kind.COMMAND, cat, List.of(), CATEGORY_HELP.get(cat), resolvedPath);
    }

    static String address(Target t) {
        return switch (t.kind()) {
            case ROOT -> "";
            case SYNTAX -> "mask".equals(t.category()) ? "mask syntax" : t.category();
            case CATEGORY -> t.category();
            case GROUP -> t.category() + " " + String.join(" ", t.groups());
            case COMMAND -> String.join(" ", t.path());
        };
    }

    static boolean isSingle(ServerCommandSource source, List<String> path) {
        CommandNode<ServerCommandSource> node = treeNode(source, path);
        if (node == null) return true;
        for (CommandNode<ServerCommandSource> c : node.getChildren()) {
            if (c instanceof LiteralCommandNode && c.canUse(source) && !isOptionWord(path.size(), c.getName())) return false;
        }
        return true;
    }

    static Set<String> above(ServerCommandSource source, Target t) {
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

    static List<String> treePath(ServerCommandSource source, String category, List<String> groups) {
        List<String> path = new ArrayList<>(List.of(category));
        for (String g : groups) {
            List<String> next = new ArrayList<>(path);
            next.add(g);
            if (treeNode(source, next) instanceof LiteralCommandNode) path = next;
        }
        return path;
    }

    static boolean isFamily(ServerCommandSource source, String category, List<String> groups) {
        return !groups.isEmpty() && treePath(source, category, groups).size() > treePath(source, category, groups.subList(0, groups.size() - 1)).size();
    }

    static List<String> nextWords(ServerCommandSource source, List<String> address) {
        Set<String> out = new LinkedHashSet<>();
        Target t = resolve(source, address);
        if (t == null || t.kind() == Kind.SYNTAX) return List.of();
        if (t.kind() == Kind.ROOT) {
            out.addAll(categories(source));
            for (String parent : new String[]{"system", "custom"}) {
                CategoryHelp holder = CATEGORY_HELP.get(parent);
                if (holder != null && holder.subCategories() != null) {
                    for (String sub : holder.subCategories().keySet()) {
                        if (!("custom".equals(parent) && "brush".equals(sub))) out.add(sub);
                    }
                }
            }
            out.add("pattern");
            return new ArrayList<>(out);
        }
        if (t.kind() != Kind.COMMAND && t.help() != null && t.help().subCategories() != null) out.addAll(t.help().subCategories().keySet());
        if (t.kind() == Kind.CATEGORY && "mask".equals(t.category())) out.add("syntax");
        out.addAll(namedChildren(source, t.path()).keySet());
        return new ArrayList<>(out);
    }

    static List<Entry> entries(CategoryHelp ch) {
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

    static Entry entryAt(ServerCommandSource source, String category, List<String> path) {
        for (Entry e : entries(CATEGORY_HELP.get(category))) {
            if (literalPath(source, fullCommand(source, e.cmd().name(), category)).equals(path)) return e;
        }
        return null;
    }

    static Map<String, String> unwritten(ServerCommandSource source, String category, List<String> at) {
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

    static List<String> familyGroups(ServerCommandSource source, String category, List<String> path) {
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

    static Map<String, Links> backLinks(ServerCommandSource source) {
        Map<String, Links> out = new HashMap<>();
        Map<String, HelpRegistry.Flow> flows;
        synchronized (HelpRegistry.FLOWS) {
            flows = new LinkedHashMap<>(HelpRegistry.FLOWS);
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

    static Links flowsOf(ServerCommandSource source, Target command, Map<String, Links> back) {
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

    static Links ownFlows(String address) {
        Links links = Links.empty();
        links.add(HelpRegistry.FLOWS.get(address));
        return links;
    }

    static String pathDescKey(List<String> path) {
        String joined = String.join(".", path);
        String key = "help.cmd." + joined;
        if (!BuildPaliCoreFabricMod.getLocalizedString(key).equals(key)) return key;
        String lowerKey = "help.cmd." + joined.toLowerCase(Locale.ROOT);
        return BuildPaliCoreFabricMod.getLocalizedString(lowerKey).equals(lowerKey) ? null : lowerKey;
    }

    static String descKey(ServerCommandSource source, String category, List<String> path) {
        Entry e = entryAt(source, category, path);
        return e != null ? e.cmd().description() : pathDescKey(path);
    }

    static String describe(ServerCommandSource source, Target t) {
        String key = switch (t.kind()) {
            case ROOT -> null;
            case SYNTAX -> "help.syntax." + t.category() + ".desc";
            case CATEGORY -> t.help() != null ? t.help().description() : categoryDesc(t.category());
            case GROUP -> t.help().description();
            case COMMAND -> descKey(source, t.category(), t.path());
        };
        return key == null ? "" : BuildPaliCoreFabricMod.getLocalizedString(key);
    }
}
