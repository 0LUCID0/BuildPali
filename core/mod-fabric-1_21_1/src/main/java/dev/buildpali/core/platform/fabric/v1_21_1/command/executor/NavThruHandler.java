package dev.buildpali.core.platform.fabric.v1_21_1.command.executor;

import com.mojang.brigadier.context.CommandContext;
import dev.buildpali.core.platform.fabric.v1_21_1.BuildPaliCoreFabricMod;
import dev.buildpali.core.platform.fabric.v1_21_1.command.CommandServices;
import dev.buildpali.core.platform.fabric.v1_21_1.command.NavConfig;
import net.minecraft.server.command.ServerCommandSource;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.hit.HitResult.Type;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.Vec3d;
import net.minecraft.util.shape.VoxelShape;
import net.minecraft.world.RaycastContext;

import java.util.Arrays;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * 벽 관통(Thru) 광선 추적 및 안전 에어 포켓 탐색 전담 핸들러.
 */
public final class NavThruHandler {

    private static final Logger LOGGER = LoggerFactory.getLogger("buildpali-command");

    private NavThruHandler() {}

    public static int executeThru(CommandContext<ServerCommandSource> ctx, int[] coords) {
        try {
            ServerCommandSource src = ctx.getSource();
            ServerPlayerEntity player = src.getPlayerOrThrow();
            ServerWorld world = src.getWorld();

            BlockPos target;
            Vec3d eye = player.getEyePos();
            Vec3d look = player.getRotationVec(1.0F);

            Vec3d useDir;
            double horizMag = Math.abs(look.x) + Math.abs(look.z);
            if (horizMag < 1e-3) {
                Direction hf = player.getHorizontalFacing();
                useDir = new Vec3d(hf.getOffsetX(), 0.0, hf.getOffsetZ());
            } else {
                useDir = look;
            }

            double startDist;
            double step = NavSafetyHelper.getRayStep();
            boolean debug = NavSafetyHelper.getDebugEnabled();

            if (coords != null && coords.length >= 3) {
                target = new BlockPos(coords[0], coords[1], coords[2]);
                startDist = eye.distanceTo(new Vec3d(target.getX() + 0.5, target.getY() + 0.5, target.getZ() + 0.5));
            } else {
                Vec3d end = eye.add(look.multiply(NavConfig.getRaycastMax()));
                BlockHitResult hit = world.raycast(new RaycastContext(eye, end, RaycastContext.ShapeType.COLLIDER, RaycastContext.FluidHandling.NONE, player));
                if (hit == null || hit.getType() == Type.MISS) {
                    src.sendFeedback(() -> BuildPaliCoreFabricMod.msg("msg.no.block"), false);
                    return 0;
                }
                target = hit.getBlockPos();
                startDist = eye.distanceTo(hit.getPos());
            }

            if (debug) LOGGER.debug("[Nav] Thru start at dist=" + startDist + " target=" + target.toShortString() + " step=" + step);

            float pWidth = player.getWidth();
            float pHeight = player.getHeight();

            boolean async = "true".equalsIgnoreCase(System.getProperty("bp.nav.async"));
            double configuredMax = NavConfig.getThruMaxDist();
            if (async && configuredMax > 128) {
                final Vec3d fEye = eye;
                final Vec3d fLook = useDir;
                final double fStart = startDist;
                final double fStep = step;
                final ServerPlayerEntity fPlayer = player;
                final ServerWorld fWorld = world;
                final ServerCommandSource fSrc = src;
                CommandServices.getSharedScheduler().submit(() -> {
                    try {
                        final BlockPos safePos = findThruSafePosition(fWorld, fEye, fLook, fStart, fStep, debug, pWidth, pHeight);
                        src.getServer().execute(() -> {
                            if (safePos == null) {
                                fSrc.sendFeedback(() -> BuildPaliCoreFabricMod.msg("msg.nav.searching.none"), false);
                            } else {
                                fPlayer.teleport(fWorld, safePos.getX() + 0.5, safePos.getY(), safePos.getZ() + 0.5, fPlayer.getYaw(), fPlayer.getPitch());
                                fPlayer.setVelocity(0, 0, 0);
                                fPlayer.fallDistance = 0.0f;
                                BuildPaliCoreFabricMod.sendCompassMessage(fPlayer, "msg.compass.thru", "x", String.valueOf(safePos.getX()), "y", String.valueOf(safePos.getY()), "z", String.valueOf(safePos.getZ()));
                            }
                        });
                    } catch (Throwable t) {
                        src.getServer().execute(() -> fSrc.sendFeedback(() -> BuildPaliCoreFabricMod.msg("error.no_safe_spot"), false));
                    }
                });
                src.sendFeedback(() -> BuildPaliCoreFabricMod.msg("msg.nav.searching"), false);
                return 1;
            }

            BlockPos safe = findThruSafePosition(world, eye, useDir, startDist, step, debug, pWidth, pHeight);

            if (safe == null) {
                Direction side = player.getHorizontalFacing();
                BlockPos forward = target.offset(side, 1).up(1);
                safe = NavSafetyHelper.findSafeTeleportPositionForPlayer(world, forward, player, NavConfig.getMinSafeRadius());
                if (debug) LOGGER.debug("[Nav] thru fallback forward -> " + forward.toShortString());
            }
            if (safe == null) {
                Direction side = player.getHorizontalFacing();
                BlockPos fallback = target.offset(side, 2).up(1);
                safe = NavSafetyHelper.findSafeTeleportPositionForPlayer(world, fallback, player, NavConfig.getMinSafeRadius());
                if (debug) LOGGER.debug("[Nav] thru fallback forward2 -> " + fallback.toShortString());
            }

            if (safe == null) {
                src.sendFeedback(() -> BuildPaliCoreFabricMod.msg("error.no_safe_spot"), false);
                return 0;
            }

            player.teleport(world, (double) safe.getX() + 0.5, safe.getY(), (double) safe.getZ() + 0.5, player.getYaw(), player.getPitch());
            player.setVelocity(0, 0, 0);
            player.fallDistance = 0.0f;

            BuildPaliCoreFabricMod.sendCompassMessage(player, "msg.compass.thru", "x", String.valueOf(safe.getX()), "y", String.valueOf(safe.getY()), "z", String.valueOf(safe.getZ()));
            if (debug) {
                final int tsx = safe.getX();
                final int tsy = safe.getY();
                final int tsz = safe.getZ();
                src.sendFeedback(() -> BuildPaliCoreFabricMod.msg("msg.compass.debug", "action", "thru", "x", String.valueOf(tsx), "y", String.valueOf(tsy), "z", String.valueOf(tsz)), false);
                LOGGER.debug("[Nav] thru -> " + safe.toShortString());
            }
            return 1;
        } catch (Exception e) {
            try {
                ctx.getSource().sendError(BuildPaliCoreFabricMod.msg("msg.error", "message", e.getMessage()));
            } catch (Throwable ignored) {}
            return 0;
        }
    }

