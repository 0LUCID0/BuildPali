package dev.buildpali.core.platform.fabric.v1_21_1.command.executor;
import java.util.Locale;
import com.mojang.brigadier.Command;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.context.CommandContext;
import dev.buildpali.core.logic.command.alias.CommandAliasRegistry;
import dev.buildpali.core.platform.fabric.v1_21_1.BuildPaliCoreFabricMod;
import dev.buildpali.core.platform.fabric.v1_21_1.command.CommandUtils;
import dev.buildpali.core.platform.fabric.v1_21_1.command.DynamicRootCommandManager;
import net.minecraft.server.command.ServerCommandSource;
import net.minecraft.server.network.ServerPlayerEntity;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.logging.Level;
import java.util.logging.Logger;
import dev.buildpali.core.platform.fabric.v1_21_1.service.BrushRecipes;

/**
 * Executor for alias commands.
 * Contains all alias command logic without depending on BuildPaliCommandRegistry.
 */
public final class AliasCommandExecutor {
    private static final Logger LOGGER = Logger.getLogger(AliasCommandExecutor.class.getName());
    private static final java.util.regex.Pattern WHITESPACE_PATTERN = java.util.regex.Pattern.compile("\\s+");

    private AliasCommandExecutor() {}

    private static CommandAliasRegistry getRegistry() {
        return BuildPaliCoreFabricMod.getAliasRegistry();
    }

    private static void saveAliases() {
        BuildPaliCoreFabricMod.saveAliases();
    }

    public static int executeAliasAdd(CommandContext<ServerCommandSource> ctx) {
        String name = StringArgumentType.getString(ctx, "name");
        String command = StringArgumentType.getString(ctx, "command");
        ServerCommandSource source = ctx.getSource();

        try {
            ServerPlayerEntity player = source.getPlayerOrThrow();
            if (CommandUtils.isReservedCommandName(name)) {
                source.sendError(BuildPaliCoreFabricMod.msg("alias.reserved_name", "name", name));
                return 0;
            }
            String playerId = player.getUuidAsString();
            String playerName = player.getName().getString();
            var registry = getRegistry();
            boolean registered = registry.registerAlias(playerId, playerName, name, command);
            if (registered) {
                saveAliases();
                DynamicRootCommandManager.mountAlias(source.getServer(), name, command, playerId);
                source.sendFeedback(() -> BuildPaliCoreFabricMod.msg("alias.registered", "alias", name, "command", command), false);
            } else {
                source.sendError(BuildPaliCoreFabricMod.msg("alias.register.failed"));
            }

            return Command.SINGLE_SUCCESS;
        } catch (Exception e) {
            LOGGER.log(Level.SEVERE, "Error in executeAliasAdd", e);
            source.sendError(BuildPaliCoreFabricMod.msg("msg.error", "message", e.getMessage()));
            return 0;
        }
    }

    public static int executeAliasList(CommandContext<ServerCommandSource> ctx) {
        ServerCommandSource source = ctx.getSource();

        try {
            ServerPlayerEntity player = source.getPlayerOrThrow();
            String playerId = player.getUuidAsString();

            var registry = getRegistry();
            Map<String, String> aliases = registry.getAliasesForOwner(playerId);

            if (aliases.isEmpty()) {
                source.sendFeedback(() -> BuildPaliCoreFabricMod.msg("alias.list.empty"), false);
            } else {
                source.sendFeedback(() -> BuildPaliCoreFabricMod.msg("alias.list.header"), false);
                for (var entry : aliases.entrySet()) {
                    String name = entry.getKey();
                    String cmd = entry.getValue();
                    source.sendFeedback(() -> BuildPaliCoreFabricMod.msg("alias.list.entry", "name", name, "command", cmd), false);
                }
            }

            return Command.SINGLE_SUCCESS;
        } catch (Exception e) {
            LOGGER.log(Level.SEVERE, "Error in executeAliasList", e);
            source.sendError(BuildPaliCoreFabricMod.msg("msg.error", "message", e.getMessage()));
            return 0;
        }
    }

