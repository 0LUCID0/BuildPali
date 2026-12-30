package dev.buildpali.core.platform.fabric.v1_21_1.command.categories;

import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import dev.buildpali.api.history.HistoryService;
import dev.buildpali.api.world.Block;
import dev.buildpali.api.world.BlockPos3i;
import dev.buildpali.core.logic.edit.mask.Mask;
import dev.buildpali.core.logic.edit.mask.MaskBinding;
import dev.buildpali.core.logic.edit.mask.MaskParser;
import dev.buildpali.core.platform.fabric.v1_21_1.BuildPaliCoreFabricMod;
import dev.buildpali.core.platform.fabric.v1_21_1.command.CommandServices;
import dev.buildpali.core.platform.fabric.v1_21_1.command.argument.MaskArgumentType;
import dev.buildpali.core.platform.fabric.v1_21_1.command.categories.object.ObjectSelectionCommandHandler;
import dev.buildpali.core.platform.fabric.v1_21_1.command.executor.SessionEditRunner;
import dev.buildpali.core.platform.fabric.v1_21_1.io.FabricWorldAccess;
import net.minecraft.server.command.CommandManager;
import net.minecraft.server.command.ServerCommandSource;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.text.Text;

/**
 * Registers {@code /bp query <blocks|objects|history|biomes> [where <mask>]} as a unified read-only query entry point.
 */
public final class QueryCommands {

    private QueryCommands() {}

    public static void register(LiteralArgumentBuilder<ServerCommandSource> parent) {
        LiteralArgumentBuilder<ServerCommandSource> query = CommandManager.literal("query")
            .requires(source -> BuildPaliCoreFabricMod.hasPermission(source, "buildpali.selection", 2))
            .executes(ctx -> HelpCommands.showCategoryPage(ctx.getSource(), "query"));

        query.then(CommandManager.literal("blocks")
            .executes(ctx -> queryBlocks(ctx, null))
            .then(CommandManager.literal("where")
                .then(CommandManager.argument("mask", MaskArgumentType.mask())
                    .executes(ctx -> queryBlocks(ctx, StringArgumentType.getString(ctx, "mask"))))));

        query.then(CommandManager.literal("objects")
            .executes(ObjectSelectionCommandHandler::executeList));

        query.then(CommandManager.literal("history")
            .executes(QueryCommands::queryHistory));

        query.then(CommandManager.literal("biomes")
            .executes(QueryCommands::queryBiome));

        parent.then(query);
    }

    private static int queryBlocks(CommandContext<ServerCommandSource> ctx, String maskExpr) {
        ServerPlayerEntity player = ctx.getSource().getPlayer();
        if (player == null) return 0;
        String playerId = player.getUuidAsString();
        var sel = BuildPaliCoreFabricMod.getPlayerSelection(playerId);
        if (sel == null || !sel.isComplete()) {
            ctx.getSource().sendError(BuildPaliCoreFabricMod.msg("error.no_selection"));
            return 0;
        }
        var world = player.getServerWorld();
        FabricWorldAccess access = new FabricWorldAccess(world);
        BlockPos3i min = sel.getMin(), max = sel.getMax();
        Mask mask = null;
        if (maskExpr != null && !maskExpr.isBlank()) {
            try {
                mask = MaskParser.parse(maskExpr);
                MaskBinding.bind(mask, access, min, max, BlockPos3i.of(player.getBlockX(), player.getBlockY(), player.getBlockZ()),
                    playerId, SessionEditRunner.seedFor(playerId));
            } catch (Exception e) {
                ctx.getSource().sendError(BuildPaliCoreFabricMod.msg("msg.engine.bad_mask", "detail", e.getMessage()));
                return 0;
            }
        }
        long matches = 0;
        long total = 0;
        for (int x = min.getX(); x <= max.getX(); x++) {
            for (int y = min.getY(); y <= max.getY(); y++) {
                for (int z = min.getZ(); z <= max.getZ(); z++) {
                    BlockPos3i p = BlockPos3i.of(x, y, z);
                    if (!sel.containsPos(p)) continue;
                    total++;
                    Block b = access.getBlock(p);
                    String id = b == null || b.getId() == null ? "minecraft:air" : b.getId();
                    if (mask == null) {
                        if (!"minecraft:air".equals(id)) matches++;
                    } else if (mask.test(p, id)) {
                        matches++;
                    }
                }
            }
        }
        final long fMatches = matches, fTotal = total;
        ctx.getSource().sendFeedback(() -> Text.literal("query blocks: " + fMatches + " / " + fTotal), false);
        return 1;
    }

    private static int queryHistory(CommandContext<ServerCommandSource> ctx) {
        ServerPlayerEntity player = ctx.getSource().getPlayer();
        if (player == null) return 0;
        HistoryService history = CommandServices.getHistoryService();
        if (history == null) {
            ctx.getSource().sendFeedback(() -> Text.literal("query history: 0 undo / 0 redo"), false);
            return 1;
        }
        String id = player.getUuidAsString();
        int undo = history.undoList(id, 1000).size();
        int redo = history.redoList(id, 1000).size();
        ctx.getSource().sendFeedback(() -> Text.literal("query history: " + undo + " undo / " + redo + " redo"), false);
        return 1;
    }

    private static int queryBiome(CommandContext<ServerCommandSource> ctx) {
        ServerPlayerEntity player = ctx.getSource().getPlayer();
        if (player == null) return 0;
        var entry = player.getServerWorld().getBiome(player.getBlockPos());
        String key = entry.getKey().map(k -> k.getValue().toString()).orElse("unknown");
        ctx.getSource().sendFeedback(() -> Text.literal("query biome: " + key), false);
        return 1;
    }
}
