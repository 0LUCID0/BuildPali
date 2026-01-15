package dev.buildpali.core.platform.fabric.v1_21_1.command.executor;

import com.mojang.brigadier.context.CommandContext;
import dev.buildpali.core.platform.fabric.v1_21_1.command.CommandConstants;
import net.minecraft.server.command.ServerCommandSource;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.world.RaycastContext;
import net.minecraft.util.math.Direction;
import net.minecraft.util.shape.VoxelShape;
import net.minecraft.util.math.Box;
import dev.buildpali.core.platform.fabric.v1_21_1.BuildPaliCoreFabricMod;
import dev.buildpali.core.platform.fabric.v1_21_1.command.CommandServices;
import dev.buildpali.core.platform.fabric.v1_21_1.command.NavConfig;
import net.minecraft.block.Blocks;
import net.minecraft.util.shape.VoxelShapes;

import java.util.logging.Logger;

public final class NavCommandExecutor {
    private static final Logger LOGGER = Logger.getLogger(NavCommandExecutor.class.getName());
    private NavCommandExecutor() {}

    // Read step and debug options from system properties so they can be tuned without code changes
    private static double getRayStep() {
        String s = System.getProperty("bp.nav.step");
        if (s == null) return 0.5;
        try { return Double.parseDouble(s); } catch (Exception e) { return 0.5; }
    }
    private static boolean getDebugEnabled() {
        String s = System.getProperty("bp.nav.debug");
        return s != null && (s.equalsIgnoreCase("true") || s.equals("1"));
    }
    private static boolean getPreferDownEnabled() {
        String s = System.getProperty("bp.nav.preferDown");
        if (s == null) return true; // default: prefer downwards
        return s.equalsIgnoreCase("true") || s.equals("1");
    }

    public static int executeJumpto(CommandContext<ServerCommandSource> ctx, int[] coords) {
        try {
            ServerCommandSource src = ctx.getSource();
            ServerPlayerEntity player = src.getPlayerOrThrow();
            ServerWorld world = src.getWorld();

            BlockPos target;
            if (coords != null && coords.length >= 3) {
                target = new BlockPos(coords[0], coords[1], coords[2]);
            } else {
                // Raycast from player eye
                Vec3d eye = player.getEyePos();
                Vec3d look = player.getRotationVec(1.0F);
                Vec3d end = eye.add(look.multiply(NavConfig.getRaycastMax()));
                BlockHitResult hit = world.raycast(new RaycastContext(eye, end, RaycastContext.ShapeType.COLLIDER, RaycastContext.FluidHandling.NONE, player));
                if (hit == null || hit.getType() == net.minecraft.util.hit.HitResult.Type.MISS) {
                    src.sendFeedback(() -> BuildPaliCoreFabricMod.msg("msg.no.block"), false);
                    return 0;
                }
                target = hit.getBlockPos();
            }

            // Find safe teleport position near target using player's bounding box
            BlockPos safe = findSafeTeleportPositionForPlayer(world, target, player, NavConfig.getDefaultSafeRadius());
            if (safe == null) {
                src.sendFeedback(() -> BuildPaliCoreFabricMod.msg("error.no_safe_spot"), false);
                return 0;
            }

            // Teleport player using server-side teleport API (world-aware)
            player.teleport(world, (double) safe.getX() + 0.5, safe.getY(), (double) safe.getZ() + 0.5, player.getYaw(), player.getPitch());
            // Mitigate fall damage / motion
            player.setVelocity(0, 0, 0);
            player.fallDistance = 0.0f;

            // Use centralized send with cooldown to avoid duplicate messages
            BuildPaliCoreFabricMod.sendCompassMessage(player, "msg.compass.jumpto", "x", String.valueOf(safe.getX()), "y", String.valueOf(safe.getY()), "z", String.valueOf(safe.getZ()));
            if (getDebugEnabled()) {
                final int dsx = safe.getX(); final int dsy = safe.getY(); final int dsz = safe.getZ();
                src.sendFeedback(() -> BuildPaliCoreFabricMod.msg("msg.compass.debug", "action", "jumpto", "x", String.valueOf(dsx), "y", String.valueOf(dsy), "z", String.valueOf(dsz)), false);
                LOGGER.info("[Nav] jumpto -> " + safe.toShortString());
             }
             return 1;
         } catch (Exception e) {
            srcError(ctx, e);
            return 0;
         }
     }

