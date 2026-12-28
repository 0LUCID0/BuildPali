package dev.buildpali.core.platform.fabric.v1_21_1.command.categories;

import dev.buildpali.core.platform.fabric.v1_21_1.service.macro.PresetPackService;
import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.suggestion.SuggestionProvider;
import net.minecraft.server.command.CommandManager;
import net.minecraft.server.command.ServerCommandSource;
import dev.buildpali.api.command.syntax.ClosestName;
import dev.buildpali.core.platform.fabric.v1_21_1.BuildPaliCoreFabricMod;
import dev.buildpali.core.platform.fabric.v1_21_1.command.CommandRecursionGuard;
import dev.buildpali.core.platform.fabric.v1_21_1.command.DynamicRootCommandManager;
import dev.buildpali.core.platform.fabric.v1_21_1.command.executor.alias.AliasMutationCommandHandler;
import dev.buildpali.core.platform.fabric.v1_21_1.command.executor.alias.AliasQueryCommandHandler;
import dev.buildpali.core.platform.fabric.v1_21_1.command.executor.alias.AliasSharingCommandHandler;
import dev.buildpali.core.logic.command.alias.CommandAliasRegistry;

import com.mojang.brigadier.tree.CommandNode;
import com.mojang.brigadier.tree.LiteralCommandNode;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Set;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import dev.buildpali.core.platform.fabric.v1_21_1.command.CommandUtils;
import dev.buildpali.core.platform.fabric.v1_21_1.service.brush.BrushRecipes;
import dev.buildpali.core.platform.fabric.v1_21_1.service.system.PlayerOutput;
import dev.buildpali.core.logic.command.alias.AliasArgs;
import dev.buildpali.core.logic.command.alias.AliasTemplate;
import dev.buildpali.core.platform.fabric.v1_21_1.command.AliasContext;
import dev.buildpali.core.platform.fabric.v1_21_1.command.AliasSuggestions;
import dev.buildpali.core.platform.fabric.v1_21_1.command.executor.alias.AliasTransfer;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.regex.Pattern;
import net.minecraft.command.CommandSource;

/**
 * Alias command registration - /bp custom alias add/list/delete/share/global/root and /bp <alias> fallback routing.
 */
public final class AliasCommands {
    private AliasCommands() {}
    private static final Logger LOGGER = LoggerFactory.getLogger("buildpali-command");
    private static final Pattern WHITESPACE_PATTERN = Pattern.compile("\\s+");

