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
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import java.util.regex.Pattern;

/**
 * Handles adding, removing, renaming, clearing, and executing aliases.
 */
public final class AliasMutationCommandHandler {

    private static final Logger LOGGER = LoggerFactory.getLogger("buildpali-command");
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
            // a type that is none ({b:myBlocks}) was taken as text and never checked: refused here, with the types
            for (var p : dev.buildpali.core.logic.command.alias.AliasArgs.params(command)) {
                if (p.position < 0 && !dev.buildpali.core.logic.command.alias.AliasParameterParser.BUILT_IN_TYPES.contains(p.rawType)) {
                    source.sendError(BuildPaliCoreFabricMod.msg("alias.bad_type", "name", p.name, "type", p.rawType));
                    return 0;
                }
            }
            String playerId = player.getUuidAsString();
            String playerName = player.getName().getString();
            var registry = BuildPaliCoreFabricMod.getAliasRegistry();
            boolean registered = registry.registerAlias(playerId, playerName, name, command);
            if (registered) {
                BuildPaliCoreFabricMod.saveAliases();
                DynamicRootCommandManager.mountAlias(source.getServer(), name, command, playerId);
                // the message shows "/bp {command}": not "/bp bp ..." for a template written with its bp
                String shown = command.startsWith("bp ") ? command.substring(3) : command.startsWith("/") ? command.substring(1) : command;
                source.sendFeedback(() -> BuildPaliCoreFabricMod.msg("alias.registered", "alias", name, "command", shown), false);
            } else {
                source.sendError(BuildPaliCoreFabricMod.msg("alias.register.failed"));
            }

            return Command.SINGLE_SUCCESS;
        } catch (Exception e) {
            LOGGER.error("Error in executeAliasAdd", e);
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
            LOGGER.error("Error in executeAliasRemove", e);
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
            LOGGER.error("Error in executeAliasRename", e);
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
            LOGGER.error("Error in executeAliasClear", e);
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
            var found = dev.buildpali.core.platform.fabric.v1_21_1.command.categories.AliasCommands.lookup(source, registry, aliasName);
            if (found == null) {
                source.sendError(BuildPaliCoreFabricMod.msg("alias.not_found", "alias", aliasName));
                return 0;
            }
            var filled = dev.buildpali.core.logic.command.alias.AliasArgs.apply("/bp sys alias run " + found.aliasName, found.template,
                argsString == null ? "" : argsString, new dev.buildpali.core.platform.fabric.v1_21_1.command.AliasContext(source));
            if (!filled.ok()) {
                source.sendError(BuildPaliCoreFabricMod.msg(filled.errorKey, filled.errorArgArray()));
                return 0;
            }
            String resolved = filled.command;

            final String finalCommand = resolved;
            source.sendFeedback(() -> BuildPaliCoreFabricMod.msg("alias.executing", "alias", aliasName, "command", "/bp " + finalCommand), false);
            return BrushRecipes.dispatch(source, "bp " + finalCommand);
        } catch (Exception e) {
            LOGGER.error("Error in executeRunAlias", e);
            source.sendError(BuildPaliCoreFabricMod.msg("msg.error", "message", e.getMessage()));
            return 0;
        }
    }
}