     public static int executeThru(CommandContext<ServerCommandSource> ctx, int[] coords) {
        try {
            ServerCommandSource src = ctx.getSource();
            ServerPlayerEntity player = src.getPlayerOrThrow();
            ServerWorld world = src.getWorld();

            BlockPos target;
            Vec3d eye = player.getEyePos();
            Vec3d look = player.getRotationVec(1.0F);
            // If player is looking almost straight up/down, prefer horizontal facing as direction
            Vec3d useDir;
            double horizMag = Math.abs(look.x) + Math.abs(look.z);
            if (horizMag < 1e-3) {
                Direction hf = player.getHorizontalFacing();
                useDir = new Vec3d(hf.getOffsetX(), 0.0, hf.getOffsetZ());
            } else {
                useDir = look;
            }
            double startDist;
            double step = getRayStep();
            boolean debug = getDebugEnabled();

            if (coords != null && coords.length >= 3) {
                target = new BlockPos(coords[0], coords[1], coords[2]);
                // approximate start distance from player to the supplied coord
                startDist = eye.distanceTo(new Vec3d(target.getX() + 0.5, target.getY() + 0.5, target.getZ() + 0.5));
            } else {
                Vec3d end = eye.add(look.multiply(NavConfig.getRaycastMax()));
                BlockHitResult hit = world.raycast(new RaycastContext(eye, end, RaycastContext.ShapeType.COLLIDER, RaycastContext.FluidHandling.NONE, player));
                if (hit == null || hit.getType() == net.minecraft.util.hit.HitResult.Type.MISS) {
                    src.sendFeedback(() -> BuildPaliCoreFabricMod.msg("msg.no.block"), false);
                    return 0;
                }
                target = hit.getBlockPos();
                startDist = eye.distanceTo(hit.getPos());
            }

            if (debug) LOGGER.info("[Nav] Thru start at dist=" + startDist + " target=" + target.toShortString() + " step=" + step);

            // First try: follow the ray from the hit point and find the first safe air pocket after leaving the solid region
            float pWidth = player.getWidth();
            float pHeight = player.getHeight();

            // Async option: if enabled and maxDist large, run search off-thread
            boolean async = "true".equalsIgnoreCase(System.getProperty("bp.nav.async"));
            double configuredMax = NavConfig.getThruMaxDist();
            if (async && configuredMax > 128) {
                 // schedule background search
                final Vec3d fEye = eye; final Vec3d fLook = useDir; final double fStart = startDist; final double fStep = step;
                 final ServerPlayerEntity fPlayer = player; final ServerWorld fWorld = world; final ServerCommandSource fSrc = src;
                 CommandServices.getSharedScheduler().submit(() -> {
                     try {
                         final BlockPos safePos = findThruSafePosition(fWorld, fEye, fLook, fStart, fStep, debug, pWidth, pHeight);
                          src.getServer().execute(() -> {
                             if (safePos == null) {
                                 fSrc.sendFeedback(() -> BuildPaliCoreFabricMod.msg("msg.nav.searching.none"), false);
                             } else {
                                 fPlayer.teleport(fWorld, safePos.getX() + 0.5, safePos.getY(), safePos.getZ() + 0.5, fPlayer.getYaw(), fPlayer.getPitch());
                                 fPlayer.setVelocity(0,0,0); fPlayer.fallDistance = 0.0f;
                                 BuildPaliCoreFabricMod.sendCompassMessage(fPlayer, "msg.compass.thru", "x", String.valueOf(safePos.getX()), "y", String.valueOf(safePos.getY()), "z", String.valueOf(safePos.getZ()));
                             }
                          });
                      } catch (Throwable t) {
                          src.getServer().execute(() -> fSrc.sendFeedback(() -> BuildPaliCoreFabricMod.msg("error.no_safe_spot"), false));
                      }
                  });
                 // Inform player that search is running
                 src.sendFeedback(() -> BuildPaliCoreFabricMod.msg("msg.nav.searching"), false);
                 return 1;
             }

            BlockPos safe = findThruSafePosition(world, eye, useDir, startDist, step, debug, pWidth, pHeight);

            // Fallbacks if ray-based search didn't find a spot
            if (safe == null) {
                // Try opposite side relative to player's horizontal facing (simple heuristic)
                Direction side = player.getHorizontalFacing();
                BlockPos forward = target.offset(side, 1).up(1);
                safe = findSafeTeleportPositionForPlayer(world, forward, player, NavConfig.getMinSafeRadius());
                if (debug) LOGGER.info("[Nav] thru fallback forward -> " + forward.toShortString());
            }
            if (safe == null) {
                // fallback: step 2 blocks opposite
                Direction side = player.getHorizontalFacing();
                BlockPos fallback = target.offset(side, 2).up(1);
                safe = findSafeTeleportPositionForPlayer(world, fallback, player, NavConfig.getMinSafeRadius());
                if (debug) LOGGER.info("[Nav] thru fallback forward2 -> " + fallback.toShortString());
            }

             if (safe == null) {
                 src.sendFeedback(() -> BuildPaliCoreFabricMod.msg("error.no_safe_spot"), false);
                 return 0;
             }

             player.teleport(world, (double) safe.getX() + 0.5, safe.getY(), (double) safe.getZ() + 0.5, player.getYaw(), player.getPitch());
             // Mitigate fall damage / motion
             player.setVelocity(0, 0, 0);
             player.fallDistance = 0.0f;

             // Use centralized send with cooldown to avoid duplicate messages
             BuildPaliCoreFabricMod.sendCompassMessage(player, "msg.compass.thru", "x", String.valueOf(safe.getX()), "y", String.valueOf(safe.getY()), "z", String.valueOf(safe.getZ()));
             if (debug) {
                 final int tsx = safe.getX(); final int tsy = safe.getY(); final int tsz = safe.getZ();
                 src.sendFeedback(() -> BuildPaliCoreFabricMod.msg("msg.compass.debug", "action", "thru", "x", String.valueOf(tsx), "y", String.valueOf(tsy), "z", String.valueOf(tsz)), false);
                 LOGGER.info("[Nav] thru -> " + safe.toShortString());
             }
             return 1;
         } catch (Exception e) {
            srcError(ctx, e);
            return 0;
         }
     }

     public static int executeAscend(CommandContext<ServerCommandSource> ctx, int levels) {
         try {
             ServerCommandSource src = ctx.getSource();
             ServerPlayerEntity player = src.getPlayerOrThrow();
             ServerWorld world = src.getWorld();

             // Find the n'th floor above the player (a solid block that has two air blocks above it)
             BlockPos start = player.getBlockPos();
             BlockPos foot = findNthFloorAbove(world, start, Math.max(1, levels), player);
             if (foot == null) {
                src.sendFeedback(() -> BuildPaliCoreFabricMod.msg("error.no_safe_spot"), false);
                return 0;
             }
             // foot is the block position the player should stand on
             player.teleport(world, (double) foot.getX() + 0.5, foot.getY(), (double) foot.getZ() + 0.5, player.getYaw(), player.getPitch());
             player.setVelocity(0,0,0); player.fallDistance = 0.0f;
             src.sendFeedback(() -> BuildPaliCoreFabricMod.msg("msg.nav.ascend", "levels", String.valueOf(levels)), false);
             return 1;
         } catch (Exception e) {
             srcError(ctx, e);
             return 0;
         }
     }

