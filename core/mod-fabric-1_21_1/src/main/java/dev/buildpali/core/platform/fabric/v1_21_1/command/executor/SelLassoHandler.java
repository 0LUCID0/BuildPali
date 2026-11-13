package dev.buildpali.core.platform.fabric.v1_21_1.command.executor;

import com.mojang.brigadier.context.CommandContext;
import dev.buildpali.api.world.BlockPos3i;
import dev.buildpali.core.platform.fabric.v1_21_1.BuildPaliCoreFabricMod;
import dev.buildpali.core.platform.fabric.v1_21_1.service.selection.SelectionOperations;
import dev.buildpali.core.platform.fabric.v1_21_1.service.selection.SelectionService;
import net.minecraft.server.command.ServerCommandSource;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.text.Text;
import dev.buildpali.api.region.BlockSetRegion;
import dev.buildpali.api.region.PolygonRegion;
import dev.buildpali.api.region.Region;
import java.util.ArrayList;
import java.util.List;

/**
 * 2D 다각형 올가미(Lasso), 3D 볼록 껍질(Convex-Hull) 올가미 및 스마트 페이스 탐지 전담 핸들러.
 */
public final class SelLassoHandler {

    private SelLassoHandler() {}

    public static int executeLassoInfo(CommandContext<ServerCommandSource> ctx) {
        ServerPlayerEntity player = SelCommandExecutor.requirePlayer(ctx);
        if (player == null) return 0;
        String playerId = player.getUuidAsString();
        SelectionService sel = BuildPaliCoreFabricMod.getPlayerSelection(playerId);
        if (sel == null) return 0;
        int pts = sel.getLassoPoints().size();
        player.sendMessage(BuildPaliCoreFabricMod.msg(pts < 3 ? "msg.sel.lasso.status_more" : "msg.sel.lasso.status_ready", "points", pts), false);
        return 1;
    }

    public static int executeLassoAdd(CommandContext<ServerCommandSource> ctx, Integer x, Integer z) {
        ServerPlayerEntity player = SelCommandExecutor.requirePlayer(ctx);
        if (player == null) return 0;
        String playerId = player.getUuidAsString();
        SelectionService sel = BuildPaliCoreFabricMod.getPlayerSelection(playerId);
        if (sel == null) return 0;
        int px = x != null ? x : player.getBlockX();
        int pz = z != null ? z : player.getBlockZ();
        sel.addLassoPoint(px, pz);
        int pts = sel.getLassoPoints().size();
        player.sendMessage(BuildPaliCoreFabricMod.msg(pts >= 3 ? "msg.sel.lasso.point_ready" : "msg.sel.lasso.point", "n", pts, "x", px, "z", pz), false);
        return 1;
    }

    public static int executeLassoFinish(CommandContext<ServerCommandSource> ctx, int minY, int maxY) {
        ServerPlayerEntity player = SelCommandExecutor.requirePlayer(ctx);
        if (player == null) return 0;
        String playerId = player.getUuidAsString();
        SelectionService sel = BuildPaliCoreFabricMod.getPlayerSelection(playerId);
        if (sel == null || !sel.hasLasso()) {
            player.sendMessage(BuildPaliCoreFabricMod.msg("msg.sel.lasso.need_points"), false);
            return 0;
        }
        sel.setLassoYRange(Math.min(minY, maxY), Math.max(minY, maxY));
        // the polygon becomes the selection: every edit keeps to it (before, the points were
        // stored and "operations will apply inside the polygon" was said, but no edit read them)
        selectRegion(player, new PolygonRegion(sel.getLassoPoints(), minY, maxY));
        int pts = sel.getLassoPoints().size();
        player.sendMessage(BuildPaliCoreFabricMod.msg("msg.sel.lasso.finished", "points", pts, "low", minY, "high", maxY), false);
        return 1;
    }

