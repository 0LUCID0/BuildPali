package dev.buildpali.core.platform.fabric.v1_21_1.command.executor.util;

import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.context.CommandContext;
import dev.buildpali.core.platform.fabric.v1_21_1.BuildPaliCoreFabricMod;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.server.command.ServerCommandSource;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.text.Text;
import dev.buildpali.core.platform.fabric.v1_21_1.command.categories.gen.GenExecutionHelper;

/**
 * Handles biome related utility commands.
 */
public final class UtilBiomeHandler {
    private UtilBiomeHandler() {}

    public static int executeSetBiome(CommandContext<ServerCommandSource> ctx) {
        String biome = GenExecutionHelper.biomeArg(ctx);
        // "setbiome" had no selection-command backing it, so this answered
        // "Unknown command". The selection-based biome writer already exists
        // behind /bp gen generatebiome — delegate rather than duplicate it.
        ServerCommandSource source = ctx.getSource();
        var server = source.getServer();
        if (server == null) return 0;
        String bare = biome.startsWith("minecraft:") ? biome.substring("minecraft:".length()) : biome;
        server.getCommandManager().executeWithPrefix(source, "/bp gen generatebiome " + bare);
        return 1;
    }

    public static int executeBiomeList(CommandContext<ServerCommandSource> ctx, int page) {
        ServerCommandSource source = ctx.getSource();
        try {
            var world = source.getWorld();
            var biomeRegistry = world.getRegistryManager().get(RegistryKeys.BIOME);
            var biomeIds = biomeRegistry.getIds().stream().map(Object::toString).sorted().toList();

            int pageSize = 10;
            int totalPages = (int) Math.ceil(biomeIds.size() / (double) pageSize);
            int actualPage = Math.min(page, totalPages);
            int start = (actualPage - 1) * pageSize;
            int end = Math.min(start + pageSize, biomeIds.size());

            source.sendFeedback(() -> BuildPaliCoreFabricMod.msg("msg.biomelist.header",
                "page", String.valueOf(actualPage), "total", String.valueOf(totalPages)), false);

            for (int i = start; i < end; i++) {
                final String biomeId = biomeIds.get(i);
                source.sendFeedback(() -> BuildPaliCoreFabricMod.msg("msg.util.biome.entry", "biome", biomeId), false);
            }

            if (actualPage < totalPages) {
                source.sendFeedback(() -> BuildPaliCoreFabricMod.msg("msg.biomelist.nextpage",
                    "cmd", "/bp util biomelist " + (actualPage + 1)), false);
            }
            return 1;
        } catch (Exception e) {
            source.sendError(BuildPaliCoreFabricMod.msg("msg.error", "message", e.getMessage()));
            return 0;
        }
    }

    public static int executeBiomeInfo(CommandContext<ServerCommandSource> ctx) {
        ServerCommandSource source = ctx.getSource();
        try {
            ServerPlayerEntity player = source.getPlayerOrThrow();
            var world = source.getWorld();
            var pos = player.getBlockPos();

            var biomeEntry = world.getBiome(pos);
            var biomeKey = biomeEntry.getKey();

            if (biomeKey.isPresent()) {
                String biomeId = biomeKey.get().getValue().toString();
                source.sendFeedback(() -> BuildPaliCoreFabricMod.msg("msg.biomeinfo.current",
                    "biome", biomeId,
                    "x", String.valueOf(pos.getX()),
                    "y", String.valueOf(pos.getY()),
                    "z", String.valueOf(pos.getZ())), false);
            } else {
                source.sendFeedback(() -> BuildPaliCoreFabricMod.msg("msg.biomeinfo.unknown"), false);
            }
            return 1;
        } catch (Exception e) {
            source.sendError(BuildPaliCoreFabricMod.msg("error.player_only"));
            return 0;
        }
    }
}