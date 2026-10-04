package dev.buildpali.core.platform.fabric.v1_21_1.command.categories;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.suggestion.SuggestionProvider;
import net.minecraft.server.command.CommandManager;
import net.minecraft.server.command.ServerCommandSource;
import dev.buildpali.core.platform.fabric.v1_21_1.BuildPaliCoreFabricMod;
import dev.buildpali.core.platform.fabric.v1_21_1.command.CommandRecursionGuard;
import dev.buildpali.core.platform.fabric.v1_21_1.command.DynamicRootCommandManager;
import dev.buildpali.core.platform.fabric.v1_21_1.command.executor.alias.AliasMutationCommandHandler;
import dev.buildpali.core.platform.fabric.v1_21_1.command.executor.alias.AliasQueryCommandHandler;
import dev.buildpali.core.platform.fabric.v1_21_1.command.executor.alias.AliasSharingCommandHandler;
import dev.buildpali.core.logic.command.alias.CommandAliasRegistry;

import java.util.Map;
import java.util.logging.Level;
import java.util.logging.Logger;
import dev.buildpali.core.logic.command.alias.AliasParameterParser;
import dev.buildpali.core.platform.fabric.v1_21_1.command.CommandUtils;
import dev.buildpali.core.platform.fabric.v1_21_1.service.BrushRecipes;

/**
 * Alias command registration - /bp alias add/list/remove/share/unshare
 */
public final class AliasCommands {
    private AliasCommands() {}
    private static final Logger LOGGER = Logger.getLogger(AliasCommands.class.getName());
    private static final java.util.regex.Pattern WHITESPACE_PATTERN = java.util.regex.Pattern.compile("\\s+");

