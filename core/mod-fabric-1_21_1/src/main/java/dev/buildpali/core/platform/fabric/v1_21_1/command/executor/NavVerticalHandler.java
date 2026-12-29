package dev.buildpali.core.platform.fabric.v1_21_1.command.executor;

import com.mojang.brigadier.context.CommandContext;
import dev.buildpali.core.platform.fabric.v1_21_1.BuildPaliCoreFabricMod;
import dev.buildpali.core.platform.fabric.v1_21_1.command.NavConfig;
import dev.buildpali.core.platform.fabric.v1_21_1.service.system.FabricLandProtectionService;
import net.minecraft.block.Blocks;
import net.minecraft.server.command.ServerCommandSource;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.BlockPos;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * 수직 이동(Ascend, Descend, Up, Ceil) 및 층/천장 탐색 전담 핸들러.
 */
public final class NavVerticalHandler {

    private static final Logger LOGGER = LoggerFactory.getLogger("buildpali-command");

    private NavVerticalHandler() {}

    public static int executeAscend(CommandContext<ServerCommandSource> ctx, int levels) {
        try {
            ServerCommandSource src = ctx.getSource();
            ServerPlayerEntity player = src.getPlayerOrThrow();
            ServerWorld world = src.getWorld();

            BlockPos start = player.getBlockPos();
            BlockPos foot = findNthFloorAbove(world, start, Math.max(1, levels), player);
            if (foot == null) {
                src.sendFeedback(() -> BuildPaliCoreFabricMod.msg("error.no_safe_spot"), false);
                return 0;
            }
            player.teleport(world, (double) foot.getX() + 0.5, foot.getY(), (double) foot.getZ() + 0.5, player.getYaw(), player.getPitch());
            player.setVelocity(0, 0, 0);
            player.fallDistance = 0.0f;
            src.sendFeedback(() -> BuildPaliCoreFabricMod.msg("msg.nav.ascend", "levels", String.valueOf(levels)), false);
            return 1;
        } catch (Exception e) {
            try {
                ctx.getSource().sendError(BuildPaliCoreFabricMod.msg("msg.error", "message", e));
            } catch (Throwable ignored) {}
            return 0;
        }
    }

    public static int executeDescend(CommandContext<ServerCommandSource> ctx, int levels) {
        try {
            ServerCommandSource src = ctx.getSource();
            ServerPlayerEntity player = src.getPlayerOrThrow();
            ServerWorld world = src.getWorld();

            BlockPos start = player.getBlockPos();
            BlockPos foot = findNthFloorBelow(world, start, Math.max(1, levels), player);
            if (foot == null) {
                src.sendFeedback(() -> BuildPaliCoreFabricMod.msg("error.no_safe_spot"), false);
                return 0;
            }
            player.teleport(world, (double) foot.getX() + 0.5, foot.getY(), (double) foot.getZ() + 0.5, player.getYaw(), player.getPitch());
            player.setVelocity(0, 0, 0);
            player.fallDistance = 0.0f;
            src.sendFeedback(() -> BuildPaliCoreFabricMod.msg("msg.nav.descend", "levels", String.valueOf(levels)), false);
            return 1;
        } catch (Exception e) {
            try {
                ctx.getSource().sendError(BuildPaliCoreFabricMod.msg("msg.error", "message", e));
            } catch (Throwable ignored) {}
            return 0;
        }
    }

    public static int executeUp(CommandContext<ServerCommandSource> ctx, int distance) {
        try {
            ServerCommandSource src = ctx.getSource();
            ServerPlayerEntity player = src.getPlayerOrThrow();
            ServerWorld world = src.getWorld();

            BlockPos pos = player.getBlockPos();
            BlockPos dest = pos.up(distance);
            BlockPos blockBelow = dest.down();
            try {
                if (world.isAir(blockBelow) || !world.getFluidState(blockBelow).isEmpty()) {
                    if (!FabricLandProtectionService.mayChange(world, player, blockBelow)) {
                        // without the glass the player would fall
                        src.sendError(BuildPaliCoreFabricMod.msg("msg.protection.no_foothold"));
                        return 0;
                    }
                    world.setBlockState(blockBelow, Blocks.GLASS.getDefaultState());
                }
            } catch (Throwable ignored) {}

            player.teleport(world, (double) dest.getX() + 0.5, dest.getY(), (double) dest.getZ() + 0.5, player.getYaw(), player.getPitch());
            player.setVelocity(0, 0, 0);
            player.fallDistance = 0.0f;
            src.sendFeedback(() -> BuildPaliCoreFabricMod.msg("msg.nav.up", "distance", String.valueOf(distance)), false);
            return 1;
        } catch (Exception e) {
            try {
                ctx.getSource().sendError(BuildPaliCoreFabricMod.msg("msg.error", "message", e));
            } catch (Throwable ignored) {}
            return 0;
        }
    }

