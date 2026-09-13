package dev.buildpali.core.platform.fabric.v1_21_1.command.categories;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.suggestion.SuggestionProvider;
import dev.buildpali.core.platform.fabric.v1_21_1.BuildPaliCoreFabricMod;
import net.minecraft.server.command.CommandManager;
import net.minecraft.server.command.ServerCommandSource;
import net.minecraft.text.ClickEvent;
import net.minecraft.text.HoverEvent;
import net.minecraft.text.MutableText;
import net.minecraft.text.Style;
import net.minecraft.text.Text;

import java.util.List;
import java.util.Locale;
import java.util.Map;

import static dev.buildpali.core.platform.fabric.v1_21_1.command.categories.HelpRegistry.CATEGORY_HELP;
import static dev.buildpali.core.platform.fabric.v1_21_1.command.categories.HelpRegistry.MAIN_CATEGORIES;

import dev.buildpali.core.platform.fabric.v1_21_1.command.categories.HelpRegistry.CategoryHelp;
import dev.buildpali.core.platform.fabric.v1_21_1.command.categories.HelpRegistry.CommandHelp;

/**
 * Optimized hierarchical help system with 3-level structure:
 * Category -> SubCategory (optional) -> Commands
 *
 * Features:
 * - Builder pattern for clean registration
 * - Clickable command suggestions
 * - Workflow hints (prev/next)
 * - Tab completion support
 */
public final class HelpCommands {
    private HelpCommands() {}

    private static String firstWord(String s) {
        if (s == null || s.isEmpty()) return "";
        int idx = s.indexOf(' ');
        return idx >= 0 ? s.substring(0, idx) : s;
    }

    private static String firstSegment(String s, char delimiter) {
        if (s == null || s.isEmpty()) return "";
        int idx = s.indexOf(delimiter);
        return idx >= 0 ? s.substring(0, idx) : s;
    }

    // ==================== The command tree ====================
    // What's registered is the truth: every /bp command appears in help, the ones with a written
    // entry with their text, the rest with the arguments the command itself takes. (Most commands
    // had no entry, and a category without one answered "unknown category", even to its own
    // commands typed without arguments.)

    /** /bp {@code path...} in the dispatcher ("sys macro" is two steps), or null. */
    private static com.mojang.brigadier.tree.CommandNode<ServerCommandSource> treeNode(ServerCommandSource source, String... path) {
        if (source.getServer() == null) return null;
        com.mojang.brigadier.tree.CommandNode<ServerCommandSource> node =
            source.getServer().getCommandManager().getDispatcher().getRoot().getChild("bp");
        for (String p : path) {
            for (String w : p.split(" ")) {
                if (node == null) return null;
                node = node.getChild(w.toLowerCase(Locale.ROOT));
            }
        }
        return node;
    }

    /**
     * Each child of {@code node} the source may use, by name, with its usage as the dispatcher spells it —
     * its name first, unwrapped: under a node that runs on its own the dispatcher writes a child as
     * optional ("[circle] [&lt;block&gt;]"), which read like a command called [circle].
     */
    private static Map<String, String> usages(ServerCommandSource source, com.mojang.brigadier.tree.CommandNode<ServerCommandSource> node) {
        Map<String, String> out = new java.util.TreeMap<>();
        if (node == null || source.getServer() == null) return out;
        var dispatcher = source.getServer().getCommandManager().getDispatcher();
        for (Map.Entry<com.mojang.brigadier.tree.CommandNode<ServerCommandSource>, String> e
                : dispatcher.getSmartUsage(node, source).entrySet()) {
            String name = e.getKey().getName();
            String usage = e.getValue();
            if (e.getKey() instanceof com.mojang.brigadier.tree.LiteralCommandNode && usage.startsWith("[" + name + "]")) {
                usage = name + usage.substring(name.length() + 2);
            }
            out.put(name, usage);
        }
        return out;
    }

    /** The command a written entry stands for, checked against the tree: "clip list" under history is /bp history clip list. */
    private static String fullCommand(ServerCommandSource source, String name, String category) {
        if (name.startsWith("/bp ")) return name;
        if (category != null && treeNode(source, category, firstWord(name)) != null) return "/bp " + category + " " + name;
        if (name.contains(" ") && CATEGORY_HELP.containsKey(firstWord(name))) return "/bp " + name;
        return category != null ? "/bp " + category + " " + name : "/bp " + name;
    }