    public static void register(LiteralArgumentBuilder<ServerCommandSource> parent, CommandDispatcher<ServerCommandSource> dispatcher) {
        var aliasRegistry = BuildPaliCoreFabricMod.getAliasRegistry();

        LiteralArgumentBuilder<ServerCommandSource> alias = CommandManager.literal("alias")
            .executes(ctx -> HelpCommands.showCategoryPage(ctx.getSource(), "custom alias"));

        // /bp alias add <name> <command>
        alias.then(literalWithUsage("add", "add")
            .then(CommandManager.argument("name", StringArgumentType.word())
                .executes(ctx -> sendUsage(ctx, "add"))
                .then(CommandManager.argument("command", StringArgumentType.greedyString())
                    .executes(AliasMutationCommandHandler::executeAliasAdd)
                )
            )
        );

        // /bp system alias list [all]
        alias.then(CommandManager.literal("list")
            .executes(AliasQueryCommandHandler::executeAliasList)
            .then(CommandManager.literal("all")
                .requires(source -> BuildPaliCoreFabricMod.hasPermission(source, "buildpali.alias.listall", 2))
                .executes(AliasQueryCommandHandler::executeAliasListAll)
            )
        );

        // /bp system alias delete <name>
        alias.then(literalWithUsage("delete", "delete")
            .then(CommandManager.argument("name", StringArgumentType.word())
                .suggests(suggestOwned(aliasRegistry))
                .executes(AliasMutationCommandHandler::executeAliasRemove)));

        // /bp alias share <name> <player>
        alias.then(literalWithUsage("share", "share")
            .then(CommandManager.argument("name", StringArgumentType.word())
                .suggests(suggestOwned(aliasRegistry))
                .executes(ctx -> sendUsage(ctx, "share"))
                .then(CommandManager.argument("player", StringArgumentType.word())
                    .suggests(suggestOnlinePlayers())
                    .executes(AliasSharingCommandHandler::executeAliasShareWithPlayer))));

        // /bp alias unshare <name> <player>
        alias.then(literalWithUsage("unshare", "unshare")
            .then(CommandManager.argument("name", StringArgumentType.word())
                .suggests(suggestOwned(aliasRegistry))
                .executes(ctx -> sendUsage(ctx, "unshare"))
                .then(CommandManager.argument("player", StringArgumentType.word())
                    .executes(AliasSharingCommandHandler::executeAliasUnshareFromPlayer))));

        // /bp system alias global [add|delete|list]
        LiteralArgumentBuilder<ServerCommandSource> global = CommandManager.literal("global")
            .executes(AliasQueryCommandHandler::executeAliasListGlobal);
        global.then(literalWithUsage("add", "global add")
            .requires(source -> BuildPaliCoreFabricMod.hasPermission(source, "buildpali.alias.global", 2))
            .then(CommandManager.argument("name", StringArgumentType.word())
                .suggests(suggestOwned(aliasRegistry))
                .executes(AliasSharingCommandHandler::executeAliasGlobal)));
        global.then(literalWithUsage("delete", "global delete")
            .requires(source -> BuildPaliCoreFabricMod.hasPermission(source, "buildpali.alias.unglobal", 2))
            .then(CommandManager.argument("name", StringArgumentType.word())
                .suggests(suggestGlobal(aliasRegistry))
                .executes(AliasSharingCommandHandler::executeAliasUnglobal)));
        global.then(CommandManager.literal("list")
            .executes(AliasQueryCommandHandler::executeAliasListGlobal));
        alias.then(global);

        // /bp alias rename <old> <new> - rename an alias
        alias.then(literalWithUsage("rename", "rename")
            .then(CommandManager.argument("from", StringArgumentType.word())
                .suggests(suggestOwned(aliasRegistry))
                .executes(ctx -> sendUsage(ctx, "rename"))
                .then(CommandManager.argument("to", StringArgumentType.word())
                    .executes(AliasMutationCommandHandler::executeAliasRename))));

        // /bp alias info <name> - show alias details
        alias.then(literalWithUsage("info", "info")
            .then(CommandManager.argument("name", StringArgumentType.word())
                .suggests(suggestOwnedAndGlobal(aliasRegistry))
                .executes(AliasQueryCommandHandler::executeAliasInfo)));

        // /bp custom alias explain <name> [args] - which word goes where, and the command, without running it
        alias.then(literalWithUsage("explain", "explain")
            .then(CommandManager.argument("name", StringArgumentType.word())
                .suggests(suggestOwnedAndGlobal(aliasRegistry))
                .executes(ctx -> AliasQueryCommandHandler.executeAliasExplain(ctx, ""))
                .then(CommandManager.argument("args", StringArgumentType.greedyString())
                    .suggests(suggestDynamicAliasArgs(aliasRegistry, "name"))
                    .executes(ctx -> AliasQueryCommandHandler.executeAliasExplain(ctx, StringArgumentType.getString(ctx, "args"))))));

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

        // /bp system alias root [add|delete|list]
        LiteralArgumentBuilder<ServerCommandSource> root = CommandManager.literal("root")
            .executes(AliasCommands::executeRootList);
        root.then(literalWithUsage("add", "root add")
            .then(CommandManager.argument("name", StringArgumentType.word())
                .suggests(suggestOwnedAndGlobal(aliasRegistry))
                .executes(AliasCommands::executeRootMount)));
        root.then(literalWithUsage("delete", "root delete")
            .then(CommandManager.argument("name", StringArgumentType.word())
                .suggests((ctx, b) -> {
                    return CommandSource.suggestMatching(DynamicRootCommandManager.getRegisteredRoots().keySet(), b);
                })
                .executes(AliasCommands::executeRootUnmount)));
        root.then(CommandManager.literal("list")
            .executes(AliasCommands::executeRootList));
        alias.then(root);

        // /bp system alias export <names...|all>, import <json|file>: aliases from one server to another
        alias.then(CommandManager.literal("export")
            .then(CommandManager.argument("names", StringArgumentType.greedyString())
                .suggests(suggestOwnedAndGlobal(aliasRegistry))
                .executes(AliasTransfer::executeExport)));
        alias.then(CommandManager.literal("import")
            .then(CommandManager.argument("data", StringArgumentType.greedyString())
                .executes(AliasTransfer::executeImport)));

        parent.then(alias);
    }

