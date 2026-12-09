package dev.buildpali.core.platform.fabric.v1_21_1.command.executor;

import com.mojang.brigadier.context.CommandContext;
import dev.buildpali.api.region.CylinderRegion;
import dev.buildpali.api.region.EllipsoidRegion;
import dev.buildpali.api.region.SphereRegion;
import dev.buildpali.api.world.BlockPos3i;
import dev.buildpali.core.platform.fabric.v1_21_1.BuildPaliCoreFabricMod;
import dev.buildpali.core.platform.fabric.v1_21_1.service.selection.SelectionOperations;
import dev.buildpali.core.platform.fabric.v1_21_1.service.selection.SelectionService;
import net.minecraft.server.command.ServerCommandSource;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.text.Text;
import net.minecraft.util.math.MathHelper;

import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 구형(Sphere), 원통(Cylinder), 타원체(Ellipsoid) 기하 선택 및 인터랙티브 완드 클릭 모드 전담 핸들러.
 */
public final class SelGeometryHandler {

    private static final Map<String, String> PLAYER_SEL_MODE = new ConcurrentHashMap<>();
    private static final Map<String, BlockPos3i> PENDING_CENTER = new ConcurrentHashMap<>();

    private SelGeometryHandler() {}

    public static String getSelMode(String playerId) {
        return PLAYER_SEL_MODE.getOrDefault(playerId, "cuboid");
    }

    public static boolean handleInteractiveClick(String playerId, BlockPos3i clickedPos, boolean isLeftClick, ServerPlayerEntity player) {
        String mode = PLAYER_SEL_MODE.getOrDefault(playerId, "cuboid");
        if ("cuboid".equals(mode)) return false;

        BlockPos3i pending = PENDING_CENTER.get(playerId);

        if (pending == null) {
            PENDING_CENTER.put(playerId, clickedPos);
            player.sendMessage(BuildPaliCoreFabricMod.msg("msg.sel.geom.center_set",
                "x", clickedPos.getX(), "y", clickedPos.getY(), "z", clickedPos.getZ()), false);
            return true;
        }

        PENDING_CENTER.remove(playerId);
        int cx = pending.getX(), cy = pending.getY(), cz = pending.getZ();
        int tx = clickedPos.getX(), ty = clickedPos.getY(), tz = clickedPos.getZ();

        switch (mode) {
            case "sphere" -> {
                int r = (int) Math.round(Math.sqrt(
                    (double) (tx - cx) * (tx - cx) + (double) (ty - cy) * (ty - cy) + (double) (tz - cz) * (tz - cz)));
                r = Math.max(1, r);
                BlockPos3i p1 = new BlockPos3i(cx - r, cy - r, cz - r);
                BlockPos3i p2 = new BlockPos3i(cx + r, cy + r, cz + r);
                BuildPaliCoreFabricMod.setPlayerPos1(playerId, p1);
                BuildPaliCoreFabricMod.setPlayerPos2(playerId, p2);
                SelectionService selSvc = BuildPaliCoreFabricMod.getPlayerSelection(playerId);
                if (selSvc != null) selSvc.setActiveRegion(new SphereRegion(pending, r));
                player.sendMessage(BuildPaliCoreFabricMod.msg("msg.sel.geom.sphere_set",
                    "x", cx, "y", cy, "z", cz, "radius", r), false);
            }
            case "cylinder" -> {
                int r = (int) Math.round(Math.sqrt(
                    (double) (tx - cx) * (tx - cx) + (double) (tz - cz) * (tz - cz)));
                r = Math.max(1, r);
                int h = Math.max(1, Math.abs(ty - cy) + 1);
                int baseY = Math.min(cy, ty);
                BlockPos3i p1 = new BlockPos3i(cx - r, baseY, cz - r);
                BlockPos3i p2 = new BlockPos3i(cx + r, baseY + h - 1, cz + r);
                BuildPaliCoreFabricMod.setPlayerPos1(playerId, p1);
                BuildPaliCoreFabricMod.setPlayerPos2(playerId, p2);
                SelectionService selSvc = BuildPaliCoreFabricMod.getPlayerSelection(playerId);
                if (selSvc != null) selSvc.setActiveRegion(new CylinderRegion(new BlockPos3i(cx, baseY, cz), r, h));
                player.sendMessage(BuildPaliCoreFabricMod.msg("msg.sel.geom.cylinder_set",
                    "x", cx, "y", cy, "z", cz, "radius", r, "height", h), false);
            }
            case "ellipsoid" -> {
                int rx = Math.max(1, Math.abs(tx - cx));
                int ry = Math.max(1, Math.abs(ty - cy));
                int rz = Math.max(1, Math.abs(tz - cz));
                BlockPos3i p1 = new BlockPos3i(cx - rx, cy - ry, cz - rz);
                BlockPos3i p2 = new BlockPos3i(cx + rx, cy + ry, cz + rz);
                BuildPaliCoreFabricMod.setPlayerPos1(playerId, p1);
                BuildPaliCoreFabricMod.setPlayerPos2(playerId, p2);
                SelectionService selSvc = BuildPaliCoreFabricMod.getPlayerSelection(playerId);
                if (selSvc != null) selSvc.setActiveRegion(new EllipsoidRegion(pending, rx, ry, rz));
                player.sendMessage(BuildPaliCoreFabricMod.msg("msg.sel.geom.ellipsoid_set",
                    "x", cx, "y", cy, "z", cz, "rx", rx, "ry", ry, "rz", rz), false);
            }
            case "chunk" -> {
                var world = player.getWorld();
                int x0 = (Math.min(cx, tx) >> 4) << 4;
                int z0 = (Math.min(cz, tz) >> 4) << 4;
                int x1 = ((Math.max(cx, tx) >> 4) << 4) + 15;
                int z1 = ((Math.max(cz, tz) >> 4) << 4) + 15;
                int bottom = world.getBottomY();
                int top = world.getTopY() - 1;
                BuildPaliCoreFabricMod.setPlayerPos1(playerId, new BlockPos3i(x0, bottom, z0));
                BuildPaliCoreFabricMod.setPlayerPos2(playerId, new BlockPos3i(x1, top, z1));
                SelectionService selSvc = BuildPaliCoreFabricMod.getPlayerSelection(playerId);
                if (selSvc != null) selSvc.setActiveRegion(null);
                player.sendMessage(BuildPaliCoreFabricMod.msg("msg.sel.geom.chunk_set",
                    "x1", x0, "z1", z0, "x2", x1, "z2", z1), false);
            }
        }
        return true;
    }