    /** "brush sphere &lt;block&gt; &lt;r&gt;" in brush → "sphere"; "/bp gen image ..." in gen → "image"; "undo [n]" → "undo". */
    private static String subWord(String name, String category) {
        String s = name.startsWith("/bp ") ? name.substring(4) : name;
        String first = firstWord(s);
        if (first.equals(category) && s.contains(" ")) s = s.substring(first.length() + 1);
        return firstSegment(firstWord(s), '|').toLowerCase(Locale.ROOT);
    }

    /** The subcommands a written category (and its subcategories) already describes. */
    private static java.util.Set<String> covered(CategoryHelp ch, String category) {
        java.util.Set<String> out = new java.util.HashSet<>();
        if (ch == null) return out;
        if (ch.commands() != null) for (CommandHelp c : ch.commands()) out.add(subWord(c.name(), category));
        if (ch.subCategories() != null) {
            for (CategoryHelp sub : ch.subCategories().values()) out.addAll(covered(sub, category));
        }
        return out;
    }

    /** Categories registered under /bp that have no written help (shape, object, schem...), not the alias router's argument. */
    private static List<String> treeOnlyCategories(ServerCommandSource source) {
        var bp = treeNode(source);
        List<String> out = new java.util.ArrayList<>();
        if (bp == null) return out;
        for (String name : usages(source, bp).keySet()) {
            var node = bp.getChild(name);
            if (!CATEGORY_HELP.containsKey(name) && node instanceof com.mojang.brigadier.tree.LiteralCommandNode
                    && !node.getChildren().isEmpty()) out.add(name);
        }
        return out;
    }

    /** Every category the source may use, in the order /bp lists them: the main ones first, then the rest. */
    private static List<String> categories(ServerCommandSource source) {
        java.util.LinkedHashSet<String> order = new java.util.LinkedHashSet<>(MAIN_CATEGORIES);
        order.addAll(CATEGORY_HELP.keySet());
        order.addAll(treeOnlyCategories(source));
        order.remove("help");
        if (source.getServer() == null) return new java.util.ArrayList<>(order);
        java.util.Set<String> usable = usages(source, treeNode(source)).keySet();
        List<String> out = new java.util.ArrayList<>();
        for (String c : order) if (usable.contains(c)) out.add(c);
        return out;
    }

    /** A category's description key, or the generic one when it has none. */
    private static String categoryDesc(String category) {
        String key = "help.category." + category + ".desc";
        return BuildPaliCoreFabricMod.getLocalizedString(key).equals(key) ? "help.category.auto.desc" : key;
    }

    private static MutableText usageLine(String command) {
        return Text.literal(" §8▸ ").append(Text.literal(command)
            .setStyle(Style.EMPTY
                .withColor(0x55FFFF)
                .withClickEvent(new ClickEvent(ClickEvent.Action.SUGGEST_COMMAND, command.replaceAll("[<\\[].*$", "").trim() + " "))
                .withHoverEvent(new HoverEvent(HoverEvent.Action.SHOW_TEXT, BuildPaliCoreFabricMod.msg("help.click.input")))));
    }

    /** The subcommands of /bp {@code category} with no written entry, each with its arguments. */
    private static void showUndocumented(ServerCommandSource source, String category, CategoryHelp ch) {
        var node = treeNode(source, category);
        java.util.Set<String> done = covered(ch, category);
        List<String> lines = new java.util.ArrayList<>();
        for (Map.Entry<String, String> e : usages(source, node).entrySet()) {
            if (!done.contains(e.getKey())) lines.add("/bp " + category + " " + e.getValue());
        }
        if (lines.isEmpty()) return;
        source.sendFeedback(() -> Text.literal(""), false);
        source.sendFeedback(() -> BuildPaliCoreFabricMod.msg(ch == null ? "help.auto.commands" : "help.other_commands"), false);
        for (String line : lines) source.sendFeedback(() -> usageLine(line), false);
    }

    /** A category with no written help, from the command tree. */
    private static int showTreeCategory(ServerCommandSource source, String category) {
        source.sendFeedback(() -> Text.literal("§6§l━━━ " + category.toUpperCase(Locale.ROOT) + " ━━━"), false);
        source.sendFeedback(() -> Text.literal("§7" + BuildPaliCoreFabricMod.getLocalizedString(categoryDesc(category))), false);
        showUndocumented(source, category, null);
        return 1;
    }

