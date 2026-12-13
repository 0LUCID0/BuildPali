package dev.buildpali.core.platform.fabric.v1_21_1.command.categories;

import com.mojang.brigadier.tree.CommandNode;
import dev.buildpali.core.platform.fabric.v1_21_1.BuildPaliCoreFabricMod;
import dev.buildpali.core.platform.fabric.v1_21_1.command.categories.HelpRegistry.CategoryHelp;
import dev.buildpali.core.platform.fabric.v1_21_1.command.categories.HelpRegistry.CommandHelp;
import net.minecraft.server.command.ServerCommandSource;
import net.minecraft.text.ClickEvent;
import net.minecraft.text.HoverEvent;
import net.minecraft.text.MutableText;
import net.minecraft.text.Style;
import net.minecraft.text.Text;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

import static dev.buildpali.core.platform.fabric.v1_21_1.command.categories.HelpRegistry.CATEGORY_HELP;

/**
 * Draws the in-game /bp help pages in chat: breadcrumbs, clickable command lines, examples, flows and the not-found page.
 */
final class HelpPageFormatter {

    private static final int HELP_LINK_COLOR = 0xFFFF55;

    private HelpPageFormatter() {}

    record Crumb(String label, String address) {}

    static void say(ServerCommandSource source, Text text) {
        source.sendFeedback(() -> text, false);
    }

    static void blank(ServerCommandSource source) {
        say(source, Text.literal(""));
    }

    static void header(ServerCommandSource source, List<Crumb> crumbs) {
        MutableText line = Text.literal("§6§l━━━ ").append(crumbLink("BP", ""));
        for (Crumb c : crumbs) {
            line.append(Text.literal(" §8› "));
            String label = c.label().toUpperCase(Locale.ROOT);
            line.append(c.address() == null ? Text.literal("§6§l" + label) : crumbLink(label, c.address()));
        }
        say(source, line.append(Text.literal(" §6§l━━━")));
    }

    static MutableText crumbLink(String label, String address) {
        return Text.literal(label).setStyle(Style.EMPTY
            .withColor(HELP_LINK_COLOR)
            .withClickEvent(new ClickEvent(ClickEvent.Action.RUN_COMMAND, HelpTreeResolver.helpCommand(address)))
            .withHoverEvent(new HoverEvent(HoverEvent.Action.SHOW_TEXT,
                BuildPaliCoreFabricMod.msg("help.click.help", "name", HelpTreeResolver.helpCommand(address)))));
    }

    static void footer(ServerCommandSource source, String parent) {
        blank(source);
        say(source, BuildPaliCoreFabricMod.msg("help.back", "command", HelpTreeResolver.helpCommand(parent))
            .setStyle(Style.EMPTY
                .withClickEvent(new ClickEvent(ClickEvent.Action.RUN_COMMAND, HelpTreeResolver.helpCommand(parent)))
                .withHoverEvent(new HoverEvent(HoverEvent.Action.SHOW_TEXT,
                    BuildPaliCoreFabricMod.msg("help.click.help", "name", HelpTreeResolver.helpCommand(parent))))));
    }

    static void description(ServerCommandSource source, String key) {
        say(source, Text.literal("§7" + BuildPaliCoreFabricMod.getLocalizedString(key)));
    }