     public static int executeDescend(CommandContext<ServerCommandSource> ctx, int levels) {
         try {
             ServerCommandSource src = ctx.getSource();
             ServerPlayerEntity player = src.getPlayerOrThrow();
             ServerWorld world = src.getWorld();

             // Find the n'th floor below the player (a solid block that has two air blocks above it)
             BlockPos start = player.getBlockPos();
             BlockPos foot = findNthFloorBelow(world, start, Math.max(1, levels), player);
             if (foot == null) {
                src.sendFeedback(() -> BuildPaliCoreFabricMod.msg("error.no_safe_spot"), false);
                return 0;
             }
             player.teleport(world, (double) foot.getX() + 0.5, foot.getY(), (double) foot.getZ() + 0.5, player.getYaw(), player.getPitch());
             player.setVelocity(0,0,0); player.fallDistance = 0.0f;
             src.sendFeedback(() -> BuildPaliCoreFabricMod.msg("msg.nav.descend", "levels", String.valueOf(levels)), false);
             return 1;
         } catch (Exception e) {
            srcError(ctx, e);
            return 0;
         }
     }

     public static int executeUp(CommandContext<ServerCommandSource> ctx, int distance) {
         try {
             ServerCommandSource src = ctx.getSource();
             ServerPlayerEntity player = src.getPlayerOrThrow();
             ServerWorld world = src.getWorld();

             // Move up by exact distance. If no block beneath destination, place glass block to stand on.
             BlockPos pos = player.getBlockPos();
             BlockPos dest = pos.up(distance);
             // Determine foot position (one block below player's feet)
             BlockPos blockBelow = dest.down();
             try {
                 if (world.isAir(blockBelow) || !world.getFluidState(blockBelow).isEmpty()) {
                     // Place glass to keep player safe (use glass block)
                     world.setBlockState(blockBelow, Blocks.GLASS.getDefaultState());
                 }
             } catch (Throwable ignored) {}
             // Teleport player to the destination (standing on the blockBelow)
             player.teleport(world, (double) dest.getX() + 0.5, dest.getY(), (double) dest.getZ() + 0.5, player.getYaw(), player.getPitch());
             player.setVelocity(0,0,0); player.fallDistance = 0.0f;
             src.sendFeedback(() -> BuildPaliCoreFabricMod.msg("msg.nav.up", "distance", String.valueOf(distance)), false);
             return 1;
         } catch (Exception e) {
            srcError(ctx, e);
            return 0;
         }
     }

     // Player-aware safe position finder: checks bounding-box emptiness using the player's width/height.
     private static BlockPos findSafeTeleportPositionForPlayer(ServerWorld world, BlockPos base, ServerPlayerEntity player, int maxRadius) {
        // Search vertically around 'base' trying nearest candidates first (distance-wise).
        // maxRadius is used as an upper bound for both up and down search magnitude.
        int top = Math.min(world.getTopY() - 1, base.getY() + Math.max(NavConfig.getMinSafeRadius(), maxRadius));
        int bottom = Math.max(world.getBottomY(), base.getY() - Math.max(NavConfig.getMinSafeRadius(), maxRadius));
        int maxDistUp = top - base.getY();
        int maxDistDown = base.getY() - bottom;
        int maxDist = Math.max(maxDistUp, maxDistDown);

        double halfWidthInit = player.getWidth() / 2.0;
        double heightInit = player.getHeight();

        boolean preferDown = getPreferDownEnabled();

        for (int d = 0; d <= maxDist; d++) {
            // d==0: test base level once
            if (d == 0) {
                BlockPos foot = new BlockPos(base.getX(), base.getY(), base.getZ());
                if (isValidFootCandidate(world, foot, player, halfWidthInit, heightInit)) return foot;
                continue;
            }

            if (preferDown) {
                // try downwards first
                int yDown = base.getY() - d;
                if (yDown >= bottom) {
                    BlockPos foot = new BlockPos(base.getX(), yDown, base.getZ());
                    if (isValidFootCandidate(world, foot, player, halfWidthInit, heightInit)) return foot;
                }
                int yUp = base.getY() + d;
                if (yUp <= top) {
                    BlockPos foot = new BlockPos(base.getX(), yUp, base.getZ());
                    if (isValidFootCandidate(world, foot, player, halfWidthInit, heightInit)) return foot;
                }
            } else {
                // try upwards first
                int yUp = base.getY() + d;
                if (yUp <= top) {
                    BlockPos foot = new BlockPos(base.getX(), yUp, base.getZ());
                    if (isValidFootCandidate(world, foot, player, halfWidthInit, heightInit)) return foot;
                }
                int yDown = base.getY() - d;
                if (yDown >= bottom) {
                    BlockPos foot = new BlockPos(base.getX(), yDown, base.getZ());
                    if (isValidFootCandidate(world, foot, player, halfWidthInit, heightInit)) return foot;
                }
            }
        }
        return null;
    }

