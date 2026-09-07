package dev.buildpali.core.platform.fabric.v1_21_1.command.executor;

import com.mojang.brigadier.context.CommandContext;
import dev.buildpali.api.region.CylinderRegion;
import dev.buildpali.api.region.EllipsoidRegion;
import dev.buildpali.api.region.SphereRegion;
import dev.buildpali.api.world.BlockPos3i;
import dev.buildpali.core.platform.fabric.v1_21_1.BuildPaliCoreFabricMod;
import dev.buildpali.core.platform.fabric.v1_21_1.service.SelectionOperations;
import dev.buildpali.core.platform.fabric.v1_21_1.service.SelectionService;
import net.minecraft.server.command.ServerCommandSource;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.text.Text;
import net.minecraft.util.math.MathHelper;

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
            player.sendMessage(Text.literal(
                "§a[BuildPali] §r중심 §e(" + clickedPos.getX() + ","
                + clickedPos.getY() + "," + clickedPos.getZ() + ")§r 설정.\n"
                + "  §7두 번째 클릭으로 반지름/크기를 결정하세요."), false);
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
                player.sendMessage(Text.literal(
                    "§a[BuildPali] §r구형 선택: 중심 §e(" + cx + "," + cy + "," + cz
                    + ")§r 반지름 §e" + r), false);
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
                player.sendMessage(Text.literal(
                    "§a[BuildPali] §r원통 선택: 중심 §e(" + cx + "," + cy + "," + cz
                    + ")§r 반지름 §e" + r + "§r 높이 §e" + h), false);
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
                player.sendMessage(Text.literal(
                    "§a[BuildPali] §r타원체 선택: 중심 §e(" + cx + "," + cy + "," + cz
                    + ")§r 반축 §e(" + rx + "," + ry + "," + rz + ")"), false);
            }
        }
        return true;
    }

    public static int executeSelMode(CommandContext<ServerCommandSource> ctx, String type) {
        ServerPlayerEntity player = SelCommandExecutor.requirePlayer(ctx);
        if (player == null) return 0;
        String playerId = player.getUuidAsString();

        if (type == null || type.equalsIgnoreCase("off") || type.equalsIgnoreCase("cuboid")) {
            PLAYER_SEL_MODE.remove(playerId);
            PENDING_CENTER.remove(playerId);
            player.sendMessage(Text.literal("§a[BuildPali] §r선택 모드: §b직육면체 (기본)§r 으로 변경."), false);
            return 1;
        }

        String normalized = type.toLowerCase();
        switch (normalized) {
            case "sphere", "cylinder", "ellipsoid" -> {
                PLAYER_SEL_MODE.put(playerId, normalized);
                PENDING_CENTER.remove(playerId);
                player.sendMessage(Text.literal(
                    "§a[BuildPali] §r선택 모드: §b" + normalized + "§r\n"
                    + "  §7첫 번째 Wand 클릭 = 중심, 두 번째 클릭 = 반지름/크기"), false);
            }
            default -> {
                player.sendMessage(Text.literal(
                    "§c[BuildPali] §r알 수 없는 모드: §e" + type
                    + "§r. 사용 가능: §7cuboid, sphere, cylinder, ellipsoid"), false);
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
        player.sendMessage(Text.literal(
            "§a[BuildPali] §r구형 선택 완료: 중심 §e(" + cx + ", " + cy + ", " + cz + ")§r"
            + " 반지름 §e" + radius + "§r (~§b" + vol + "§r 블록)"), false);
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
        player.sendMessage(Text.literal(
            "§a[BuildPali] §r원통 선택 완료: 중심 §e(" + cx + ", " + cy + ", " + cz + ")§r"
            + " 반지름 §e" + radius + "§r 높이 §e" + height + "§r (~§b" + vol + "§r 블록)"), false);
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
        player.sendMessage(Text.literal(
            "§a[BuildPali] §r타원체 선택: 중심 §e(" + cx + "," + cy + "," + cz
            + ")§r 반축 §e(" + rx + "," + ry + "," + rz + ")§r (~§b" + rgn.getVolume() + "§r 블록)"), false);
        return 1;
    }
}