    public static int executeAliasListAll(CommandContext<ServerCommandSource> ctx) {
        ServerCommandSource source = ctx.getSource();

        try {
            var registry = getRegistry();
            var allAliases = registry.getAllAliasesWithOwners();

            if (allAliases.isEmpty()) {
                source.sendFeedback(() -> BuildPaliCoreFabricMod.msg("alias.listall.empty"), false);
            } else {
                source.sendFeedback(() -> BuildPaliCoreFabricMod.msg("alias.listall.header", "count", String.valueOf(allAliases.size())), false);

                Map<String, List<CommandAliasRegistry.AliasWithOwner>> byOwner = new HashMap<>();
                for (var entry : allAliases.values()) {
                    byOwner.computeIfAbsent(entry.ownerId, k -> new ArrayList<>()).add(entry);
                }

                for (var ownerEntry : byOwner.entrySet()) {
                    String ownerDisplay = ownerEntry.getKey().equals("__global__") ? "§e[GLOBAL]" : "§7" + ownerEntry.getKey();
                    source.sendFeedback(() -> BuildPaliCoreFabricMod.msg("msg.alias.owner_header", "owner", ownerDisplay), false);
                    for (var alias : ownerEntry.getValue()) {
                        boolean isPublished = registry.isPublishedGlobally(alias.aliasName);
                        String publishedTag = isPublished ? " §a[global]" : "";
                        source.sendFeedback(() -> BuildPaliCoreFabricMod.msg("msg.alias.entry",
                            "name", alias.aliasName, "published", publishedTag, "command", alias.command), false);
                    }
                }
            }

            return Command.SINGLE_SUCCESS;
        } catch (Exception e) {
            LOGGER.log(Level.SEVERE, "Error in executeAliasListAll", e);
            source.sendError(BuildPaliCoreFabricMod.msg("msg.error", "message", e.getMessage()));
            return 0;
        }
    }

    public static int executeAliasRemove(CommandContext<ServerCommandSource> ctx) {
        String name = StringArgumentType.getString(ctx, "name");
        ServerCommandSource source = ctx.getSource();

        try {
            ServerPlayerEntity player = source.getPlayerOrThrow();
            String playerId = player.getUuidAsString();
            boolean isAdmin = BuildPaliCoreFabricMod.hasPermission(source, "buildpali.alias.manage", 2);

            var registry = getRegistry();
            boolean removed = registry.removeAlias(playerId, name, isAdmin);

            if (removed) {
                saveAliases();
                DynamicRootCommandManager.unmountAlias(source.getServer(), name);
                source.sendFeedback(() -> BuildPaliCoreFabricMod.msg("alias.removed", "alias", name), false);
            } else {
                source.sendError(BuildPaliCoreFabricMod.msg("alias.not_found", "alias", name));
            }

            return Command.SINGLE_SUCCESS;
        } catch (Exception e) {
            LOGGER.log(Level.SEVERE, "Error in executeAliasRemove", e);
            source.sendError(BuildPaliCoreFabricMod.msg("msg.error", "message", e.getMessage()));
            return 0;
        }
    }

    public static int executeAliasShareWithPlayer(CommandContext<ServerCommandSource> ctx) {
        String name = StringArgumentType.getString(ctx, "name");
        String targetPlayerName = StringArgumentType.getString(ctx, "player");
        ServerCommandSource source = ctx.getSource();

        try {
            ServerPlayerEntity player = source.getPlayerOrThrow();
            String playerId = player.getUuidAsString();

            var registry = getRegistry();
            Map<String, String> ownAliases = registry.getAliasesForOwner(playerId);
            String nameLower = name != null ? name.toLowerCase(Locale.ROOT) : "";

            if (!ownAliases.containsKey(nameLower)) {
                source.sendError(BuildPaliCoreFabricMod.msg("alias.not_yours", "name", name));
                return 0;
            }

            String targetPlayerId = resolvePlayerId(source, targetPlayerName);
            if (targetPlayerId == null) {
                source.sendError(BuildPaliCoreFabricMod.msg("alias.player_not_found", "player", targetPlayerName));
                return 0;
            }

            boolean shared = registry.shareAliasWithPlayer(playerId, name, targetPlayerId);
            if (shared) {
                saveAliases();
                source.sendFeedback(() -> BuildPaliCoreFabricMod.msg("alias.shared.player", "name", name, "player", targetPlayerName), false);
            } else {
                source.sendError(BuildPaliCoreFabricMod.msg("alias.share.failed", "name", name));
            }

            return Command.SINGLE_SUCCESS;
        } catch (Exception e) {
            LOGGER.log(Level.SEVERE, "Error in executeAliasShareWithPlayer", e);
            source.sendError(BuildPaliCoreFabricMod.msg("msg.error", "message", e.getMessage()));
            return 0;
        }
    }