    // Small helper used by vertical search to validate a foot candidate
    private static boolean isValidFootCandidate(ServerWorld world, BlockPos foot, ServerPlayerEntity player, double halfWidth, double height) {
        // below must be a full solid block layer
        if (!isFullBlock(world, foot.down())) return false;
        // head blocks need to be empty (no collision)
        try {
            VoxelShape sFoot = world.getBlockState(foot).getCollisionShape(world, foot);
            VoxelShape sHead = world.getBlockState(foot.up()).getCollisionShape(world, foot.up());
            if (sFoot != null && !sFoot.isEmpty()) return false;
            if (sHead != null && !sHead.isEmpty()) return false;
        } catch (Throwable ignored) { return false; }
        // bounding-box check via isSpaceEmpty
        double cx = foot.getX() + 0.5;
        double cz = foot.getZ() + 0.5;
        Box candidate = new Box(cx - halfWidth, foot.getY(), cz - halfWidth, cx + halfWidth, foot.getY() + height, cz + halfWidth);
        try {
            if (!world.isSpaceEmpty(player, candidate)) return false;
        } catch (Throwable ignored) {
            // fallback
            if (!isSafeForPlayer(world, foot, player)) return false;
        }
        // no fluids at foot or head
        if (!world.getFluidState(foot).isEmpty() || !world.getFluidState(foot.up()).isEmpty()) return false;
        return true;
    }

    // Find n'th floor above/below (player-aware)
    private static BlockPos findNthFloorAbove(ServerWorld world, BlockPos start, int n, ServerPlayerEntity player) {
         int found = 0;
         BlockPos lastRejected = null;
         String lastReason = null;
         int top = Math.min(world.getTopY() - 2, start.getY() + NavConfig.getVerticalSearchDistance());
         for (int y = start.getY() + 1; y <= top; y++) {
             BlockPos b = new BlockPos(start.getX(), y, start.getZ());
             try {
                 // Require a full solid block layer at b and two empty blocks above (no collision)
                 if (isFullBlock(world, b) && isCollisionEmpty(world, b.up()) && isCollisionEmpty(world, b.up(2))) {
                     BlockPos candidateFoot = b.up();
                     boolean ok = isSafeForPlayer(world, candidateFoot, player);
                     if (ok) {
                         found++;
                         if (found >= n) return candidateFoot;
                     } else if (getDebugEnabled()) {
                         String reason = checkSafeReason(world, candidateFoot, player);
                         LOGGER.fine(String.format("[Nav:debug] floorAbove candidate %s rejected: %s; block=%s", candidateFoot.toShortString(), reason, world.getBlockState(b).toString()));
                        lastRejected = candidateFoot;
                        lastReason = reason;
                     }
                 }
              } catch (Throwable ignored) {}
         }
         if (lastRejected != null && lastReason != null) {
            LOGGER.info(String.format("[Nav:diagnose] findNthFloorAbove none found; last rejected=%s reason=%s", lastRejected.toShortString(), lastReason));
         }
         return null;
     }

    private static BlockPos findNthFloorBelow(ServerWorld world, BlockPos start, int n, ServerPlayerEntity player) {
         int found = 0;
         BlockPos lastRejected = null;
         String lastReason = null;
         // support negative world bottoms: clamp to world.getBottomY()
         int bottom = Math.max(world.getBottomY(), start.getY() - NavConfig.getVerticalSearchDistance());
         for (int y = start.getY() - 1; y >= bottom; y--) {
             BlockPos b = new BlockPos(start.getX(), y, start.getZ());
             try {
                 // Require a full solid block layer at b and two empty blocks above (no collision)
                 if (isFullBlock(world, b) && isCollisionEmpty(world, b.up()) && isCollisionEmpty(world, b.up(2))) {
                     BlockPos candidateFoot = b.up();
                     boolean ok = isSafeForPlayer(world, candidateFoot, player);
                     if (ok) {
                         found++;
                         if (found >= n) return candidateFoot;
                     } else if (getDebugEnabled()) {
                         String reason = checkSafeReason(world, candidateFoot, player);
                         LOGGER.fine(String.format("[Nav:debug] floorBelow candidate %s rejected: %s; block=%s", candidateFoot.toShortString(), reason, world.getBlockState(b).toString()));
                        lastRejected = candidateFoot;
                        lastReason = reason;
                     }
                 }
              } catch (Throwable ignored) {}
         }
         if (lastRejected != null && lastReason != null) {
            LOGGER.info(String.format("[Nav:diagnose] findNthFloorBelow none found; last rejected=%s reason=%s", lastRejected.toShortString(), lastReason));
         }
         return null;
     }

    // Player-aware safety using world.isSpaceEmpty
    private static boolean isSafeForPlayer(ServerWorld world, BlockPos foot, ServerPlayerEntity player) {
        double halfWidth = player.getWidth() / 2.0;
        double height = player.getHeight();
        double cx = foot.getX() + 0.5;
        double cz = foot.getZ() + 0.5;
        Box candidate = new Box(cx - halfWidth, foot.getY(), cz - halfWidth, cx + halfWidth, foot.getY() + height, cz + halfWidth);
        try {
            if (!world.isSpaceEmpty(player, candidate)) return false;
        } catch (Throwable ignored) {
            // fallback: ensure foot and head collision shapes are empty
            try {
                VoxelShape sFoot = world.getBlockState(foot).getCollisionShape(world, foot);
                VoxelShape sHead = world.getBlockState(foot.up()).getCollisionShape(world, foot.up());
                if (sFoot != null && !sFoot.isEmpty()) return false;
                if (sHead != null && !sHead.isEmpty()) return false;
            } catch (Throwable t) { return false; }
        }
        // require block below to be a full solid block layer
        if (!isFullBlock(world, foot.down())) return false;
        if (!world.getFluidState(foot).isEmpty() || !world.getFluidState(foot.up()).isEmpty()) return false;
        return true;
    }

