package dev.buildpali.core.platform.fabric.v1_21_1.command.executor;

import com.mojang.brigadier.context.CommandContext;
import dev.buildpali.api.region.BlockSetRegion;
import dev.buildpali.api.world.BlockPos3i;
import dev.buildpali.core.logic.edit.ConnectedSelector;
import dev.buildpali.core.platform.fabric.v1_21_1.BuildPaliCoreFabricMod;
import dev.buildpali.core.platform.fabric.v1_21_1.service.system.LocalizationService;
import net.minecraft.registry.Registries;
import net.minecraft.server.command.ServerCommandSource;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.BlockPos;

/**
 * Selects the blocks joined to the one a player looks at, for the command and for the editor's plain magic select.
 */
public final class SelConnectedHandler {

    private SelConnectedHandler() {}

    public static int executeSelConnected(CommandContext<ServerCommandSource> ctx, ConnectedSelector.Options options) {
        ServerPlayerEntity player = SelCommandExecutor.requirePlayer(ctx);
        if (player == null) return 0;

        BlockPos3i target = BuildPaliCoreFabricMod.getHPosTarget(player);
        if (target == null) {
            player.sendMessage(BuildPaliCoreFabricMod.msg("msg.sel.connected.no_target"), false);
            return 0;
        }
        return connectedSelectAt(player, target, options);
    }

    /** {@code options} reading {@code world}: the editor's tool and the command join the same blocks. */
    public static ConnectedSelector.Options readFrom(ServerWorld world, ConnectedSelector.Options options) {
        options.id = p -> Registries.BLOCK.getId(world.getBlockState(at(p)).getBlock()).toString();
        options.state = p -> world.getBlockState(at(p)).toString();
        options.solid = p -> !world.getBlockState(at(p)).getCollisionShape(world, at(p)).isEmpty();
        return options;
    }

    private static BlockPos at(BlockPos3i p) {
        return new BlockPos(p.getX(), p.getY(), p.getZ());
    }

    public static int connectedSelectAt(ServerPlayerEntity player, BlockPos3i target, ConnectedSelector.Options options) {
        String playerId = player.getUuidAsString();
        ConnectedSelector.Result result = ConnectedSelector.select(target, readFrom(player.getServerWorld(), options));

        if (result.positions.isEmpty()) {
            player.sendMessage(BuildPaliCoreFabricMod.msg("msg.sel.connected.empty"), false);
            return 0;
        }

        BlockPos3i[] bbox = ConnectedSelector.boundingBox(result.positions);
        if (bbox == null) return 0;

        SelCommandExecutor.recordSelectionHistory(playerId);
        BuildPaliCoreFabricMod.setPlayerPos1(playerId, bbox[0]);
        BuildPaliCoreFabricMod.setPlayerPos2(playerId, bbox[1]);

        var selection = BuildPaliCoreFabricMod.getPlayerSelection(playerId);
        if (selection != null) {
            selection.setActiveRegion(new BlockSetRegion(result.positions));
        }

        String limitMsg = result.limitHit ? LocalizationService.getLocalizedString("msg.sel.connected.limit_hit") : "";
        player.sendMessage(BuildPaliCoreFabricMod.msg("msg.sel.connected.done",
            "block", result.targetBlockId,
            "count", String.valueOf(result.positions.size()),
            "limit", limitMsg), false);
        return 1;
    }
}