    public static int executeCeil(CommandContext<ServerCommandSource> ctx, int clearance) {
        try {
            ServerCommandSource src = ctx.getSource();
            ServerPlayerEntity player = src.getPlayerOrThrow();
            ServerWorld world = src.getWorld();
            BlockPos start = player.getBlockPos();
            int clr = Math.max(0, clearance);

            int top = Math.min(world.getTopY() - 1, start.getY() + NavConfig.getVerticalSearchDistance());
            BlockPos ceiling = null;
            BlockPos.Mutable pMut = new BlockPos.Mutable(start.getX(), start.getY(), start.getZ());
            for (int y = start.getY() + 1; y <= top; y++) {
                pMut.setY(y);
                try {
                    if (NavSafetyHelper.isFullBlock(world, pMut)) {
                        ceiling = pMut.toImmutable();
                        break;
                    }
                } catch (Throwable ignored) {}
            }

            if (ceiling == null) {
                src.sendFeedback(() -> BuildPaliCoreFabricMod.msg("error.no_safe_spot"), false);
                return 0;
            }

            int footY = ceiling.getY() - 2 - clr;
            int minY = world.getBottomY();
            if (footY < minY) footY = minY;
            BlockPos foot = new BlockPos(start.getX(), footY, start.getZ());

            BlockPos blockBelow = foot.down();
            try {
                if (!NavSafetyHelper.isFullBlock(world, blockBelow)) {
                    if (!FabricLandProtectionService.mayChange(world, player, blockBelow)) {
                        // without the glass the player would fall
                        src.sendError(BuildPaliCoreFabricMod.msg("msg.protection.no_foothold"));
                        return 0;
                    }
                    world.setBlockState(blockBelow, Blocks.GLASS.getDefaultState());
                }
            } catch (Throwable ignored) {}

            player.teleport(world, (double) foot.getX() + 0.5, foot.getY(), (double) foot.getZ() + 0.5, player.getYaw(), player.getPitch());
            player.setVelocity(0, 0, 0);
            player.fallDistance = 0.0f;
            src.sendFeedback(() -> BuildPaliCoreFabricMod.msg("msg.nav.ceil", "clearance", String.valueOf(clearance)), false);
            if (NavSafetyHelper.getDebugEnabled()) {
                LOGGER.debug("[Nav] ceil -> ceiling=" + ceiling.toShortString() + " foot=" + foot.toShortString());
            }
            return 1;
        } catch (Exception e) {
            try {
                ctx.getSource().sendError(BuildPaliCoreFabricMod.msg("msg.error", "message", e));
            } catch (Throwable ignored) {}
            return 0;
        }
    }

    public static BlockPos findNthFloorAbove(ServerWorld world, BlockPos start, int n, ServerPlayerEntity player) {
        int found = 0;
        BlockPos lastRejected = null;
        String lastReason = null;
        int top = Math.min(world.getTopY() - 2, start.getY() + NavConfig.getVerticalSearchDistance());
        BlockPos.Mutable bMut = new BlockPos.Mutable(start.getX(), start.getY(), start.getZ());
        for (int y = start.getY() + 1; y <= top; y++) {
            bMut.setY(y);
            try {
                if (NavSafetyHelper.isFullBlock(world, bMut) && NavSafetyHelper.isCollisionEmpty(world, bMut.up()) && NavSafetyHelper.isCollisionEmpty(world, bMut.up(2))) {
                    BlockPos candidateFoot = bMut.up().toImmutable();
                    boolean ok = NavSafetyHelper.isSafeForPlayer(world, candidateFoot, player);
                    if (ok) {
                        found++;
                        if (found >= n) return candidateFoot;
                    } else if (NavSafetyHelper.getDebugEnabled()) {
                        String reason = NavSafetyHelper.checkSafeReason(world, candidateFoot, player);
                        LOGGER.debug(String.format("[Nav:debug] floorAbove candidate %s rejected: %s; block=%s", candidateFoot.toShortString(), reason, world.getBlockState(bMut).toString()));
                        lastRejected = candidateFoot;
                        lastReason = reason;
                    }
                }
            } catch (Throwable ignored) {}
        }
        if (lastRejected != null && lastReason != null) {
            LOGGER.debug(String.format("[Nav:diagnose] findNthFloorAbove none found; last rejected=%s reason=%s", lastRejected.toShortString(), lastReason));
        }
        return null;
    }