    // Returns true when the block at pos is a full solid cube (full block layer)
    private static boolean isFullBlock(ServerWorld world, BlockPos pos) {
        try {
            if (world.isAir(pos)) return false;
            VoxelShape shape = world.getBlockState(pos).getCollisionShape(world, pos);
            if (shape == null) return false;
            if (shape.equals(VoxelShapes.fullCube())) return true;
            // Fallback: compute aggregate bounds of all boxes and accept if they cover the unit cube
            double minX = Double.POSITIVE_INFINITY, minY = Double.POSITIVE_INFINITY, minZ = Double.POSITIVE_INFINITY;
            double maxX = Double.NEGATIVE_INFINITY, maxY = Double.NEGATIVE_INFINITY, maxZ = Double.NEGATIVE_INFINITY;
            try {
                for (Box box : shape.getBoundingBoxes()) {
                    minX = Math.min(minX, box.minX);
                    minY = Math.min(minY, box.minY);
                    minZ = Math.min(minZ, box.minZ);
                    maxX = Math.max(maxX, box.maxX);
                    maxY = Math.max(maxY, box.maxY);
                    maxZ = Math.max(maxZ, box.maxZ);
                }
            } catch (Throwable ignored) {
                return false;
            }
            final double EPS = 1e-6;
            if (minX <= 0.0 + EPS && minY <= 0.0 + EPS && minZ <= 0.0 + EPS &&
                maxX >= 1.0 - EPS && maxY >= 1.0 - EPS && maxZ >= 1.0 - EPS) {
                return true;
            }
            return false;
        } catch (Throwable t) {
            return false;
        }
     }

    // Find the foot position directly under the first ceiling above 'start' (player-aware overload)
    public static BlockPos findClosestCeilingFoot(ServerWorld world, BlockPos start, int clearance, ServerPlayerEntity player) {
         int top = Math.min(world.getTopY() - 1, start.getY() + NavConfig.getVerticalSearchDistance());
          // use player's height to calculate required clearance under ceiling
          double playerHeight = player != null ? player.getHeight() : 1.8;
          // start searching from just above player's eye height to avoid finding the block they're inside
          int searchStartY = (int) Math.floor((player != null ? player.getEyeY() : (start.getY() + 1)));
          int playerFootY = start.getY();
         BlockPos lastRejected = null;
         String lastReason = null;
          for (int y = Math.max(start.getY() + 1, searchStartY); y <= top; y++) {
              BlockPos ceiling = new BlockPos(start.getX(), y, start.getZ());
              try {
                 // Only consider real full-block ceilings (complete block layer)
                 if (isFullBlock(world, ceiling)) {
                      // Use block bottom (y) as ceiling reference: require footY + playerHeight + clearance <= y
                      int maxFootY = (int) Math.floor(y - clearance - playerHeight);
                      // respect world bottom instead of assuming 0
                      if (maxFootY < world.getBottomY()) continue;
                     {
                         // Prefer not to move the player downward: try to find a foot >= current footY first (small window)
                         int preferMin = Math.max(Math.max(playerFootY, maxFootY - 1), world.getBottomY());
                         int preferMax = maxFootY;
                         for (int fy = preferMax; fy >= preferMin; fy--) {
                             BlockPos foot = new BlockPos(start.getX(), fy, start.getZ());
                             // ensure head-space is collision-empty (use helper)
                             if (!isCollisionEmpty(world, foot) || !isCollisionEmpty(world, foot.up())) {
                                 if (getDebugEnabled()) LOGGER.fine(String.format("[Nav:debug] ceil candidate %s rejected early: head/foot collision", foot.toShortString()));
                                 continue;
                             }
                             if (isSafeForPlayer(world, foot, player)) {
                                 if (getDebugEnabled()) LOGGER.fine("[Nav:ceil] ceiling=" + ceiling.toShortString() + " chosen foot=" + foot.toShortString());
                                 return foot;
                             } else if (getDebugEnabled()) {
                                String reason = checkSafeReason(world, foot, player);
                                LOGGER.fine(String.format("[Nav:debug] ceil candidate %s rejected: %s; ceilingBlock=%s", foot.toShortString(), reason, world.getBlockState(ceiling).toString()));
                                lastRejected = foot;
                                lastReason = reason;
                             } else {
                                // store last rejection even when debug disabled
                                lastRejected = foot;
                                lastReason = checkSafeReason(world, foot, player);
                             }
                         }

                         // If none found above or equal to player's current foot, allow a small downward placement window
                         int minFootY = Math.max(world.getBottomY(), maxFootY - NavConfig.getVerticalDownWindow());
                          for (int fy = Math.min(preferMin - 1, maxFootY - 2); fy >= minFootY; fy--) {
                             BlockPos foot = new BlockPos(start.getX(), fy, start.getZ());
                              if (isSafeForPlayer(world, foot, player)) {
                                  if (getDebugEnabled()) LOGGER.fine("[Nav:ceil] ceiling=" + ceiling.toShortString() + " downward foot=" + foot.toShortString());
                                  return foot;
                              } else if (getDebugEnabled()) {
                                 String reason = checkSafeReason(world, foot, player);
                                 LOGGER.fine(String.format("[Nav:debug] ceil downward candidate %s rejected: %s; ceilingBlock=%s", foot.toShortString(), reason, world.getBlockState(ceiling).toString()));
                                 lastRejected = foot;
                                 lastReason = reason;
                              } else {
                                 // store last rejection even when debug disabled
                                 lastRejected = foot;
                                 lastReason = checkSafeReason(world, foot, player);
                              }
                         }
                     }
                 }
              } catch (Throwable ignored) {}
          }
         if (lastRejected != null && lastReason != null) LOGGER.info(String.format("[Nav:diagnose] findClosestCeilingFoot none found; lastRejected=%s reason=%s", lastRejected.toShortString(), lastReason));
          return null;
      }

