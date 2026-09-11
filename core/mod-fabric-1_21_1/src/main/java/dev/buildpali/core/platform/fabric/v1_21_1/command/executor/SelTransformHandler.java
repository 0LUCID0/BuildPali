package dev.buildpali.core.platform.fabric.v1_21_1.command.executor;

import com.mojang.brigadier.context.CommandContext;
import dev.buildpali.api.world.BlockPos3i;
import dev.buildpali.core.logic.edit.FuzzySelector;
import dev.buildpali.core.platform.fabric.v1_21_1.BuildPaliCoreFabricMod;
import dev.buildpali.core.platform.fabric.v1_21_1.service.SelectionOperations;
import dev.buildpali.core.platform.fabric.v1_21_1.service.SelectionService;
import net.minecraft.block.BlockState;
import net.minecraft.registry.Registries;
import net.minecraft.server.command.ServerCommandSource;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.text.Text;
import net.minecraft.util.math.BlockPos;

import java.util.function.Function;

/**
 * 선택 영역 변형(Expand, Contract, Shift, Inset, Outset, Grow, Fuzzy, Chunk) 전담 핸들러.
 */
public final class SelTransformHandler {

    private SelTransformHandler() {}

    public static int executeChunk(CommandContext<ServerCommandSource> ctx) {
        ServerPlayerEntity player = SelCommandExecutor.requirePlayer(ctx);
        if (player == null) return 0;
        String playerId = player.getUuidAsString();
        SelCommandExecutor.recordSelectionHistory(playerId);

        BlockPos pos = player.getBlockPos();
        int chunkX = pos.getX() >> 4;
        int chunkZ = pos.getZ() >> 4;
        int minX = chunkX << 4;
        int minZ = chunkZ << 4;
        int maxX = minX + 15;
        int maxZ = minZ + 15;
        int minY = player.getWorld().getBottomY();
        int maxY = player.getWorld().getTopY() - 1;

        BuildPaliCoreFabricMod.setPlayerPos1(playerId, new BlockPos3i(minX, minY, minZ));
        BuildPaliCoreFabricMod.setPlayerPos2(playerId, new BlockPos3i(maxX, maxY, maxZ));

        player.sendMessage(BuildPaliCoreFabricMod.msg("msg.chunk.selected",
            "x1", String.valueOf(minX), "z1", String.valueOf(minZ),
            "x2", String.valueOf(maxX), "z2", String.valueOf(maxZ)), false);
        return 1;
    }

    public static int executeChunkExpand(CommandContext<ServerCommandSource> ctx) {
        ServerPlayerEntity player = SelCommandExecutor.requirePlayer(ctx);
        if (player == null) return 0;
        String playerId = player.getUuidAsString();

        SelectionService sel = BuildPaliCoreFabricMod.getPlayerSelection(playerId);
        if (sel == null || !sel.isComplete()) {
            player.sendMessage(BuildPaliCoreFabricMod.msg("error.no_selection"), false);
            return 0;
        }

        SelCommandExecutor.recordSelectionHistory(playerId);

        BlockPos3i min = sel.getMin();
        BlockPos3i max = sel.getMax();

        int chunkMinX = (min.getX() >> 4) << 4;
        int chunkMinZ = (min.getZ() >> 4) << 4;
        int chunkMaxX = ((max.getX() >> 4) << 4) + 15;
        int chunkMaxZ = ((max.getZ() >> 4) << 4) + 15;
        int minY = player.getWorld().getBottomY();
        int maxY = player.getWorld().getTopY() - 1;

        BuildPaliCoreFabricMod.setPlayerPos1(playerId, new BlockPos3i(chunkMinX, minY, chunkMinZ));
        BuildPaliCoreFabricMod.setPlayerPos2(playerId, new BlockPos3i(chunkMaxX, maxY, chunkMaxZ));

        int chunkCount = ((chunkMaxX - chunkMinX) / 16 + 1) * ((chunkMaxZ - chunkMinZ) / 16 + 1);
        player.sendMessage(BuildPaliCoreFabricMod.msg("msg.sel.chunk_expand.done",
            "count", String.valueOf(chunkCount),
            "minX", String.valueOf(chunkMinX),
            "minZ", String.valueOf(chunkMinZ),
            "maxX", String.valueOf(chunkMaxX),
            "maxZ", String.valueOf(chunkMaxZ)), false);
        return 1;
    }