    public static int executeSelMode(CommandContext<ServerCommandSource> ctx, String type) {
        ServerPlayerEntity player = SelCommandExecutor.requirePlayer(ctx);
        if (player == null) return 0;
        String playerId = player.getUuidAsString();

        if (type == null) {
            player.sendMessage(BuildPaliCoreFabricMod.msg("msg.sel.geom.current_mode", "mode", getSelMode(playerId)), false);
            return 1;
        }
        if (type.equalsIgnoreCase("off") || type.equalsIgnoreCase("cuboid")) {
            PLAYER_SEL_MODE.remove(playerId);
            PENDING_CENTER.remove(playerId);
            // back to a box: the sphere/cylinder/ellipsoid picked before no longer shapes the edits
            SelectionService sel = BuildPaliCoreFabricMod.getPlayerSelection(playerId);
            if (sel != null) sel.setActiveRegion(null);
            player.sendMessage(BuildPaliCoreFabricMod.msg("msg.sel.geom.mode_cuboid"), false);
            return 1;
        }

        String normalized = type.toLowerCase(Locale.ROOT);
        switch (normalized) {
            case "sphere", "cylinder", "ellipsoid", "chunk" -> {
                PLAYER_SEL_MODE.put(playerId, normalized);
                PENDING_CENTER.remove(playerId);
                player.sendMessage(BuildPaliCoreFabricMod.msg("msg.sel.geom.mode_set", "mode", normalized), false);
            }
            default -> {
                player.sendMessage(BuildPaliCoreFabricMod.msg("msg.sel.geom.unknown_mode", "mode", type), false);
                return 0;
            }
        }
        return 1;
    }