    public static void executeThruDirect(ServerPlayerEntity player, int x, int y, int z) {
        if (player == null) return;
        try {
            ServerWorld world = (ServerWorld) player.getWorld();
            Vec3d eye = player.getEyePos();
            Vec3d look = player.getRotationVec(1.0F);
            BlockPos target = new BlockPos(x, y, z);
            double startDist = eye.distanceTo(new Vec3d(target.getX() + 0.5, target.getY() + 0.5, target.getZ() + 0.5));
            double step = NavSafetyHelper.getRayStep();
            boolean debug = NavSafetyHelper.getDebugEnabled();
            float pWidth = player.getWidth();
            float pHeight = player.getHeight();

            BlockPos safe = findThruSafePosition(world, eye, look, startDist, step, debug, pWidth, pHeight);
            if (safe == null) {
                Direction side = player.getHorizontalFacing();
                BlockPos forward = target.offset(side, 1).up(1);
                safe = NavSafetyHelper.findSafeTeleportPositionForPlayer(world, forward, player, NavConfig.getMinSafeRadius());
                if (safe == null) {
                    BlockPos fallback = target.offset(side.getOpposite(), 2).up(1);
                    safe = NavSafetyHelper.findSafeTeleportPositionForPlayer(world, fallback, player, NavConfig.getMinSafeRadius());
                }
            }
            if (safe == null) {
                player.sendMessage(BuildPaliCoreFabricMod.msg("error.no_safe_spot"), false);
                return;
            }
            player.teleport(world, safe.getX() + 0.5, safe.getY(), safe.getZ() + 0.5, player.getYaw(), player.getPitch());
            player.setVelocity(0, 0, 0);
            player.fallDistance = 0.0f;
            BuildPaliCoreFabricMod.sendCompassMessage(player, "msg.compass.thru", "x", String.valueOf(safe.getX()), "y", String.valueOf(safe.getY()), "z", String.valueOf(safe.getZ()));
        } catch (Throwable ignored) {}
    }

