package dev.buildpali.core.platform.fabric.v1_21_1.command.executor;

import dev.buildpali.core.platform.fabric.v1_21_1.command.NavConfig;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.shape.VoxelShape;
import net.minecraft.util.shape.VoxelShapes;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * 네비게이션 텔레포트 시 안전 착지 위치 및 충돌체 검사 전담 유틸리티.
 */
public final class NavSafetyHelper {

    private static final Logger LOGGER = LoggerFactory.getLogger("buildpali-command");

    private NavSafetyHelper() {}

    public static double getRayStep() {
        String s = System.getProperty("bp.nav.step");
        if (s == null) return 0.5;
        try {
            return Double.parseDouble(s);
        } catch (Exception e) {
            return 0.5;
        }
    }

    public static boolean getDebugEnabled() {
        String s = System.getProperty("bp.nav.debug");
        return s != null && (s.equalsIgnoreCase("true") || s.equals("1"));
    }

    public static boolean getPreferDownEnabled() {
        String s = System.getProperty("bp.nav.preferDown");
        if (s == null) return true;
        return s.equalsIgnoreCase("true") || s.equals("1");
    }

    public static boolean isCollisionEmpty(ServerWorld world, BlockPos pos) {
        try {
            VoxelShape s = world.getBlockState(pos).getCollisionShape(world, pos);
            return s == null || s.isEmpty();
        } catch (Throwable t) {
            return false;
        }
    }

    public static boolean isFullBlock(ServerWorld world, BlockPos pos) {
        try {
            if (world.isAir(pos)) return false;
            VoxelShape shape = world.getBlockState(pos).getCollisionShape(world, pos);
            if (shape == null) return false;
            if (shape.equals(VoxelShapes.fullCube())) return true;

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
            return minX <= 0.0 + EPS && minY <= 0.0 + EPS && minZ <= 0.0 + EPS &&
                   maxX >= 1.0 - EPS && maxY >= 1.0 - EPS && maxZ >= 1.0 - EPS;
        } catch (Throwable t) {
            return false;
        }
    }

    public static boolean isSafeForPlayer(ServerWorld world, BlockPos foot, ServerPlayerEntity player) {
        double halfWidth = player.getWidth() / 2.0;
        double height = player.getHeight();
        double cx = foot.getX() + 0.5;
        double cz = foot.getZ() + 0.5;
        Box candidate = new Box(cx - halfWidth, foot.getY(), cz - halfWidth, cx + halfWidth, foot.getY() + height, cz + halfWidth);
        try {
            if (!world.isSpaceEmpty(player, candidate)) return false;
        } catch (Throwable ignored) {
            try {
                VoxelShape sFoot = world.getBlockState(foot).getCollisionShape(world, foot);
                VoxelShape sHead = world.getBlockState(foot.up()).getCollisionShape(world, foot.up());
                if (sFoot != null && !sFoot.isEmpty()) return false;
                if (sHead != null && !sHead.isEmpty()) return false;
            } catch (Throwable t) {
                return false;
            }
        }
        if (!isFullBlock(world, foot.down())) return false;
        if (!world.getFluidState(foot).isEmpty() || !world.getFluidState(foot.up()).isEmpty()) return false;
        return true;
    }

    public static boolean isSafeForPlayer(ServerWorld world, BlockPos foot, float playerWidth, float playerHeight) {
        try {
            if (!world.isAir(foot)) return false;
            if (!world.isAir(foot.up())) return false;
            if (world.isAir(foot.down())) return false;
            if (!world.getFluidState(foot).isEmpty() || !world.getFluidState(foot.up()).isEmpty()) return false;
            try {
                VoxelShape headShape = world.getBlockState(foot.up()).getCollisionShape(world, foot.up());
                if (headShape != null && !headShape.isEmpty()) return false;
            } catch (Throwable ignored) {}
            return true;
        } catch (Throwable t) {
            return false;
        }
    }