    public static int executeAliasUnshareFromPlayer(CommandContext<ServerCommandSource> ctx) {
        String name = StringArgumentType.getString(ctx, "name");
        String targetPlayerName = StringArgumentType.getString(ctx, "player");
        ServerCommandSource source = ctx.getSource();

        try {
            ServerPlayerEntity player = source.getPlayerOrThrow();
            String playerId = player.getUuidAsString();

            String targetPlayerId = resolvePlayerId(source, targetPlayerName);
            if (targetPlayerId == null) {
                source.sendError(BuildPaliCoreFabricMod.msg("alias.player_not_found", "player", targetPlayerName));
                return 0;
            }

            var registry = getRegistry();
            boolean unshared = registry.unshareAliasFromPlayer(playerId, name, targetPlayerId);
            if (unshared) {
                saveAliases();
                source.sendFeedback(() -> BuildPaliCoreFabricMod.msg("alias.unshared.player", "name", name, "player", targetPlayerName), false);
            } else {
                source.sendError(BuildPaliCoreFabricMod.msg("alias.not_shared_with", "name", name, "player", targetPlayerName));
            }

            return Command.SINGLE_SUCCESS;
        } catch (Exception e) {
            LOGGER.log(Level.SEVERE, "Error in executeAliasUnshareFromPlayer", e);
            source.sendError(BuildPaliCoreFabricMod.msg("msg.error", "message", e.getMessage()));
            return 0;
        }
    }

    public static int executeAliasGlobal(CommandContext<ServerCommandSource> ctx) {
        String name = StringArgumentType.getString(ctx, "name");
        ServerCommandSource source = ctx.getSource();

        try {
            var registry = getRegistry();
            boolean published = registry.publishAliasGlobally(name);

            if (published) {
                saveAliases();
                CommandUtils.syncCommandTreeAll(source.getServer());
                source.sendFeedback(() -> BuildPaliCoreFabricMod.msg("alias.global.published", "name", name), false);
            } else {
                source.sendError(BuildPaliCoreFabricMod.msg("alias.not_found", "alias", name));
            }

            return Command.SINGLE_SUCCESS;
        } catch (Exception e) {
            LOGGER.log(Level.SEVERE, "Error in executeAliasGlobal", e);
            source.sendError(BuildPaliCoreFabricMod.msg("msg.error", "message", e.getMessage()));
            return 0;
        }
    }

    public static int executeAliasUnglobal(CommandContext<ServerCommandSource> ctx) {
        String name = StringArgumentType.getString(ctx, "name");
        ServerCommandSource source = ctx.getSource();

        try {
            var registry = getRegistry();
            boolean unpublished = registry.unpublishAliasGlobally(name);

            if (unpublished) {
                saveAliases();
                CommandUtils.syncCommandTreeAll(source.getServer());
                source.sendFeedback(() -> BuildPaliCoreFabricMod.msg("alias.global.unpublished", "name", name), false);
            } else {
                source.sendError(BuildPaliCoreFabricMod.msg("alias.not_global", "name", name));
            }

            return Command.SINGLE_SUCCESS;
        } catch (Exception e) {
            LOGGER.log(Level.SEVERE, "Error in executeAliasUnglobal", e);
            source.sendError(BuildPaliCoreFabricMod.msg("msg.error", "message", e.getMessage()));
            return 0;
        }
    }

