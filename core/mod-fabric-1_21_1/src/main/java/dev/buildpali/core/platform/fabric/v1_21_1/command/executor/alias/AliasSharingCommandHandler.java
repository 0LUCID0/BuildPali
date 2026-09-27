package dev.buildpali.core.platform.fabric.v1_21_1.command.executor.alias;

import com.mojang.brigadier.Command;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.context.CommandContext;
import dev.buildpali.core.platform.fabric.v1_21_1.BuildPaliCoreFabricMod;
import dev.buildpali.core.platform.fabric.v1_21_1.command.CommandUtils;
import net.minecraft.server.command.ServerCommandSource;
import net.minecraft.server.network.ServerPlayerEntity;

import java.util.Locale;
import java.util.Map;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * Handles sharing, unsharing, and global publishing of aliases.
 */
public final class AliasSharingCommandHandler {

    private static final Logger LOGGER = Logger.getLogger(AliasSharingCommandHandler.class.getName());

    private AliasSharingCommandHandler() {}

    public static int executeAliasShareWithPlayer(CommandContext<ServerCommandSource> ctx) {
        String name = StringArgumentType.getString(ctx, "name");
        String targetPlayerName = StringArgumentType.getString(ctx, "player");
        ServerCommandSource source = ctx.getSource();

        try {
            ServerPlayerEntity player = source.getPlayerOrThrow();
            String playerId = player.getUuidAsString();

            var registry = BuildPaliCoreFabricMod.getAliasRegistry();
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
                BuildPaliCoreFabricMod.saveAliases();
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

            var registry = BuildPaliCoreFabricMod.getAliasRegistry();
            boolean unshared = registry.unshareAliasFromPlayer(playerId, name, targetPlayerId);
            if (unshared) {
                BuildPaliCoreFabricMod.saveAliases();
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
            var registry = BuildPaliCoreFabricMod.getAliasRegistry();
            boolean published = registry.publishAliasGlobally(name);

            if (published) {
                BuildPaliCoreFabricMod.saveAliases();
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
            var registry = BuildPaliCoreFabricMod.getAliasRegistry();
            boolean unpublished = registry.unpublishAliasGlobally(name);

            if (unpublished) {
                BuildPaliCoreFabricMod.saveAliases();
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

    public static String resolvePlayerId(ServerCommandSource source, String playerName) {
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
}
