package dev.buildpali.core.platform.fabric.v1_21_1.service;

import dev.buildpali.api.shape.BlockSampling;
import dev.buildpali.core.platform.fabric.v1_21_1.service.selection.SelectionService;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.entity.mob.HostileEntity;
import net.minecraft.entity.mob.MobEntity;
import net.minecraft.entity.passive.PassiveEntity;
import net.minecraft.entity.passive.VillagerEntity;
import net.minecraft.registry.Registries;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.Vec3d;


import dev.buildpali.api.world.BlockPos3i;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.BlockPos;

/**
 * EditOperations contains the block manipulation and world-mutating algorithms
 * (drain, fill, removeabove, removebelow, extinguish, fall, butcher, expandvert, fixlighting).
 */
public final class EditOperations {

    private static final Direction[] DIRECTIONS = Direction.values();

    private EditOperations() {}

    // ========== Helpers ==========

    public static boolean isFluid(ServerWorld world, BlockPos p) {
        BlockState s = world.getBlockState(p);
        return s.getBlock() == Blocks.WATER
            || s.getBlock() == Blocks.LAVA
            || !s.getFluidState().isEmpty();
    }

    public static boolean isFire(ServerWorld world, BlockPos p) {
        Block b = world.getBlockState(p).getBlock();
        return b == Blocks.FIRE
            || b == Blocks.SOUL_FIRE;
    }

    public static Block resolveBlock(String pattern) {
        try {
            String id = pattern.contains(":") ? pattern : "minecraft:" + pattern;
            Identifier identifier = Identifier.of(id);
            return Registries.BLOCK.getOrEmpty(identifier).orElse(null);
        } catch (Exception e) {
            return null;
        }
    }

    // ========== Algorithms ==========

