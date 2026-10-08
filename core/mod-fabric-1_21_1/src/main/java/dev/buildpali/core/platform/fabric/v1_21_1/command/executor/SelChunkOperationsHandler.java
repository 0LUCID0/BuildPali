package dev.buildpali.core.platform.fabric.v1_21_1.command.executor;

import com.mojang.brigadier.context.CommandContext;
import dev.buildpali.api.world.BlockPos3i;
import dev.buildpali.core.platform.fabric.v1_21_1.BuildPaliCoreFabricMod;
import dev.buildpali.core.platform.fabric.v1_21_1.service.selection.SelectionService;
import net.minecraft.server.command.ServerCommandSource;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.ChunkPos;

/**
 * Handles chunk selection, chunk expansion, and chunk inspection commands.
 */
public final class SelChunkOperationsHandler {

    private SelChunkOperationsHandler() {}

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

    public static int executeChunkInfo(CommandContext<ServerCommandSource> ctx) {
        ServerPlayerEntity player = SelCommandExecutor.requirePlayer(ctx);
        if (player == null) return 0;
        ChunkPos c = player.getChunkPos();
        player.sendMessage(BuildPaliCoreFabricMod.msg("msg.chunk.info",
            "x", String.valueOf(c.x), "z", String.valueOf(c.z),
            "x1", String.valueOf(c.getStartX()), "z1", String.valueOf(c.getStartZ()),
            "x2", String.valueOf(c.getEndX()), "z2", String.valueOf(c.getEndZ()),
            "file", "region/r." + c.getRegionX() + "." + c.getRegionZ() + ".mca"), false);
        return 1;
    }

    public static int executeListChunks(CommandContext<ServerCommandSource> ctx) {
        SelCommandExecutor.SelectionContext selection = SelCommandExecutor.requireSelection(ctx, false);
        if (selection == null) return 0;
        BlockPos3i min = selection.sel().getMin(), max = selection.sel().getMax();
        int cx0 = min.getX() >> 4, cz0 = min.getZ() >> 4, cx1 = max.getX() >> 4, cz1 = max.getZ() >> 4;
        long count = (long) (cx1 - cx0 + 1) * (cz1 - cz0 + 1);
        StringBuilder list = new StringBuilder();
        int shown = 0;
        for (int cx = cx0; cx <= cx1 && shown < 32; cx++) {
            for (int cz = cz0; cz <= cz1 && shown < 32; cz++) {
                if (shown++ > 0) list.append(", ");
                list.append(cx).append(' ').append(cz);
            }
        }
        if (count > shown) list.append(", …");
        selection.player().sendMessage(BuildPaliCoreFabricMod.msg("msg.chunk.list",
            "count", String.valueOf(count), "chunks", list.toString(),
            "regions", String.valueOf(((cx1 >> 5) - (cx0 >> 5) + 1) * ((cz1 >> 5) - (cz0 >> 5) + 1))), false);
        return 1;
    }
}
