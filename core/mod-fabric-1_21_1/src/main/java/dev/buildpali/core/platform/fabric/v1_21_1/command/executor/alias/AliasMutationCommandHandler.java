package dev.buildpali.core.platform.fabric.v1_21_1.command.executor.alias;

import dev.buildpali.api.msg.InputException;
import dev.buildpali.core.platform.fabric.v1_21_1.service.macro.ArgsService;
import com.mojang.brigadier.Command;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.context.CommandContext;
import dev.buildpali.core.platform.fabric.v1_21_1.BuildPaliCoreFabricMod;
import dev.buildpali.core.platform.fabric.v1_21_1.command.CommandUtils;
import dev.buildpali.core.platform.fabric.v1_21_1.command.DynamicRootCommandManager;
import dev.buildpali.core.platform.fabric.v1_21_1.service.brush.BrushRecipes;
import net.minecraft.server.command.ServerCommandSource;
import net.minecraft.server.network.ServerPlayerEntity;

import java.util.ArrayList;
import java.util.List;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import java.util.regex.Pattern;
import dev.buildpali.core.logic.command.alias.AliasArgs;
import dev.buildpali.core.logic.command.alias.AliasTemplate;
import dev.buildpali.core.platform.fabric.v1_21_1.command.AliasContext;
import dev.buildpali.core.platform.fabric.v1_21_1.command.categories.AliasCommands;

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
            AliasTemplate template;
            try {
                template = AliasTemplate.parse(command);
            } catch (InputException refused) {   // said now, not when it is first run
                source.sendError(BuildPaliCoreFabricMod.msg(refused.getKey(), refused.getArgs()));
                return 0;
            }
            if (AliasCommands.refuseLoop(source, BuildPaliCoreFabricMod.getAliasRegistry(), name, command)) return 0;
            String playerId = player.getUuidAsString();
            String playerName = player.getName().getString();
            var registry = BuildPaliCoreFabricMod.getAliasRegistry();
            boolean registered = registry.registerAlias(playerId, playerName, name, command);
            if (registered) {
                BuildPaliCoreFabricMod.saveAliases();
                DynamicRootCommandManager.mountAlias(source.getServer(), name, command, playerId);
                // the message shows "/bp {command}": not "/bp bp ..." for a template written with its bp
                String body = template.body;
                String shown = body.startsWith("bp ") ? body.substring(3) : body.startsWith("/") ? body.substring(1) : body;
                source.sendFeedback(() -> BuildPaliCoreFabricMod.msg("alias.registered", "alias", name, "command", shown), false);
                if (!template.alike().isEmpty()) {   // nothing would notice two of them the wrong way round
                    List<String> places = new ArrayList<>(), named = new ArrayList<>();
                    for (var p : template.alike()) {
                        places.add("$" + p.name);
                        named.add(p.name + "=…");
                    }
                    source.sendFeedback(() -> BuildPaliCoreFabricMod.msg("alias.alike", "names", String.join(" ", places),
                        "example", "/bp " + name + " " + String.join(" ", named)), false);
                }
                var own = ArgsService.getInstance().listArgs(playerId).keySet();
                for (var p : template.params) {
                    if (own.contains(p.name)) {   // inside the alias the place wins
                        source.sendFeedback(() -> BuildPaliCoreFabricMod.msg("alias.hides_variable", "name", p.name), false);
                    }
                }
            } else {
                source.sendError(BuildPaliCoreFabricMod.msg("alias.register.failed"));
            }

            return Command.SINGLE_SUCCESS;
        } catch (Exception e) {
            LOGGER.error("Error in executeAliasAdd", e);
            source.sendError(BuildPaliCoreFabricMod.msg("msg.error", "message", e));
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
            source.sendError(BuildPaliCoreFabricMod.msg("msg.error", "message", e));
            return 0;
        }
    }

    public static int executeAliasRename(CommandContext<ServerCommandSource> ctx) {
        String oldName = StringArgumentType.getString(ctx, "from");
        String newName = StringArgumentType.getString(ctx, "to");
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
            if (AliasCommands.refuseLoop(source, registry, newName, command)) return 0;
            registry.removeAlias(playerId, oldName, false);
            registry.registerAlias(playerId, newName, command);
            BuildPaliCoreFabricMod.saveAliases();
            DynamicRootCommandManager.unmountAlias(source.getServer(), oldName);
            DynamicRootCommandManager.mountAlias(source.getServer(), newName, command, playerId);

            source.sendFeedback(() -> BuildPaliCoreFabricMod.msg("alias.renamed", "old", oldName, "new", newName), false);
            return Command.SINGLE_SUCCESS;
        } catch (Exception e) {
            LOGGER.error("Error in executeAliasRename", e);
            source.sendError(BuildPaliCoreFabricMod.msg("msg.error", "message", e));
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
            source.sendError(BuildPaliCoreFabricMod.msg("msg.error", "message", e));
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
            var found = AliasCommands.lookup(source, registry, aliasName);
            if (found == null) {
                source.sendError(BuildPaliCoreFabricMod.msg("alias.not_found", "alias", aliasName));
                return 0;
            }
            var filled = AliasArgs.apply("/bp " + found.aliasName, found.template,
                argsString == null ? "" : argsString, new AliasContext(source));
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
            source.sendError(BuildPaliCoreFabricMod.msg("msg.error", "message", e));
            return 0;
        }
    }
}
