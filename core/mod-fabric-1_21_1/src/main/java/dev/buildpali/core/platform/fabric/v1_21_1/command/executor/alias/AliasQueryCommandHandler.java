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
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Handles listing and inspecting aliases.
 */
public final class AliasQueryCommandHandler {

    private static final Logger LOGGER = LoggerFactory.getLogger("buildpali-command");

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
            LOGGER.error("Error in executeAliasList", e);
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
            LOGGER.error("Error in executeAliasListAll", e);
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
            LOGGER.error("Error in executeAliasListGlobal", e);
            source.sendError(BuildPaliCoreFabricMod.msg("msg.error", "message", e.getMessage()));
            return 0;
        }
    }

    /**
     * One alias in full: its command, how to call it (the same usage line its argument errors show), whether /name works
     * (another mod may have the name: then /bp name only), the values it fills in itself, whose it is and who may run it.
     */
    public static int executeAliasInfo(CommandContext<ServerCommandSource> ctx) {
        String name = StringArgumentType.getString(ctx, "name");
        ServerCommandSource source = ctx.getSource();
        var registry = BuildPaliCoreFabricMod.getAliasRegistry();
        var found = dev.buildpali.core.platform.fabric.v1_21_1.command.categories.AliasCommands.lookup(source, registry, name);
        if (found == null) {
            source.sendError(BuildPaliCoreFabricMod.msg("alias.not_found", "alias", name));
            return 0;
        }
        String n = found.aliasName, t = found.template;
        source.sendFeedback(() -> BuildPaliCoreFabricMod.msg("alias.info.header", "name", n), false);
        source.sendFeedback(() -> BuildPaliCoreFabricMod.msg("alias.info.command", "command", t), false);
        source.sendFeedback(() -> BuildPaliCoreFabricMod.msg("alias.info.usage",
            "usage", dev.buildpali.core.logic.command.alias.AliasArgs.usage("/bp " + n, t)), false);

        var server = source.getServer();
        var dispatcher = server == null ? null : server.getCommandManager().getDispatcher();
        var missed = dev.buildpali.core.platform.fabric.v1_21_1.command.categories.RootAliasCommands.notMounted.get(n);
        if (dispatcher != null && dev.buildpali.core.platform.fabric.v1_21_1.command.DynamicRootCommandManager.isMountedIn(dispatcher, n)) {
            source.sendFeedback(() -> BuildPaliCoreFabricMod.msg("alias.info.root",
                "usage", dev.buildpali.core.logic.command.alias.AliasArgs.usage("/" + n, t)), false);
        } else if (missed == dev.buildpali.core.platform.fabric.v1_21_1.command.DynamicRootCommandManager.Mount.TAKEN) {
            source.sendFeedback(() -> BuildPaliCoreFabricMod.msg("alias.info.root_taken", "name", n), false);
        } else if (missed == dev.buildpali.core.platform.fabric.v1_21_1.command.DynamicRootCommandManager.Mount.RESERVED) {
            source.sendFeedback(() -> BuildPaliCoreFabricMod.msg("alias.info.root_reserved", "name", n), false);
        } else {
            source.sendFeedback(() -> BuildPaliCoreFabricMod.msg("alias.info.root_none", "name", n), false);
        }

        var ctxNames = new java.util.ArrayList<String>();
        var cm = java.util.regex.Pattern.compile("\\{@([A-Za-z_][A-Za-z0-9_]*)\\}").matcher(t);
        while (cm.find()) if (!ctxNames.contains("@" + cm.group(1))) ctxNames.add("@" + cm.group(1));
        if (!ctxNames.isEmpty()) {
            source.sendFeedback(() -> BuildPaliCoreFabricMod.msg("alias.info.context", "names", String.join(", ", ctxNames)), false);
        }

        String owner = registry.getOwnerName(found.ownerId);
        source.sendFeedback(() -> BuildPaliCoreFabricMod.msg("alias.info.owner", "owner", owner), false);
        boolean published = found.ownerId.equals(registry.publishedOwner(n));
        source.sendFeedback(() -> BuildPaliCoreFabricMod.msg("alias.info.global", "status",
            BuildPaliCoreFabricMod.msg(published ? "alias.info.yes" : "alias.info.no").getString()), false);
        int shared = registry.getSharedWithPlayers(found.ownerId, n).size();
        if (shared > 0) {
            source.sendFeedback(() -> BuildPaliCoreFabricMod.msg("alias.info.shared", "count", String.valueOf(shared)), false);
        }
        source.sendFeedback(() -> BuildPaliCoreFabricMod.msg("alias.info.macro"), false);
        return Command.SINGLE_SUCCESS;
    }
}