    /** {@code literal}, which typed alone shows the help page of {@code custom alias <path>}. */
    private static LiteralArgumentBuilder<ServerCommandSource> literalWithUsage(String literal, String path) {
        return CommandManager.literal(literal).executes(ctx -> sendUsage(ctx, path));
    }

    private static int sendUsage(CommandContext<ServerCommandSource> ctx, String path) {
        return HelpCommands.showIncompleteSubCommandHelp(ctx.getSource(), "custom alias", path);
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
        return suggestAliases(registry, false);
    }

    /**
     * Alias names; {@code underBp}: for the word after /bp, without a pack's names that are root commands too - the
     * built-in WorldEdit names (//set) would bury the fifteen categories. They still run there.
     */
    private static SuggestionProvider<ServerCommandSource> suggestAliases(CommandAliasRegistry registry, boolean underBp) {
        return (ctx, builder) -> {
            try {
                String playerId = ctx.getSource().getPlayerOrThrow().getUuidAsString();
                if (registry != null) {
                    // only the names that start with what is typed: "/bp ed" listed every alias ahead of "edit"
                    var global = registry.getGlobalAliases();
                    CommandSource.suggestMatching(registry.getAliasesForOwner(playerId).entrySet().stream()   // the global ones too
                        .filter(e -> !(underBp && e.getValue().equals(global.get(e.getKey()))
                            && DynamicRootCommandManager.isRootRegistered(e.getKey())
                            && PresetPackService.PACK_ALIAS_OWNER.equals(registry.publishedOwner(e.getKey()))))
                        .map(java.util.Map.Entry::getKey), builder);
                }
            } catch (Exception ignored) {}
            return builder.buildFuture();
        };
    }

    private static SuggestionProvider<ServerCommandSource> suggestDynamicAliasArgs(CommandAliasRegistry registry, String nameArgument) {
        return (ctx, builder) -> {
            try {
                var found = lookup(ctx.getSource(), registry, StringArgumentType.getString(ctx, nameArgument));
                if (found == null) return builder.buildFuture();
                var server = ctx.getSource().getServer();
                return AliasSuggestions.suggest(ctx.getSource(), found.template,
                    builder.getRemaining(), builder, server == null ? null : server.getCommandManager().getDispatcher());
            } catch (Throwable failure) {
                LOGGER.debug("Alias argument suggestions failed", failure);
                return builder.buildFuture();
            }
        };
    }

    /** The alias a name means for this caller (CommandAliasRegistry#lookup: own, shared, published, an admin's anyone's). */
    public static CommandAliasRegistry.Found lookup(ServerCommandSource source,
            CommandAliasRegistry registry, String aliasName) {
        if (registry == null) return null;
        var player = source.getPlayer();
        String playerId = player == null ? null : player.getUuidAsString();
        boolean isAdmin = player == null || BuildPaliCoreFabricMod.hasPermission(source, "buildpali.alias.admin", 2);
        return registry.lookup(playerId, isAdmin, aliasName);
    }

