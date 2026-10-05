package dev.buildpali.core.platform.fabric.v1_21_1.command.executor;

import com.mojang.brigadier.context.CommandContext;
import dev.buildpali.core.platform.fabric.v1_21_1.BuildPaliCoreFabricMod;
import dev.buildpali.core.platform.fabric.v1_21_1.command.CommandConstants;
import dev.buildpali.core.platform.fabric.v1_21_1.command.NavConfig;
import net.minecraft.server.command.ServerCommandSource;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.hit.HitResult.Type;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.RaycastContext;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * 플레이어 내비게이션(Jumpto, Thru, Ascend, Descend, Up, Ceil, Unstuck) 명령어 실행기.
 * 단일 책임 원칙(SRP)에 따라 안전 위치 검사는 NavSafetyHelper,
 * 관통 탐색은 NavThruHandler, 수직 이동은 NavVerticalHandler로 위임합니다.
 */
public final class NavCommandExecutor {

    private static final Logger LOGGER = LoggerFactory.getLogger("buildpali-command");

    private NavCommandExecutor() {}

    // ========== Jumpto Methods ==========

    public static int executeJumpto(CommandContext<ServerCommandSource> ctx, int[] coords) {
        try {
            ServerCommandSource src = ctx.getSource();
            ServerPlayerEntity player = src.getPlayerOrThrow();
            ServerWorld world = src.getWorld();

            BlockPos target;
            if (coords != null && coords.length >= 3) {
                target = new BlockPos(coords[0], coords[1], coords[2]);
            } else {
                Vec3d eye = player.getEyePos();
                Vec3d look = player.getRotationVec(1.0F);
                Vec3d end = eye.add(look.multiply(NavConfig.getRaycastMax()));
                BlockHitResult hit = world.raycast(new RaycastContext(eye, end, RaycastContext.ShapeType.COLLIDER, RaycastContext.FluidHandling.NONE, player));
                if (hit == null || hit.getType() == Type.MISS) {
                    src.sendFeedback(() -> BuildPaliCoreFabricMod.msg("msg.no.block"), false);
                    return 0;
                }
                target = hit.getBlockPos();
            }

            BlockPos safe = NavSafetyHelper.findSafeTeleportPositionForPlayer(world, target, player, NavConfig.getDefaultSafeRadius());
            if (safe == null) {
                src.sendFeedback(() -> BuildPaliCoreFabricMod.msg("error.no_safe_spot"), false);
                return 0;
            }

            player.teleport(world, (double) safe.getX() + 0.5, safe.getY(), (double) safe.getZ() + 0.5, player.getYaw(), player.getPitch());
            player.setVelocity(0, 0, 0);
            player.fallDistance = 0.0f;

            BuildPaliCoreFabricMod.sendCompassMessage(player, "msg.compass.jumpto", "x", String.valueOf(safe.getX()), "y", String.valueOf(safe.getY()), "z", String.valueOf(safe.getZ()));
            if (NavSafetyHelper.getDebugEnabled()) {
                final int dsx = safe.getX();
                final int dsy = safe.getY();
                final int dsz = safe.getZ();
                src.sendFeedback(() -> BuildPaliCoreFabricMod.msg("msg.compass.debug", "action", "jumpto", "x", String.valueOf(dsx), "y", String.valueOf(dsy), "z", String.valueOf(dsz)), false);
                LOGGER.debug("[Nav] jumpto -> " + safe.toShortString());
            }
            return 1;
        } catch (Exception e) {
            srcError(ctx, e);
            return 0;
        }
    }