    /** /bp {@code category} {@code sub} from the command tree: its usage, and its branches' when it has any. */
    private static int showTreeCommand(ServerCommandSource source, String category, String sub) {
        var parent = treeNode(source, category);
        var node = treeNode(source, category, sub);
        if (node == null) return 0;
        String own = usages(source, parent).get(node.getName());
        source.sendFeedback(() -> Text.literal("§6§l━━━ " + category.toUpperCase(Locale.ROOT) + " "
            + sub.toUpperCase(Locale.ROOT) + " ━━━"), false);
        source.sendFeedback(() -> BuildPaliCoreFabricMod.msg("help.single.usage"), false);
        if (own != null) source.sendFeedback(() -> usageLine("/bp " + category + " " + own), false);
        Map<String, String> branches = usages(source, node);
        if (branches.size() > 1) {
            for (String b : branches.values()) source.sendFeedback(() -> usageLine("/bp " + category + " " + sub + " " + b), false);
        }
        return 1;
    }

    // ==================== Public API ====================

    /**
     * /bp and /bp help, one page: every category (/bp showed ten, /bp help all of them, each its own way),
     * then the mask and pattern syntax.
     */
    public static int showRootHelp(ServerCommandSource source) {
        source.sendFeedback(() -> BuildPaliCoreFabricMod.msg("help.title"), false);
        source.sendFeedback(() -> BuildPaliCoreFabricMod.msg("help.usage"), false);
        source.sendFeedback(() -> Text.literal(""), false);
        source.sendFeedback(() -> BuildPaliCoreFabricMod.msg("help.main_categories"), false);
        for (String cat : categories(source)) {
            CategoryHelp ch = CATEGORY_HELP.get(cat);
            source.sendFeedback(() -> createCategoryLine(source, cat, ch != null ? ch.description() : categoryDesc(cat)), false);
        }
        source.sendFeedback(() -> Text.literal(""), false);
        source.sendFeedback(() -> BuildPaliCoreFabricMod.msg("help.syntax.header"), false);
        for (String kind : new String[]{"mask", "pattern"}) {
            source.sendFeedback(() -> createCategoryLine(source, kind, "help.syntax." + kind + ".desc"), false);
        }
        source.sendFeedback(() -> Text.literal(""), false);
        source.sendFeedback(() -> BuildPaliCoreFabricMod.msg("help.category.click_hint"), false);
        return 1;
    }

