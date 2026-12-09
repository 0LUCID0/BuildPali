package dev.buildpali.core.platform.fabric.v1_21_1.command.categories;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.suggestion.SuggestionProvider;
import com.mojang.brigadier.suggestion.SuggestionsBuilder;
import net.minecraft.server.command.CommandManager;
import net.minecraft.server.command.ServerCommandSource;

import java.util.List;
import java.util.Locale;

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

    /**
     * Whether the word at {@code index} of a /bp path (0: the category) is an option of the command before it — a flag
     * (clip paste -a) or a switch (sys fast on, sys job pause all). A category's own commands never are (sys job confirm).
     */
    public static boolean isOptionWord(int index, String word) {
        return HelpTreeResolver.isOptionWord(index, word);
    }

    /**
     * What's wrong with the flows: an address that isn't a page or isn't written in full, a step to the command itself or
     * to what it sits in (never shown). Empty when all is well; help.covers_every_command runs it.
     */
    public static List<String> flowProblems(ServerCommandSource source) {
        return HelpDiagnostics.flowProblems(source);
    }

    /**
     * How many single commands (not options, not /bp tool brush, which is /bp tool brush again) have a flow step: {with, all},
     * and the addresses of those without, after the counts.
     */
    public static List<String> flowCoverage(ServerCommandSource source) {
        return HelpDiagnostics.flowCoverage(source);
    }

    /**
     * The commands whose page has no description — no written entry and no help.cmd.&lt;path&gt; — by address (not
     * /bp tool brush, which is /bp tool brush again). Empty when all is well; help.covers_every_command runs it.
     */
    public static List<String> undescribed(ServerCommandSource source) {
        return HelpDiagnostics.undescribed(source);
    }

    /**
     * /bp and /bp help, one page: every category (/bp showed ten, /bp help all of them, each its own way),
     * then the mask and pattern syntax.
     */
    public static int showRootHelp(ServerCommandSource source) {
        return HelpPageFormatter.showRootHelp(source);
    }

    /**
     * /bp {@code category} typed on its own: the page /bp help {@code category} shows. It used to be five
     * commands under an "incomplete" warning, and history, object and schem each answered something else.
     */
    public static int showCategoryPage(ServerCommandSource source, String category) {
        return HelpPageFormatter.showCategoryPage(source, category);
    }

    /**
     * /bp {@code category} {@code sub} typed without its arguments: the page /bp help {@code category} {@code sub}
     * shows, under the "needs more arguments" warning (/bp tool brush size used to show the whole category, or "unknown
     * category" when it had no written help). A group of commands (/bp history selection) is a page, not a mistake: no warning.
     */
    public static int showIncompleteSubCommandHelp(ServerCommandSource source, String category, String subCategory) {
        return HelpPageFormatter.showIncompleteSubCommandHelp(source, category, subCategory);
    }

    /** Tab completion for /bp help's words: what may follow the ones typed so far. */
    private static final SuggestionProvider<ServerCommandSource> PATH_SUGGESTIONS = (ctx, builder) -> {
        String typed = builder.getRemaining().toLowerCase(Locale.ROOT);
        int cut = typed.lastIndexOf(' ') + 1;
        String partial = typed.substring(cut);
        SuggestionsBuilder next = builder.createOffset(builder.getStart() + cut);
        for (String w : HelpTreeResolver.nextWords(ctx.getSource(), HelpTreeResolver.words(typed.substring(0, cut)))) {
            if (w.startsWith(partial)) next.suggest(w);
        }
        return next.buildFuture();
    };

    @SuppressWarnings("unused") // dispatcher reserved for future use
    public static void register(LiteralArgumentBuilder<ServerCommandSource> parent, CommandDispatcher<ServerCommandSource> dispatcher) {
        // /bp and /bp help: the same category list
        parent.executes(ctx -> showRootHelp(ctx.getSource()));
        // /bp help <address>: as many words as the page is deep (sys macro recording, tool superpickaxe single)
        parent.then(CommandManager.literal("help")
            .executes(ctx -> showRootHelp(ctx.getSource()))
            .then(CommandManager.argument("path", StringArgumentType.greedyString())
                .suggests(PATH_SUGGESTIONS)
                .executes(ctx -> HelpPageFormatter.showPath(ctx.getSource(), HelpTreeResolver.words(StringArgumentType.getString(ctx, "path"))))));
    }
}
