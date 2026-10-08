package dev.buildpali.core.platform.fabric.v1_21_1.command.executor.util;

import com.mojang.brigadier.context.CommandContext;
import dev.buildpali.api.world.Block;
import dev.buildpali.api.world.BlockPos3i;
import dev.buildpali.core.platform.fabric.v1_21_1.BuildPaliCoreFabricMod;
import dev.buildpali.core.platform.fabric.v1_21_1.command.CommandUtils;
import dev.buildpali.core.platform.fabric.v1_21_1.command.argument.PatternArgumentType;
import dev.buildpali.core.platform.fabric.v1_21_1.service.selection.SelectionService;
import net.minecraft.registry.Registries;
import net.minecraft.server.command.ServerCommandSource;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.BlockPos;

import java.util.HashMap;
import java.util.Map;
import net.minecraft.block.BlockState;
import net.minecraft.command.argument.BlockArgumentParser;

/**
 * Handles count and distribution analysis within selections.
 */
public final class UtilAnalysisHandler {
    private UtilAnalysisHandler() {}

    public static int executeCount(CommandContext<ServerCommandSource> ctx) {
        ServerCommandSource source = ctx.getSource();
        String playerId = CommandUtils.getPlayerId(source);
        if (playerId == null) return 0;

        SelectionService sel = BuildPaliCoreFabricMod.getPlayerSelection(playerId);
        if (!CommandUtils.requireCompleteSelection(source, sel)) return 0;

        String pattern = PatternArgumentType.getPattern(ctx, "pattern");
        Block targetBlock = CommandUtils.parseBlockPatternOrSendError(source, pattern);
        if (targetBlock == null) return 0;

        BlockPos3i p1 = sel.getPos1();
        BlockPos3i p2 = sel.getPos2();

        int minX = Math.min(p1.getX(), p2.getX());
        int minY = Math.min(p1.getY(), p2.getY());
        int minZ = Math.min(p1.getZ(), p2.getZ());
        int maxX = Math.max(p1.getX(), p2.getX());
        int maxY = Math.max(p1.getY(), p2.getY());
        int maxZ = Math.max(p1.getZ(), p2.getZ());

        int count = 0;
        var world = source.getWorld();
        String targetId = targetBlock.getId();
        Identifier targetIdent = Identifier.of(targetId.contains(":") ? targetId : "minecraft:" + targetId);
        net.minecraft.block.Block targetMcBlock = Registries.BLOCK.getOrEmpty(targetIdent).orElse(null);

        BlockPos.Mutable mut = new BlockPos.Mutable();
        for (int x = minX; x <= maxX; x++) {
            for (int y = minY; y <= maxY; y++) {
                for (int z = minZ; z <= maxZ; z++) {
                    mut.set(x, y, z);
                    var blockState = world.getBlockState(mut);
                    if (targetMcBlock != null) {
                        if (blockState.getBlock() == targetMcBlock) {
                            count++;
                        }
                    } else {
                        String blockId = Registries.BLOCK.getId(blockState.getBlock()).toString();
                        if (blockId.equals(targetId) || blockId.equals("minecraft:" + targetId)) {
                            count++;
                        }
                    }
                }
            }
        }

        final int finalCount = count;
        source.sendFeedback(() -> BuildPaliCoreFabricMod.msg("msg.count.result",
            "count", String.valueOf(finalCount), "block", pattern), false);
        return 1;
    }

    public static int executeDistr(CommandContext<ServerCommandSource> ctx, boolean clipboard) {
        return executeDistr(ctx, clipboard, false);
    }

    /** @param byState one entry per block state ("oak_stairs[facing=north,...]"), not per block */
    public static int executeDistr(CommandContext<ServerCommandSource> ctx, boolean clipboard, boolean byState) {
        ServerCommandSource source = ctx.getSource();
        String playerId = CommandUtils.getPlayerId(source);
        if (playerId == null) return 0;

        if (clipboard) {
            source.sendFeedback(() -> BuildPaliCoreFabricMod.msg("msg.distr.clipboard.notimpl"), false);
            return 1;
        }

        SelectionService sel = BuildPaliCoreFabricMod.getPlayerSelection(playerId);
        if (!CommandUtils.requireCompleteSelection(source, sel)) return 0;

        BlockPos3i p1 = sel.getPos1();
        BlockPos3i p2 = sel.getPos2();

        int minX = Math.min(p1.getX(), p2.getX());
        int minY = Math.min(p1.getY(), p2.getY());
        int minZ = Math.min(p1.getZ(), p2.getZ());
        int maxX = Math.max(p1.getX(), p2.getX());
        int maxY = Math.max(p1.getY(), p2.getY());
        int maxZ = Math.max(p1.getZ(), p2.getZ());

        Map<Object, int[]> blockCounts = new HashMap<>();
        var world = source.getWorld();
        int total = 0;
        BlockPos.Mutable mut = new BlockPos.Mutable();

        for (int x = minX; x <= maxX; x++) {
            for (int y = minY; y <= maxY; y++) {
                for (int z = minZ; z <= maxZ; z++) {
                    mut.set(x, y, z);
                    var blockState = world.getBlockState(mut);
                    Object key = byState ? blockState : blockState.getBlock();
                    int[] c = blockCounts.get(key);
                    if (c == null) {
                        c = new int[1];
                        blockCounts.put(key, c);
                    }
                    c[0]++;
                    total++;
                }
            }
        }

        Map<String, Integer> distribution = new HashMap<>(blockCounts.size());
        for (Map.Entry<Object, int[]> entry : blockCounts.entrySet()) {
            String blockId = entry.getKey() instanceof BlockState st
                ? BlockArgumentParser.stringifyBlockState(st)
                : Registries.BLOCK.getId((net.minecraft.block.Block) entry.getKey()).toString();
            distribution.put(blockId, entry.getValue()[0]);
        }

        final int finalTotal = total;
        // the header's placeholder is {desc}: passing only "total" printed a literal "{desc}"
        source.sendFeedback(() -> BuildPaliCoreFabricMod.msg("msg.distr.header",
            "desc", String.valueOf(finalTotal), "total", String.valueOf(finalTotal)), false);

        distribution.entrySet().stream()
            .sorted((a, b) -> b.getValue().compareTo(a.getValue()))
            .limit(10)
            .forEach(entry -> {
                double percent = (entry.getValue() * 100.0) / finalTotal;
                source.sendFeedback(() -> Text.literal(
                    String.format("  %s: %d (%.1f%%)", entry.getKey(), entry.getValue(), percent)), false);
            });

        return 1;
    }
}