    static MutableText commandItem(List<String> path, int from, String args, String desc) {
        String literal = "/bp " + String.join(" ", path);
        int page = path.size();
        while (page > 2 && HelpTreeResolver.isOptionWord(page - 1, path.get(page - 1))) page--;
        String opens = String.join(" ", path.subList(0, page));
        MutableText hover = Text.literal("§f" + literal + (args.isEmpty() ? "" : " " + args));
        if (desc != null && !desc.isEmpty()) hover.append(Text.literal("\n§7" + desc));
        hover.append(Text.literal("\n\n")).append(BuildPaliCoreFabricMod.msg("help.click.details"))
            .append(Text.literal("\n")).append(BuildPaliCoreFabricMod.msg("help.click.insert"));
        MutableText line = Text.literal(" §8▸ ").append(Text.literal(String.join(" ", path.subList(from, path.size())))
            .setStyle(Style.EMPTY
                .withColor(HELP_LINK_COLOR)
                .withClickEvent(new ClickEvent(ClickEvent.Action.RUN_COMMAND, HelpTreeResolver.helpCommand(opens)))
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

    static MutableText writtenItem(ServerCommandSource source, String category, CommandHelp cmd) {
        String full = HelpTreeResolver.fullCommand(source, cmd.name(), category);
        List<String> path = HelpTreeResolver.literalPath(source, full);
        String desc = BuildPaliCoreFabricMod.getLocalizedString(cmd.description());
        if (path.size() < 2) return Text.literal(" §8· §7" + cmd.name() + " §8— §7" + desc);
        return commandItem(path, 1, HelpTreeResolver.argsAfter(full, path.size()), desc);
    }

    static MutableText treeItem(List<String> at, String name, String usage) {
        List<String> path = new ArrayList<>(at);
        path.add(name);
        String key = HelpTreeResolver.pathDescKey(path);
        return commandItem(path, 1, usage.length() > name.length() ? usage.substring(name.length()).trim() : "",
            key == null ? null : BuildPaliCoreFabricMod.getLocalizedString(key));
    }

    static MutableText usageLine(String command) {
        return Text.literal("  ").append(BuildPaliCoreFabricMod.msg("help.input.label").append(" ").append(command)
            .setStyle(Style.EMPTY
                .withColor(0x55FFFF)
                .withClickEvent(new ClickEvent(ClickEvent.Action.SUGGEST_COMMAND, command.replaceAll("[<\\[(].*$", "").trim() + " "))
                .withHoverEvent(new HoverEvent(HoverEvent.Action.SHOW_TEXT, BuildPaliCoreFabricMod.msg("help.click.input")))));
    }

    static void examples(ServerCommandSource source, CategoryHelp ch) {
        if (ch == null || ch.examples() == null || ch.examples().length == 0) return;
        blank(source);
        say(source, BuildPaliCoreFabricMod.msg("help.examples"));
        for (String ex : ch.examples()) say(source, usageLine(ex));
    }

    static void groupBody(ServerCommandSource source, String category, List<String> groups, CategoryHelp group) {
        List<MutableText> commands = new ArrayList<>();
        if (group.commands() != null) for (CommandHelp c : group.commands()) commands.add(writtenItem(source, category, c));
        if (HelpTreeResolver.isFamily(source, category, groups)) {
            List<String> at = HelpTreeResolver.treePath(source, category, groups);
            for (Map.Entry<String, String> e : HelpTreeResolver.unwritten(source, category, at).entrySet()) commands.add(treeItem(at, e.getKey(), e.getValue()));
        }
        if (!commands.isEmpty()) {
            say(source, BuildPaliCoreFabricMod.msg("help.commands"));
            for (MutableText command : commands) say(source, command);
        }
        if (group.subCategories() != null) {
            for (Map.Entry<String, CategoryHelp> n : group.subCategories().entrySet()) {
                List<String> nested = new ArrayList<>(groups);
                nested.add(n.getKey());
                section(source, category, nested, n.getValue());
            }
        }
    }

    static void section(ServerCommandSource source, String category, List<String> groups, CategoryHelp group) {
        String desc = BuildPaliCoreFabricMod.getLocalizedString(group.description());
        String elsewhere = HelpTreeResolver.ownCategory(category, group);
        String address = elsewhere != null ? elsewhere : category + " " + String.join(" ", groups);
        blank(source);
        MutableText heading = Text.literal("").append(Text.literal(String.join(" › ", groups))
                .setStyle(Style.EMPTY
                    .withColor(HELP_LINK_COLOR)
                    .withClickEvent(new ClickEvent(ClickEvent.Action.RUN_COMMAND, HelpTreeResolver.helpCommand(address)))
                    .withHoverEvent(new HoverEvent(HoverEvent.Action.SHOW_TEXT,
                        Text.literal("§7" + desc + "\n\n").append(BuildPaliCoreFabricMod.msg("help.click.details"))))))
            .append(Text.literal(" §8— §7" + desc));
        if (elsewhere != null) heading.append(Text.literal(" ")).append(BuildPaliCoreFabricMod.msg("help.group.elsewhere", "name", elsewhere));
        say(source, heading);
        if (elsewhere == null) groupBody(source, category, groups, group);
    }

    static void showFlows(ServerCommandSource source, HelpTreeResolver.Links links) {
        if (links.isEmpty()) return;
        blank(source);
        say(source, BuildPaliCoreFabricMod.msg("help.single.workflow"));
        if (!links.prev().isEmpty()) say(source, flowLine(source, "help.single.prev", links.prev()));
        if (!links.next().isEmpty()) say(source, flowLine(source, "help.single.next", links.next()));
        if (!links.related().isEmpty()) say(source, flowLine(source, "help.single.related", links.related()));
    }

    static MutableText flowLine(ServerCommandSource source, String labelKey, Set<String> addresses) {
        MutableText line = BuildPaliCoreFabricMod.msg(labelKey);
        boolean first = true;
        for (String a : addresses) {
            if (!first) line.append(Text.literal("§8 · "));
            first = false;
            line.append(flowTarget(source, a));
        }
        return line;
    }

    static MutableText flowTarget(ServerCommandSource source, String address) {
        HelpTreeResolver.Target t = HelpTreeResolver.resolve(source, HelpTreeResolver.words(address));
        if (t == null) return Text.literal("§7" + address);
        boolean any = t.kind() != HelpTreeResolver.Kind.COMMAND || !HelpTreeResolver.isSingle(source, t.path());
        String desc = HelpTreeResolver.describe(source, t);
        MutableText hover = any
            ? BuildPaliCoreFabricMod.msg("help.flow.any", "name", address).append(Text.literal(desc.isEmpty() ? "" : "\n§7" + desc))
            : Text.literal("§f/bp " + address + (desc.isEmpty() ? "" : "\n§7" + desc));
        hover.append(Text.literal("\n\n")).append(BuildPaliCoreFabricMod.msg("help.click.details"));
        return Text.literal(address).setStyle(Style.EMPTY
            .withColor(HELP_LINK_COLOR)
            .withClickEvent(new ClickEvent(ClickEvent.Action.RUN_COMMAND, HelpTreeResolver.helpCommand(HelpTreeResolver.address(t))))
            .withHoverEvent(new HoverEvent(HoverEvent.Action.SHOW_TEXT, hover)));
    }

    static int showRootHelp(ServerCommandSource source) {
        say(source, BuildPaliCoreFabricMod.msg("help.title"));
        say(source, BuildPaliCoreFabricMod.msg("help.usage"));
        blank(source);
        say(source, BuildPaliCoreFabricMod.msg("help.main_categories"));
        for (String cat : HelpTreeResolver.categories(source)) {
            CategoryHelp ch = CATEGORY_HELP.get(cat);
            say(source, categoryLine(source, cat, ch != null ? ch.description() : HelpTreeResolver.categoryDesc(cat)));
        }
        StringBuilder shortcuts = new StringBuilder();
        for (java.util.Map.Entry<String, String> e : CategoryShortcuts.SHORT_TO_FULL.entrySet()) {
            if (shortcuts.length() > 0) shortcuts.append(", ");
            shortcuts.append(e.getKey()).append(" = ").append(e.getValue());
        }
        say(source, BuildPaliCoreFabricMod.msg("help.shortcuts", "list", shortcuts.toString()));
        blank(source);
        say(source, BuildPaliCoreFabricMod.msg("help.syntax.header"));
        for (String kind : new String[]{"mask syntax", "pattern"}) say(source, categoryLine(source, kind, "help.syntax." + kind.split(" ")[0] + ".desc"));
        return 1;
    }

    static MutableText categoryLine(ServerCommandSource source, String category, String descriptionKey) {
        String description = BuildPaliCoreFabricMod.getLocalizedString(descriptionKey);
        MutableText hover = Text.literal("§f" + category.toUpperCase(Locale.ROOT) + "\n§7" + description);
        int count = HelpTreeResolver.usages(source, HelpTreeResolver.treeNode(source, category)).size();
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
                    .withColor(HELP_LINK_COLOR)
                    .withClickEvent(new ClickEvent(ClickEvent.Action.RUN_COMMAND, HelpTreeResolver.helpCommand(category)))
                    .withHoverEvent(new HoverEvent(HoverEvent.Action.SHOW_TEXT, hover))))
            .append(Text.literal(" §7- " + description));
    }

    static void showSyntax(ServerCommandSource source, String kind) {
        if ("mask".equals(kind)) {
            header(source, List.of(new Crumb("mask", "mask"), new Crumb("syntax", null)));
        } else {
            header(source, List.of(new Crumb(kind, null)));
        }
        description(source, "help.syntax." + kind + ".desc");
        blank(source);
        for (int i = 1; ; i++) {
            String key = "help.syntax." + kind + "." + i;
            String line = BuildPaliCoreFabricMod.getLocalizedString(key);
            if (line.equals(key)) break;
            int bar = line.lastIndexOf('|');   // the example may itself hold | (or)
            String token = bar < 0 ? line : line.substring(0, bar);
            String text = bar < 0 ? "" : line.substring(bar + 1);
            say(source, Text.literal(" §8· §b" + token + " §7— " + text));
        }
        footer(source, "mask".equals(kind) ? "mask" : "");
    }

    static void showCategory(ServerCommandSource source, String category) {
        CategoryHelp ch = CATEGORY_HELP.get(category);
        header(source, List.of(new Crumb(category, null)));
        description(source, ch != null ? ch.description() : HelpTreeResolver.categoryDesc(category));
        examples(source, ch);
        showFlows(source, HelpTreeResolver.ownFlows(category));
        if (ch != null && ch.commands() != null && !ch.commands().isEmpty()) {
            blank(source);
            say(source, BuildPaliCoreFabricMod.msg("help.commands"));
            for (CommandHelp c : ch.commands()) say(source, writtenItem(source, category, c));
        }
        if (ch != null && ch.subCategories() != null) {
            for (Map.Entry<String, CategoryHelp> g : ch.subCategories().entrySet()) section(source, category, List.of(g.getKey()), g.getValue());
        }
        List<String> at = List.of(category);
        Map<String, String> rest = HelpTreeResolver.unwritten(source, category, at);
        if (!rest.isEmpty()) {
            blank(source);
            say(source, BuildPaliCoreFabricMod.msg(ch == null ? "help.auto.commands" : "help.other_commands"));
            for (Map.Entry<String, String> e : rest.entrySet()) say(source, treeItem(at, e.getKey(), e.getValue()));
        }
        footer(source, "");
    }

    static void showGroup(ServerCommandSource source, String category, List<String> groups, CategoryHelp group) {
        List<Crumb> crumbs = new ArrayList<>();
        crumbs.add(new Crumb(category, category));
        for (int i = 0; i < groups.size(); i++) {
            crumbs.add(new Crumb(groups.get(i), i == groups.size() - 1 ? null : category + " " + String.join(" ", groups.subList(0, i + 1))));
        }
        header(source, crumbs);
        description(source, group.description());
        examples(source, group);
        showFlows(source, HelpTreeResolver.ownFlows(category + " " + String.join(" ", groups)));
        blank(source);
        groupBody(source, category, groups, group);
        footer(source, crumbs.get(crumbs.size() - 2).address());
    }

    static void showCommand(ServerCommandSource source, String category, List<String> path) {
        HelpTreeResolver.Entry entry = HelpTreeResolver.entryAt(source, category, path);
        List<String> groups = entry != null ? entry.groups() : HelpTreeResolver.familyGroups(source, category, path);
        List<Crumb> crumbs = new ArrayList<>();
        crumbs.add(new Crumb(category, category));
        for (int i = 0; i < groups.size(); i++) crumbs.add(new Crumb(groups.get(i), category + " " + String.join(" ", groups.subList(0, i + 1))));
        for (int i = HelpTreeResolver.treePath(source, category, groups).size(); i < path.size() - 1; i++) {
            crumbs.add(new Crumb(path.get(i), String.join(" ", path.subList(0, i + 1))));
        }
        crumbs.add(new Crumb(path.get(path.size() - 1), null));
        header(source, crumbs);
        String desc = HelpTreeResolver.descKey(source, category, path);
        if (desc != null) description(source, desc);
        CommandNode<ServerCommandSource> node = HelpTreeResolver.treeNode(source, path);
        Map<String, String> under = HelpTreeResolver.namedChildren(source, path);
        String address = String.join(" ", path);
        if (under.isEmpty() || (node != null && node.getCommand() != null)) {
            blank(source);
            say(source, BuildPaliCoreFabricMod.msg(under.isEmpty() ? "help.single.usage" : "help.on_its_own"));
            if (entry != null) {
                say(source, usageLine(HelpTreeResolver.fullCommand(source, entry.cmd().name(), category)));
            } else if (under.isEmpty()) {
                List<String> parent = path.subList(0, path.size() - 1);
                String own = HelpTreeResolver.usages(source, HelpTreeResolver.treeNode(source, parent)).get(path.get(path.size() - 1));
                say(source, usageLine("/bp " + String.join(" ", parent) + " " + (own != null ? own : path.get(path.size() - 1))));
            } else {
                say(source, usageLine("/bp " + address));
            }
        }
        List<String> options = HelpTreeResolver.optionChildren(source, path);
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
            showFlows(source, HelpTreeResolver.flowsOf(source, new HelpTreeResolver.Target(HelpTreeResolver.Kind.COMMAND, category, List.of(), CATEGORY_HELP.get(category), path), HelpTreeResolver.backLinks(source)));
        } else {
            showFlows(source, HelpTreeResolver.ownFlows(address));
            blank(source);
            say(source, BuildPaliCoreFabricMod.msg("help.branches"));
            for (Map.Entry<String, String> b : under.entrySet()) {
                List<String> at = new ArrayList<>(path);
                at.add(b.getKey());
                HelpTreeResolver.Entry written = HelpTreeResolver.entryAt(source, category, at);
                say(source, written != null ? writtenItem(source, category, written.cmd()) : treeItem(path, b.getKey(), b.getValue()));
            }
        }
        footer(source, crumbs.get(crumbs.size() - 2).address());
    }