    public static void register(LiteralArgumentBuilder<ServerCommandSource> parent, CommandDispatcher<ServerCommandSource> dispatcher) {
        var aliasRegistry = BuildPaliCoreFabricMod.getAliasRegistry();

        LiteralArgumentBuilder<ServerCommandSource> alias = CommandManager.literal("alias")
            .executes(ctx -> HelpCommands.showCategoryPage(ctx.getSource(), "alias"));

        // /bp alias add <name> <command>
        alias.then(literalWithUsage("add", "usage.alias.add")
            .then(CommandManager.argument("name", StringArgumentType.word())
                .executes(ctx -> sendUsage(ctx, "usage.alias.add"))
                .then(CommandManager.argument("command", StringArgumentType.greedyString())
                    .executes(AliasMutationCommandHandler::executeAliasAdd)
                )
            )
        );

        // /bp alias list
        alias.then(CommandManager.literal("list")
            .executes(AliasQueryCommandHandler::executeAliasList)
        );

        // /bp alias listall (admin only -> permission-node)
        alias.then(CommandManager.literal("listall")
            .requires(source -> BuildPaliCoreFabricMod.hasPermission(source, "buildpali.alias.listall", 2))
            .executes(AliasQueryCommandHandler::executeAliasListAll)
        );

        // /bp alias remove <name>
        alias.then(literalWithUsage("remove", "usage.alias.remove")
            .then(CommandManager.argument("name", StringArgumentType.word())
                .suggests(suggestOwned(aliasRegistry))
                .executes(AliasMutationCommandHandler::executeAliasRemove)));

        // /bp alias share <name> <player>
        alias.then(literalWithUsage("share", "usage.alias.share")
            .then(CommandManager.argument("name", StringArgumentType.word())
                .suggests(suggestOwned(aliasRegistry))
                .executes(ctx -> sendUsage(ctx, "usage.alias.share"))
                .then(CommandManager.argument("player", StringArgumentType.word())
                    .suggests(suggestOnlinePlayers())
                    .executes(AliasSharingCommandHandler::executeAliasShareWithPlayer))));

        // /bp alias unshare <name> <player>
        alias.then(literalWithUsage("unshare", "usage.alias.unshare")
            .then(CommandManager.argument("name", StringArgumentType.word())
                .suggests(suggestOwned(aliasRegistry))
                .executes(ctx -> sendUsage(ctx, "usage.alias.unshare"))
                .then(CommandManager.argument("player", StringArgumentType.word())
                    .executes(AliasSharingCommandHandler::executeAliasUnshareFromPlayer))));

        // /bp alias global <name> (permission-node: buildpali.alias.global)
        alias.then(literalWithUsage("global", "usage.alias.global")
            .requires(source -> BuildPaliCoreFabricMod.hasPermission(source, "buildpali.alias.global", 2))
            .then(CommandManager.argument("name", StringArgumentType.word())
                .suggests(suggestOwned(aliasRegistry))
                .executes(AliasSharingCommandHandler::executeAliasGlobal)));

        // /bp alias unglobal <name> (permission-node: buildpali.alias.unglobal)
        alias.then(literalWithUsage("unglobal", "usage.alias.unglobal")
            .requires(source -> BuildPaliCoreFabricMod.hasPermission(source, "buildpali.alias.unglobal", 2))
            .then(CommandManager.argument("name", StringArgumentType.word())
                .suggests(suggestGlobal(aliasRegistry))
                .executes(AliasSharingCommandHandler::executeAliasUnglobal)));

        // /bp alias rename <old> <new> - rename an alias
        alias.then(literalWithUsage("rename", "usage.alias.rename")
            .then(CommandManager.argument("oldname", StringArgumentType.word())
                .suggests(suggestOwned(aliasRegistry))
                .executes(ctx -> sendUsage(ctx, "usage.alias.rename"))
                .then(CommandManager.argument("newname", StringArgumentType.word())
                    .executes(AliasMutationCommandHandler::executeAliasRename))));

        // /bp alias info <name> - show alias details
        alias.then(literalWithUsage("info", "usage.alias.info")
            .then(CommandManager.argument("name", StringArgumentType.word())
                .suggests(suggestOwnedAndGlobal(aliasRegistry))
                .executes(AliasQueryCommandHandler::executeAliasInfo)));

        // /bp alias clear - remove all your aliases
        alias.then(CommandManager.literal("clear")
            .executes(ctx -> {
                ctx.getSource().sendFeedback(() -> BuildPaliCoreFabricMod.msg("alias.clear.confirm"), false);
                return 1;
            })
            .then(CommandManager.literal("confirm")
                .executes(AliasMutationCommandHandler::executeAliasClear)
            )
        );

        // /bp alias listglobal - list all global aliases
        alias.then(CommandManager.literal("listglobal")
            .executes(AliasQueryCommandHandler::executeAliasListGlobal)
        );

        // /bp alias root <name> - mounts alias as root slash command (/name and //name)
        alias.then(literalWithUsage("root", "usage.alias.root")
            .then(CommandManager.argument("name", StringArgumentType.word())
                .suggests(suggestOwnedAndGlobal(aliasRegistry))
                .executes(AliasCommands::executeRootMount)));

        // /bp alias unroot <name> - unmounts root slash command
        alias.then(literalWithUsage("unroot", "usage.alias.unroot")
            .then(CommandManager.argument("name", StringArgumentType.word())
                .suggests((ctx, b) -> {
                    return net.minecraft.command.CommandSource.suggestMatching(DynamicRootCommandManager.getRegisteredRoots().keySet(), b);
                })
                .executes(AliasCommands::executeRootUnmount)));

        // /bp alias listroot - lists all registered root commands
        alias.then(CommandManager.literal("listroot")
            .executes(AliasCommands::executeRootList));

        parent.then(alias);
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
                    // only the names that start with what is typed: "/bp ed" listed every alias ahead of "edit"
                    net.minecraft.command.CommandSource.suggestMatching(java.util.stream.Stream.concat(
                        registry.getAliasesForOwner(playerId).keySet().stream(), registry.getGlobalAliases().keySet().stream())
                        .filter(name -> !CommandUtils.isReservedCommandName(name)), builder);
                }
            } catch (Exception ignored) {}
            return builder.buildFuture();
        };
    }

    private static SuggestionProvider<ServerCommandSource> suggestDynamicAliasArgs(CommandAliasRegistry registry) {
        return (ctx, builder) -> {
            try {
                String aliasName = StringArgumentType.getString(ctx, "alias_name");
                if (registry == null) return builder.buildFuture();

                String playerId = ctx.getSource().getPlayerOrThrow().getUuidAsString();
                String target = registry.getAliasesForOwner(playerId).get(aliasName.toLowerCase(java.util.Locale.ROOT));
                if (target == null) {
                    target = registry.getGlobalAliases().get(aliasName.toLowerCase(java.util.Locale.ROOT));
                }
                if (target == null) return builder.buildFuture();

                var server = ctx.getSource().getServer();
                if (server != null) {
                    var dispatcher = server.getCommandManager().getDispatcher();
                    String input = builder.getInput();
                    int bpIdx = input.indexOf("bp " + aliasName + " ");
                    if (bpIdx >= 0) {
                        String userTypedArgs = input.substring(bpIdx + ("bp " + aliasName + " ").length());
                        String[] argTokens = WHITESPACE_PATTERN.split(userTypedArgs, -1);
                        String partial = AliasParameterParser.substituteParameters(target, argTokens);
                        if (partial != null) {
                            String normalized = partial.startsWith("/") ? partial.substring(1) : (partial.startsWith("bp ") ? partial : "bp " + partial);
                            var parseResults = dispatcher.parse(normalized, ctx.getSource());
                            return dispatcher.getCompletionSuggestions(parseResults).thenApply(sug -> {
                                for (var s : sug.getList()) {
                                    builder.suggest(s.getText());
                                }
                                return builder.build();
                            });
                        }
                    }
                }
            } catch (Throwable ignored) {}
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
     * Registers dynamic alias routing under /bp: /bp <alias> [args...]
     * Works immediately for any runtime-added alias without requiring /reload.
     */
    public static void registerDynamicAliasRouter(LiteralArgumentBuilder<ServerCommandSource> bp) {
        var registry = BuildPaliCoreFabricMod.getAliasRegistry();

        bp.then(CommandManager.argument("alias_name", StringArgumentType.word())
            .suggests(suggestOwnedAndGlobal(registry))
            .executes(ctx -> executeStoredAlias(ctx, StringArgumentType.getString(ctx, "alias_name"), ""))
            .then(CommandManager.argument("alias_args", StringArgumentType.greedyString())
                .suggests(suggestDynamicAliasArgs(registry))
                .executes(ctx -> executeStoredAlias(ctx, StringArgumentType.getString(ctx, "alias_name"), StringArgumentType.getString(ctx, "alias_args")))));
    }

    public static int executeStoredAlias(CommandContext<ServerCommandSource> ctx, String aliasName, String args) {
        if (!CommandRecursionGuard.checkAndPush()) {
            ctx.getSource().sendFeedback(() -> BuildPaliCoreFabricMod.msg("error.recursion_limit",
                "max", String.valueOf(CommandRecursionGuard.MAX_DEPTH)), false);
            return 0;
        }

        try {
            var registry = BuildPaliCoreFabricMod.getAliasRegistry();
            if (registry == null) return 0;

            String[] argArray = args == null || args.isBlank() ? new String[0] : WHITESPACE_PATTERN.split(args);
            String resolved = null;
            try {
                String playerId = ctx.getSource().getPlayerOrThrow().getUuidAsString();
                boolean isAdmin = BuildPaliCoreFabricMod.hasPermission(ctx.getSource(), "buildpali.alias.admin", 2);
                resolved = registry.resolveAliasForAdmin(aliasName, isAdmin, playerId, argArray);
            } catch (Exception ignored) {}

            if (resolved == null) {
                resolved = registry.resolveAlias(aliasName, argArray);
            }

            if (resolved == null) {
                ctx.getSource().sendError(BuildPaliCoreFabricMod.msg("alias.not_found", "alias", aliasName));
                return 0;
            }

            String trimmed = resolved.trim();
            String full;
            if (trimmed.startsWith("/")) {
                full = trimmed.substring(1);
            } else if (trimmed.startsWith("bp ")) {
                full = trimmed;
            } else {
                full = "bp " + trimmed;
            }

            try {
                return BrushRecipes.dispatch(ctx.getSource(), full);
            } catch (Exception e) {
                LOGGER.log(Level.SEVERE, "Failed to execute alias '" + aliasName + "'", e);
                ctx.getSource().sendError(BuildPaliCoreFabricMod.msg("msg.error", "message", e.getMessage()));
                return 0;
            }
        } finally {
            CommandRecursionGuard.pop();
        }
    }

    private static int executeRootMount(CommandContext<ServerCommandSource> ctx) {
        String name = StringArgumentType.getString(ctx, "name");
        var registry = BuildPaliCoreFabricMod.getAliasRegistry();
        if (registry == null) return 0;

        String target = null;
        String playerId = null;
        try {
            playerId = ctx.getSource().getPlayerOrThrow().getUuidAsString();
            target = registry.getAliasesForOwner(playerId).get(name.toLowerCase(java.util.Locale.ROOT));
        } catch (Exception ignored) {}

        if (target == null) {
            target = registry.getGlobalAliases().get(name.toLowerCase(java.util.Locale.ROOT));
        }

        if (target == null) {
            ctx.getSource().sendError(BuildPaliCoreFabricMod.msg("alias.not_found", "alias", name));
            return 0;
        }

        var server = ctx.getSource().getServer();
        var dispatcher = server.getCommandManager().getDispatcher();
        boolean success = DynamicRootCommandManager.registerRoot(dispatcher, server, name, target, playerId, false);
        if (success) {
            ctx.getSource().sendFeedback(() -> BuildPaliCoreFabricMod.msg("alias.root.mounted", "name", name), false);
            return 1;
        } else {
            ctx.getSource().sendError(BuildPaliCoreFabricMod.msg("alias.root.failed", "name", name));
            return 0;
        }
    }

    private static int executeRootUnmount(CommandContext<ServerCommandSource> ctx) {
        String name = StringArgumentType.getString(ctx, "name");
        var server = ctx.getSource().getServer();
        var dispatcher = server.getCommandManager().getDispatcher();
        boolean success = DynamicRootCommandManager.unregisterRoot(dispatcher, server, name);
        if (success) {
            ctx.getSource().sendFeedback(() -> BuildPaliCoreFabricMod.msg("alias.root.unmounted", "name", name), false);
            return 1;
        } else {
            ctx.getSource().sendError(BuildPaliCoreFabricMod.msg("alias.root.not_found", "name", name));
            return 0;
        }
    }

    private static int executeRootList(CommandContext<ServerCommandSource> ctx) {
        var roots = DynamicRootCommandManager.getRegisteredRoots();
        if (roots.isEmpty()) {
            ctx.getSource().sendFeedback(() -> BuildPaliCoreFabricMod.msg("alias.root.list.empty"), false);
            return 1;
        }
        ctx.getSource().sendFeedback(() -> BuildPaliCoreFabricMod.msg("alias.root.list.header", "count", String.valueOf(roots.size())), false);
        roots.forEach((name, entry) -> {
            ctx.getSource().sendFeedback(() -> BuildPaliCoreFabricMod.msg("alias.root.list.entry",
                "name", name, "target", entry.targetCommand(), "type", entry.isMacro() ? "Macro" : "Alias"), false);
        });
        return 1;
    }
}