    public static boolean isValidFootCandidate(ServerWorld world, BlockPos foot, ServerPlayerEntity player, double halfWidth, double height) {
        if (!isFullBlock(world, foot.down())) return false;
        try {
            VoxelShape sFoot = world.getBlockState(foot).getCollisionShape(world, foot);
            VoxelShape sHead = world.getBlockState(foot.up()).getCollisionShape(world, foot.up());
            if (sFoot != null && !sFoot.isEmpty()) return false;
            if (sHead != null && !sHead.isEmpty()) return false;
        } catch (Throwable ignored) {
            return false;
        }
        double cx = foot.getX() + 0.5;
        double cz = foot.getZ() + 0.5;
        Box candidate = new Box(cx - halfWidth, foot.getY(), cz - halfWidth, cx + halfWidth, foot.getY() + height, cz + halfWidth);
        try {
            if (!world.isSpaceEmpty(player, candidate)) return false;
        } catch (Throwable ignored) {
            if (!isSafeForPlayer(world, foot, player)) return false;
        }
        if (!world.getFluidState(foot).isEmpty() || !world.getFluidState(foot.up()).isEmpty()) return false;
        return true;
    }

    public static BlockPos findSafeTeleportPositionForPlayer(ServerWorld world, BlockPos base, ServerPlayerEntity player, int maxRadius) {
        int top = Math.min(world.getTopY() - 1, base.getY() + Math.max(NavConfig.getMinSafeRadius(), maxRadius));
        int bottom = Math.max(world.getBottomY(), base.getY() - Math.max(NavConfig.getMinSafeRadius(), maxRadius));
        int maxDistUp = top - base.getY();
        int maxDistDown = base.getY() - bottom;
        int maxDist = Math.max(maxDistUp, maxDistDown);

        double halfWidthInit = player.getWidth() / 2.0;
        double heightInit = player.getHeight();
        boolean preferDown = getPreferDownEnabled();

        for (int d = 0; d <= maxDist; d++) {
            if (d == 0) {
                BlockPos foot = new BlockPos(base.getX(), base.getY(), base.getZ());
                if (isValidFootCandidate(world, foot, player, halfWidthInit, heightInit)) return foot;
                continue;
            }

            if (preferDown) {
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

    public static String checkSafeReason(ServerWorld world, BlockPos foot, ServerPlayerEntity player) {
        try {
            if (!isFullBlock(world, foot.down())) return "below is not full block: " + world.getBlockState(foot.down()).toString();
            if (!world.getFluidState(foot).isEmpty()) return "fluid at foot: " + world.getFluidState(foot).toString();
            if (!world.getFluidState(foot.up()).isEmpty()) return "fluid at head: " + world.getFluidState(foot.up()).toString();
            try {
                VoxelShape sFoot = world.getBlockState(foot).getCollisionShape(world, foot);
                if (sFoot != null && !sFoot.isEmpty()) return "collision at foot: " + world.getBlockState(foot).toString();
                VoxelShape sHead = world.getBlockState(foot.up()).getCollisionShape(world, foot.up());
                if (sHead != null && !sHead.isEmpty()) return "collision at head: " + world.getBlockState(foot.up()).toString();
            } catch (Throwable t) {
                return "collision check failed: " + t.getMessage();
            }
            double halfWidth = player.getWidth() / 2.0;
            double height = player.getHeight();
            double cx = foot.getX() + 0.5;
            double cz = foot.getZ() + 0.5;
            Box candidate = new Box(cx - halfWidth, foot.getY(), cz - halfWidth, cx + halfWidth, foot.getY() + height, cz + halfWidth);
            try {
                if (!world.isSpaceEmpty(player, candidate)) return "space not empty for bounding box";
            } catch (Throwable t) {
                return "isSpaceEmpty threw: " + t.getMessage();
            }
            return "unknown reason";
        } catch (Throwable t) {
            return "exception: " + t.getMessage();
        }
    }
}