    // Compatibility overload: check safety using width/height values (used by tryFindSafeNearby)
    private static boolean isSafeForPlayer(ServerWorld world, BlockPos foot, float playerWidth, float playerHeight) {
        // require foot and head to be air, block below solid-ish, and no fluids
        try {
            if (!world.isAir(foot)) return false;
            if (!world.isAir(foot.up())) return false;
            if (world.isAir(foot.down())) return false;
            if (!world.getFluidState(foot).isEmpty() || !world.getFluidState(foot.up()).isEmpty()) return false;
            // additionally, check collision shapes for head space
            try {
                VoxelShape headShape = world.getBlockState(foot.up()).getCollisionShape(world, foot.up());
                if (headShape != null && !headShape.isEmpty()) return false;
            } catch (Throwable ignored) {}
            return true;
        } catch (Throwable t) {
            return false;
        }
    }

    private static void srcError(CommandContext<ServerCommandSource> ctx, Exception e) {
        try {
            ctx.getSource().sendError(BuildPaliCoreFabricMod.msg("msg.error", "message", e.getMessage()));
        } catch (Throwable ignored) {}
    }

    // Direct calls used by wand packet handlers (server-side) to perform jumpto/thru without a command context
    public static void executeJumptoDirect(ServerPlayerEntity player, int x, int y, int z) {
        if (player == null) return;
        try {
            ServerWorld world = (ServerWorld) player.getWorld();
            BlockPos target = new BlockPos(x, y, z);
            BlockPos safe = findSafeTeleportPositionForPlayer(world, target, player, NavConfig.getDefaultSafeRadius());
            if (safe == null) {
                player.sendMessage(BuildPaliCoreFabricMod.msg("error.no_safe_spot"), false);
                return;
            }
            player.teleport(world, safe.getX() + 0.5, safe.getY(), safe.getZ() + 0.5, player.getYaw(), player.getPitch());
            player.setVelocity(0,0,0); player.fallDistance = 0.0f;
            BuildPaliCoreFabricMod.sendCompassMessage(player, "msg.compass.jumpto", "x", String.valueOf(safe.getX()), "y", String.valueOf(safe.getY()), "z", String.valueOf(safe.getZ()));
        } catch (Throwable t) {
            // ignore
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
            double step = getRayStep();
            boolean debug = getDebugEnabled();
            float pWidth = player.getWidth();
            float pHeight = player.getHeight();

            BlockPos safe = findThruSafePosition(world, eye, look, startDist, step, debug, pWidth, pHeight);
            if (safe == null) {
                // fallback heuristics
                Direction side = player.getHorizontalFacing();
                BlockPos forward = target.offset(side, 1).up(1);
                safe = findSafeTeleportPositionForPlayer(world, forward, player, NavConfig.getMinSafeRadius());
                if (safe == null) {
                    BlockPos fallback = target.offset(side.getOpposite(), 2).up(1);
                    safe = findSafeTeleportPositionForPlayer(world, fallback, player, NavConfig.getMinSafeRadius());
                }
            }
            if (safe == null) {
                player.sendMessage(BuildPaliCoreFabricMod.msg("error.no_safe_spot"), false);
                return;
            }
            player.teleport(world, safe.getX() + 0.5, safe.getY(), safe.getZ() + 0.5, player.getYaw(), player.getPitch());
            player.setVelocity(0,0,0); player.fallDistance = 0.0f;
            BuildPaliCoreFabricMod.sendCompassMessage(player, "msg.compass.thru", "x", String.valueOf(safe.getX()), "y", String.valueOf(safe.getY()), "z", String.valueOf(safe.getZ()));
        } catch (Throwable t) {
            // ignore
        }
    }

