package dev.buildpali.core.platform.fabric.v1_21_1.command.categories;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.suggestion.SuggestionProvider;
import dev.buildpali.core.logic.command.syntax.FlagDictionary;
import dev.buildpali.core.logic.command.syntax.OptionException;
import dev.buildpali.core.platform.fabric.v1_21_1.BuildPaliCoreFabricMod;
import dev.buildpali.core.platform.fabric.v1_21_1.command.CommandRegistryState;
import net.minecraft.server.command.CommandManager;
import net.minecraft.server.command.ServerCommandSource;
import net.minecraft.server.network.ServerPlayerEntity;

import java.util.Map;

/**
 * Registers /bp custom flag, where a player gives a free letter their own meaning ({@code -m} = {@code algo=prim
 * shape=circle}) for every command's options.
 */
public final class FlagCommands {

    private FlagCommands() {}

    private static FlagDictionary flags() {
        return CommandRegistryState.getAliasRegistry().flags();
    }

    private static final SuggestionProvider<ServerCommandSource> MINE = (ctx, builder) -> {
        ServerPlayerEntity player = ctx.getSource().getPlayer();
        if (player != null) {
            for (Character c : flags().userFlags(player.getUuidAsString()).keySet()) builder.suggest(String.valueOf(c));
        }
        return builder.buildFuture();
    };

    public static void register(LiteralArgumentBuilder<ServerCommandSource> parent, CommandDispatcher<ServerCommandSource> dispatcher) {
        assert dispatcher != null;
        LiteralArgumentBuilder<ServerCommandSource> flag = CommandManager.literal("flag")
            .executes(ctx -> HelpCommands.showCategoryPage(ctx.getSource(), "custom flag"));

        // /bp custom flag set <letter> <name=value ...>
        flag.then(CommandManager.literal("set")
            .executes(ctx -> HelpCommands.showIncompleteSubCommandHelp(ctx.getSource(), "custom flag", "set"))
            .then(CommandManager.argument("letter", StringArgumentType.word())
                .executes(ctx -> HelpCommands.showIncompleteSubCommandHelp(ctx.getSource(), "custom flag", "set"))
                .then(CommandManager.argument("expansion", StringArgumentType.greedyString())
                    .executes(FlagCommands::executeSet))));

        // /bp custom flag delete <letter>
        flag.then(CommandManager.literal("delete")
            .executes(ctx -> HelpCommands.showIncompleteSubCommandHelp(ctx.getSource(), "custom flag", "delete"))
            .then(CommandManager.argument("letter", StringArgumentType.word())
                .suggests(MINE)
                .executes(FlagCommands::executeRemove)));

        // /bp system flag list
        flag.then(CommandManager.literal("list").executes(FlagCommands::executeList));

        parent.then(flag);
    }

    private static ServerPlayerEntity player(CommandContext<ServerCommandSource> ctx) {
        ServerPlayerEntity player = ctx.getSource().getPlayer();
        if (player == null) ctx.getSource().sendFeedback(() -> BuildPaliCoreFabricMod.msg("error.player_only"), false);
        return player;
    }

    private static int executeSet(CommandContext<ServerCommandSource> ctx) {
        ServerPlayerEntity player = player(ctx);
        if (player == null) return 0;
        String letter = StringArgumentType.getString(ctx, "letter");
        String expansion = StringArgumentType.getString(ctx, "expansion");
        if (letter.startsWith("-")) letter = letter.substring(1);
        if (letter.length() != 1) {
            ctx.getSource().sendError(BuildPaliCoreFabricMod.msg("msg.option.bad_letter", "word", letter));
            return 0;
        }
        try {
            flags().define(player.getUuidAsString(), letter.charAt(0), expansion);
        } catch (OptionException e) {
            ctx.getSource().sendError(BuildPaliCoreFabricMod.msg("msg.option." + e.key(), "word", e.word()));
            return 0;
        }
        CommandRegistryState.saveFlags();
        String l = letter;
        ctx.getSource().sendFeedback(() -> BuildPaliCoreFabricMod.msg("msg.flag.set", "letter", l, "expansion", expansion.trim()), false);
        return 1;
    }

    private static int executeRemove(CommandContext<ServerCommandSource> ctx) {
        ServerPlayerEntity player = player(ctx);
        if (player == null) return 0;
        String letter = StringArgumentType.getString(ctx, "letter");
        if (letter.startsWith("-")) letter = letter.substring(1);
        String l = letter;
        if (letter.length() == 1 && flags().remove(player.getUuidAsString(), letter.charAt(0))) {
            CommandRegistryState.saveFlags();
            ctx.getSource().sendFeedback(() -> BuildPaliCoreFabricMod.msg("msg.flag.removed", "letter", l), false);
            return 1;
        }
        ctx.getSource().sendError(BuildPaliCoreFabricMod.msg("msg.flag.not_found", "letter", l));
        return 0;
    }

    private static int executeList(CommandContext<ServerCommandSource> ctx) {
        ServerPlayerEntity player = player(ctx);
        if (player == null) return 0;
        ServerCommandSource source = ctx.getSource();
        source.sendFeedback(() -> BuildPaliCoreFabricMod.msg("msg.flag.list.built_in"), false);
        for (Map.Entry<Character, String> f : FlagDictionary.builtIn().entrySet()) {
            source.sendFeedback(() -> BuildPaliCoreFabricMod.msg("msg.flag.list.entry",
                "letter", String.valueOf(f.getKey()), "expansion", f.getValue()), false);
        }
        Map<Character, String> mine = flags().userFlags(player.getUuidAsString());
        if (mine.isEmpty()) {
            source.sendFeedback(() -> BuildPaliCoreFabricMod.msg("msg.flag.list.mine_empty"), false);
            return 1;
        }
        source.sendFeedback(() -> BuildPaliCoreFabricMod.msg("msg.flag.list.mine"), false);
        for (Map.Entry<Character, String> f : mine.entrySet()) {
            source.sendFeedback(() -> BuildPaliCoreFabricMod.msg("msg.flag.list.entry",
                "letter", String.valueOf(f.getKey()), "expansion", f.getValue()), false);
        }
        return 1;
    }
}
