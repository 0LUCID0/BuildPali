package dev.buildpali.core.platform.fabric.v1_21_1.command.categories;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.suggestion.SuggestionProvider;
import net.minecraft.server.command.CommandManager;
import net.minecraft.server.command.ServerCommandSource;
import dev.buildpali.core.platform.fabric.v1_21_1.BuildPaliCoreFabricMod;
import dev.buildpali.core.platform.fabric.v1_21_1.command.executor.AliasCommandExecutor;
import dev.buildpali.core.logic.command.alias.CommandAliasRegistry;

import java.util.Map;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * Alias command registration - /bp alias add/list/remove/share/unshare
 */
public final class AliasCommands {
    private AliasCommands() {}
    private static final Logger LOGGER = Logger.getLogger(AliasCommands.class.getName());

    public static void register(LiteralArgumentBuilder<ServerCommandSource> parent, CommandDispatcher<ServerCommandSource> dispatcher) {
        var aliasRegistry = BuildPaliCoreFabricMod.getAliasRegistry();

        LiteralArgumentBuilder<ServerCommandSource> alias = CommandManager.literal("alias")
            .executes(ctx -> HelpCommands.showIncompleteCommandHelp(ctx.getSource(), "alias"));

        // /bp alias add <name> <command>
        alias.then(literalWithUsage("add", "usage.alias.add")
            .then(CommandManager.argument("name", StringArgumentType.word())
                .executes(ctx -> sendUsage(ctx, "usage.alias.add"))
                .then(CommandManager.argument("command", StringArgumentType.greedyString())
                    .executes(AliasCommandExecutor::executeAliasAdd)
                )
            )
        );

        // /bp alias list
        alias.then(CommandManager.literal("list")
            .executes(AliasCommandExecutor::executeAliasList)
        );

        // /bp alias listall (admin only -> permission-node)
        alias.then(CommandManager.literal("listall")
            .requires(source -> dev.buildpali.core.platform.fabric.v1_21_1.BuildPaliCoreFabricMod.hasPermission(source, "buildpali.alias.listall", 2))
            .executes(AliasCommandExecutor::executeAliasListAll)
        );

        // /bp alias remove <name>
        alias.then(literalWithUsage("remove", "usage.alias.remove")
            .then(CommandManager.argument("name", StringArgumentType.word())
                .suggests(suggestOwned(aliasRegistry))
                .executes(AliasCommandExecutor::executeAliasRemove)));

        // /bp alias share <name> <player>
        alias.then(literalWithUsage("share", "usage.alias.share")
            .then(CommandManager.argument("name", StringArgumentType.word())
                .suggests(suggestOwned(aliasRegistry))
                .executes(ctx -> sendUsage(ctx, "usage.alias.share"))
                .then(CommandManager.argument("player", StringArgumentType.word())
                    .suggests(suggestOnlinePlayers())
                    .executes(AliasCommandExecutor::executeAliasShareWithPlayer))));

        // /bp alias unshare <name> <player>
        alias.then(literalWithUsage("unshare", "usage.alias.unshare")
            .then(CommandManager.argument("name", StringArgumentType.word())
                .suggests(suggestOwned(aliasRegistry))
                .executes(ctx -> sendUsage(ctx, "usage.alias.unshare"))
                .then(CommandManager.argument("player", StringArgumentType.word())
                    .executes(AliasCommandExecutor::executeAliasUnshareFromPlayer))));

        // /bp alias global <name> (permission-node: buildpali.alias.global)
        alias.then(literalWithUsage("global", "usage.alias.global")
            .requires(source -> dev.buildpali.core.platform.fabric.v1_21_1.BuildPaliCoreFabricMod.hasPermission(source, "buildpali.alias.global", 2))
            .then(CommandManager.argument("name", StringArgumentType.word())
                .suggests(suggestOwned(aliasRegistry))
                .executes(AliasCommandExecutor::executeAliasGlobal)));

        // /bp alias unglobal <name> (permission-node: buildpali.alias.unglobal)
        alias.then(literalWithUsage("unglobal", "usage.alias.unglobal")
            .requires(source -> dev.buildpali.core.platform.fabric.v1_21_1.BuildPaliCoreFabricMod.hasPermission(source, "buildpali.alias.unglobal", 2))
            .then(CommandManager.argument("name", StringArgumentType.word())
                .suggests(suggestGlobal(aliasRegistry))
                .executes(AliasCommandExecutor::executeAliasUnglobal)));

        // /bp alias rename <old> <new> - rename an alias
        alias.then(literalWithUsage("rename", "usage.alias.rename")
            .then(CommandManager.argument("oldname", StringArgumentType.word())
                .suggests(suggestOwned(aliasRegistry))
                .executes(ctx -> sendUsage(ctx, "usage.alias.rename"))
                .then(CommandManager.argument("newname", StringArgumentType.word())
                    .executes(AliasCommandExecutor::executeAliasRename))));

        // /bp alias info <name> - show alias details
        alias.then(literalWithUsage("info", "usage.alias.info")
            .then(CommandManager.argument("name", StringArgumentType.word())
                .suggests(suggestOwnedAndGlobal(aliasRegistry))
                .executes(AliasCommandExecutor::executeAliasInfo)));

        // /bp alias clear - remove all your aliases
        alias.then(CommandManager.literal("clear")
            .executes(ctx -> {
                ctx.getSource().sendFeedback(() -> BuildPaliCoreFabricMod.msg("alias.clear.confirm"), false);
                return 1;
            })
            .then(CommandManager.literal("confirm")
                .executes(AliasCommandExecutor::executeAliasClear)
            )
        );

        // /bp alias listglobal - list all global aliases
        alias.then(CommandManager.literal("listglobal")
            .executes(AliasCommandExecutor::executeAliasListGlobal)
        );

        parent.then(alias);

        // Dynamic execution nodes for user/global aliases: /bp <alias> [args]
        registerAliasExecutionNodes(dispatcher);
    }