    /**
     * Makes {@code region} the player's selection: its box as pos1/pos2 and the region itself
     * as the shape edits keep to (set after the corners, which clear any shape).
     */
    public static void selectRegion(ServerPlayerEntity player, Region region) {
        String playerId = player.getUuidAsString();
        SelCommandExecutor.recordSelectionHistory(playerId);
        BuildPaliCoreFabricMod.setPlayerPos1(playerId, region.getMinimumPoint());
        BuildPaliCoreFabricMod.setPlayerPos2(playerId, region.getMaximumPoint());
        SelectionService sel = BuildPaliCoreFabricMod.getPlayerSelection(playerId);
        if (sel != null) sel.setActiveRegion(region);
    }

    /**
     * The editor's lasso tool: {@code points} "x,z;x,z;..." (the clicked columns, in order),
     * extruded from minY to maxY.
     */
    public static void lassoFromEditor(ServerPlayerEntity player, String points, int minY, int maxY) {
        List<int[]> pts = new ArrayList<>();
        for (String s : (points == null ? "" : points).split(";")) {
            String[] xz = s.trim().split(",");
            if (xz.length != 2) continue;
            try {
                pts.add(new int[]{Integer.parseInt(xz[0].trim()), Integer.parseInt(xz[1].trim())});
            } catch (NumberFormatException ignored) { }
        }
        if (pts.size() < 3 || pts.size() > 64) {
            player.sendMessage(BuildPaliCoreFabricMod.msg("msg.sel.lasso.need_points"), false);
            return;
        }
        int lo = Math.max(player.getServerWorld().getBottomY(), Math.min(minY, maxY));
        int hi = Math.min(player.getServerWorld().getTopY() - 1, Math.max(minY, maxY));
        selectRegion(player, new PolygonRegion(pts, lo, hi));
        player.sendMessage(BuildPaliCoreFabricMod.msg("msg.sel.lasso.points", "points", pts.size(), "low", lo, "high", hi), true);
    }

    public static int executeLassoClear(CommandContext<ServerCommandSource> ctx) {
        ServerPlayerEntity player = SelCommandExecutor.requirePlayer(ctx);
        if (player == null) return 0;
        String playerId = player.getUuidAsString();
        SelectionService sel = BuildPaliCoreFabricMod.getPlayerSelection(playerId);
        if (sel != null) sel.clearLasso();
        player.sendMessage(BuildPaliCoreFabricMod.msg("msg.sel.lasso.cleared"), false);
        return 1;
    }

    public static int executeLasso3dInfo(CommandContext<ServerCommandSource> ctx) {
        ServerPlayerEntity player = SelCommandExecutor.requirePlayer(ctx);
        if (player == null) return 0;
        String playerId = player.getUuidAsString();
        SelectionService sel = BuildPaliCoreFabricMod.getPlayerSelection(playerId);
        if (sel == null) return 0;
        int pts = sel.getLasso3dPoints().size();
        player.sendMessage(BuildPaliCoreFabricMod.msg(pts < 4 ? "msg.sel.lasso3d.status_more" : "msg.sel.lasso3d.status_ready", "points", pts), false);
        return 1;
    }

    public static int executeLasso3dAdd(CommandContext<ServerCommandSource> ctx, Integer x, Integer y, Integer z) {
        ServerPlayerEntity player = SelCommandExecutor.requirePlayer(ctx);
        if (player == null) return 0;
        String playerId = player.getUuidAsString();
        SelectionService sel = BuildPaliCoreFabricMod.getPlayerSelection(playerId);
        if (sel == null) return 0;
        int px = x != null ? x : player.getBlockX();
        int py = y != null ? y : player.getBlockY();
        int pz = z != null ? z : player.getBlockZ();
        sel.addLasso3dPoint(px, py, pz);
        int pts = sel.getLasso3dPoints().size();
        player.sendMessage(BuildPaliCoreFabricMod.msg(pts >= 4 ? "msg.sel.lasso3d.point_ready" : "msg.sel.lasso3d.point", "n", pts, "x", px, "y", py, "z", pz), false);
        return 1;
    }