    public static int executeExpandVert(CommandContext<ServerCommandSource> ctx) {
        SelCommandExecutor.SelectionContext selection = SelCommandExecutor.requireSelection(ctx, true);
        if (selection == null) return 0;

        BlockPos3i p1 = selection.sel().getPos1();
        BlockPos3i p2 = selection.sel().getPos2();
        ServerWorld world = selection.player().getServerWorld();

        BlockPos3i[] newBounds = SelectionOperations.expandVert(world, p1, p2);
        BuildPaliCoreFabricMod.setPlayerPos1(selection.playerId(), newBounds[0]);
        BuildPaliCoreFabricMod.setPlayerPos2(selection.playerId(), newBounds[1]);

        selection.player().sendMessage(BuildPaliCoreFabricMod.msg("msg.sel.expand_vert.done",
            "minY", String.valueOf(newBounds[0].getY()),
            "maxY", String.valueOf(newBounds[1].getY())), false);
        return 1;
    }

    public static int executeExpand(CommandContext<ServerCommandSource> ctx, int amount, String direction) {
        SelCommandExecutor.SelectionContext selection = SelCommandExecutor.requireSelection(ctx, true);
        if (selection == null) return 0;

        BlockPos3i p1 = selection.sel().getPos1();
        BlockPos3i p2 = selection.sel().getPos2();

        BlockPos3i[] newBounds = SelectionOperations.expand(p1, p2, amount, direction, selection.player());
        if (newBounds == null) {
            selection.player().sendMessage(BuildPaliCoreFabricMod.msg("msg.invalid.direction", "direction", direction), false);
            return 0;
        }

        BuildPaliCoreFabricMod.setPlayerPos1(selection.playerId(), newBounds[0]);
        BuildPaliCoreFabricMod.setPlayerPos2(selection.playerId(), newBounds[1]);

        String resolvedDir = SelectionOperations.resolveDirection(direction, selection.player());
        selection.player().sendMessage(BuildPaliCoreFabricMod.msg("msg.selection.expanded",
            "amount", String.valueOf(amount), "direction", resolvedDir), false);
        return 1;
    }

    public static int executeContract(CommandContext<ServerCommandSource> ctx, int amount, String direction) {
        SelCommandExecutor.SelectionContext selection = SelCommandExecutor.requireSelection(ctx, true);
        if (selection == null) return 0;

        BlockPos3i p1 = selection.sel().getPos1();
        BlockPos3i p2 = selection.sel().getPos2();

        BlockPos3i[] newBounds = SelectionOperations.contract(p1, p2, amount, direction, selection.player());
        if (newBounds == null) {
            selection.player().sendMessage(BuildPaliCoreFabricMod.msg("msg.invalid.direction", "direction", direction), false);
            return 0;
        }

        BuildPaliCoreFabricMod.setPlayerPos1(selection.playerId(), newBounds[0]);
        BuildPaliCoreFabricMod.setPlayerPos2(selection.playerId(), newBounds[1]);

        String resolvedDir = SelectionOperations.resolveDirection(direction, selection.player());
        selection.player().sendMessage(BuildPaliCoreFabricMod.msg("msg.selection.contracted",
            "amount", String.valueOf(amount), "direction", resolvedDir), false);
        return 1;
    }

    public static int executeShift(CommandContext<ServerCommandSource> ctx, int amount, String direction) {
        SelCommandExecutor.SelectionContext selection = SelCommandExecutor.requireSelection(ctx, true);
        if (selection == null) return 0;

        BlockPos3i p1 = selection.sel().getPos1();
        BlockPos3i p2 = selection.sel().getPos2();

        BlockPos3i[] newBounds = SelectionOperations.shift(p1, p2, amount, direction, selection.player());
        if (newBounds == null) {
            selection.player().sendMessage(BuildPaliCoreFabricMod.msg("msg.invalid.direction", "direction", direction), false);
            return 0;
        }

        BuildPaliCoreFabricMod.setPlayerPos1(selection.playerId(), newBounds[0]);
        BuildPaliCoreFabricMod.setPlayerPos2(selection.playerId(), newBounds[1]);

        String resolvedDir = SelectionOperations.resolveDirection(direction, selection.player());
        selection.player().sendMessage(BuildPaliCoreFabricMod.msg("msg.selection.shifted",
            "amount", String.valueOf(amount), "direction", resolvedDir), false);
        return 1;
    }