    // Raytrace-based search: two-phase scan (coarse then fine) for better performance and accuracy
    private static BlockPos findThruSafePosition(ServerWorld world, Vec3d eye, Vec3d dir, double startDist, double fineStep, boolean debug, float playerWidth, float playerHeight) {
        // Configurable parameters via system properties
        double maxDist = 256.0;
        try { maxDist = Math.max(16.0, Double.parseDouble(System.getProperty("bp.nav.maxdist", "256"))); } catch (Exception ignored) {}
        double fine = Math.max(0.25, fineStep);
        double coarse = Math.max(fine * 4.0, 1.0); // coarse step larger for speed

        // Precompute direction components to avoid Vec3d allocations in the hot loop
        double dx = dir.x; double dy = dir.y; double dz = dir.z;

        BlockPos lastChecked = null;
        boolean wasInsideSolid = true; // we assume starting near/inside solid region
        boolean benchmark = "true".equalsIgnoreCase(System.getProperty("bp.nav.benchmark"));
        long coarseChecked = 0; long fineChecked = 0; long tStart = 0;
        if (benchmark) tStart = System.nanoTime();

        // Phase 1: coarse scan to quickly find a boundary region (solid -> non-solid)
        for (double d = startDist + coarse; d <= maxDist; d += coarse) {
            double px = eye.x + dx * d;
            double py = eye.y + dy * d;
            double pz = eye.z + dz * d;
            BlockPos pos = new BlockPos((int) Math.floor(px), (int) Math.floor(py), (int) Math.floor(pz));
            if (pos.equals(lastChecked)) continue;
            lastChecked = pos;

            // Fast solidity heuristic: treat non-air non-fluid blocks as 'coarsely solid'
            boolean coarseSolid;
            try {
                coarseSolid = !world.isAir(pos) && world.getFluidState(pos).isEmpty();
            } catch (Throwable t) { coarseSolid = false; }

            if (debug) {
                // low-volume logging
                LOGGER.finer("[Nav:coarse] d=" + d + " pos=" + pos.toShortString() + " coarseSolid=" + coarseSolid);
            }

            if (wasInsideSolid && !coarseSolid) {
                // possible exit zone: refine around this distance
                double refineStart = Math.max(startDist, d - coarse - 1.0);
                double refineEnd = Math.min(maxDist, d + coarse + 1.0);
                // limit refine window size
                if (refineEnd - refineStart > 8.0) refineStart = refineEnd - 8.0;

                // Phase 2: fine-grained scan with collision-shape checks
                for (double fd = refineStart; fd <= refineEnd; fd += fine) {
                    double fx = eye.x + dx * fd;
                    double fy = eye.y + dy * fd;
                    double fz = eye.z + dz * fd;
                    BlockPos fpos = new BlockPos((int) Math.floor(fx), (int) Math.floor(fy), (int) Math.floor(fz));
                    if (fpos.equals(lastChecked)) continue;
                    lastChecked = fpos;
                    fineChecked++;

                    // Check precise collision shape to detect exit from solid volume
                    try {
                        VoxelShape shape = world.getBlockState(fpos).getCollisionShape(world, fpos);
                        boolean preciseSolid = shape != null && !shape.isEmpty();
                        if (debug) LOGGER.finer("[Nav:fine] fd=" + fd + " pos=" + fpos.toShortString() + " preciseSolid=" + preciseSolid);

                        if (!preciseSolid) {
                            // Found non-solid — attempt candidate and BFS neighbors for safe landing spots
                            BlockPos candidate = tryFindSafeNearby(world, fpos, playerWidth, playerHeight, debug, dir);
                             if (candidate != null) {
                                 if (benchmark) {
                                     long tEnd = System.nanoTime();
                                     LOGGER.info(String.format("[Nav:bench] coords=%s coarse=%d fine=%d time_ms=%.3f", candidate.toShortString(), coarseChecked, fineChecked, (tEnd - tStart)/1e6));
                                 }
                                 return candidate;
                             }
                        }
                    } catch (Throwable t) {
                        // ignore and continue
                    }
                }
                 // if fine scan didn't find safe spot, continue coarse scanning after this region
            }

            wasInsideSolid = coarseSolid;
            coarseChecked++;
        }

        if (benchmark) {
            long tEnd = System.nanoTime();
            LOGGER.info(String.format("[Nav:bench] none found coarse=%d fine=%d time_ms=%.3f", coarseChecked, fineChecked, (tEnd - tStart)/1e6));
        }
        return null;
    }

    // Try to find safe spot near a non-solid block using a small BFS (radius up to 2) checking player bounding box requirements
    private static BlockPos tryFindSafeNearby(ServerWorld world, BlockPos center, float playerWidth, float playerHeight, boolean debug, Vec3d lookVec) {
        // Candidate offsets ordered to prefer forward/near positions
        int[] ox = NavConfig.getNearbyHorizontalOffsets();
        int[] oz = new int[ox.length];
        for (int i = 0; i < ox.length; i++) oz[i] = 0; // will combine with order using look projection
        // heights to try (foot Y offsets) - prefer same, then down, then up, then further down/up
        int[] oy = NavConfig.getNearbyVerticalOffsets();

         // prioritize offsets by dot product with look vector
         double lx = lookVec.x; double lz = lookVec.z;
         int n = ox.length;
         Integer[] order = new Integer[n]; for (int i = 0; i < n; i++) order[i] = i;
         java.util.Arrays.sort(order, (a,b) -> {
             double da = ox[a]*lx + oz[a]*lz; double db = ox[b]*lx + oz[b]*lz;
             return Double.compare(db, da); // descending
         });
         for (int yi : oy) {
             for (int idx = 0; idx < n; idx++) {
                 int i = order[idx];
                 BlockPos p = center.add(ox[i], yi, oz[i]);
                 if (isSafeForPlayer(world, p, playerWidth, playerHeight)) {
                     if (debug) LOGGER.fine("[Nav:tryFind] found safe at " + p.toShortString());
                     return p;
                 }
             }
         }
          // last resort: small 3x3x3 scan
         int hr = NavConfig.getNearbyHorizontalRadius();
         int vrUp = NavConfig.getNearbyVerticalRadiusUp();
         int vrDown = NavConfig.getNearbyVerticalRadiusDown();
         for (int dx0 = -hr; dx0 <= hr; dx0++) for (int dy = -vrDown; dy <= vrUp; dy++) for (int dz0 = -hr; dz0 <= hr; dz0++) {
             BlockPos p = center.add(dx0, dy, dz0);
             if (isSafeForPlayer(world, p, playerWidth, playerHeight)) return p;
         }
         return null;
     }