    private static LiteralArgumentBuilder<ServerCommandSource> literalWithUsage(String literal, String usageKey) {
        return CommandManager.literal(literal)
            .executes(ctx -> sendUsage(ctx, usageKey));
    }

    private static int sendUsage(CommandContext<ServerCommandSource> ctx, String usageKey) {
        ctx.getSource().sendFeedback(() -> BuildPaliCoreFabricMod.msg(usageKey), false);
        return 1;
    }

    private static SuggestionProvider<ServerCommandSource> suggestOwned(CommandAliasRegistry registry) {
        return (ctx, builder) -> {
            try {
                String playerId = ctx.getSource().getPlayerOrThrow().getUuidAsString();
                if (registry != null) {
                    registry.getAliasesForOwner(playerId).keySet().forEach(builder::suggest);
                }
            } catch (Exception ignored) {}
            return builder.buildFuture();
        };
    }

    private static SuggestionProvider<ServerCommandSource> suggestGlobal(CommandAliasRegistry registry) {
        return (ctx, builder) -> {
            if (registry != null) {
                registry.getGlobalAliases().keySet().forEach(builder::suggest);
            }
            return builder.buildFuture();
        };
    }

    private static SuggestionProvider<ServerCommandSource> suggestOwnedAndGlobal(CommandAliasRegistry registry) {
        return (ctx, builder) -> {
            try {
                String playerId = ctx.getSource().getPlayerOrThrow().getUuidAsString();
                if (registry != null) {
                    registry.getAliasesForOwner(playerId).keySet().forEach(builder::suggest);
                    registry.getGlobalAliases().keySet().forEach(builder::suggest);
                }
            } catch (Exception ignored) {}
            return builder.buildFuture();
        };
    }

    private static SuggestionProvider<ServerCommandSource> suggestOnlinePlayers() {
        return (ctx, builder) -> {
            var server = ctx.getSource().getServer();
            if (server != null) {
                for (var player : server.getPlayerManager().getPlayerList()) {
                    builder.suggest(player.getName().getString());
                }
            }
            return builder.buildFuture();
        };
    }

    /**
     * Registers literals for each stored alias so users can run them directly: /bp <alias> [args...]
     */
    private static void registerAliasExecutionNodes(CommandDispatcher<ServerCommandSource> dispatcher) {
        var registry = BuildPaliCoreFabricMod.getAliasRegistry();
        if (registry == null) return;

        LiteralArgumentBuilder<ServerCommandSource> bp = CommandManager.literal("bp");
        Map<String, CommandAliasRegistry.AliasWithOwner> aliases = registry.getAllAliasesWithOwners();

        for (CommandAliasRegistry.AliasWithOwner alias : aliases.values()) {
            LiteralArgumentBuilder<ServerCommandSource> lit = CommandManager.literal(alias.aliasName)
                .executes(ctx -> executeStoredAlias(ctx, alias.aliasName, ""))
                .then(CommandManager.argument("args", StringArgumentType.greedyString())
                    .executes(ctx -> executeStoredAlias(ctx, alias.aliasName, StringArgumentType.getString(ctx, "args"))));
            bp.then(lit);
        }

        // Merge with existing /bp root
        dispatcher.register(bp);
    }

    private static int executeStoredAlias(CommandContext<ServerCommandSource> ctx, String aliasName, String args) {
        var registry = BuildPaliCoreFabricMod.getAliasRegistry();
        if (registry == null) return 0;

        String[] argArray = args == null || args.isBlank() ? new String[0] : args.split("\\s+");
        String resolved = registry.resolveAlias(aliasName, argArray);
        if (resolved == null) {
            ctx.getSource().sendError(BuildPaliCoreFabricMod.msg("alias.not_found", "name", aliasName));
            return 0;
        }

        String full = "bp " + resolved;
        try {
            return ctx.getSource().getServer().getCommandManager().getDispatcher().execute(full, ctx.getSource());
        } catch (Exception e) {
            LOGGER.log(Level.SEVERE, "Failed to execute alias '" + aliasName + "'", e);
            ctx.getSource().sendError(BuildPaliCoreFabricMod.msg("msg.error", "message", e.getMessage()));
            return 0;
        }
    }
}
