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
        return builder.buildFuture();
    };

    private static final SuggestionProvider<ServerCommandSource> SUBCATEGORY_SUGGESTIONS = (ctx, builder) -> {
        try {
            String topic = StringArgumentType.getString(ctx, "topic");
            CategoryHelp cat = CATEGORY_HELP.get(topic.toLowerCase(Locale.ROOT));
            if (cat != null && cat.subCategories() != null) {
                cat.subCategories().keySet().forEach(builder::suggest);
            }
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
    public static int showIncompleteCommandHelp(ServerCommandSource source, String category) {
        CategoryHelp ch = CATEGORY_HELP.get(category.toLowerCase(Locale.ROOT));
        if (ch == null) {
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
        CategoryHelp ch = CATEGORY_HELP.get(category.toLowerCase(Locale.ROOT));
        if (ch == null || ch.subCategories() == null) {
            return showIncompleteCommandHelp(source, category);
        }

        CategoryHelp sub = ch.subCategories().get(subCategory.toLowerCase(Locale.ROOT));
        if (sub == null) {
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
        String fullCmd;
        if (cmd.name().startsWith("/bp ")) {
            fullCmd = cmd.name();
        } else if (cmd.name().contains(" ") && CATEGORY_HELP.containsKey(firstWord(cmd.name()))) {
            fullCmd = "/bp " + cmd.name();
        } else {
            fullCmd = "/bp " + firstSegment(category, '/') + " " + cmd.name();
        }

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
        CategoryHelp ch = CATEGORY_HELP.get(topic.toLowerCase(Locale.ROOT));
        if (ch == null) {
            source.sendFeedback(() -> BuildPaliCoreFabricMod.msg("help.unknown_category", "topic", topic), false);
            source.sendFeedback(() -> BuildPaliCoreFabricMod.msg("help.available", "list", String.join(", ", CATEGORY_HELP.keySet())), false);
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

            // 못 찾음
            source.sendFeedback(() -> BuildPaliCoreFabricMod.msg("help.not_found", "topic", topic, "subtopic", subtopic), false);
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
                showCommandHelp(source, cmd);
            }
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
        // 명령어가 이미 카테고리로 시작하면 그대로 사용, 아니면 prefix 추가
        String fullCmd;
        String category;
        if (cmd.name().startsWith("/bp ")) {
            fullCmd = cmd.name();
            int sp1 = cmd.name().indexOf(' ');
            int sp2 = sp1 >= 0 ? cmd.name().indexOf(' ', sp1 + 1) : -1;
            category = sp1 >= 0 ? (sp2 >= 0 ? cmd.name().substring(sp1 + 1, sp2) : cmd.name().substring(sp1 + 1)) : "";
        } else if (cmd.name().contains(" ") && CATEGORY_HELP.containsKey(firstWord(cmd.name()))) {
            fullCmd = "/bp " + cmd.name();
            category = firstWord(cmd.name());
        } else if (categoryPrefix != null) {
            fullCmd = "/bp " + categoryPrefix + " " + cmd.name();
            category = categoryPrefix;
        } else {
            fullCmd = "/bp " + cmd.name();
            category = firstWord(cmd.name());
        }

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
