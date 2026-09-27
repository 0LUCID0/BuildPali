package dev.buildpali.core.platform.fabric.v1_21_1.command.executor;

import com.mojang.brigadier.context.CommandContext;
import dev.buildpali.api.region.BlockSetRegion;
import dev.buildpali.api.world.BlockPos3i;
import dev.buildpali.core.logic.edit.mask.Mask;
import dev.buildpali.core.logic.edit.mask.MaskBinding;
import dev.buildpali.core.logic.edit.mask.MaskParser;
import dev.buildpali.core.platform.fabric.v1_21_1.BuildPaliCoreFabricMod;
import dev.buildpali.core.platform.fabric.v1_21_1.io.FabricWorldAccess;
import net.minecraft.block.Block;
import net.minecraft.registry.Registries;
import net.minecraft.server.command.ServerCommandSource;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.text.Text;
import net.minecraft.util.math.BlockPos;

/**
 * Handles mask-based selection filtering, boundary trimming, and freehand paint selection.
 */
public final class SelMaskFilterHandler {

    public static final long TRIM_MAX_VOLUME = 8_000_000L;
    public static final int MAX_PAINTED = 500_000;

    private SelMaskFilterHandler() {}

    public static int executeTrim(CommandContext<ServerCommandSource> ctx, String maskExpr) {
        SelCommandExecutor.SelectionContext selection = SelCommandExecutor.requireSelection(ctx, true);
        if (selection == null) return 0;
        ServerPlayerEntity player = selection.player();
        String expr = maskExpr == null || maskExpr.isBlank() ? "#existing" : maskExpr.trim();
        Mask mask;
        try {
            mask = MaskParser.parse(expr);
        } catch (RuntimeException e) {
            player.sendMessage(BuildPaliCoreFabricMod.msg("msg.error", "message", "Invalid mask: " + e.getMessage()), false);
            return 0;
        }
        var sel = selection.sel();
        BlockPos3i min = sel.getMin(), max = sel.getMax();
        long volume = (long) (max.getX() - min.getX() + 1) * (max.getY() - min.getY() + 1) * (max.getZ() - min.getZ() + 1);
        if (volume > TRIM_MAX_VOLUME) {
            player.sendMessage(BuildPaliCoreFabricMod.msg("msg.error", "message",
                "Selection too big to trim (" + volume + " blocks, at most " + TRIM_MAX_VOLUME + ")"), false);
            return 0;
        }
        SessionEditRunner.inOrder(player, () -> {
            ServerWorld serverWorld = player.getServerWorld();
            var bound = MaskBinding.bind(mask,
                new FabricWorldAccess(serverWorld, false), min, max, min,
                player.getUuidAsString());
            java.util.Map<Block, String> ids = new java.util.IdentityHashMap<>();
            BlockPos.Mutable at = new BlockPos.Mutable();
            int x0 = Integer.MAX_VALUE, y0 = Integer.MAX_VALUE, z0 = Integer.MAX_VALUE;
            int x1 = Integer.MIN_VALUE, y1 = Integer.MIN_VALUE, z1 = Integer.MIN_VALUE;
            for (int x = min.getX(); x <= max.getX(); x++) {
                for (int y = min.getY(); y <= max.getY(); y++) {
                    for (int z = min.getZ(); z <= max.getZ(); z++) {
                        BlockPos3i p = BlockPos3i.of(x, y, z);
                        if (!sel.containsPos(p)) continue;
                        String id = ids.computeIfAbsent(serverWorld.getBlockState(at.set(x, y, z)).getBlock(),
                            b -> Registries.BLOCK.getId(b).toString());
                        if (!bound.test(p, id)) continue;
                        x0 = Math.min(x0, x); y0 = Math.min(y0, y); z0 = Math.min(z0, z);
                        x1 = Math.max(x1, x); y1 = Math.max(y1, y); z1 = Math.max(z1, z);
                    }
                }
            }
            if (x0 == Integer.MAX_VALUE) {
                player.sendMessage(BuildPaliCoreFabricMod.msg("msg.selection.trim_none", "mask", expr), false);
                return null;
            }
            BuildPaliCoreFabricMod.setPlayerPos1(selection.playerId(), BlockPos3i.of(x0, y0, z0));
            BuildPaliCoreFabricMod.setPlayerPos2(selection.playerId(), BlockPos3i.of(x1, y1, z1));
            player.sendMessage(BuildPaliCoreFabricMod.msg("msg.selection.trimmed",
                "size", (x1 - x0 + 1) + "×" + (y1 - y0 + 1) + "×" + (z1 - z0 + 1), "mask", expr), false);
            return null;
        });
        return 1;
    }