    public static int drain(ServerWorld world, BlockPos center, SelectionService sel, int radius) {
        int removed = 0;
        BlockPos.Mutable p = new BlockPos.Mutable();
        if (radius > 0) {
            int cx = center.getX(), cy = center.getY(), cz = center.getZ();
            long r2 = BlockSampling.reachSquared(radius);
            for (int dx = -radius; dx <= radius; dx++) {
                int px = cx + dx;
                long dx2 = (long) dx * dx;
                for (int dy = -radius; dy <= radius; dy++) {
                    int py = cy + dy;
                    long dy2 = (long) dy * dy;
                    for (int dz = -radius; dz <= radius; dz++) {
                        if (dx2 + dy2 + (long) dz * dz > r2) continue;
                        p.set(px, py, cz + dz);
                        if (isFluid(world, p)) {
                            world.setBlockState(p, Blocks.AIR.getDefaultState());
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
                        p.set(x, y, z);
                        if (isFluid(world, p)) {
                            world.setBlockState(p, Blocks.AIR.getDefaultState());
                            removed++;
                        }
                    }
                }
            }
        }
        return removed;
    }

    public static int fill(ServerWorld world, BlockPos origin, String pattern, int radius, int depth) {
        Block block = resolveBlock(pattern);
        if (block == null) {
            return -1; // Unknown block sentinel
        }

        int effectiveDepth = depth <= 0 ? 256 : depth;
        int filled = 0;

        Deque<BlockPos> queue = new ArrayDeque<>();
        Set<BlockPos> visited = new HashSet<>();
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

            for (Direction dir : DIRECTIONS) {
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
        BlockPos.Mutable p = new BlockPos.Mutable();
        int ox = origin.getX(), oy = origin.getY(), oz = origin.getZ();
        for (int dx = -size; dx <= size; dx++) {
            int px = ox + dx;
            for (int dz = -size; dz <= size; dz++) {
                int pz = oz + dz;
                for (int dy = 1; dy <= height; dy++) {
                    p.set(px, oy + dy, pz);
                    if (!world.isInBuildLimit(p)) continue;
                    if (!world.getBlockState(p).isAir()) {
                        world.setBlockState(p, Blocks.AIR.getDefaultState());
                        removed++;
                    }
                }
            }
        }
        return removed;
    }

    public static int removeBelow(ServerWorld world, BlockPos origin, int size, int depth) {
        int removed = 0;
        BlockPos.Mutable p = new BlockPos.Mutable();
        int ox = origin.getX(), oy = origin.getY(), oz = origin.getZ();
        for (int dx = -size; dx <= size; dx++) {
            int px = ox + dx;
            for (int dz = -size; dz <= size; dz++) {
                int pz = oz + dz;
                for (int dy = 1; dy <= depth; dy++) {
                    p.set(px, oy - dy, pz);
                    if (!world.isInBuildLimit(p)) continue;
                    if (!world.getBlockState(p).isAir()) {
                        world.setBlockState(p, Blocks.AIR.getDefaultState());
                        removed++;
                    }
                }
            }
        }
        return removed;
    }

    public static int extinguish(ServerWorld world, BlockPos center, SelectionService sel, int radius) {
        int removed = 0;
        BlockPos.Mutable p = new BlockPos.Mutable();
        if (radius > 0) {
            int cx = center.getX(), cy = center.getY(), cz = center.getZ();
            long r2 = BlockSampling.reachSquared(radius);
            for (int dx = -radius; dx <= radius; dx++) {
                int px = cx + dx;
                long dx2 = (long) dx * dx;
                for (int dy = -radius; dy <= radius; dy++) {
                    int py = cy + dy;
                    long dy2 = (long) dy * dy;
                    for (int dz = -radius; dz <= radius; dz++) {
                        if (dx2 + dy2 + (long) dz * dz > r2) continue;
                        p.set(px, py, cz + dz);
                        if (isFire(world, p)) {
                            world.setBlockState(p, Blocks.AIR.getDefaultState());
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
                        p.set(x, y, z);
                        if (isFire(world, p)) {
                            world.setBlockState(p, Blocks.AIR.getDefaultState());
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
        BlockPos.Mutable p = new BlockPos.Mutable();
        BlockPos.Mutable targetPos = new BlockPos.Mutable();
        for (int x = min.getX(); x <= max.getX(); x++) {
            for (int z = min.getZ(); z <= max.getZ(); z++) {
                if (!reverse) {
                    int emptyY = min.getY();
                    for (int y = min.getY(); y <= max.getY(); y++) {
                        p.set(x, y, z);
                        BlockState state = world.getBlockState(p);
                        if (!state.isAir()) {
                            if (y > emptyY) {
                                targetPos.set(x, emptyY, z);
                                world.setBlockState(targetPos, state);
                                world.setBlockState(p, Blocks.AIR.getDefaultState());
                                moved++;
                            }
                            emptyY++;
                        }
                    }
                } else {
                    int emptyY = max.getY();
                    for (int y = max.getY(); y >= min.getY(); y--) {
                        p.set(x, y, z);
                        BlockState state = world.getBlockState(p);
                        if (!state.isAir()) {
                            if (y < emptyY) {
                                targetPos.set(x, emptyY, z);
                                world.setBlockState(targetPos, state);
                                world.setBlockState(p, Blocks.AIR.getDefaultState());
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

    public static int butcher(ServerWorld world, Vec3d centerPos, int radius,
                               boolean killPeaceful, boolean killNpcs, boolean killAll) {
        Box box = Box.of(centerPos, radius * 2.0, radius * 2.0, radius * 2.0);
        List<MobEntity> mobs = world.getEntitiesByClass(
            MobEntity.class, box,
            e -> {
                double d = e.squaredDistanceTo(centerPos.x, centerPos.y, centerPos.z);
                if (d > (double)radius*radius) return false;
                if (killAll) return true;
                if (e instanceof HostileEntity) return true;
                if (killPeaceful && e instanceof PassiveEntity) return true;
                if (killNpcs && e instanceof VillagerEntity) return true;
                return false;
            });

        int killed = mobs.size();
        for (MobEntity mob : mobs) {
            mob.discard();
        }
        return killed;
    }


    public static int fixLighting(ServerWorld world, BlockPos3i min, BlockPos3i max) {
        int updated = 0;
        var lightProvider = world.getChunkManager().getLightingProvider();
        BlockPos.Mutable p = new BlockPos.Mutable();
        for (int x = min.getX(); x <= max.getX(); x++) {
            for (int y = min.getY(); y <= max.getY(); y++) {
                for (int z = min.getZ(); z <= max.getZ(); z++) {
                    p.set(x, y, z);
                    BlockState state = world.getBlockState(p);
                    world.setBlockState(p, state,
                        Block.NOTIFY_LISTENERS | Block.FORCE_STATE);
                    lightProvider.checkBlock(p);
                    updated++;
                }
            }
        }
        return updated;
    }
}