    public static BlockPos findThruSafePosition(ServerWorld world, Vec3d eye, Vec3d dir, double startDist, double fineStep, boolean debug, float playerWidth, float playerHeight) {
        double maxDist = 256.0;
        try {
            maxDist = Math.max(16.0, Double.parseDouble(System.getProperty("bp.nav.maxdist", "256")));
        } catch (Exception ignored) {}
        double fine = Math.max(0.25, fineStep);
        double coarse = Math.max(fine * 4.0, 1.0);

        double dx = dir.x;
        double dy = dir.y;
        double dz = dir.z;

        BlockPos lastChecked = null;
        boolean wasInsideSolid = true;
        boolean benchmark = "true".equalsIgnoreCase(System.getProperty("bp.nav.benchmark"));
        long coarseChecked = 0;
        long fineChecked = 0;
        long tStart = 0;
        if (benchmark) tStart = System.nanoTime();

        BlockPos.Mutable mutPos = new BlockPos.Mutable();
        BlockPos.Mutable fineMutPos = new BlockPos.Mutable();
        int lastX = Integer.MIN_VALUE, lastY = Integer.MIN_VALUE, lastZ = Integer.MIN_VALUE;

        for (double d = startDist + coarse; d <= maxDist; d += coarse) {
            double px = eye.x + dx * d;
            double py = eye.y + dy * d;
            double pz = eye.z + dz * d;
            int bx = (int) Math.floor(px);
            int by = (int) Math.floor(py);
            int bz = (int) Math.floor(pz);
            if (bx == lastX && by == lastY && bz == lastZ) continue;
            lastX = bx; lastY = by; lastZ = bz;
            mutPos.set(bx, by, bz);

            boolean coarseSolid;
            try {
                coarseSolid = !world.isAir(mutPos) && world.getFluidState(mutPos).isEmpty();
            } catch (Throwable t) {
                coarseSolid = false;
            }

            if (debug) {
                LOGGER.trace("[Nav:coarse] d=" + d + " pos=" + mutPos.toShortString() + " coarseSolid=" + coarseSolid);
            }

            if (wasInsideSolid && !coarseSolid) {
                double refineStart = Math.max(startDist, d - coarse - 1.0);
                double refineEnd = Math.min(maxDist, d + coarse + 1.0);
                if (refineEnd - refineStart > 8.0) refineStart = refineEnd - 8.0;

                for (double fd = refineStart; fd <= refineEnd; fd += fine) {
                    double fx = eye.x + dx * fd;
                    double fy = eye.y + dy * fd;
                    double fz = eye.z + dz * fd;
                    int fbx = (int) Math.floor(fx);
                    int fby = (int) Math.floor(fy);
                    int fbz = (int) Math.floor(fz);
                    if (fbx == lastX && fby == lastY && fbz == lastZ) continue;
                    lastX = fbx; lastY = fby; lastZ = fbz;
                    fineMutPos.set(fbx, fby, fbz);
                    fineChecked++;

                    try {
                        VoxelShape shape = world.getBlockState(fineMutPos).getCollisionShape(world, fineMutPos);
                        boolean preciseSolid = shape != null && !shape.isEmpty();
                        if (debug) LOGGER.trace("[Nav:fine] fd=" + fd + " pos=" + fineMutPos.toShortString() + " preciseSolid=" + preciseSolid);

                        if (!preciseSolid) {
                            BlockPos candidate = tryFindSafeNearby(world, fineMutPos, playerWidth, playerHeight, debug, dir);
                            if (candidate != null) {
                                if (benchmark) {
                                    long tEnd = System.nanoTime();
                                    LOGGER.debug(String.format("[Nav:bench] coords=%s coarse=%d fine=%d time_ms=%.3f", candidate.toShortString(), coarseChecked, fineChecked, (tEnd - tStart) / 1e6));
                                }
                                return candidate;
                            }
                        }
                    } catch (Throwable ignored) {}
                }
            }

            wasInsideSolid = coarseSolid;
            coarseChecked++;
        }

        if (benchmark) {
            long tEnd = System.nanoTime();
            LOGGER.debug(String.format("[Nav:bench] none found coarse=%d fine=%d time_ms=%.3f", coarseChecked, fineChecked, (tEnd - tStart) / 1e6));
        }
        return null;
    }

    private static BlockPos tryFindSafeNearby(ServerWorld world, BlockPos center, float playerWidth, float playerHeight, boolean debug, Vec3d lookVec) {
        int[] ox = NavConfig.getNearbyHorizontalOffsets();
        int[] oz = new int[ox.length];
        for (int i = 0; i < ox.length; i++) oz[i] = 0;
        int[] oy = NavConfig.getNearbyVerticalOffsets();

        double lx = lookVec.x;
        double lz = lookVec.z;
        int n = ox.length;
        Integer[] order = new Integer[n];
        for (int i = 0; i < n; i++) order[i] = i;
        Arrays.sort(order, (a, b) -> {
            double da = ox[a] * lx + oz[a] * lz;
            double db = ox[b] * lx + oz[b] * lz;
            return Double.compare(db, da);
        });

        for (int yi : oy) {
            for (int idx = 0; idx < n; idx++) {
                int i = order[idx];
                BlockPos p = center.add(ox[i], yi, oz[i]);
                if (NavSafetyHelper.isSafeForPlayer(world, p, playerWidth, playerHeight)) {
                    if (debug) LOGGER.debug("[Nav:tryFind] found safe at " + p.toShortString());
                    return p;
                }
            }
        }

        int hr = NavConfig.getNearbyHorizontalRadius();
        int vrUp = NavConfig.getNearbyVerticalRadiusUp();
        int vrDown = NavConfig.getNearbyVerticalRadiusDown();
        for (int dx0 = -hr; dx0 <= hr; dx0++) {
            for (int dy = -vrDown; dy <= vrUp; dy++) {
                for (int dz0 = -hr; dz0 <= hr; dz0++) {
                    BlockPos p = center.add(dx0, dy, dz0);
                    if (NavSafetyHelper.isSafeForPlayer(world, p, playerWidth, playerHeight)) return p;
                }
            }
        }
        return null;
    }
}
