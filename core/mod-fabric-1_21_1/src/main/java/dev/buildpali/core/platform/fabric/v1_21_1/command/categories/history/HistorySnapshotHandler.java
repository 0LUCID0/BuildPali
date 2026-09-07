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
            player.sendMessage(Text.literal(
                "§c[BuildPali] §r선택 영역이 없습니다. /bp sel wand 로 선택 후 사용하세요."), false);
            return 0;
        }

        ServerWorld world = player.getServerWorld();
        BlockPos3i min = sel.getMin();
        BlockPos3i max = sel.getMax();

        Map<BlockPos3i, String> blocks = new LinkedHashMap<>();
        for (int x = min.getX(); x <= max.getX(); x++) {
            for (int y = min.getY(); y <= max.getY(); y++) {
                for (int z = min.getZ(); z <= max.getZ(); z++) {
                    BlockPos bp = new BlockPos(x, y, z);
                    BlockState state = world.getBlockState(bp);
                    String id = Registries.BLOCK.getId(state.getBlock()).toString();
                    blocks.put(new BlockPos3i(x, y, z), id);
                }
            }
        }

        int count = SnapshotManager.save(playerId, name, blocks);
        player.sendMessage(Text.literal(
            "§a[BuildPali] §r스냅샷 §e'" + name + "'§r 저장 완료: §b" + count + "§r 블록."), false);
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
            player.sendMessage(Text.literal(
                "§c[BuildPali] §r저장된 스냅샷이 없습니다."), false);
            return 0;
        }

        SnapshotManager.SnapshotData snap = SnapshotManager.get(playerId, resolvedName);
        if (snap == null) {
            player.sendMessage(Text.literal(
                "§c[BuildPali] §r스냅샷 §e'" + resolvedName + "'§r 을 찾을 수 없습니다."), false);
            return 0;
        }

        ServerWorld world = player.getServerWorld();
        int restored = 0;
        for (Entry<BlockPos3i, String> e : snap.blocks.entrySet()) {
            BlockPos3i p = e.getKey();
            BlockPos bp = new BlockPos(p.getX(), p.getY(), p.getZ());
            if (!world.isInBuildLimit(bp)) continue;
            try {
                String id = e.getValue().contains(":") ? e.getValue() : "minecraft:" + e.getValue();
                Identifier ident = Identifier.of(id);
                Block block = Registries.BLOCK.getOrEmpty(ident).orElse(null);
                if (block != null) {
                    world.setBlockState(bp, block.getDefaultState());
                    restored++;
                }
            } catch (Exception ex) { /* skip unknown blocks */ }
        }

        final int r = restored;
        player.sendMessage(Text.literal(
            "§a[BuildPali] §r스냅샷 §e'" + resolvedName + "'§r 복원 완료: §b" + r + "§r 블록"
            + " §7(저장 시각: " + snap.formattedTime() + ")"), false);
        return 1;
    }

    /** /bp history snapshots — list all named snapshots */
    public static int executeSnapshotList(CommandContext<ServerCommandSource> ctx) {
        ServerPlayerEntity player = ctx.getSource().getPlayer();
        if (player == null) return 0;
        List<String> snaps = SnapshotManager.list(player.getUuidAsString());
        if (snaps.isEmpty()) {
            player.sendMessage(Text.literal(
                "§e[BuildPali] §r저장된 스냅샷이 없습니다."), false);
            return 1;
        }
        player.sendMessage(Text.literal(
            "§a[BuildPali] §r스냅샷 목록 (" + snaps.size() + "개):"), false);
        for (String s : snaps) {
            SnapshotManager.SnapshotData sd = SnapshotManager.get(player.getUuidAsString(), s);
            String size = sd != null ? String.valueOf(sd.size()) : "?";
            player.sendMessage(Text.literal(
                "  §e" + s + " §7— §b" + size + "§7 블록"), false);
        }
        return 1;
    }

    /** /bp history delsnap <name> */
    public static int executeDeleteSnapshot(CommandContext<ServerCommandSource> ctx, String name) {
        ServerPlayerEntity player = ctx.getSource().getPlayer();
        if (player == null) return 0;
        boolean removed = SnapshotManager.delete(player.getUuidAsString(), name);
        if (!removed) {
            player.sendMessage(Text.literal(
                "§c[BuildPali] §r스냅샷 §e'" + name + "'§r 을 찾을 수 없습니다."), false);
            return 0;
        }
        player.sendMessage(Text.literal(
            "§a[BuildPali] §r스냅샷 §e'" + name + "'§r 삭제 완료."), false);
        return 1;
    }
}