    public static void executeJumptoDirect(ServerPlayerEntity player, int x, int y, int z) {
        if (player == null) return;
        try {
            ServerWorld world = (ServerWorld) player.getWorld();
            BlockPos target = new BlockPos(x, y, z);
            BlockPos safe = NavSafetyHelper.findSafeTeleportPositionForPlayer(world, target, player, NavConfig.getDefaultSafeRadius());
            if (safe == null) {
                player.sendMessage(BuildPaliCoreFabricMod.msg("error.no_safe_spot"), false);
                return;
            }
            player.teleport(world, safe.getX() + 0.5, safe.getY(), safe.getZ() + 0.5, player.getYaw(), player.getPitch());
            player.setVelocity(0, 0, 0);
            player.fallDistance = 0.0f;
            BuildPaliCoreFabricMod.sendCompassMessage(player, "msg.compass.jumpto", "x", String.valueOf(safe.getX()), "y", String.valueOf(safe.getY()), "z", String.valueOf(safe.getZ()));
        } catch (Throwable ignored) {}
    }

    // ========== Thru Delegation ==========

    public static int executeThru(CommandContext<ServerCommandSource> ctx, int[] coords) {
        return NavThruHandler.executeThru(ctx, coords);
    }

    public static void executeThruDirect(ServerPlayerEntity player, int x, int y, int z) {
        NavThruHandler.executeThruDirect(player, x, y, z);
    }

    // ========== Vertical Navigation Delegation ==========

    public static int executeAscend(CommandContext<ServerCommandSource> ctx, int levels) {
        return NavVerticalHandler.executeAscend(ctx, levels);
    }

    public static int executeDescend(CommandContext<ServerCommandSource> ctx, int levels) {
        return NavVerticalHandler.executeDescend(ctx, levels);
    }

    public static int executeUp(CommandContext<ServerCommandSource> ctx, int distance) {
        return NavVerticalHandler.executeUp(ctx, distance);
    }

    public static int executeCeil(CommandContext<ServerCommandSource> ctx, int clearance) {
        return NavVerticalHandler.executeCeil(ctx, clearance);
    }

    public static BlockPos findClosestCeilingFoot(ServerWorld world, BlockPos start, int clearance, ServerPlayerEntity player) {
        return NavVerticalHandler.findClosestCeilingFoot(world, start, clearance, player);
    }

    // ========== Unstuck Method ==========

    public static int executeUnstuck(CommandContext<ServerCommandSource> ctx) {
        try {
            ServerCommandSource src = ctx.getSource();
            ServerPlayerEntity player = src.getPlayerOrThrow();
            ServerWorld world = src.getWorld();
            BlockPos pos = player.getBlockPos();
            int hr = CommandConstants.UNSTUCK_HR;
            int vrUp = CommandConstants.UNSTUCK_VR_UP;
            int vrDown = CommandConstants.UNSTUCK_VR_DOWN;

            for (int dx = -hr; dx <= hr; dx++) {
                for (int dz = -hr; dz <= hr; dz++) {
                    for (int dy = -vrDown; dy <= vrUp; dy++) {
                        BlockPos c = pos.add(dx, dy, dz);
                        BlockPos safe = NavSafetyHelper.findSafeTeleportPositionForPlayer(world, c, player, 8);
                        if (safe != null) {
                            player.teleport(world, (double) safe.getX() + 0.5, (double) safe.getY() + 0.5, (double) safe.getZ() + 0.5, player.getYaw(), player.getPitch());
                            player.setVelocity(0, 0, 0);
                            player.fallDistance = 0.0f;
                            src.sendFeedback(() -> BuildPaliCoreFabricMod.msg("msg.nav.unstuck"), false);
                            return 1;
                        }
                    }
                }
            }
            src.sendFeedback(() -> BuildPaliCoreFabricMod.msg("error.no_safe_spot"), false);
            return 0;
        } catch (Exception e) {
            srcError(ctx, e);
            return 0;
        }
    }

    private static void srcError(CommandContext<ServerCommandSource> ctx, Exception e) {
        try {
            ctx.getSource().sendError(BuildPaliCoreFabricMod.msg("msg.error", "message", e.getMessage()));
        } catch (Throwable ignored) {}
    }
}
