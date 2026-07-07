package dev.buildpali.core.platform.fabric.v1_21_1.service;

import dev.buildpali.api.world.BlockPos3i;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.BlockPos;

/**
 * EditOperations contains the block manipulation and world-mutating algorithms
 * (drain, fill, removeabove, removebelow, extinguish, fall, butcher, expandvert, fixlighting).
 */
public final class EditOperations {

    private EditOperations() {}

    // ========== Helpers ==========

    public static boolean isFluid(ServerWorld world, BlockPos p) {
        net.minecraft.block.BlockState s = world.getBlockState(p);
        return s.getBlock() == net.minecraft.block.Blocks.WATER
            || s.getBlock() == net.minecraft.block.Blocks.LAVA
            || !s.getFluidState().isEmpty();
    }

    public static boolean isFire(ServerWorld world, BlockPos p) {
        net.minecraft.block.Block b = world.getBlockState(p).getBlock();
        return b == net.minecraft.block.Blocks.FIRE
            || b == net.minecraft.block.Blocks.SOUL_FIRE;
    }

    public static net.minecraft.block.Block resolveBlock(String pattern) {
        try {
            String id = pattern.contains(":") ? pattern : "minecraft:" + pattern;
            net.minecraft.util.Identifier identifier = net.minecraft.util.Identifier.of(id);
            return net.minecraft.registry.Registries.BLOCK.getOrEmpty(identifier).orElse(null);
        } catch (Exception e) {
            return null;
        }
    }

    // ========== Algorithms ==========

    public static int drain(ServerWorld world, BlockPos center, SelectionService sel, int radius) {
        int removed = 0;
        if (radius > 0) {
            for (int dx = -radius; dx <= radius; dx++) {
                for (int dy = -radius; dy <= radius; dy++) {
                    for (int dz = -radius; dz <= radius; dz++) {
                        if ((long)dx*dx + (long)dy*dy + (long)dz*dz > (long)radius*radius) continue;
                        BlockPos p = center.add(dx, dy, dz);
                        if (isFluid(world, p)) {
                            world.setBlockState(p, net.minecraft.block.Blocks.AIR.getDefaultState());
                            removed++;
                        }
                    }
                }
            }
        } else if (sel != null && sel.isComplete()) {
            BlockPos3i min = sel.getMin();
            BlockPos3i max = sel.getMax();
            for (int x = min.getX(); x <= max.getX(); x++) {
                for (int y = min.getY(); y <= max.getY(); y++) {
                    for (int z = min.getZ(); z <= max.getZ(); z++) {
                        BlockPos p = new BlockPos(x, y, z);
                        if (isFluid(world, p)) {
                            world.setBlockState(p, net.minecraft.block.Blocks.AIR.getDefaultState());
                            removed++;
                        }
                    }
                }
            }
        }
        return removed;
    }

    public static int fill(ServerWorld world, BlockPos origin, String pattern, int radius, int depth) {
        net.minecraft.block.Block block = resolveBlock(pattern);
        if (block == null) {
            return -1; // Unknown block sentinel
        }

        int effectiveDepth = depth <= 0 ? 256 : depth;
        int filled = 0;

        java.util.Deque<BlockPos> queue = new java.util.ArrayDeque<>();
        java.util.Set<BlockPos> visited = new java.util.HashSet<>();
        queue.add(origin);
        visited.add(origin);

        while (!queue.isEmpty()) {
            BlockPos cur = queue.poll();
            if (!world.getBlockState(cur).isAir()) continue;
            if (origin.getY() - cur.getY() > effectiveDepth) continue;
            double dx = cur.getX() - origin.getX(), dz = cur.getZ() - origin.getZ();
            if (dx*dx + dz*dz > (double)radius*radius) continue;

            world.setBlockState(cur, block.getDefaultState());
            filled++;

            for (net.minecraft.util.math.Direction dir : net.minecraft.util.math.Direction.values()) {
                BlockPos nb = cur.offset(dir);
                if (!visited.contains(nb)) {
                    visited.add(nb);
                    if (world.getBlockState(nb).isAir()) queue.add(nb);
                }
            }
        }
        return filled;
    }

    public static int removeAbove(ServerWorld world, BlockPos origin, int size, int height) {
        int removed = 0;
        for (int dx = -size; dx <= size; dx++) {
            for (int dz = -size; dz <= size; dz++) {
                for (int dy = 1; dy <= height; dy++) {
                    BlockPos p = origin.add(dx, dy, dz);
                    if (!world.isInBuildLimit(p)) continue;
                    if (!world.getBlockState(p).isAir()) {
                        world.setBlockState(p, net.minecraft.block.Blocks.AIR.getDefaultState());
                        removed++;
                    }
                }
            }
        }
        return removed;
    }