    public static BlockPos findNthFloorBelow(ServerWorld world, BlockPos start, int n, ServerPlayerEntity player) {
        int found = 0;
        BlockPos lastRejected = null;
        String lastReason = null;
        int bottom = Math.max(world.getBottomY(), start.getY() - NavConfig.getVerticalSearchDistance());
        BlockPos.Mutable bMut = new BlockPos.Mutable(start.getX(), start.getY(), start.getZ());
        for (int y = start.getY() - 1; y >= bottom; y--) {
            bMut.setY(y);
            try {
                if (NavSafetyHelper.isFullBlock(world, bMut) && NavSafetyHelper.isCollisionEmpty(world, bMut.up()) && NavSafetyHelper.isCollisionEmpty(world, bMut.up(2))) {
                    BlockPos candidateFoot = bMut.up().toImmutable();
                    boolean ok = NavSafetyHelper.isSafeForPlayer(world, candidateFoot, player);
                    if (ok) {
                        found++;
                        if (found >= n) return candidateFoot;
                    } else if (NavSafetyHelper.getDebugEnabled()) {
                        String reason = NavSafetyHelper.checkSafeReason(world, candidateFoot, player);
                        LOGGER.debug(String.format("[Nav:debug] floorBelow candidate %s rejected: %s; block=%s", candidateFoot.toShortString(), reason, world.getBlockState(bMut).toString()));
                        lastRejected = candidateFoot;
                        lastReason = reason;
                    }
                }
            } catch (Throwable ignored) {}
        }
        if (lastRejected != null && lastReason != null) {
            LOGGER.debug(String.format("[Nav:diagnose] findNthFloorBelow none found; last rejected=%s reason=%s", lastRejected.toShortString(), lastReason));
        }
        return null;
    }

    public static BlockPos findClosestCeilingFoot(ServerWorld world, BlockPos start, int clearance, ServerPlayerEntity player) {
        int top = Math.min(world.getTopY() - 1, start.getY() + NavConfig.getVerticalSearchDistance());
        double playerHeight = player != null ? player.getHeight() : 1.8;
        int searchStartY = (int) Math.floor(player != null ? player.getEyeY() : (start.getY() + 1));
        int playerFootY = start.getY();
        BlockPos lastRejected = null;
        String lastReason = null;

        for (int y = Math.max(start.getY() + 1, searchStartY); y <= top; y++) {
            BlockPos ceiling = new BlockPos(start.getX(), y, start.getZ());
            try {
                if (NavSafetyHelper.isFullBlock(world, ceiling)) {
                    int maxFootY = (int) Math.floor(y - clearance - playerHeight);
                    if (maxFootY < world.getBottomY()) continue;

                    int preferMin = Math.max(Math.max(playerFootY, maxFootY - 1), world.getBottomY());
                    int preferMax = maxFootY;
                    for (int fy = preferMax; fy >= preferMin; fy--) {
                        BlockPos foot = new BlockPos(start.getX(), fy, start.getZ());
                        if (!NavSafetyHelper.isCollisionEmpty(world, foot) || !NavSafetyHelper.isCollisionEmpty(world, foot.up())) {
                            continue;
                        }
                        if (NavSafetyHelper.isSafeForPlayer(world, foot, player)) {
                            return foot;
                        } else {
                            lastRejected = foot;
                            lastReason = NavSafetyHelper.checkSafeReason(world, foot, player);
                        }
                    }

                    int minFootY = Math.max(world.getBottomY(), maxFootY - NavConfig.getVerticalDownWindow());
                    for (int fy = Math.min(preferMin - 1, maxFootY - 2); fy >= minFootY; fy--) {
                        BlockPos foot = new BlockPos(start.getX(), fy, start.getZ());
                        if (NavSafetyHelper.isSafeForPlayer(world, foot, player)) {
                            return foot;
                        } else {
                            lastRejected = foot;
                            lastReason = NavSafetyHelper.checkSafeReason(world, foot, player);
                        }
                    }
                }
            } catch (Throwable ignored) {}
        }
        if (lastRejected != null && lastReason != null) {
            LOGGER.debug(String.format("[Nav:diagnose] findClosestCeilingFoot none found; lastRejected=%s reason=%s", lastRejected.toShortString(), lastReason));
        }
        return null;
    }
}