    public static int executeSelSphere(CommandContext<ServerCommandSource> ctx, int cx, int cy, int cz, int radius) {
        ServerPlayerEntity player = SelCommandExecutor.requirePlayer(ctx);
        if (player == null) return 0;
        String playerId = player.getUuidAsString();
        SelCommandExecutor.recordSelectionHistory(playerId);

        BlockPos3i[] newBounds = SelectionOperations.getSphereBounds(cx, cy, cz, radius);
        BuildPaliCoreFabricMod.setPlayerPos1(playerId, newBounds[0]);
        BuildPaliCoreFabricMod.setPlayerPos2(playerId, newBounds[1]);

        SelectionService sel = BuildPaliCoreFabricMod.getPlayerSelection(playerId);
        if (sel != null) {
            sel.setActiveRegion(new SphereRegion(new BlockPos3i(cx, cy, cz), radius));
        }

        long vol = Math.round((4.0 / 3.0) * Math.PI * radius * radius * radius);
        player.sendMessage(BuildPaliCoreFabricMod.msg("msg.sel.geom.sphere_done",
            "x", cx, "y", cy, "z", cz, "radius", radius, "vol", vol), false);
        return 1;
    }

    public static int executeSelCylinder(CommandContext<ServerCommandSource> ctx, int cx, int cy, int cz, int radius, int height) {
        ServerPlayerEntity player = SelCommandExecutor.requirePlayer(ctx);
        if (player == null) return 0;
        String playerId = player.getUuidAsString();
        SelCommandExecutor.recordSelectionHistory(playerId);

        BlockPos3i[] newBounds = SelectionOperations.getCylinderBounds(cx, cy, cz, radius, height);
        BuildPaliCoreFabricMod.setPlayerPos1(playerId, newBounds[0]);
        BuildPaliCoreFabricMod.setPlayerPos2(playerId, newBounds[1]);

        SelectionService sel = BuildPaliCoreFabricMod.getPlayerSelection(playerId);
        if (sel != null) {
            sel.setActiveRegion(new CylinderRegion(new BlockPos3i(cx, cy, cz), radius, height));
        }

        long vol = Math.round(MathHelper.PI * radius * radius * height);
        player.sendMessage(BuildPaliCoreFabricMod.msg("msg.sel.geom.cylinder_done",
            "x", cx, "y", cy, "z", cz, "radius", radius, "height", height, "vol", vol), false);
        return 1;
    }

    public static int executeSelEllipsoid(CommandContext<ServerCommandSource> ctx, int cx, int cy, int cz, int rx, int ry, int rz) {
        ServerPlayerEntity player = SelCommandExecutor.requirePlayer(ctx);
        if (player == null) return 0;
        String playerId = player.getUuidAsString();
        SelCommandExecutor.recordSelectionHistory(playerId);

        BlockPos3i[] newBounds = SelectionOperations.getEllipsoidBounds(cx, cy, cz, rx, ry, rz);
        BuildPaliCoreFabricMod.setPlayerPos1(playerId, newBounds[0]);
        BuildPaliCoreFabricMod.setPlayerPos2(playerId, newBounds[1]);

        SelectionService sel = BuildPaliCoreFabricMod.getPlayerSelection(playerId);
        if (sel != null) {
            sel.setActiveRegion(new EllipsoidRegion(new BlockPos3i(cx, cy, cz), rx, ry, rz));
        }

        EllipsoidRegion rgn = new EllipsoidRegion(new BlockPos3i(cx, cy, cz), rx, ry, rz);
        player.sendMessage(BuildPaliCoreFabricMod.msg("msg.sel.geom.ellipsoid_done",
            "x", cx, "y", cy, "z", cz, "rx", rx, "ry", ry, "rz", rz, "vol", rgn.getVolume()), false);
        return 1;
    }
}
