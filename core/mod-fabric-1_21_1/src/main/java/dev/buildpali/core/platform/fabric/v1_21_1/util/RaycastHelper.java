package dev.buildpali.core.platform.fabric.v1_21_1.util;

import dev.buildpali.api.world.BlockPos3i;
import dev.buildpali.core.platform.fabric.v1_21_1.BuildPaliCoreFabricMod;
import dev.buildpali.core.platform.fabric.v1_21_1.config.BuildPaliConfig;
import dev.buildpali.core.platform.fabric.v1_21_1.service.CompassService;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.RaycastContext;

public final class RaycastHelper {

    private RaycastHelper() {}

    // Compute HPos target (hit-position) from player - placeholder uses player's block position
    public static BlockPos3i getHPosTarget(ServerPlayerEntity player) {
        if (player == null) return BlockPos3i.of(0, 0, 0);
        BlockPos pos = player.getBlockPos();
        return BlockPos3i.of(pos.getX(), pos.getY(), pos.getZ());
    }

    // Helper: perform a block-only raycast (ignore entities) using RaycastContext
    public static BlockHitResult raycastBlockOnly(ServerPlayerEntity player, double maxDistance, boolean includeFluids) {
        try {
            Vec3d start = player.getCameraPosVec(1.0F);
            Vec3d look = player.getRotationVec(1.0F);
            Vec3d end = start.add(look.x * maxDistance, look.y * maxDistance, look.z * maxDistance);
            RaycastContext.FluidHandling fluid = includeFluids ? RaycastContext.FluidHandling.ANY : RaycastContext.FluidHandling.NONE;
            RaycastContext ctx = new RaycastContext(start, end, RaycastContext.ShapeType.COLLIDER, fluid, player);
            HitResult res = player.getWorld().raycast(ctx);
            if (res instanceof BlockHitResult) return (BlockHitResult) res;
        } catch (Throwable ignored) {}
        return null;
    }

    // 플레이어가 바라보는 블록을 pos1으로 설정
    public static void performHPos1(ServerPlayerEntity player) {
        double dist = 256.0;
        boolean includeFluids = false;
        try {
            BuildPaliConfig c = BuildPaliCoreFabricMod.getConfig();
            if (c != null) {
                dist = c.getRayTraceDistance();
                includeFluids = c.isIncludeFluids();
            }
        } catch (Throwable ignored) {}
        HitResult hit = player.raycast((float) dist, 0, includeFluids);
        if (hit instanceof BlockHitResult blockHit) {
            BlockPos pos = blockHit.getBlockPos();
            if (BuildPaliCoreFabricMod.setPlayerPos1(player.getUuidAsString(), new BlockPos3i(pos.getX(), pos.getY(), pos.getZ()))) {
                CompassService.sendCompassMessage(player, "msg.pos1.set", "x", String.valueOf(pos.getX()), "y", String.valueOf(pos.getY()), "z", String.valueOf(pos.getZ()));
                BuildPaliCoreFabricMod.sendSelectionInfoIfComplete(player);
            }
        } else {
            // If initial ray hit an entity or nothing, retry with block-only raycast to ignore entities
            BlockHitResult retry = raycastBlockOnly(player, dist, includeFluids);
            if (retry != null) {
                BlockPos pos = retry.getBlockPos();
                if (BuildPaliCoreFabricMod.setPlayerPos1(player.getUuidAsString(), new BlockPos3i(pos.getX(), pos.getY(), pos.getZ()))) {
                    CompassService.sendCompassMessage(player, "msg.pos1.set", "x", String.valueOf(pos.getX()), "y", String.valueOf(pos.getY()), "z", String.valueOf(pos.getZ()));
                    BuildPaliCoreFabricMod.sendSelectionInfoIfComplete(player);
                }
            } else {
                CompassService.sendCompassMessage(player, "msg.no.block");
            }
        }
    }

    // 플레이어가 바라보는 블록을 pos2로 설정
    public static void performHPos2(ServerPlayerEntity player) {
        double dist = 256.0;
        boolean includeFluids = false;
        try {
            BuildPaliConfig c = BuildPaliCoreFabricMod.getConfig();
            if (c != null) {
                dist = c.getRayTraceDistance();
                includeFluids = c.isIncludeFluids();
            }
        } catch (Throwable ignored) {}
        HitResult hit = player.raycast((float) dist, 0, includeFluids);
        if (hit instanceof BlockHitResult blockHit) {
            BlockPos pos = blockHit.getBlockPos();
            if (BuildPaliCoreFabricMod.setPlayerPos2(player.getUuidAsString(), new BlockPos3i(pos.getX(), pos.getY(), pos.getZ()))) {
                CompassService.sendCompassMessage(player, "msg.pos2.set", "x", String.valueOf(pos.getX()), "y", String.valueOf(pos.getY()), "z", String.valueOf(pos.getZ()));
                BuildPaliCoreFabricMod.sendSelectionInfoIfComplete(player);
            }
        } else {
            // If initial ray hit an entity or nothing, retry with block-only raycast to ignore entities
            BlockHitResult retry = raycastBlockOnly(player, dist, includeFluids);
            if (retry != null) {
                BlockPos pos = retry.getBlockPos();
                if (BuildPaliCoreFabricMod.setPlayerPos2(player.getUuidAsString(), new BlockPos3i(pos.getX(), pos.getY(), pos.getZ()))) {
                    CompassService.sendCompassMessage(player, "msg.pos2.set", "x", String.valueOf(pos.getX()), "y", String.valueOf(pos.getY()), "z", String.valueOf(pos.getZ()));
                    BuildPaliCoreFabricMod.sendSelectionInfoIfComplete(player);
                }
            } else {
                CompassService.sendCompassMessage(player, "msg.no.block");
            }
        }
    }
}