    // Public wrappers matching NavCommands signatures (resolve NavCommands -> executor calls)// javajava
    public static int executeCeil(CommandContext<ServerCommandSource> ctx, int clearance) {
        try {
            ServerCommandSource src = ctx.getSource();
            ServerPlayerEntity player = src.getPlayerOrThrow();
            ServerWorld world = src.getWorld();
            BlockPos start = player.getBlockPos();
            int clr = Math.max(0, clearance);

            // 1) 천장(첫 번째 full block) 찾기
            int top = Math.min(world.getTopY() - 1, start.getY() + NavConfig.getVerticalSearchDistance());
            BlockPos ceiling = null;
            for (int y = start.getY() + 1; y <= top; y++) {
                BlockPos p = new BlockPos(start.getX(), y, start.getZ());
                try {
                    if (isFullBlock(world, p)) { ceiling = p; break; }
                } catch (Throwable ignored) {}
            }

            if (ceiling == null) {
                src.sendFeedback(() -> BuildPaliCoreFabricMod.msg("error.no_safe_spot"), false);
                return 0;
            }

            // 2) 천장에서 아래로 2칸, 그리고 clearance만큼 더 내린 위치가 발 위치
            int footY = ceiling.getY() - 2 - clr;
            // respect world bottom (minecraft supports negative Y)
            int minY = world.getBottomY();
            if (footY < minY) footY = minY;
            BlockPos foot = new BlockPos(start.getX(), footY, start.getZ());

            // 3) 발밑 검사: 비고체면 유리 설치
            BlockPos blockBelow = foot.down();
            try {
                if (!isFullBlock(world, blockBelow)) {
                    world.setBlockState(blockBelow, Blocks.GLASS.getDefaultState());
                }
            } catch (Throwable ignored) {}

            // 4) 텔레포트 및 안전화
            player.teleport(world, (double) foot.getX() + 0.5, foot.getY(), (double) foot.getZ() + 0.5, player.getYaw(), player.getPitch());
            player.setVelocity(0, 0, 0);
            player.fallDistance = 0.0f;
            src.sendFeedback(() -> BuildPaliCoreFabricMod.msg("msg.nav.ceil", "clearance", String.valueOf(clearance)), false);
            if (getDebugEnabled()) LOGGER.info("[Nav] ceil -> ceiling=" + ceiling.toShortString() + " foot=" + foot.toShortString());
            return 1;
        } catch (Exception e) {
            srcError(ctx, e);
            return 0;
        }
    }

    public static int executeUnstuck(CommandContext<ServerCommandSource> ctx) {
        try {
            ServerCommandSource src = ctx.getSource();
            ServerPlayerEntity player = src.getPlayerOrThrow();
            ServerWorld world = src.getWorld();
            BlockPos pos = player.getBlockPos();
            int hr = CommandConstants.UNSTUCK_HR;
            int vrUp = CommandConstants.UNSTUCK_VR_UP;
            int vrDown = CommandConstants.UNSTUCK_VR_DOWN;
            for (int dx = -hr; dx <= hr; dx++) for (int dz = -hr; dz <= hr; dz++) for (int dy = -vrDown; dy <= vrUp; dy++) {
                BlockPos c = pos.add(dx, dy, dz);
                BlockPos safe = findSafeTeleportPositionForPlayer(world, c, player, 8);
                if (safe != null) {
                    player.teleport(world, (double) safe.getX() + 0.5, (double) safe.getY() + 0.5, (double) safe.getZ() + 0.5, player.getYaw(), player.getPitch());
                    player.setVelocity(0,0,0); player.fallDistance = 0.0f;
                    src.sendFeedback(() -> BuildPaliCoreFabricMod.msg("msg.nav.unstuck"), false);
                    return 1;
                }
             }
             src.sendFeedback(() -> BuildPaliCoreFabricMod.msg("error.no_safe_spot"), false);
             return 0;
         } catch (Exception e) { srcError(ctx, e); return 0; }
    }

    // Diagnostic helper: returns null if foot is safe, otherwise human-readable reason why it's not
    private static String checkSafeReason(ServerWorld world, BlockPos foot, ServerPlayerEntity player) {
        try {
            if (!isFullBlock(world, foot.down())) return "below is not full block: " + world.getBlockState(foot.down()).toString();
            if (!world.getFluidState(foot).isEmpty()) return "fluid at foot: " + world.getFluidState(foot).toString();
            if (!world.getFluidState(foot.up()).isEmpty()) return "fluid at head: " + world.getFluidState(foot.up()).toString();
            try {
                VoxelShape sFoot = world.getBlockState(foot).getCollisionShape(world, foot);
                if (sFoot != null && !sFoot.isEmpty()) return "collision at foot: " + world.getBlockState(foot).toString();
                VoxelShape sHead = world.getBlockState(foot.up()).getCollisionShape(world, foot.up());
                if (sHead != null && !sHead.isEmpty()) return "collision at head: " + world.getBlockState(foot.up()).toString();
            } catch (Throwable t) { return "collision check failed: " + t.getMessage(); }
            // bounding-box check via isSpaceEmpty
            double halfWidth = player.getWidth() / 2.0;
            double height = player.getHeight();
            double cx = foot.getX() + 0.5;
            double cz = foot.getZ() + 0.5;
            Box candidate = new Box(cx - halfWidth, foot.getY(), cz - halfWidth, cx + halfWidth, foot.getY() + height, cz + halfWidth);
            try {
                if (!world.isSpaceEmpty(player, candidate)) return "space not empty for bounding box";
            } catch (Throwable t) { return "isSpaceEmpty threw: " + t.getMessage(); }
            return "unknown reason";
        } catch (Throwable t) { return "exception: " + t.getMessage(); }
    }

    // Helper: return true when collision shape at pos is empty (no collision), safer than isAir
    private static boolean isCollisionEmpty(ServerWorld world, BlockPos pos) {
        try {
            VoxelShape s = world.getBlockState(pos).getCollisionShape(world, pos);
            return s == null || s.isEmpty();
        } catch (Throwable t) { return false; }
    }
}

