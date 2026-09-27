package dev.buildpali.core.platform.fabric.v1_21_1.command.executor.alias;

import com.mojang.brigadier.Command;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.context.CommandContext;
import dev.buildpali.core.logic.command.alias.CommandAliasRegistry;
import dev.buildpali.core.platform.fabric.v1_21_1.BuildPaliCoreFabricMod;
import net.minecraft.server.command.ServerCommandSource;
import net.minecraft.server.network.ServerPlayerEntity;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * Handles listing and inspecting aliases.
 */
public final class AliasQueryCommandHandler {

    private static final Logger LOGGER = Logger.getLogger(AliasQueryCommandHandler.class.getName());

    private AliasQueryCommandHandler() {}

    public static int executeAliasList(CommandContext<ServerCommandSource> ctx) {
        ServerCommandSource source = ctx.getSource();

        try {
            ServerPlayerEntity player = source.getPlayerOrThrow();
            String playerId = player.getUuidAsString();

            var registry = BuildPaliCoreFabricMod.getAliasRegistry();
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
            var registry = BuildPaliCoreFabricMod.getAliasRegistry();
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

    public static int executeAliasListGlobal(CommandContext<ServerCommandSource> ctx) {
        ServerCommandSource source = ctx.getSource();

        try {
            var registry = BuildPaliCoreFabricMod.getAliasRegistry();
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

    public static int executeAliasInfo(CommandContext<ServerCommandSource> ctx) {
        String name = StringArgumentType.getString(ctx, "name");
        ServerCommandSource source = ctx.getSource();

        try {
            String playerId = source.getPlayerOrThrow().getUuidAsString();
            var registry = BuildPaliCoreFabricMod.getAliasRegistry();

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
}
