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
import java.util.Locale;
import java.util.Map;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import dev.buildpali.api.msg.InputException;
import dev.buildpali.core.logic.command.alias.AliasArgs;
import dev.buildpali.core.logic.command.alias.AliasTemplate;
import dev.buildpali.core.platform.fabric.v1_21_1.command.AliasContext;
import dev.buildpali.core.platform.fabric.v1_21_1.command.CommandRecursionGuard;
import dev.buildpali.core.platform.fabric.v1_21_1.command.DynamicRootCommandManager;
import dev.buildpali.core.platform.fabric.v1_21_1.command.categories.AliasCommands;
import dev.buildpali.core.platform.fabric.v1_21_1.command.categories.RootAliasCommands;

/**
 * Handles listing, inspecting and explaining aliases.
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
                    String cmd = AliasTemplate.bodyOf(entry.getValue());
                    source.sendFeedback(() -> BuildPaliCoreFabricMod.msg("alias.list.entry", "name", name, "command", cmd), false);
                }
            }

            return Command.SINGLE_SUCCESS;
        } catch (Exception e) {
            LOGGER.error("Error in executeAliasList", e);
            source.sendError(BuildPaliCoreFabricMod.msg("msg.error", "message", e));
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
                    String ownerDisplay = "§7" + ownerEntry.getKey();
                    source.sendFeedback(() -> BuildPaliCoreFabricMod.msg("msg.alias.owner_header", "owner", ownerDisplay), false);
                    for (var alias : ownerEntry.getValue()) {
                        boolean isPublished = registry.isPublishedGlobally(alias.aliasName);
                        String publishedTag = isPublished ? " §a[global]" : "";
                        source.sendFeedback(() -> BuildPaliCoreFabricMod.msg("msg.alias.entry",
                            "name", alias.aliasName, "published", publishedTag, "command", AliasTemplate.bodyOf(alias.command)), false);
                    }
                }
            }

            return Command.SINGLE_SUCCESS;
        } catch (Exception e) {
            LOGGER.error("Error in executeAliasListAll", e);
            source.sendError(BuildPaliCoreFabricMod.msg("msg.error", "message", e));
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
                source.sendFeedback(() -> BuildPaliCoreFabricMod.msg("alias.list.entry", "name", entry.getKey(), "command", AliasTemplate.bodyOf(entry.getValue())), false);
            }
            return Command.SINGLE_SUCCESS;
        } catch (Exception e) {
            LOGGER.error("Error in executeAliasListGlobal", e);
            source.sendError(BuildPaliCoreFabricMod.msg("msg.error", "message", e));
            return 0;
        }
    }

    /**
     * What the alias would do with {@code args}, without doing it: which word goes to which place, the command, and what
     * each alias that command calls makes of it in turn.
     */
    public static int executeAliasExplain(CommandContext<ServerCommandSource> ctx, String args) {
        ServerCommandSource source = ctx.getSource();
        var registry = BuildPaliCoreFabricMod.getAliasRegistry();
        String name = StringArgumentType.getString(ctx, "name"), words = args;
        for (int depth = 0; depth < CommandRecursionGuard.MAX_DEPTH; depth++) {
            var found = AliasCommands.lookup(source, registry, name);
            if (found == null) {
                if (depth > 0) return Command.SINGLE_SUCCESS;   // no alias: the command shown last is unknown, which running it says
                source.sendError(BuildPaliCoreFabricMod.msg("alias.not_found", "alias", name));
                return 0;
            }
            var result = AliasArgs.apply("/bp " + found.aliasName, found.template, words, new AliasContext(source));
            String call = (found.aliasName + " " + words).trim();
            source.sendFeedback(() -> BuildPaliCoreFabricMod.msg("alias.explain.header", "call", "/bp " + call), false);
            if (!result.ok()) {
                source.sendError(BuildPaliCoreFabricMod.msg(result.errorKey, result.errorArgArray()));
                return 0;
            }
            for (var place : result.filled) {
                String how = BuildPaliCoreFabricMod.getLocalizedString("alias.explain." + place.source.name().toLowerCase(Locale.ROOT));
                source.sendFeedback(() -> BuildPaliCoreFabricMod.msg("alias.explain.place", "place", place.place,
                    "value", place.value.isEmpty() ? "-" : place.value, "how", how), false);
            }
            String[] next = CommandAliasRegistry.call(result.command);
            source.sendFeedback(() -> BuildPaliCoreFabricMod.msg("alias.explain.command",
                "command", ("/bp " + next[0] + " " + next[1]).trim()), false);
            // /bp's own command wins over an alias of its name
            var bp = source.getServer().getCommandManager().getDispatcher().getRoot().getChild("bp");
            if (bp != null && bp.getChild(next[0]) != null) return Command.SINGLE_SUCCESS;
            name = next[0];
            words = next[1];
        }
        source.sendError(BuildPaliCoreFabricMod.msg("error.recursion_limit", "max", String.valueOf(CommandRecursionGuard.MAX_DEPTH)));
        return 0;
    }

    /**
     * One alias in full: its command, how to call it (the same usage line its argument errors show), whether /name works
     * (another mod may have the name: then /bp name only), the values it fills in itself, whose it is and who may run it.
     */
    public static int executeAliasInfo(CommandContext<ServerCommandSource> ctx) {
        String name = StringArgumentType.getString(ctx, "name");
        ServerCommandSource source = ctx.getSource();
        var registry = BuildPaliCoreFabricMod.getAliasRegistry();
        var found = AliasCommands.lookup(source, registry, name);
        if (found == null) {
            source.sendError(BuildPaliCoreFabricMod.msg("alias.not_found", "alias", name));
            return 0;
        }
        String n = found.aliasName, t = found.template;
        source.sendFeedback(() -> BuildPaliCoreFabricMod.msg("alias.info.header", "name", n), false);
        source.sendFeedback(() -> BuildPaliCoreFabricMod.msg("alias.info.command", "command", t), false);
        source.sendFeedback(() -> BuildPaliCoreFabricMod.msg("alias.info.usage",
            "usage", AliasArgs.usage("/bp " + n, t)), false);

        var server = source.getServer();
        var dispatcher = server == null ? null : server.getCommandManager().getDispatcher();
        var missed = RootAliasCommands.notMounted.get(n);
        if (dispatcher != null && DynamicRootCommandManager.isMountedIn(dispatcher, n)) {
            source.sendFeedback(() -> BuildPaliCoreFabricMod.msg("alias.info.root",
                "usage", AliasArgs.usage("/" + n, t)), false);
        } else if (missed == DynamicRootCommandManager.Mount.TAKEN) {
            source.sendFeedback(() -> BuildPaliCoreFabricMod.msg("alias.info.root_taken", "name", n), false);
        } else if (missed == DynamicRootCommandManager.Mount.RESERVED) {
            source.sendFeedback(() -> BuildPaliCoreFabricMod.msg("alias.info.root_reserved", "name", n), false);
        } else {
            source.sendFeedback(() -> BuildPaliCoreFabricMod.msg("alias.info.root_none", "name", n), false);
        }

        var ctxNames = new ArrayList<String>();
        try {
            for (String s : AliasTemplate.parse(t).situation) ctxNames.add("$" + s);
        } catch (InputException refused) {   // it came from a file: say what running it would say
            source.sendError(BuildPaliCoreFabricMod.msg(refused.getKey(), refused.getArgs()));
        }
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