    public static int executeAliasRename(CommandContext<ServerCommandSource> ctx) {
        String oldName = StringArgumentType.getString(ctx, "oldname");
        String newName = StringArgumentType.getString(ctx, "newname");
        ServerCommandSource source = ctx.getSource();

        try {
            ServerPlayerEntity player = source.getPlayerOrThrow();
            if (CommandUtils.isReservedCommandName(newName)) {
                source.sendError(BuildPaliCoreFabricMod.msg("alias.reserved_name", "name", newName));
                return 0;
            }
            String playerId = player.getUuidAsString();
            var registry = getRegistry();
            var aliases = registry.getAliasesForOwner(playerId);

            if (!aliases.containsKey(oldName)) {
                source.sendError(BuildPaliCoreFabricMod.msg("alias.not_found", "alias", oldName));
                return 0;
            }

            if (aliases.containsKey(newName)) {
                source.sendError(BuildPaliCoreFabricMod.msg("alias.already_exists", "name", newName));
                return 0;
            }

            String command = aliases.get(oldName);
            registry.removeAlias(playerId, oldName, false);
            registry.registerAlias(playerId, newName, command);
            saveAliases();
            DynamicRootCommandManager.unmountAlias(source.getServer(), oldName);
            DynamicRootCommandManager.mountAlias(source.getServer(), newName, command, playerId);

            source.sendFeedback(() -> BuildPaliCoreFabricMod.msg("alias.renamed", "old", oldName, "new", newName), false);
            return Command.SINGLE_SUCCESS;
        } catch (Exception e) {
            LOGGER.log(Level.SEVERE, "Error in executeAliasRename", e);
            source.sendError(BuildPaliCoreFabricMod.msg("msg.error", "message", e.getMessage()));
            return 0;
        }
    }

    public static int executeAliasInfo(CommandContext<ServerCommandSource> ctx) {
        String name = StringArgumentType.getString(ctx, "name");
        ServerCommandSource source = ctx.getSource();

        try {
            String playerId = source.getPlayerOrThrow().getUuidAsString();
            var registry = getRegistry();

            var aliases = registry.getAliasesForOwner(playerId);
            if (aliases.containsKey(name)) {
                String command = aliases.get(name);
                source.sendFeedback(() -> BuildPaliCoreFabricMod.msg("alias.info.header", "name", name), false);
                source.sendFeedback(() -> BuildPaliCoreFabricMod.msg("alias.info.command", "command", command), false);
                source.sendFeedback(() -> BuildPaliCoreFabricMod.msg("alias.info.owner", "owner", "You"), false);

                var globalAliases = registry.getGlobalAliases();
                if (globalAliases.containsKey(name)) {
                    source.sendFeedback(() -> BuildPaliCoreFabricMod.msg("alias.info.global", "status", "Yes"), false);
                }
                return Command.SINGLE_SUCCESS;
            }

            var globalAliases = registry.getGlobalAliases();
            if (globalAliases.containsKey(name)) {
                String command = globalAliases.get(name);
                source.sendFeedback(() -> BuildPaliCoreFabricMod.msg("alias.info.header", "name", name), false);
                source.sendFeedback(() -> BuildPaliCoreFabricMod.msg("alias.info.command", "command", command), false);
                source.sendFeedback(() -> BuildPaliCoreFabricMod.msg("alias.info.owner", "owner", "[Global]"), false);
                source.sendFeedback(() -> BuildPaliCoreFabricMod.msg("alias.info.global", "status", "Yes"), false);
                return Command.SINGLE_SUCCESS;
            }

            source.sendError(BuildPaliCoreFabricMod.msg("alias.not_found", "alias", name));
            return 0;
        } catch (Exception e) {
            LOGGER.log(Level.SEVERE, "Error in executeAliasInfo", e);
            source.sendError(BuildPaliCoreFabricMod.msg("msg.error", "message", e.getMessage()));
            return 0;
        }
    }

