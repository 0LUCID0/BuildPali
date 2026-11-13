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
import dev.buildpali.core.platform.fabric.v1_21_1.service.selection.SelectionService;
import java.nio.ByteBuffer;
import java.util.ArrayList;
import java.util.Base64;
import java.util.Collection;
import java.util.HashSet;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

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
            player.sendMessage(BuildPaliCoreFabricMod.msg("msg.error", "message", BuildPaliCoreFabricMod.getLocalizedString("msg.engine.bad_mask", "detail", e)), false);
            return 0;
        }
        var sel = selection.sel();
        BlockPos3i min = sel.getMin(), max = sel.getMax();
        long volume = (long) (max.getX() - min.getX() + 1) * (max.getY() - min.getY() + 1) * (max.getZ() - min.getZ() + 1);
        if (volume > TRIM_MAX_VOLUME) {
            player.sendMessage(BuildPaliCoreFabricMod.msg("msg.error", "message", BuildPaliCoreFabricMod.getLocalizedString("msg.sel.trim.too_big", "volume", volume, "max", TRIM_MAX_VOLUME)), false);
            return 0;
        }
        SessionEditRunner.inOrder(player, () -> {
            ServerWorld serverWorld = player.getServerWorld();
            var bound = MaskBinding.bind(mask,
                new FabricWorldAccess(serverWorld, false), min, max, min,
                player.getUuidAsString());
            Map<Block, String> ids = new IdentityHashMap<>();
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
            player.sendMessage(BuildPaliCoreFabricMod.msg("msg.error", "message", BuildPaliCoreFabricMod.getLocalizedString("msg.engine.no_selection")), false);
            return 0;
        }
        Mask mask;
        try {
            mask = MaskParser.parse(maskExpr == null ? "" : maskExpr.trim());
        } catch (RuntimeException e) {
            player.sendMessage(BuildPaliCoreFabricMod.msg("msg.error", "message", BuildPaliCoreFabricMod.getLocalizedString("msg.engine.bad_mask", "detail", e)), false);
            return 0;
        }
        BlockPos3i min = selection.getMin(), max = selection.getMax();
        MaskBinding.bind(mask,
            new FabricWorldAccess((ServerWorld) player.getWorld(), false),
            min, max, min, player.getUuidAsString());
        long volume = (long) (max.getX() - min.getX() + 1) * (max.getY() - min.getY() + 1) * (max.getZ() - min.getZ() + 1);
        if (volume > 8_000_000L) {
            player.sendMessage(BuildPaliCoreFabricMod.msg("msg.error", "message", BuildPaliCoreFabricMod.getLocalizedString("msg.sel.filter.too_big_volume", "volume", volume, "max", 8_000_000)), false);
            return 0;
        }
        ServerWorld world = player.getServerWorld();
        List<BlockPos3i> kept = new ArrayList<>();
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
                        player.sendMessage(BuildPaliCoreFabricMod.msg("msg.error", "message", BuildPaliCoreFabricMod.getLocalizedString("msg.sel.filter.too_many", "max", maxBlocks)), false);
                        return 0;
                    }
                }
            }
        }
        if (kept.isEmpty()) {
            player.sendMessage(BuildPaliCoreFabricMod.msg("msg.error", "message", BuildPaliCoreFabricMod.getLocalizedString("msg.sel.filter.none", "mask", maskExpr)), false);
            return 0;
        }
        SelLassoHandler.selectRegion(player, new BlockSetRegion(kept));
        player.sendMessage(BuildPaliCoreFabricMod.msg("msg.sel.filter.done", "count", kept.size(), "mask", maskExpr), true);
        return 1;
    }

    /**
     * The selection tools' "new / add / subtract": {@code blocks} becomes the selection ("new"), joins it ("add") or
     * comes out of it ("sub"). What there is to add to or take from: a block set selection as it is, a box its
     * non-air blocks. {@code history}: the selection before is kept for undo (a tool's first step, not each piece).
     */
    public static void combineSelection(ServerPlayerEntity player, Collection<BlockPos3i> blocks, String mode,
                                        boolean history) {
        String playerId = player.getUuidAsString();
        var selection = BuildPaliCoreFabricMod.getPlayerSelection(playerId);
        if (selection == null) return;
        String m = mode == null ? "new" : mode;
        Set<BlockPos3i> result = new HashSet<>();
        if (!"new".equals(m)) result.addAll(currentBlocks(player, selection));
        if ("sub".equals(m)) result.removeAll(new HashSet<>(blocks));
        else result.addAll(blocks);
        if (result.size() > MAX_PAINTED) {
            player.sendMessage(BuildPaliCoreFabricMod.msg("msg.sel.filter.too_big", "max", MAX_PAINTED), true);
            return;
        }
        if (history) SelCommandExecutor.recordSelectionHistory(playerId);
        if (result.isEmpty()) {   // all of it taken out: no selection, as clearing it
            var server = player.getServer();
            if (server != null) server.getCommandManager().executeWithPrefix(player.getCommandSource(), "/bp sel clear");
            return;
        }
        var region = new BlockSetRegion(result);
        BuildPaliCoreFabricMod.setPlayerPos1(playerId, region.getMinimumPoint());
        BuildPaliCoreFabricMod.setPlayerPos2(playerId, region.getMaximumPoint());
        selection.setActiveRegion(region);
    }

    /** The selection's blocks: a block set's, or a box's non-air ones (none for a box over {@link #MAX_PAINTED}). */
    private static Set<BlockPos3i> currentBlocks(ServerPlayerEntity player, SelectionService selection) {
        Set<BlockPos3i> out = new HashSet<>();
        if (selection.getActiveRegion() instanceof BlockSetRegion set) {
            for (BlockPos3i p : set.positions()) out.add(p);
            return out;
        }
        if (!selection.isComplete()) return out;
        BlockPos3i a = selection.getMin(), b = selection.getMax();
        long vol = (long) (b.getX() - a.getX() + 1) * (b.getY() - a.getY() + 1) * (b.getZ() - a.getZ() + 1);
        if (vol > MAX_PAINTED) return out;
        ServerWorld world = player.getServerWorld();
        BlockPos.Mutable bp = new BlockPos.Mutable();
        for (int x = a.getX(); x <= b.getX(); x++) for (int y = a.getY(); y <= b.getY(); y++) for (int z = a.getZ(); z <= b.getZ(); z++) {
            if (!world.getBlockState(bp.set(x, y, z)).isAir()) out.add(BlockPos3i.of(x, y, z));
        }
        return out;
    }

    /**
     * The editor's lasso (and any client-chosen block set): {@code runs} is base64 of big-endian shorts, four a run -
     * dx, dy, dz from {@code origin} and the run's length along +x.
     */
    public static void selectionFromRuns(ServerPlayerEntity player, BlockPos3i origin, String runs, String mode, boolean first) {
        byte[] bytes;
        try {
            bytes = Base64.getDecoder().decode(runs == null ? "" : runs.trim());
        } catch (IllegalArgumentException e) {
            return;
        }
        ByteBuffer buf = ByteBuffer.wrap(bytes);
        List<BlockPos3i> blocks = new ArrayList<>();
        while (buf.remaining() >= 8) {
            int dx = buf.getShort(), dy = buf.getShort(), dz = buf.getShort(), len = buf.getShort();
            if (len <= 0 || len > 4096) continue;
            for (int i = 0; i < len; i++) blocks.add(BlockPos3i.of(origin.getX() + dx + i, origin.getY() + dy, origin.getZ() + dz));
        }
        combineSelection(player, blocks, mode, first);
    }

    /** The non-air blocks in a sphere of {@code radius} (1..16) round {@code center}. */
    public static List<BlockPos3i> sphereBlocks(ServerPlayerEntity player, BlockPos3i center, int radius) {
        List<BlockPos3i> out = new ArrayList<>();
        ServerWorld world = player.getServerWorld();
        int r = Math.clamp(radius, 1, 16);
        BlockPos.Mutable bp = new BlockPos.Mutable();
        for (int x = -r; x <= r; x++) for (int y = -r; y <= r; y++) for (int z = -r; z <= r; z++) {
            if (x * x + y * y + z * z > r * r) continue;
            if (!world.getBlockState(bp.set(center.getX() + x, center.getY() + y, center.getZ() + z)).isAir())
                out.add(BlockPos3i.of(bp.getX(), bp.getY(), bp.getZ()));
        }
        return out;
    }

    public static void paintSelection(ServerPlayerEntity player, BlockPos3i center, int radius, boolean fresh) {
        String playerId = player.getUuidAsString();
        var selection = BuildPaliCoreFabricMod.getPlayerSelection(playerId);
        if (selection == null) return;
        Set<BlockPos3i> blocks = new HashSet<>();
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
            player.sendMessage(BuildPaliCoreFabricMod.msg("msg.sel.paint.too_big", "max", MAX_PAINTED), true);
            return;
        }
        if (fresh) SelCommandExecutor.recordSelectionHistory(playerId);
        var region = new BlockSetRegion(blocks);
        BuildPaliCoreFabricMod.setPlayerPos1(playerId, region.getMinimumPoint());
        BuildPaliCoreFabricMod.setPlayerPos2(playerId, region.getMaximumPoint());
        selection.setActiveRegion(region);
    }
}
