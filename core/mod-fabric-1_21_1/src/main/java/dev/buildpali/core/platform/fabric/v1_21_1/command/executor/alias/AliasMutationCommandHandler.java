package dev.buildpali.core.platform.fabric.v1_21_1.command.executor.alias;

import com.mojang.brigadier.Command;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.context.CommandContext;
import dev.buildpali.core.platform.fabric.v1_21_1.BuildPaliCoreFabricMod;
import dev.buildpali.core.platform.fabric.v1_21_1.command.CommandUtils;
import dev.buildpali.core.platform.fabric.v1_21_1.command.DynamicRootCommandManager;
import dev.buildpali.core.platform.fabric.v1_21_1.service.BrushRecipes;
import net.minecraft.server.command.ServerCommandSource;
import net.minecraft.server.network.ServerPlayerEntity;

import java.util.ArrayList;
import java.util.logging.Level;
import java.util.logging.Logger;
import java.util.regex.Pattern;

/**
 * Handles adding, removing, renaming, clearing, and executing aliases.
 */
public final class AliasMutationCommandHandler {

    private static final Logger LOGGER = Logger.getLogger(AliasMutationCommandHandler.class.getName());
    private static final Pattern WHITESPACE_PATTERN = Pattern.compile("\\s+");

    private AliasMutationCommandHandler() {}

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
            var registry = BuildPaliCoreFabricMod.getAliasRegistry();
            boolean registered = registry.registerAlias(playerId, playerName, name, command);
            if (registered) {
                BuildPaliCoreFabricMod.saveAliases();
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

    public static int executeAliasRemove(CommandContext<ServerCommandSource> ctx) {
        String name = StringArgumentType.getString(ctx, "name");
        ServerCommandSource source = ctx.getSource();

        try {
            ServerPlayerEntity player = source.getPlayerOrThrow();
            String playerId = player.getUuidAsString();
            boolean isAdmin = BuildPaliCoreFabricMod.hasPermission(source, "buildpali.alias.manage", 2);

            var registry = BuildPaliCoreFabricMod.getAliasRegistry();
            boolean removed = registry.removeAlias(playerId, name, isAdmin);

            if (removed) {
                BuildPaliCoreFabricMod.saveAliases();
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
            var registry = BuildPaliCoreFabricMod.getAliasRegistry();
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
            BuildPaliCoreFabricMod.saveAliases();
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

    public static int executeAliasClear(CommandContext<ServerCommandSource> ctx) {
        ServerCommandSource source = ctx.getSource();

        try {
            ServerPlayerEntity player = source.getPlayerOrThrow();
            String playerId = player.getUuidAsString();
            var registry = BuildPaliCoreFabricMod.getAliasRegistry();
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
            BuildPaliCoreFabricMod.saveAliases();

            source.sendFeedback(() -> BuildPaliCoreFabricMod.msg("alias.clear.done", "count", String.valueOf(count)), false);
            return Command.SINGLE_SUCCESS;
        } catch (Exception e) {
            LOGGER.log(Level.SEVERE, "Error in executeAliasClear", e);
            source.sendError(BuildPaliCoreFabricMod.msg("msg.error", "message", e.getMessage()));
            return 0;
        }
    }

    public static int executeRunAlias(CommandContext<ServerCommandSource> ctx, String argsString) {
        String aliasName = StringArgumentType.getString(ctx, "alias");
        String[] args = argsString != null ? WHITESPACE_PATTERN.split(argsString) : new String[0];
        ServerCommandSource source = ctx.getSource();
        var registry = BuildPaliCoreFabricMod.getAliasRegistry();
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