    public static int executeLasso3dFinish(CommandContext<ServerCommandSource> ctx) {
        ServerPlayerEntity player = SelCommandExecutor.requirePlayer(ctx);
        if (player == null) return 0;
        String playerId = player.getUuidAsString();
        SelectionService sel = BuildPaliCoreFabricMod.getPlayerSelection(playerId);
        if (sel == null || !sel.hasLasso3d()) {
            player.sendMessage(BuildPaliCoreFabricMod.msg("msg.sel.lasso3d.need_points"), false);
            return 0;
        }
        int pts = sel.getLasso3dPoints().size();
        // the hull's blocks become the selection (read once: later lasso3d points don't move it)
        int minX = Integer.MAX_VALUE, minY = Integer.MAX_VALUE, minZ = Integer.MAX_VALUE;
        int maxX = Integer.MIN_VALUE, maxY = Integer.MIN_VALUE, maxZ = Integer.MIN_VALUE;
        for (int[] q : sel.getLasso3dPoints()) {
            minX = Math.min(minX, q[0]); maxX = Math.max(maxX, q[0]);
            minY = Math.min(minY, q[1]); maxY = Math.max(maxY, q[1]);
            minZ = Math.min(minZ, q[2]); maxZ = Math.max(maxZ, q[2]);
        }
        long volume = (long) (maxX - minX + 1) * (maxY - minY + 1) * (maxZ - minZ + 1);
        if (volume > 4_000_000L) {
            player.sendMessage(BuildPaliCoreFabricMod.msg("msg.sel.lasso3d.too_big", "volume", volume, "max", 4_000_000), false);
            return 0;
        }
        List<BlockPos3i> inside = new ArrayList<>();
        for (int x = minX; x <= maxX; x++) for (int y = minY; y <= maxY; y++) for (int z = minZ; z <= maxZ; z++) {
            BlockPos3i p = BlockPos3i.of(x, y, z);
            if (sel.isInLasso3d(p)) inside.add(p);
        }
        if (inside.isEmpty()) {
            player.sendMessage(BuildPaliCoreFabricMod.msg("msg.sel.lasso3d.empty"), false);
            return 0;
        }
        selectRegion(player, new BlockSetRegion(inside));
        player.sendMessage(BuildPaliCoreFabricMod.msg("msg.sel.lasso3d.active", "points", pts), false);
        return 1;
    }

    public static int executeLasso3dClear(CommandContext<ServerCommandSource> ctx) {
        ServerPlayerEntity player = SelCommandExecutor.requirePlayer(ctx);
        if (player == null) return 0;
        String playerId = player.getUuidAsString();
        SelectionService sel = BuildPaliCoreFabricMod.getPlayerSelection(playerId);
        if (sel != null) sel.clearLasso3d();
        player.sendMessage(BuildPaliCoreFabricMod.msg("msg.sel.lasso.3d.cleared"), false);
        return 1;
    }

    public static int executeSmartFace(CommandContext<ServerCommandSource> ctx, int maxBlocks) {
        ServerPlayerEntity player = SelCommandExecutor.requirePlayer(ctx);
        if (player == null) return 0;
        String playerId = player.getUuidAsString();

        BlockPos3i target = BuildPaliCoreFabricMod.getHPosTarget(player);
        if (target == null) {
            player.sendMessage(BuildPaliCoreFabricMod.msg("msg.sel.lasso.no_target"), false);
            return 0;
        }

        ServerWorld world = player.getServerWorld();
        SelectionOperations.FaceResult res = SelectionOperations.computeSmartFace(world, target, player, maxBlocks);
        if (res == null) {
            player.sendMessage(BuildPaliCoreFabricMod.msg("msg.sel.lasso.air_target"), false);
            return 0;
        }

        SelectionService selSvc = BuildPaliCoreFabricMod.getPlayerSelection(playerId);
        if (selSvc != null) {
            selSvc.setPos1(res.p1);
            selSvc.setPos2(res.p2);
        }
        BuildPaliCoreFabricMod.setPlayerPos1(playerId, res.p1);
        BuildPaliCoreFabricMod.setPlayerPos2(playerId, res.p2);

        player.sendMessage(BuildPaliCoreFabricMod.msg("msg.sel.smart_face", "count", res.count, "block", res.targetBlockId), false);
        return 1;
    }
}
