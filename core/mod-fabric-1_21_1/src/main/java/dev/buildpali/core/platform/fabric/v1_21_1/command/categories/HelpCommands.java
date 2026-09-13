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

    /** /bp {@code path...} in the dispatcher, or null. */
    private static com.mojang.brigadier.tree.CommandNode<ServerCommandSource> treeNode(ServerCommandSource source, String... path) {
        if (source.getServer() == null) return null;
        com.mojang.brigadier.tree.CommandNode<ServerCommandSource> node =
            source.getServer().getCommandManager().getDispatcher().getRoot().getChild("bp");
        for (String p : path) {
            if (node == null) return null;
            node = node.getChild(p.toLowerCase(Locale.ROOT));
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

    /** Categories registered under /bp that have no written help (shape, object, schem...). */
    private static List<String> treeOnlyCategories(ServerCommandSource source) {
        var bp = treeNode(source);
        List<String> out = new java.util.ArrayList<>();
        if (bp == null) return out;
        for (String name : usages(source, bp).keySet()) {
            var node = bp.getChild(name);
            if (!CATEGORY_HELP.containsKey(name) && node != null && !node.getChildren().isEmpty()) out.add(name);
        }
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
     * 루트 /bp 명령어 실행 시 도움말 표시
     */
    public static int showRootHelp(ServerCommandSource source) {
        source.sendFeedback(() -> BuildPaliCoreFabricMod.msg("help.title"), false);
        source.sendFeedback(() -> BuildPaliCoreFabricMod.msg("help.usage"), false);
        source.sendFeedback(() -> Text.literal(""), false);
        source.sendFeedback(() -> BuildPaliCoreFabricMod.msg("help.main_categories"), false);

        // 등록된 카테고리에서 주요 카테고리만 표시
        for (String cat : MAIN_CATEGORIES) {
            CategoryHelp ch = CATEGORY_HELP.get(cat);
            if (ch != null) {
                source.sendFeedback(() -> createCategoryLine(cat, ch.description()), false);
            } else if (treeNode(source, cat) != null) {
                source.sendFeedback(() -> createCategoryLine(cat, categoryDesc(cat)), false);
            }
        }

        source.sendFeedback(() -> Text.literal(""), false);
        source.sendFeedback(() -> Text.literal(" §8▸ ")
            .append(BuildPaliCoreFabricMod.msg("help.view_all")
                .setStyle(Style.EMPTY
                    .withColor(0x55FF55)
                    .withClickEvent(new ClickEvent(ClickEvent.Action.RUN_COMMAND, "/bp help"))
                    .withHoverEvent(new HoverEvent(HoverEvent.Action.SHOW_TEXT,
                        BuildPaliCoreFabricMod.msg("help.view_all.hover"))))), false);
        return 1;
    }

    /**
     * 클릭 가능한 카테고리 라인 생성
     */
    private static MutableText createCategoryLine(String category, String descriptionKey) {
        String description = BuildPaliCoreFabricMod.getLocalizedString(descriptionKey);
        return Text.literal(" §8▸ ")
            .append(Text.literal("§e" + category)
                .setStyle(Style.EMPTY
                    .withColor(0xFFFF55)
                    .withClickEvent(new ClickEvent(ClickEvent.Action.RUN_COMMAND, "/bp help " + category))
                    .withHoverEvent(new HoverEvent(HoverEvent.Action.SHOW_TEXT,
                        BuildPaliCoreFabricMod.msg("help.category.hover", "category", category.toUpperCase(Locale.ROOT), "desc", description)))))
            .append(Text.literal(" §7- " + description));
    }

    // ==================== Tab Completion ====================

    private static final SuggestionProvider<ServerCommandSource> CATEGORY_SUGGESTIONS = (ctx, builder) -> {
        CATEGORY_HELP.keySet().forEach(builder::suggest);
        treeOnlyCategories(ctx.getSource()).forEach(builder::suggest);
        builder.suggest("mask").suggest("pattern");
        return builder.buildFuture();
    };

    private static final SuggestionProvider<ServerCommandSource> SUBCATEGORY_SUGGESTIONS = (ctx, builder) -> {
        try {
            String topic = StringArgumentType.getString(ctx, "topic");
            CategoryHelp cat = CATEGORY_HELP.get(topic.toLowerCase(Locale.ROOT));
            if (cat != null && cat.subCategories() != null) {
                cat.subCategories().keySet().forEach(builder::suggest);
            }
            usages(ctx.getSource(), treeNode(ctx.getSource(), topic)).keySet().forEach(builder::suggest);
        } catch (IllegalArgumentException ignored) {
            // topic argument not yet specified
        }
        return builder.buildFuture();
    };

    // ==================== Public API for incomplete commands ====================

    /**
     * 명령어가 미완성일 때 해당 카테고리의 도움말을 표시합니다.
     * 다른 Commands 클래스에서 호출할 수 있습니다.
     *
     * @param source 명령어 소스
     * @param category 카테고리 이름 (예: "sel", "edit", "clip")
     * @return 성공 시 1
     */
    /** alias, args, macro, job: written help under sys (their commands are /bp sys ...), or null. */
    private static CategoryHelp underSys(String category) {
        CategoryHelp sys = CATEGORY_HELP.get("sys");
        String c = category.toLowerCase(Locale.ROOT);
        return CATEGORY_HELP.containsKey(c) || sys == null || sys.subCategories() == null ? null : sys.subCategories().get(c);
    }

    public static int showIncompleteCommandHelp(ServerCommandSource source, String category) {
        CategoryHelp inSys = underSys(category);
        if (inSys != null) {   // "/bp sys macro" typed bare: that part of sys, not "unknown category"
            source.sendFeedback(() -> BuildPaliCoreFabricMod.msg("help.incomplete.warning"), false);
            return showSubCategoryHelp(source, "sys", category.toLowerCase(Locale.ROOT), inSys);
        }
        CategoryHelp ch = CATEGORY_HELP.get(category.toLowerCase(Locale.ROOT));
        if (ch == null) {
            if (treeNode(source, category) != null) {
                source.sendFeedback(() -> BuildPaliCoreFabricMod.msg("help.incomplete.warning"), false);
                return showTreeCategory(source, category.toLowerCase(Locale.ROOT));
            }
            source.sendFeedback(() -> BuildPaliCoreFabricMod.msg("help.unknown_category", "topic", category), false);
            return 0;
        }

        source.sendFeedback(() -> BuildPaliCoreFabricMod.msg("help.incomplete.warning"), false);
        source.sendFeedback(() -> Text.literal(""), false);

        // Show category header
        source.sendFeedback(() -> BuildPaliCoreFabricMod.msg("help.category.usage", "category", category.toUpperCase(Locale.ROOT)), false);
        source.sendFeedback(() -> Text.literal("§7" + BuildPaliCoreFabricMod.getLocalizedString(ch.description())), false);
        source.sendFeedback(() -> Text.literal(""), false);

        // Show subcategories if any (compact)
        if (ch.subCategories() != null && !ch.subCategories().isEmpty()) {
            source.sendFeedback(() -> BuildPaliCoreFabricMod.msg("help.subcategories.hint",
                "category", category, "subs", String.join(" | ", ch.subCategories().keySet())), false);
        }

        // Show examples (clickable)
        if (ch.examples() != null && ch.examples().length > 0) {
            source.sendFeedback(() -> BuildPaliCoreFabricMod.msg("help.examples"), false);
            for (String ex : ch.examples()) {
                source.sendFeedback(() -> Text.literal(" §8▸ ").append(clickableCommand(ex,
                    BuildPaliCoreFabricMod.getLocalizedString("help.click.input"))), false);
            }
        }

        // Quick command list
        if (ch.commands() != null && !ch.commands().isEmpty()) {
            source.sendFeedback(() -> Text.literal(""), false);
            source.sendFeedback(() -> BuildPaliCoreFabricMod.msg("help.main_commands"), false);
            int count = 0;
            for (CommandHelp cmd : ch.commands()) {
                if (count++ >= 5) {
                    int remaining = ch.commands().size() - 5;
                    source.sendFeedback(() -> BuildPaliCoreFabricMod.msg("help.more_commands",
                        "count", String.valueOf(remaining), "category", category)
                        .setStyle(Style.EMPTY
                            .withClickEvent(new ClickEvent(ClickEvent.Action.RUN_COMMAND, "/bp help " + category))), false);
                    break;
                }
                String cmdName = cmd.name().startsWith(category) ? cmd.name() : category + " " + cmd.name();
                source.sendFeedback(() -> Text.literal(" §8▸ ").append(clickableCommand("/bp " + cmdName, cmd.description()))
                    .append(Text.literal(" §7— " + BuildPaliCoreFabricMod.getLocalizedString(cmd.description()))), false);
            }
        }

        source.sendFeedback(() -> Text.literal(""), false);
        source.sendFeedback(() -> BuildPaliCoreFabricMod.msg("help.full_help", "category", category)
            .setStyle(Style.EMPTY
                .withClickEvent(new ClickEvent(ClickEvent.Action.RUN_COMMAND, "/bp help " + category))), false);

        return 1;
    }

    /**
     * 서브카테고리 명령어가 미완성일 때 도움말을 표시합니다.
     */
    public static int showIncompleteSubCommandHelp(ServerCommandSource source, String category, String subCategory) {
        CategoryHelp inSys = underSys(category);
        if (inSys != null) {   // "/bp sys macro record" typed bare: that command's written help
            source.sendFeedback(() -> BuildPaliCoreFabricMod.msg("help.incomplete.warning"), false);
            CommandHelp written = findCommandAnywhere(inSys, subCategory, category.toLowerCase(Locale.ROOT));
            if (written != null) return showSingleCommandHelp(source, "sys", written);
            return showSubCategoryHelp(source, "sys", category.toLowerCase(Locale.ROOT), inSys);
        }
        CategoryHelp ch = CATEGORY_HELP.get(category.toLowerCase(Locale.ROOT));
        CategoryHelp sub = ch == null || ch.subCategories() == null ? null : ch.subCategories().get(subCategory.toLowerCase(Locale.ROOT));
        if (sub == null) {
            // "/bp brush size" typed bare: that command's help, written or from the command tree —
            // it used to show the whole category, or "unknown category" when it had no written help
            source.sendFeedback(() -> BuildPaliCoreFabricMod.msg("help.incomplete.warning"), false);
            CommandHelp written = ch == null ? null : findCommandAnywhere(ch, subCategory, category);
            if (written != null) return showSingleCommandHelp(source, category, written);
            if (treeNode(source, category, subCategory) != null) return showTreeCommand(source, category, subCategory);
            return showIncompleteCommandHelp(source, category);
        }

        source.sendFeedback(() -> BuildPaliCoreFabricMod.msg("help.incomplete.warning"), false);
        source.sendFeedback(() -> Text.literal(""), false);
        source.sendFeedback(() -> Text.literal("§6§l━━━ " + category.toUpperCase(Locale.ROOT) + " / " + subCategory.toUpperCase(Locale.ROOT) + " ━━━"), false);
        source.sendFeedback(() -> Text.literal("§7" + BuildPaliCoreFabricMod.getLocalizedString(sub.description())), false);
        source.sendFeedback(() -> Text.literal(""), false);

        if (sub.commands() != null && !sub.commands().isEmpty()) {
            source.sendFeedback(() -> BuildPaliCoreFabricMod.msg("help.commands"), false);
            for (CommandHelp cmd : sub.commands()) {
                String fullCmd = "/bp " + category + " " + cmd.name();
                source.sendFeedback(() -> Text.literal(" §8▸ ").append(clickableCommand(fullCmd, cmd.description()))
                    .append(Text.literal(" §7— " + BuildPaliCoreFabricMod.getLocalizedString(cmd.description()))), false);
            }
        }

        return 1;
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

    private static MutableText categoryLink(String category, String descriptionKey) {
        String description = BuildPaliCoreFabricMod.getLocalizedString(descriptionKey);
        return Text.literal("§e" + category)
            .setStyle(Style.EMPTY
                .withClickEvent(new ClickEvent(ClickEvent.Action.RUN_COMMAND, "/bp help " + category))
                .withHoverEvent(new HoverEvent(HoverEvent.Action.SHOW_TEXT,
                    Text.literal(description + "\n").append(BuildPaliCoreFabricMod.msg("help.click.details")))));
    }

    // ==================== Command Registration ====================

    @SuppressWarnings("unused") // dispatcher reserved for future use
    public static void register(LiteralArgumentBuilder<ServerCommandSource> parent, CommandDispatcher<ServerCommandSource> dispatcher) {
        // /bp 만 쳤을 때 카테고리 리스트 표시
        parent.executes(ctx -> showRootHelp(ctx.getSource()));

        LiteralArgumentBuilder<ServerCommandSource> help = CommandManager.literal("help")
            .executes(ctx -> {
                ctx.getSource().sendFeedback(() -> BuildPaliCoreFabricMod.msg("help.title"), false);
                ctx.getSource().sendFeedback(() -> BuildPaliCoreFabricMod.msg("help.usage"), false);
                ctx.getSource().sendFeedback(() -> Text.literal(""), false);

                CATEGORY_HELP.forEach((name, ch) -> {
                    MutableText line = Text.literal(" §8▸ ")
                        .append(categoryLink(name, ch.description()))
                        .append(Text.literal(" §7- " + BuildPaliCoreFabricMod.getLocalizedString(ch.description())));

                    // Show subcategory count if any
                    if (ch.subCategories() != null && !ch.subCategories().isEmpty()) {
                        line.append(BuildPaliCoreFabricMod.msg("help.subcategory_count", "count", String.valueOf(ch.subCategories().size())));
                    }

                    ctx.getSource().sendFeedback(() -> line, false);
                });
                // registered categories without written help, from the command tree
                for (String name : treeOnlyCategories(ctx.getSource())) {
                    String desc = categoryDesc(name);
                    ctx.getSource().sendFeedback(() -> Text.literal(" §8▸ ").append(categoryLink(name, desc))
                        .append(Text.literal(" §7- " + BuildPaliCoreFabricMod.getLocalizedString(desc))), false);
                }
                // the mask and pattern syntax
                for (String name : new String[]{"mask", "pattern"}) {
                    String desc = "help.syntax." + name + ".desc";
                    ctx.getSource().sendFeedback(() -> Text.literal(" §8▸ ").append(categoryLink(name, desc))
                        .append(Text.literal(" §7- " + BuildPaliCoreFabricMod.getLocalizedString(desc))), false);
                }

                ctx.getSource().sendFeedback(() -> Text.literal(""), false);
                ctx.getSource().sendFeedback(() -> BuildPaliCoreFabricMod.msg("help.category.click_hint"), false);
                return 1;
            });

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
        if (ch == null) {
            if (treeNode(source, lowerTopic) != null) {
                if (subtopic != null && treeNode(source, lowerTopic, subtopic) != null) {
                    return showTreeCommand(source, lowerTopic, subtopic.toLowerCase(Locale.ROOT));
                }
                return showTreeCategory(source, lowerTopic);
            }
            source.sendFeedback(() -> BuildPaliCoreFabricMod.msg("help.unknown_category", "topic", topic), false);
            List<String> all = new java.util.ArrayList<>(CATEGORY_HELP.keySet());
            all.addAll(treeOnlyCategories(source));
            source.sendFeedback(() -> BuildPaliCoreFabricMod.msg("help.available", "list", String.join(", ", all)), false);
            return 0;
        }

        // If subtopic requested
        if (subtopic != null) {
            String subLower = subtopic.toLowerCase(Locale.ROOT);

            // 1. 먼저 서브카테고리 확인
            if (ch.subCategories() != null) {
                CategoryHelp subHelp = ch.subCategories().get(subLower);
                if (subHelp != null) {
                    return showSubCategoryHelp(source, topic, subtopic, subHelp);
                }
            }

            // 2. 서브카테고리에 없으면 개별 명령어 검색
            CommandHelp foundCmd = findCommandInCategory(ch, subLower, topic);
            if (foundCmd != null) {
                return showSingleCommandHelp(source, topic, foundCmd);
            }

            // 3. 서브카테고리 내의 명령어도 검색
            if (ch.subCategories() != null) {
                for (Map.Entry<String, CategoryHelp> subEntry : ch.subCategories().entrySet()) {
                    CommandHelp subCmd = findCommandInCategory(subEntry.getValue(), subLower, topic);
                    if (subCmd != null) {
                        return showSingleCommandHelp(source, topic + "/" + subEntry.getKey(), subCmd);
                    }
                }
            }

            // a registered command without a written entry: what the command tree knows
            if (treeNode(source, lowerTopic, subLower) != null) return showTreeCommand(source, lowerTopic, subLower);

            // 못 찾음
            source.sendFeedback(() -> BuildPaliCoreFabricMod.msg("help.not_found", "name", topic + " " + subtopic), false);
            if (ch.subCategories() != null && !ch.subCategories().isEmpty()) {
                source.sendFeedback(() -> BuildPaliCoreFabricMod.msg("help.subcategories.available", "list", String.join(", ", ch.subCategories().keySet())), false);
            }
            if (ch.commands() != null && !ch.commands().isEmpty()) {
                List<String> cmdNames = ch.commands().stream()
                    .map(c -> firstWord(c.name()).replace(topic + " ", ""))
                    .distinct()
                    .limit(5)
                    .toList();
                source.sendFeedback(() -> BuildPaliCoreFabricMod.msg("help.commands.available", "list", String.join(", ", cmdNames)), false);
            }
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