    public static int executeInset(CommandContext<ServerCommandSource> ctx, int amount) {
        SelCommandExecutor.SelectionContext selection = SelCommandExecutor.requireSelection(ctx, true);
        if (selection == null) return 0;

        BlockPos3i p1 = selection.sel().getPos1();
        BlockPos3i p2 = selection.sel().getPos2();

        BlockPos3i[] newBounds = SelectionOperations.inset(p1, p2, amount);

        BuildPaliCoreFabricMod.setPlayerPos1(selection.playerId(), newBounds[0]);
        BuildPaliCoreFabricMod.setPlayerPos2(selection.playerId(), newBounds[1]);

        selection.player().sendMessage(BuildPaliCoreFabricMod.msg("msg.selection.inset", "amount", String.valueOf(amount)), false);
        return 1;
    }

    public static int executeOutset(CommandContext<ServerCommandSource> ctx, int amount) {
        SelCommandExecutor.SelectionContext selection = SelCommandExecutor.requireSelection(ctx, true);
        if (selection == null) return 0;

        BlockPos3i p1 = selection.sel().getPos1();
        BlockPos3i p2 = selection.sel().getPos2();

        BlockPos3i[] newBounds = SelectionOperations.outset(p1, p2, amount);

        BuildPaliCoreFabricMod.setPlayerPos1(selection.playerId(), newBounds[0]);
        BuildPaliCoreFabricMod.setPlayerPos2(selection.playerId(), newBounds[1]);

        selection.player().sendMessage(BuildPaliCoreFabricMod.msg("msg.selection.outset", "amount", String.valueOf(amount)), false);
        return 1;
    }

    public static int executeSelGrow(CommandContext<ServerCommandSource> ctx, int amount) {
        ServerPlayerEntity player = SelCommandExecutor.requirePlayer(ctx);
        if (player == null) return 0;
        String playerId = player.getUuidAsString();

        SelectionService sel = BuildPaliCoreFabricMod.getPlayerSelection(playerId);
        if (sel == null || !sel.isComplete()) {
            player.sendMessage(BuildPaliCoreFabricMod.msg("error.no_selection"), false);
            return 0;
        }

        ServerWorld world = player.getServerWorld();
        BlockPos3i[] newBounds = SelectionOperations.growSelection(world, sel.getMin(), sel.getMax(), amount);

        SelCommandExecutor.recordSelectionHistory(playerId);
        BuildPaliCoreFabricMod.setPlayerPos1(playerId, newBounds[0]);
        BuildPaliCoreFabricMod.setPlayerPos2(playerId, newBounds[1]);

        player.sendMessage(BuildPaliCoreFabricMod.msg("msg.sel.grow.done", "amount", String.valueOf(amount)), false);
        return 1;
    }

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

    /**
     * Selects the blocks of the target's kind connected to it (Axiom's Magic Select, FAWE's
     * fuzzy selection): the selection is exactly those blocks, its box only their bounds.
     */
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
        // the blocks themselves, not just their box (setting pos1/pos2 clears the shape, so after)
        var selection = BuildPaliCoreFabricMod.getPlayerSelection(playerId);
        if (selection != null) {
            selection.setActiveRegion(new dev.buildpali.api.region.BlockSetRegion(result.positions));
        }

        String limitMsg = result.limitHit ? dev.buildpali.core.platform.fabric.v1_21_1.service.LocalizationService.getLocalizedString("msg.sel.fuzzy.limit_hit") : "";
        player.sendMessage(BuildPaliCoreFabricMod.msg("msg.sel.fuzzy.done",
            "block", result.targetBlockId,
            "count", String.valueOf(result.positions.size()),
            "limit", limitMsg), false);
        return 1;
    }
}
