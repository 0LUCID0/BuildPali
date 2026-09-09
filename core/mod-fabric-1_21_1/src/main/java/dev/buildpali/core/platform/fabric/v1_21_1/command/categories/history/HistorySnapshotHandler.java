package dev.buildpali.core.platform.fabric.v1_21_1.command.categories.history;

import com.mojang.brigadier.context.CommandContext;
import dev.buildpali.api.world.BlockPos3i;
import dev.buildpali.core.logic.history.SnapshotManager;
import dev.buildpali.core.platform.fabric.v1_21_1.BuildPaliCoreFabricMod;
import dev.buildpali.core.platform.fabric.v1_21_1.service.SelectionService;
import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.registry.Registries;
import net.minecraft.server.command.ServerCommandSource;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.BlockPos;

import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Map.Entry;

/**
 * Handles snapshot commands: snapshot saving, restoring, listing, and deletion.
 */
public final class HistorySnapshotHandler {
    private HistorySnapshotHandler() {}

    /**
     * /bp history snapshot [name]
     * Captures all blocks in the current selection and stores them under {@code name}.
     */
    public static int executeSnapshot(CommandContext<ServerCommandSource> ctx, String name) {
        ServerPlayerEntity player = ctx.getSource().getPlayer();
        if (player == null) {
            ctx.getSource().sendFeedback(() -> BuildPaliCoreFabricMod.msg("error.player_only"), false);
            return 0;
        }
        String playerId = player.getUuidAsString();

        SelectionService sel = BuildPaliCoreFabricMod.getPlayerSelection(playerId);
        if (sel == null || !sel.isComplete()) {
            player.sendMessage(BuildPaliCoreFabricMod.msg("msg.history.snap.no_selection"), false);
            return 0;
        }

        ServerWorld world = player.getServerWorld();
        BlockPos3i min = sel.getMin();
        BlockPos3i max = sel.getMax();

        Map<BlockPos3i, String> blocks = new LinkedHashMap<>();
        BlockPos.Mutable bp = new BlockPos.Mutable();
        Map<Block, String> blockIdCache = new HashMap<>();

        for (int x = min.getX(); x <= max.getX(); x++) {
            for (int y = min.getY(); y <= max.getY(); y++) {
                for (int z = min.getZ(); z <= max.getZ(); z++) {
                    bp.set(x, y, z);
                    BlockState state = world.getBlockState(bp);
                    Block block = state.getBlock();
                    String id = blockIdCache.computeIfAbsent(block, b -> Registries.BLOCK.getId(b).toString());
                    blocks.put(new BlockPos3i(x, y, z), id);
                }
            }
        }

        int count = SnapshotManager.save(playerId, name, blocks);
        player.sendMessage(BuildPaliCoreFabricMod.msg("msg.history.snap.saved", "name", name, "count", count), false);
        return 1;
    }

    /**
     * /bp history restore [name]
     * Restores all blocks from the snapshot back to the world.
     */
    public static int executeRestore(CommandContext<ServerCommandSource> ctx, String name) {
        ServerPlayerEntity player = ctx.getSource().getPlayer();
        if (player == null) {
            ctx.getSource().sendFeedback(() -> BuildPaliCoreFabricMod.msg("error.player_only"), false);
            return 0;
        }
        String playerId = player.getUuidAsString();

        String resolvedName = name != null ? name : SnapshotManager.latestName(playerId);
        if (resolvedName == null) {
            player.sendMessage(BuildPaliCoreFabricMod.msg("msg.history.snap.empty"), false);
            return 0;
        }

        SnapshotManager.SnapshotData snap = SnapshotManager.get(playerId, resolvedName);
        if (snap == null) {
            player.sendMessage(BuildPaliCoreFabricMod.msg("msg.history.snap.not_found", "name", resolvedName), false);
            return 0;
        }

        ServerWorld world = player.getServerWorld();
        int restored = 0;
        BlockPos.Mutable bp = new BlockPos.Mutable();
        Map<String, Block> blockCache = new HashMap<>();

        for (Entry<BlockPos3i, String> e : snap.blocks.entrySet()) {
            BlockPos3i p = e.getKey();
            bp.set(p.getX(), p.getY(), p.getZ());
            if (!world.isInBuildLimit(bp)) continue;
            try {
                String id = e.getValue().contains(":") ? e.getValue() : "minecraft:" + e.getValue();
                Block block = blockCache.computeIfAbsent(id, k -> Registries.BLOCK.getOrEmpty(Identifier.of(k)).orElse(null));
                if (block != null) {
                    world.setBlockState(bp, block.getDefaultState());
                    restored++;
                }
            } catch (Exception ex) { /* skip unknown blocks */ }
        }

        final int r = restored;
        player.sendMessage(BuildPaliCoreFabricMod.msg("msg.history.snap.restored",
            "name", resolvedName, "count", r, "time", snap.formattedTime()), false);
        return 1;
    }

    /** /bp history snapshots — list all named snapshots */
    public static int executeSnapshotList(CommandContext<ServerCommandSource> ctx) {
        ServerPlayerEntity player = ctx.getSource().getPlayer();
        if (player == null) return 0;
        List<String> snaps = SnapshotManager.list(player.getUuidAsString());
        if (snaps.isEmpty()) {
            player.sendMessage(BuildPaliCoreFabricMod.msg("msg.history.snap.empty"), false);
            return 1;
        }
        player.sendMessage(BuildPaliCoreFabricMod.msg("msg.history.snap.list_header", "count", snaps.size()), false);
        for (String s : snaps) {
            SnapshotManager.SnapshotData sd = SnapshotManager.get(player.getUuidAsString(), s);
            String size = sd != null ? String.valueOf(sd.size()) : "?";
            player.sendMessage(BuildPaliCoreFabricMod.msg("msg.history.snap.list_entry", "name", s, "count", size), false);
        }
        return 1;
    }

    /** /bp history delsnap <name> */
    public static int executeDeleteSnapshot(CommandContext<ServerCommandSource> ctx, String name) {
        ServerPlayerEntity player = ctx.getSource().getPlayer();
        if (player == null) return 0;
        boolean removed = SnapshotManager.delete(player.getUuidAsString(), name);
        if (!removed) {
            player.sendMessage(BuildPaliCoreFabricMod.msg("msg.history.snap.not_found", "name", name), false);
            return 0;
        }
        player.sendMessage(BuildPaliCoreFabricMod.msg("msg.history.snap.deleted", "name", name), false);
        return 1;
    }
}