    static int notFound(ServerCommandSource source, List<String> address) {
        int known = address.size() - 1;
        while (known > 0 && HelpTreeResolver.resolve(source, address.subList(0, known)) == null) known--;
        if (known == 0) {
            source.sendFeedback(() -> BuildPaliCoreFabricMod.msg("help.unknown_category", "topic", address.get(0)), false);
        } else {
            source.sendFeedback(() -> BuildPaliCoreFabricMod.msg("help.not_found", "name", String.join(" ", address)), false);
        }
        List<String> parent = address.subList(0, known);
        List<String> options = HelpTreeResolver.nextWords(source, parent);
        if (!options.isEmpty()) {
            MutableText line = BuildPaliCoreFabricMod.msg("help.available");
            String prefix = parent.isEmpty() ? "" : String.join(" ", parent) + " ";
            for (int i = 0; i < options.size(); i++) {
                String option = options.get(i);
                line.append(Text.literal(i == 0 ? " " : ", ")).append(crumbLink(option, prefix + option));
            }
            say(source, line);
        }
        footer(source, String.join(" ", parent));
        return 0;
    }

    static int render(ServerCommandSource source, HelpTreeResolver.Target t) {
        switch (t.kind()) {
            case ROOT -> showRootHelp(source);
            case SYNTAX -> showSyntax(source, t.category());
            case CATEGORY -> showCategory(source, t.category());
            case GROUP -> showGroup(source, t.category(), t.groups(), t.help());
            case COMMAND -> showCommand(source, t.category(), t.path());
        }
        return 1;
    }

    static int showPath(ServerCommandSource source, List<String> address) {
        HelpTreeResolver.Target t = HelpTreeResolver.resolve(source, address);
        return t == null ? notFound(source, address) : render(source, t);
    }

    static int showCategoryPage(ServerCommandSource source, String category) {
        return showPath(source, HelpTreeResolver.words(category));
    }

    static int showIncompleteSubCommandHelp(ServerCommandSource source, String category, String subCategory) {
        HelpTreeResolver.Target t = HelpTreeResolver.resolve(source, HelpTreeResolver.words(category + " " + subCategory));
        if (t == null || t.kind() != HelpTreeResolver.Kind.GROUP) source.sendFeedback(() -> BuildPaliCoreFabricMod.msg("help.incomplete.warning"), false);
        return t == null ? showCategoryPage(source, category) : render(source, t);
    }
}