    public static int filterSelection(ServerPlayerEntity player, String maskExpr, int maxBlocks) {
        String playerId = player.getUuidAsString();
        var selection = BuildPaliCoreFabricMod.getPlayerSelection(playerId);
        if (selection == null || !selection.isComplete()) {
            player.sendMessage(BuildPaliCoreFabricMod.msg("msg.error", "message", "No selection! Set pos1/pos2 first."), false);
            return 0;
        }
        Mask mask;
        try {
            mask = MaskParser.parse(maskExpr == null ? "" : maskExpr.trim());
        } catch (RuntimeException e) {
            player.sendMessage(BuildPaliCoreFabricMod.msg("msg.error", "message", "Invalid mask: " + e.getMessage()), false);
            return 0;
        }
        BlockPos3i min = selection.getMin(), max = selection.getMax();
        MaskBinding.bind(mask,
            new FabricWorldAccess((ServerWorld) player.getWorld(), false),
            min, max, min, player.getUuidAsString());
        long volume = (long) (max.getX() - min.getX() + 1) * (max.getY() - min.getY() + 1) * (max.getZ() - min.getZ() + 1);
        if (volume > 8_000_000L) {
            player.sendMessage(BuildPaliCoreFabricMod.msg("msg.error", "message",
                "Selection too big to filter (" + volume + " blocks, at most 8000000)"), false);
            return 0;
        }
        ServerWorld world = player.getServerWorld();
        java.util.List<BlockPos3i> kept = new java.util.ArrayList<>();
        BlockPos.Mutable bp = new BlockPos.Mutable();
        for (int x = min.getX(); x <= max.getX(); x++) {
            for (int y = min.getY(); y <= max.getY(); y++) {
                for (int z = min.getZ(); z <= max.getZ(); z++) {
                    BlockPos3i pos = BlockPos3i.of(x, y, z);
                    if (!selection.containsPos(pos)) continue;
                    bp.set(x, y, z);
                    String id = Registries.BLOCK.getId(world.getBlockState(bp).getBlock()).toString();
                    if (!mask.test(pos, id)) continue;
                    kept.add(pos);
                    if (kept.size() > maxBlocks) {
                        player.sendMessage(BuildPaliCoreFabricMod.msg("msg.error", "message",
                            "Too many matching blocks (more than " + maxBlocks + ")"), false);
                        return 0;
                    }
                }
            }
        }
        if (kept.isEmpty()) {
            player.sendMessage(BuildPaliCoreFabricMod.msg("msg.error", "message", "No selected block matches " + maskExpr), false);
            return 0;
        }
        SelLassoHandler.selectRegion(player, new BlockSetRegion(kept));
        player.sendMessage(Text.literal("§aSelection filtered: " + kept.size() + " blocks match " + maskExpr), true);
        return 1;
    }

    public static void paintSelection(ServerPlayerEntity player, BlockPos3i center, int radius, boolean fresh) {
        String playerId = player.getUuidAsString();
        var selection = BuildPaliCoreFabricMod.getPlayerSelection(playerId);
        if (selection == null) return;
        java.util.Set<BlockPos3i> blocks = new java.util.HashSet<>();
        if (!fresh && selection.getActiveRegion() instanceof BlockSetRegion painted) {
            for (BlockPos3i p : painted.positions()) blocks.add(p);
        }
        ServerWorld world = player.getServerWorld();
        int r = Math.clamp(radius, 1, 16);
        BlockPos.Mutable bp = new BlockPos.Mutable();
        for (int x = -r; x <= r; x++) for (int y = -r; y <= r; y++) for (int z = -r; z <= r; z++) {
            if (x * x + y * y + z * z > r * r) continue;
            bp.set(center.getX() + x, center.getY() + y, center.getZ() + z);
            if (!world.getBlockState(bp).isAir()) blocks.add(BlockPos3i.of(bp.getX(), bp.getY(), bp.getZ()));
        }
        if (blocks.isEmpty()) return;
        if (blocks.size() > MAX_PAINTED) {
            player.sendMessage(Text.literal("§cPainted selection too big (at most " + MAX_PAINTED + " blocks)"), true);
            return;
        }
        if (fresh) SelCommandExecutor.recordSelectionHistory(playerId);
        var region = new BlockSetRegion(blocks);
        BuildPaliCoreFabricMod.setPlayerPos1(playerId, region.getMinimumPoint());
        BuildPaliCoreFabricMod.setPlayerPos2(playerId, region.getMaximumPoint());
        selection.setActiveRegion(region);
    }
}