    /** Says so and returns true when an alias of that name would come round to itself ({@link CommandAliasRegistry#loop}). */
    public static boolean refuseLoop(ServerCommandSource source, CommandAliasRegistry registry, String name, String template) {
        var player = source.getPlayer();
        var chain = registry.loop(player == null ? null : player.getUuidAsString(),
            player == null || BuildPaliCoreFabricMod.hasPermission(source, "buildpali.alias.admin", 2),
            name, template, CommandUtils::isReservedCommandName);
        if (chain == null) return false;
        source.sendError(BuildPaliCoreFabricMod.msg("alias.loop", "chain", String.join(" → ", chain)));
        return true;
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
            .suggests(suggestAliases(registry, true))
            .executes(ctx -> executeStoredAlias(ctx, StringArgumentType.getString(ctx, "alias_name"), ""))
            .then(CommandManager.argument("alias_args", StringArgumentType.greedyString())
                .suggests(suggestDynamicAliasArgs(registry, "alias_name"))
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

            var found = lookup(ctx.getSource(), registry, aliasName);
            if (found == null) {
                String suggestion = suggestNearestCommandOrAlias(ctx, registry, aliasName);
                if (suggestion != null) {
                    ctx.getSource().sendError(BuildPaliCoreFabricMod.msg(
                        "alias.not_found_suggest", "alias", aliasName, "suggestion", suggestion));
                } else {
                    ctx.getSource().sendError(BuildPaliCoreFabricMod.msg("alias.not_found", "alias", aliasName));
                }
                return 0;
            }
            var filled = AliasArgs.apply("/bp " + found.aliasName, found.template,
                args == null ? "" : args, new AliasContext(ctx.getSource()));
            if (!filled.ok()) {
                ctx.getSource().sendError(BuildPaliCoreFabricMod.msg(filled.errorKey, filled.errorArgArray()));
                return 0;
            }
            String resolved = filled.command;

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
                PlayerOutput.aliasExpanded(ctx.getSource(), found.aliasName, "/" + full);
                return BrushRecipes.dispatch(ctx.getSource(), full);
            } catch (Exception e) {
                LOGGER.error("Failed to execute alias '" + aliasName + "'", e);
                ctx.getSource().sendError(BuildPaliCoreFabricMod.msg("msg.error", "message", e));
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
            target = registry.getAliasesForOwner(playerId).get(name.toLowerCase(Locale.ROOT));
        } catch (Exception ignored) {}

        if (target == null) {
            target = registry.getGlobalAliases().get(name.toLowerCase(Locale.ROOT));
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
                "name", name, "target", AliasTemplate.bodyOf(entry.targetCommand()), "type", BuildPaliCoreFabricMod.getLocalizedString(entry.isMacro() ? "alias.root.type.macro" : "alias.root.type.alias")), false);
        });
        // the aliases that are not root commands (another mod has the name, or it is reserved): /bp <name> only
        var missed = RootAliasCommands.notMounted;
        List<String> taken = new ArrayList<>(), reserved = new ArrayList<>();
        missed.forEach((n, why) -> (why == DynamicRootCommandManager.Mount.TAKEN ? taken : reserved).add(n));
        if (!taken.isEmpty()) {
            ctx.getSource().sendFeedback(() -> BuildPaliCoreFabricMod.msg("alias.root.list.taken", "count", String.valueOf(taken.size()),
                "names", String.join(", ", taken)), false);
        }
        if (!reserved.isEmpty()) {
            ctx.getSource().sendFeedback(() -> BuildPaliCoreFabricMod.msg("alias.root.list.reserved", "count", String.valueOf(reserved.size()),
                "names", String.join(", ", reserved)), false);
        }
        return 1;
    }

    private static String suggestNearestCommandOrAlias(CommandContext<ServerCommandSource> ctx,
            CommandAliasRegistry registry, String typed) {
        if (typed == null || typed.isEmpty()) return null;
        ServerCommandSource source = ctx.getSource();
        Set<String> candidates = new LinkedHashSet<>();
        CommandNode<ServerCommandSource> bp = bpRootNode(ctx);
        if (bp != null) {
            for (CommandNode<ServerCommandSource> child : bp.getChildren()) {
                if (child instanceof LiteralCommandNode && canUseQuietly(child, source)) {
                    candidates.add(child.getName());
                }
            }
        }
        if (registry != null) {
            var player = source == null ? null : source.getPlayer();
            if (player != null) {
                candidates.addAll(registry.getAliasesForOwner(player.getUuidAsString()).keySet());
            }
            candidates.addAll(registry.getGlobalAliases().keySet());
        }
        return ClosestName.of(typed, candidates);
    }

    private static CommandNode<ServerCommandSource> bpRootNode(CommandContext<ServerCommandSource> ctx) {
        CommandNode<ServerCommandSource> root = ctx.getRootNode();
        if (root != null) {
            if ("bp".equals(root.getName())) return root;
            CommandNode<ServerCommandSource> child = root.getChild("bp");
            if (child != null) return child;
        }
        if (!ctx.getNodes().isEmpty()) {
            CommandNode<ServerCommandSource> first = ctx.getNodes().get(0).getNode();
            if ("bp".equals(first.getName())) return first;
        }
        return null;
    }

    private static boolean canUseQuietly(CommandNode<ServerCommandSource> node, ServerCommandSource source) {
        if (source == null) return true;
        try {
            return node.canUse(source);
        } catch (RuntimeException e) {
            return true;
        }
    }
}