    public static int removeBelow(ServerWorld world, BlockPos origin, int size, int depth) {
        int removed = 0;
        for (int dx = -size; dx <= size; dx++) {
            for (int dz = -size; dz <= size; dz++) {
                for (int dy = 1; dy <= depth; dy++) {
                    BlockPos p = origin.add(dx, -dy, dz);
                    if (!world.isInBuildLimit(p)) continue;
                    if (!world.getBlockState(p).isAir()) {
                        world.setBlockState(p, net.minecraft.block.Blocks.AIR.getDefaultState());
                        removed++;
                    }
                }
            }
        }
        return removed;
    }

    public static int extinguish(ServerWorld world, BlockPos center, SelectionService sel, int radius) {
        int removed = 0;
        if (radius > 0) {
            for (int dx = -radius; dx <= radius; dx++) {
                for (int dy = -radius; dy <= radius; dy++) {
                    for (int dz = -radius; dz <= radius; dz++) {
                        if ((long)dx*dx + (long)dy*dy + (long)dz*dz > (long)radius*radius) continue;
                        BlockPos p = center.add(dx, dy, dz);
                        if (isFire(world, p)) {
                            world.setBlockState(p, net.minecraft.block.Blocks.AIR.getDefaultState());
                            removed++;
                        }
                    }
                }
            }
        } else if (sel != null && sel.isComplete()) {
            BlockPos3i min = sel.getMin();
            BlockPos3i max = sel.getMax();
            for (int x = min.getX(); x <= max.getX(); x++) {
                for (int y = min.getY(); y <= max.getY(); y++) {
                    for (int z = min.getZ(); z <= max.getZ(); z++) {
                        BlockPos p = new BlockPos(x, y, z);
                        if (isFire(world, p)) {
                            world.setBlockState(p, net.minecraft.block.Blocks.AIR.getDefaultState());
                            removed++;
                        }
                    }
                }
            }
        }
        return removed;
    }

    public static int fall(ServerWorld world, BlockPos3i min, BlockPos3i max, boolean reverse) {
        int moved = 0;
        for (int x = min.getX(); x <= max.getX(); x++) {
            for (int z = min.getZ(); z <= max.getZ(); z++) {
                if (!reverse) {
                    int emptyY = min.getY();
                    for (int y = min.getY(); y <= max.getY(); y++) {
                        BlockPos p = new BlockPos(x, y, z);
                        net.minecraft.block.BlockState state = world.getBlockState(p);
                        if (!state.isAir()) {
                            if (y > emptyY) {
                                world.setBlockState(new BlockPos(x, emptyY, z), state);
                                world.setBlockState(p, net.minecraft.block.Blocks.AIR.getDefaultState());
                                moved++;
                            }
                            emptyY++;
                        }
                    }
                } else {
                    int emptyY = max.getY();
                    for (int y = max.getY(); y >= min.getY(); y--) {
                        BlockPos p = new BlockPos(x, y, z);
                        net.minecraft.block.BlockState state = world.getBlockState(p);
                        if (!state.isAir()) {
                            if (y < emptyY) {
                                world.setBlockState(new BlockPos(x, emptyY, z), state);
                                world.setBlockState(p, net.minecraft.block.Blocks.AIR.getDefaultState());
                                moved++;
                            }
                            emptyY--;
                        }
                    }
                }
            }
        }
        return moved;
    }

    public static int butcher(ServerWorld world, net.minecraft.util.math.Vec3d centerPos, int radius,
                               boolean killPeaceful, boolean killNpcs, boolean killAll) {
        net.minecraft.util.math.Box box = net.minecraft.util.math.Box.of(centerPos, radius * 2.0, radius * 2.0, radius * 2.0);
        java.util.List<net.minecraft.entity.mob.MobEntity> mobs = world.getEntitiesByClass(
            net.minecraft.entity.mob.MobEntity.class, box,
            e -> {
                double d = e.squaredDistanceTo(centerPos.x, centerPos.y, centerPos.z);
                if (d > (double)radius*radius) return false;
                if (killAll) return true;
                if (e instanceof net.minecraft.entity.mob.HostileEntity) return true;
                if (killPeaceful && e instanceof net.minecraft.entity.passive.PassiveEntity) return true;
                if (killNpcs && e instanceof net.minecraft.entity.passive.VillagerEntity) return true;
                return false;
            });

        int killed = mobs.size();
        for (net.minecraft.entity.mob.MobEntity mob : mobs) {
            mob.discard();
        }
        return killed;
    }


    public static int fixLighting(ServerWorld world, BlockPos3i min, BlockPos3i max) {
        int updated = 0;
        for (int x = min.getX(); x <= max.getX(); x++) {
            for (int y = min.getY(); y <= max.getY(); y++) {
                for (int z = min.getZ(); z <= max.getZ(); z++) {
                    BlockPos p = new BlockPos(x, y, z);
                    net.minecraft.block.BlockState state = world.getBlockState(p);
                    world.setBlockState(p, state,
                        net.minecraft.block.Block.NOTIFY_LISTENERS | net.minecraft.block.Block.FORCE_STATE);
                    updated++;
                }
            }
        }
        return updated;
    }
}
