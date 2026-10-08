package dev.buildpali.core.platform.fabric.v1_21_1.command.executor;

import com.mojang.brigadier.context.CommandContext;
import dev.buildpali.api.region.BlockSetRegion;
import dev.buildpali.api.world.BlockPos3i;
import dev.buildpali.core.logic.edit.FuzzySelector;
import dev.buildpali.core.platform.fabric.v1_21_1.BuildPaliCoreFabricMod;
import dev.buildpali.core.platform.fabric.v1_21_1.service.system.LocalizationService;
import net.minecraft.block.BlockState;
import net.minecraft.registry.Registries;
import net.minecraft.server.command.ServerCommandSource;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.BlockPos;

import java.util.function.Function;

/**
 * Handles fuzzy connected block selection (Magic Select / FAWE fuzzy selection).
 */
public final class SelFuzzyHandler {

    private SelFuzzyHandler() {}

    public static int executeSelFuzzy(CommandContext<ServerCommandSource> ctx, int maxBlocks) {
        ServerPlayerEntity player = SelCommandExecutor.requirePlayer(ctx);
        if (player == null) return 0;

        BlockPos3i target = BuildPaliCoreFabricMod.getHPosTarget(player);
        if (target == null) {
            player.sendMessage(BuildPaliCoreFabricMod.msg("msg.sel.fuzzy.no_target"), false);
            return 0;
        }
        return fuzzySelectAt(player, target, maxBlocks);
    }

    public static int fuzzySelectAt(ServerPlayerEntity player, BlockPos3i target, int maxBlocks) {
        String playerId = player.getUuidAsString();
        ServerWorld world = player.getServerWorld();

        Function<BlockPos3i, String> accessor = pos -> {
            BlockPos bp = new BlockPos(pos.getX(), pos.getY(), pos.getZ());
            BlockState state = world.getBlockState(bp);
            return Registries.BLOCK.getId(state.getBlock()).toString();
        };

        FuzzySelector.Result result = FuzzySelector.selectWithResult(target, accessor, maxBlocks);

        if (result.positions.isEmpty()) {
            player.sendMessage(BuildPaliCoreFabricMod.msg("msg.sel.fuzzy.empty"), false);
            return 0;
        }

        BlockPos3i[] bbox = FuzzySelector.boundingBox(result.positions);
        if (bbox == null) return 0;

        SelCommandExecutor.recordSelectionHistory(playerId);
        BuildPaliCoreFabricMod.setPlayerPos1(playerId, bbox[0]);
        BuildPaliCoreFabricMod.setPlayerPos2(playerId, bbox[1]);

        var selection = BuildPaliCoreFabricMod.getPlayerSelection(playerId);
        if (selection != null) {
            selection.setActiveRegion(new BlockSetRegion(result.positions));
        }

        String limitMsg = result.limitHit ? LocalizationService.getLocalizedString("msg.sel.fuzzy.limit_hit") : "";
        player.sendMessage(BuildPaliCoreFabricMod.msg("msg.sel.fuzzy.done",
            "block", result.targetBlockId,
            "count", String.valueOf(result.positions.size()),
            "limit", limitMsg), false);
        return 1;
    }
}