    /** A category in the root list: its description beside it, and on hover how many commands and which groups it holds. */
    private static MutableText createCategoryLine(ServerCommandSource source, String category, String descriptionKey) {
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
                    .withClickEvent(new ClickEvent(ClickEvent.Action.RUN_COMMAND, "/bp help " + category))
                    .withHoverEvent(new HoverEvent(HoverEvent.Action.SHOW_TEXT, hover))))
            .append(Text.literal(" §7- " + description));
    }

    // ==================== Tab Completion ====================

    private static final SuggestionProvider<ServerCommandSource> CATEGORY_SUGGESTIONS = (ctx, builder) -> {
        categories(ctx.getSource()).forEach(builder::suggest);
        CategoryHelp sys = CATEGORY_HELP.get("sys");
        if (sys != null && sys.subCategories() != null) sys.subCategories().keySet().forEach(builder::suggest);   // /bp help macro
        builder.suggest("mask").suggest("pattern");
        return builder.buildFuture();
    };

    private static final SuggestionProvider<ServerCommandSource> SUBCATEGORY_SUGGESTIONS = (ctx, builder) -> {
        try {
            String topic = StringArgumentType.getString(ctx, "topic").toLowerCase(Locale.ROOT);
            CategoryHelp cat = underSys(topic) != null ? underSys(topic) : CATEGORY_HELP.get(topic);
            if (cat != null && cat.subCategories() != null) {
                cat.subCategories().keySet().forEach(builder::suggest);
            }
            usages(ctx.getSource(), treeNode(ctx.getSource(), underSys(topic) != null ? "sys " + topic : topic)).keySet().forEach(builder::suggest);
        } catch (IllegalArgumentException ignored) {
            // topic argument not yet specified
        }
        return builder.buildFuture();
    };

    // ==================== Public API for bare categories and incomplete commands ====================

    /** alias, args, macro, job: written help under sys (their commands are /bp sys ...), or null. */
    private static CategoryHelp underSys(String category) {
        CategoryHelp sys = CATEGORY_HELP.get("sys");
        String c = category.toLowerCase(Locale.ROOT);
        return CATEGORY_HELP.containsKey(c) || sys == null || sys.subCategories() == null ? null : sys.subCategories().get(c);
    }

    /**
     * /bp {@code category} typed on its own: the page /bp help {@code category} shows. It used to be five
     * commands under an "incomplete" warning, and history, object and schem each answered something else.
     */
    public static int showCategoryPage(ServerCommandSource source, String category) {
        String c = category.toLowerCase(Locale.ROOT);
        CategoryHelp inSys = underSys(c);
        if (inSys != null) return showSubCategoryHelp(source, "sys", c, inSys);   // /bp sys macro = /bp help sys macro
        return showCategoryHelp(source, c, null);
    }

    /**
     * /bp {@code category} {@code sub} typed without its arguments: the page /bp help {@code category} {@code sub}
     * shows, under the "needs more arguments" warning (/bp brush size used to show the whole category, or "unknown
     * category" when it had no written help). A group of commands (/bp history sel) is a page, not a mistake: no warning.
     */
    public static int showIncompleteSubCommandHelp(ServerCommandSource source, String category, String subCategory) {
        String c = category.toLowerCase(Locale.ROOT);
        String s = subCategory.toLowerCase(Locale.ROOT);
        CategoryHelp ch = underSys(c) != null ? underSys(c) : CATEGORY_HELP.get(c);
        boolean group = ch != null && ch.subCategories() != null && ch.subCategories().containsKey(s);
        if (!group) source.sendFeedback(() -> BuildPaliCoreFabricMod.msg("help.incomplete.warning"), false);
        if (showSubtopic(source, c, s, false) == 0) return showCategoryPage(source, c);
        return 1;
    }

    /**
     * /bp help {@code topic} {@code sub}: a group of the category's commands, or one command, written or from the
     * command tree. Groups come first — none is named after a command other than its own family (see
     * {@link HelpRegistry.CategoryHelp.Builder#sub}). The sys parts (macro, alias...) answer as categories of their own.
     *
     * @return 0, having said nothing, when there's no such group or command (unless {@code sayMissing})
     */
    private static int showSubtopic(ServerCommandSource source, String topic, String sub, boolean sayMissing) {
        CategoryHelp inSys = underSys(topic);
        CategoryHelp ch = inSys != null ? inSys : CATEGORY_HELP.get(topic);
        String parent = inSys != null ? "sys" : topic;
        String label = inSys != null ? "sys/" + topic : topic;
        if (ch != null && ch.subCategories() != null && ch.subCategories().containsKey(sub)) {
            // /bp help macro recording: its entries are written relative to sys ("macro record <name>")
            return showSubCategoryHelp(source, parent, inSys != null ? topic + " " + sub : sub, ch.subCategories().get(sub));
        }
        if (ch != null) {
            CommandHelp found = findCommandInCategory(ch, sub, topic);
            if (found != null) return showSingleCommandHelp(source, label, found);
            if (ch.subCategories() != null) {
                for (Map.Entry<String, CategoryHelp> g : ch.subCategories().entrySet()) {
                    found = findCommandAnywhere(g.getValue(), sub, topic);
                    if (found != null) return showSingleCommandHelp(source, label + "/" + g.getKey(), found);
                }
            }
        }
        // a registered command without a written entry: what the command tree knows
        String[] path = inSys != null ? new String[]{"sys", topic, sub} : new String[]{topic, sub};
        if (treeNode(source, path) != null) {
            return inSys != null ? showTreeCommand(source, "sys " + topic, sub) : showTreeCommand(source, topic, sub);
        }
        if (!sayMissing) return 0;
        source.sendFeedback(() -> BuildPaliCoreFabricMod.msg("help.not_found", "name", topic + " " + sub), false);
        if (ch != null && ch.subCategories() != null && !ch.subCategories().isEmpty()) {
            source.sendFeedback(() -> BuildPaliCoreFabricMod.msg("help.subcategories.available", "list", String.join(", ", ch.subCategories().keySet())), false);
        }
        List<String> names = new java.util.ArrayList<>(usages(source, treeNode(source, inSys != null ? new String[]{"sys", topic} : new String[]{topic})).keySet());
        if (!names.isEmpty()) {
            source.sendFeedback(() -> BuildPaliCoreFabricMod.msg("help.commands.available", "list", String.join(", ", names)), false);
        }
        return 0;
    }

    // ==================== Command Search ====================

    /** A written command in the category or any of its subcategories. */
    private static CommandHelp findCommandAnywhere(CategoryHelp ch, String cmdName, String categoryName) {
        CommandHelp found = findCommandInCategory(ch, cmdName.toLowerCase(Locale.ROOT), categoryName);
        if (found != null || ch.subCategories() == null) return found;
        for (CategoryHelp sub : ch.subCategories().values()) {
            found = findCommandAnywhere(sub, cmdName, categoryName);
            if (found != null) return found;
        }
        return null;
    }

    /**
     * 카테고리 내에서 명령어 검색
     */
    private static CommandHelp findCommandInCategory(CategoryHelp ch, String cmdName, String categoryName) {
        if (ch.commands() == null) return null;

        String searchLower = cmdName.toLowerCase(Locale.ROOT);
        String categoryPrefix = categoryName.toLowerCase(Locale.ROOT) + " ";
        for (CommandHelp cmd : ch.commands()) {
            String name = cmd.name().toLowerCase(Locale.ROOT);
            // 정확히 일치
            if (name.equals(searchLower)) return cmd;
            // "category cmdname" 형태에서 cmdname만 일치
            if (name.startsWith(categoryPrefix) &&
                firstWord(name.substring(categoryName.length() + 1)).equals(searchLower)) {
                return cmd;
            }
            // 첫 단어만 일치
            if (firstWord(name).equals(searchLower)) return cmd;
        }
        return null;
    }

    /**
     * 개별 명령어 상세 도움말 표시
     */
    private static int showSingleCommandHelp(ServerCommandSource source, String category, CommandHelp cmd) {
        String cmdDisplayName = firstWord(cmd.name()).toUpperCase(Locale.ROOT);

        source.sendFeedback(() -> Text.literal("§6§l━━━ " + category.toUpperCase(Locale.ROOT) + " " + cmdDisplayName + " ━━━"), false);
        source.sendFeedback(() -> Text.literal("§7" + BuildPaliCoreFabricMod.getLocalizedString(cmd.description())), false);
        source.sendFeedback(() -> Text.literal(""), false);

        // 사용법
        String fullCmd = fullCommand(source, cmd.name(), firstSegment(category, '/'));

        source.sendFeedback(() -> BuildPaliCoreFabricMod.msg("help.single.usage"), false);
        source.sendFeedback(() -> Text.literal(" §8▸ ").append(clickableCommand(fullCmd,
            BuildPaliCoreFabricMod.getLocalizedString("help.click.input"))), false);
        source.sendFeedback(() -> Text.literal(""), false);

        // 워크플로우
        if ((cmd.workflowPrev() != null && !cmd.workflowPrev().isEmpty()) ||
            (cmd.workflowNext() != null && !cmd.workflowNext().isEmpty())) {
            source.sendFeedback(() -> BuildPaliCoreFabricMod.msg("help.single.workflow"), false);

            if (cmd.workflowPrev() != null && !cmd.workflowPrev().isEmpty()) {
                MutableText prevLine = BuildPaliCoreFabricMod.msg("help.single.prev");
                boolean first = true;
                for (String prev : cmd.workflowPrev()) {
                    if (!first) prevLine.append(Text.literal("§7, "));
                    first = false;
                    prevLine.append(Text.literal("§b" + prev)
                        .setStyle(Style.EMPTY
                            .withClickEvent(new ClickEvent(ClickEvent.Action.RUN_COMMAND, "/bp help " + firstWord(prev)))
                            .withHoverEvent(new HoverEvent(HoverEvent.Action.SHOW_TEXT,
                                BuildPaliCoreFabricMod.msg("help.click.help", "name", prev)))));
                }
                source.sendFeedback(() -> prevLine, false);
            }

            if (cmd.workflowNext() != null && !cmd.workflowNext().isEmpty()) {
                MutableText nextLine = BuildPaliCoreFabricMod.msg("help.single.next");
                boolean first = true;
                for (String next : cmd.workflowNext()) {
                    if (!first) nextLine.append(Text.literal("§7, "));
                    first = false;
                    nextLine.append(Text.literal("§a" + next)
                        .setStyle(Style.EMPTY
                            .withClickEvent(new ClickEvent(ClickEvent.Action.RUN_COMMAND, "/bp help " + firstWord(next)))
                            .withHoverEvent(new HoverEvent(HoverEvent.Action.SHOW_TEXT,
                                BuildPaliCoreFabricMod.msg("help.click.help", "name", next)))));
                }
                source.sendFeedback(() -> nextLine, false);
            }
        }

        source.sendFeedback(() -> Text.literal(""), false);
        String backCategory = firstSegment(category, '/');
        source.sendFeedback(() -> BuildPaliCoreFabricMod.msg("help.back", "category", backCategory)
            .setStyle(Style.EMPTY
                .withClickEvent(new ClickEvent(ClickEvent.Action.RUN_COMMAND, "/bp help " + backCategory))), false);

        return 1;
    }

    // ==================== Text Formatting ====================

    private static MutableText clickableCommand(String command, String descriptionKey) {
        String description = BuildPaliCoreFabricMod.getLocalizedString(descriptionKey);
        return Text.literal(command)
            .setStyle(Style.EMPTY
                .withColor(0x55FFFF)
                .withClickEvent(new ClickEvent(ClickEvent.Action.SUGGEST_COMMAND, command))
                .withHoverEvent(new HoverEvent(HoverEvent.Action.SHOW_TEXT,
                    Text.literal(description + "\n").append(BuildPaliCoreFabricMod.msg("help.click.input")))));
    }

    // ==================== Command Registration ====================

    @SuppressWarnings("unused") // dispatcher reserved for future use
    public static void register(LiteralArgumentBuilder<ServerCommandSource> parent, CommandDispatcher<ServerCommandSource> dispatcher) {
        // /bp and /bp help: the same category list
        parent.executes(ctx -> showRootHelp(ctx.getSource()));

        LiteralArgumentBuilder<ServerCommandSource> help = CommandManager.literal("help")
            .executes(ctx -> showRootHelp(ctx.getSource()));

        // /bp help <category>
        help.then(CommandManager.argument("topic", StringArgumentType.word())
            .suggests(CATEGORY_SUGGESTIONS)
            .executes(ctx -> showCategoryHelp(ctx.getSource(), StringArgumentType.getString(ctx, "topic"), null))
            // /bp help <category> <subcategory>
            .then(CommandManager.argument("subtopic", StringArgumentType.word())
                .suggests(SUBCATEGORY_SUGGESTIONS)
                .executes(ctx -> showCategoryHelp(
                    ctx.getSource(),
                    StringArgumentType.getString(ctx, "topic"),
                    StringArgumentType.getString(ctx, "subtopic")
                ))
            )
        );

        parent.then(help);
    }

    private static int showCategoryHelp(ServerCommandSource source, String topic, String subtopic) {
        String lowerTopic = topic.toLowerCase(Locale.ROOT);
        if (lowerTopic.equals("mask") || lowerTopic.equals("pattern")) return showSyntaxHelp(source, lowerTopic);
        CategoryHelp ch = CATEGORY_HELP.get(lowerTopic);
        if (subtopic != null && (ch != null || underSys(lowerTopic) != null)) {
            return showSubtopic(source, lowerTopic, subtopic.toLowerCase(Locale.ROOT), true);
        }
        if (underSys(lowerTopic) != null) {   // /bp help macro: it lives under sys
            return showSubCategoryHelp(source, "sys", lowerTopic, underSys(lowerTopic));
        }
        if (ch == null) {
            if (treeNode(source, lowerTopic) != null) {
                if (subtopic != null && treeNode(source, lowerTopic, subtopic) != null) {
                    return showTreeCommand(source, lowerTopic, subtopic.toLowerCase(Locale.ROOT));
                }
                return showTreeCategory(source, lowerTopic);
            }
            source.sendFeedback(() -> BuildPaliCoreFabricMod.msg("help.unknown_category", "topic", topic), false);
            List<String> all = new java.util.ArrayList<>(categories(source));
            all.add("mask");
            all.add("pattern");
            source.sendFeedback(() -> BuildPaliCoreFabricMod.msg("help.available", "list", String.join(", ", all)), false);
            return 0;
        }

        // Show main category help
        source.sendFeedback(() -> Text.literal("§6§l━━━ " + topic.toUpperCase(Locale.ROOT) + " ━━━"), false);
        source.sendFeedback(() -> Text.literal("§7" + BuildPaliCoreFabricMod.getLocalizedString(ch.description())), false);
        source.sendFeedback(() -> Text.literal(""), false);

        // Show subcategories if any
        if (ch.subCategories() != null && !ch.subCategories().isEmpty()) {
            source.sendFeedback(() -> BuildPaliCoreFabricMod.msg("help.subcategories"), false);
            for (Map.Entry<String, CategoryHelp> sub : ch.subCategories().entrySet()) {
                String subDesc = BuildPaliCoreFabricMod.getLocalizedString(sub.getValue().description());
                MutableText subLine = Text.literal(" §8▸ ")
                    .append(Text.literal("§b" + sub.getKey())
                        .setStyle(Style.EMPTY
                            .withClickEvent(new ClickEvent(ClickEvent.Action.RUN_COMMAND, "/bp help " + topic + " " + sub.getKey()))
                            .withHoverEvent(new HoverEvent(HoverEvent.Action.SHOW_TEXT,
                                Text.literal(subDesc + "\n").append(BuildPaliCoreFabricMod.msg("help.click.details"))))))
                    .append(Text.literal(" §7- " + subDesc));
                source.sendFeedback(() -> subLine, false);
            }
            source.sendFeedback(() -> Text.literal(""), false);
        }

        // Show examples
        if (ch.examples() != null && ch.examples().length > 0) {
            source.sendFeedback(() -> BuildPaliCoreFabricMod.msg("help.examples"), false);
            for (String ex : ch.examples()) {
                source.sendFeedback(() -> Text.literal(" §8▸ ").append(clickableCommand(ex,
                    BuildPaliCoreFabricMod.getLocalizedString("help.click.input"))), false);
            }
            source.sendFeedback(() -> Text.literal(""), false);
        }

        // Show commands
        if (ch.commands() != null && !ch.commands().isEmpty()) {
            source.sendFeedback(() -> BuildPaliCoreFabricMod.msg("help.commands"), false);
            for (CommandHelp cmd : ch.commands()) {
                // with the category: "limit" in sys is /bp sys limit (it showed /bp limit, no such command)
                showCommandHelp(source, cmd, lowerTopic);
            }
        }

        // and every registered one the text above doesn't cover
        showUndocumented(source, lowerTopic, ch);
        return 1;
    }

    /** One line of syntax help: the token and what it does (help.syntax.&lt;kind&gt;.&lt;n&gt; = "token|text"). */
    private static int showSyntaxHelp(ServerCommandSource source, String kind) {
        source.sendFeedback(() -> Text.literal("§6§l━━━ " + kind.toUpperCase(Locale.ROOT) + " ━━━"), false);
        source.sendFeedback(() -> Text.literal("§7" + BuildPaliCoreFabricMod.getLocalizedString("help.syntax." + kind + ".desc")), false);
        source.sendFeedback(() -> Text.literal(""), false);
        for (int i = 1; ; i++) {
            String key = "help.syntax." + kind + "." + i;
            String line = BuildPaliCoreFabricMod.getLocalizedString(key);
            if (line.equals(key)) break;
            int bar = line.indexOf('|');
            String token = bar < 0 ? line : line.substring(0, bar);
            String text = bar < 0 ? "" : line.substring(bar + 1);
            source.sendFeedback(() -> Text.literal(" §8▸ §b" + token + " §7— " + text), false);
        }
        return 1;
    }

    private static int showSubCategoryHelp(ServerCommandSource source, String parent, String subName, CategoryHelp sub) {
        source.sendFeedback(() -> Text.literal("§6§l━━━ " + parent.toUpperCase(Locale.ROOT) + " / " + subName.toUpperCase(Locale.ROOT) + " ━━━"), false);
        source.sendFeedback(() -> Text.literal("§7" + BuildPaliCoreFabricMod.getLocalizedString(sub.description())), false);
        source.sendFeedback(() -> Text.literal(""), false);

        if (sub.commands() != null && !sub.commands().isEmpty()) {
            source.sendFeedback(() -> BuildPaliCoreFabricMod.msg("help.commands"), false);
            for (CommandHelp cmd : sub.commands()) {
                showCommandHelp(source, cmd, parent);
            }
        }
        // its own subcategories inline: /bp help takes two words, so sys alias manage or tool brush shape
        // could never be asked for, and their commands showed nowhere
        if (sub.subCategories() != null) {
            for (Map.Entry<String, CategoryHelp> nested : sub.subCategories().entrySet()) {
                source.sendFeedback(() -> Text.literal(""), false);
                source.sendFeedback(() -> Text.literal("§6" + nested.getKey() + " §7- "
                    + BuildPaliCoreFabricMod.getLocalizedString(nested.getValue().description())), false);
                if (nested.getValue().commands() != null) {
                    for (CommandHelp cmd : nested.getValue().commands()) showCommandHelp(source, cmd, parent);
                }
            }
        }

        source.sendFeedback(() -> Text.literal(""), false);
        source.sendFeedback(() -> BuildPaliCoreFabricMod.msg("help.back", "category", parent)
            .setStyle(Style.EMPTY
                .withClickEvent(new ClickEvent(ClickEvent.Action.RUN_COMMAND, "/bp help " + parent))), false);

        return 1;
    }

    private static void showCommandHelp(ServerCommandSource source, CommandHelp cmd) {
        showCommandHelp(source, cmd, null);
    }

    private static void showCommandHelp(ServerCommandSource source, CommandHelp cmd, String categoryPrefix) {
        // the command the entry stands for (checked against the tree), and the category its help link opens
        String fullCmd = fullCommand(source, cmd.name(), categoryPrefix);
        String afterBp = fullCmd.substring(4);
        String category = firstWord(afterBp);

        // 명령어 첫 단어 추출 (도움말 링크용)
        String cmdFirstWord = firstSegment(firstWord(cmd.name().replace(category + " ", "")), '|');
        String helpCmd = "/bp help " + category + " " + cmdFirstWord;

        MutableText line = Text.literal(" §8▸ ")
            .append(Text.literal("§b" + cmdFirstWord)
                .setStyle(Style.EMPTY
                    .withColor(0x55FFFF)
                    .withClickEvent(new ClickEvent(ClickEvent.Action.RUN_COMMAND, helpCmd))
                    .withHoverEvent(new HoverEvent(HoverEvent.Action.SHOW_TEXT,
                        BuildPaliCoreFabricMod.msg("help.cmd.details", "cmd", cmdFirstWord)))))
            .append(Text.literal(" §8"))
            .append(clickableCommand(fullCmd, BuildPaliCoreFabricMod.getLocalizedString("help.click.input")))
            .append(Text.literal(" §7— " + BuildPaliCoreFabricMod.getLocalizedString(cmd.description())));
        source.sendFeedback(() -> line, false);

        // Show workflow hints (클릭 가능)
        if ((cmd.workflowPrev() != null && !cmd.workflowPrev().isEmpty()) ||
            (cmd.workflowNext() != null && !cmd.workflowNext().isEmpty())) {

            MutableText wfLine = Text.literal("   §8↳ ");

            if (cmd.workflowPrev() != null && !cmd.workflowPrev().isEmpty()) {
                wfLine.append(BuildPaliCoreFabricMod.msg("help.workflow.prev"));
                boolean first = true;
                for (String prev : cmd.workflowPrev()) {
                    if (!first) wfLine.append(Text.literal("§7, "));
                    first = false;
                    String prevCat = firstWord(prev);
                    wfLine.append(Text.literal("§7" + prev)
                        .setStyle(Style.EMPTY
                            .withClickEvent(new ClickEvent(ClickEvent.Action.RUN_COMMAND, "/bp help " + prevCat))
                            .withHoverEvent(new HoverEvent(HoverEvent.Action.SHOW_TEXT,
                                BuildPaliCoreFabricMod.msg("help.click.help", "name", prev)))));
                }
                wfLine.append(Text.literal(" "));
            }

            if (cmd.workflowNext() != null && !cmd.workflowNext().isEmpty()) {
                wfLine.append(BuildPaliCoreFabricMod.msg("help.workflow.next"));
                boolean first = true;
                for (String next : cmd.workflowNext()) {
                    if (!first) wfLine.append(Text.literal("§7, "));
                    first = false;
                    String nextCat = firstWord(next);
                    wfLine.append(Text.literal("§7" + next)
                        .setStyle(Style.EMPTY
                            .withClickEvent(new ClickEvent(ClickEvent.Action.RUN_COMMAND, "/bp help " + nextCat))
                            .withHoverEvent(new HoverEvent(HoverEvent.Action.SHOW_TEXT,
                                BuildPaliCoreFabricMod.msg("help.click.help", "name", next)))));
                }
            }

            source.sendFeedback(() -> wfLine, false);
        }
    }
}