    public static int executeAliasClear(CommandContext<ServerCommandSource> ctx) {
        ServerCommandSource source = ctx.getSource();

        try {
            ServerPlayerEntity player = source.getPlayerOrThrow();
            String playerId = player.getUuidAsString();
            var registry = getRegistry();
            var aliases = registry.getAliasesForOwner(playerId);
            int count = aliases.size();

            if (count == 0) {
                source.sendFeedback(() -> BuildPaliCoreFabricMod.msg("alias.list.empty"), false);
                return 0;
            }

            for (String name : new ArrayList<>(aliases.keySet())) {
                registry.removeAlias(playerId, name, false);
                DynamicRootCommandManager.unmountAlias(source.getServer(), name);
            }
            saveAliases();

            source.sendFeedback(() -> BuildPaliCoreFabricMod.msg("alias.clear.done", "count", String.valueOf(count)), false);
            return Command.SINGLE_SUCCESS;
        } catch (Exception e) {
            LOGGER.log(Level.SEVERE, "Error in executeAliasClear", e);
            source.sendError(BuildPaliCoreFabricMod.msg("msg.error", "message", e.getMessage()));
            return 0;
        }
    }

    public static int executeAliasListGlobal(CommandContext<ServerCommandSource> ctx) {
        ServerCommandSource source = ctx.getSource();

        try {
            var registry = getRegistry();
            var globalAliases = registry.getGlobalAliases();
            if (globalAliases.isEmpty()) {
                source.sendFeedback(() -> BuildPaliCoreFabricMod.msg("alias.listglobal.empty"), false);
                return Command.SINGLE_SUCCESS;
            }

            source.sendFeedback(() -> BuildPaliCoreFabricMod.msg("alias.listglobal.header", "count", String.valueOf(globalAliases.size())), false);
            for (var entry : globalAliases.entrySet()) {
                source.sendFeedback(() -> BuildPaliCoreFabricMod.msg("alias.list.entry", "name", entry.getKey(), "command", entry.getValue()), false);
            }
            return Command.SINGLE_SUCCESS;
        } catch (Exception e) {
            LOGGER.log(Level.SEVERE, "Error in executeAliasListGlobal", e);
            source.sendError(BuildPaliCoreFabricMod.msg("msg.error", "message", e.getMessage()));
            return 0;
        }
    }

    private static String resolvePlayerId(ServerCommandSource source, String playerName) {
        var server = source.getServer();
        var targetPlayer = server.getPlayerManager().getPlayer(playerName);
        if (targetPlayer != null) return targetPlayer.getUuidAsString();
        try {
            var cache = server.getUserCache();
            if (cache != null) {
                var profile = cache.findByName(playerName);
                if (profile != null && profile.isPresent()) return profile.get().getId().toString();
            }
        } catch (Exception ignored) {}
        return null;
    }

    public static int executeRunAlias(CommandContext<ServerCommandSource> ctx, String argsString) {
        String aliasName = StringArgumentType.getString(ctx, "alias");
        String[] args = argsString != null ? WHITESPACE_PATTERN.split(argsString) : new String[0];
        ServerCommandSource source = ctx.getSource();
        var registry = getRegistry();
        if (registry == null || !registry.hasAlias(aliasName)) {
            source.sendError(BuildPaliCoreFabricMod.msg("alias.not_found", "alias", aliasName));
            return 0;
        }

        try {
            ServerPlayerEntity player = source.getPlayerOrThrow();
            String playerId = player.getUuidAsString();
            boolean isAdmin = BuildPaliCoreFabricMod.hasPermission(source, "buildpali.alias.admin", 2);
            String resolved = registry.resolveAliasForAdmin(aliasName, isAdmin, playerId, args);
            if (resolved == null) resolved = registry.resolveAlias(aliasName, args);
            if (resolved == null) {
                source.sendError(BuildPaliCoreFabricMod.msg("alias.not_found", "alias", aliasName));
                return 0;
            }

            final String finalCommand = resolved;
            source.sendFeedback(() -> BuildPaliCoreFabricMod.msg("alias.executing", "alias", aliasName, "command", "/bp " + finalCommand), false);
            return BrushRecipes.dispatch(source, "bp " + finalCommand);
        } catch (Exception e) {
            LOGGER.log(Level.SEVERE, "Error in executeRunAlias", e);
            source.sendError(BuildPaliCoreFabricMod.msg("msg.error", "message", e.getMessage()));
            return 0;
        }
    }
}
