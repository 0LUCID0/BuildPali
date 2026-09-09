package dev.buildpali.core.platform.fabric.v1_21_1.command.categories.gen;

import com.mojang.brigadier.context.CommandContext;
import dev.buildpali.api.world.BlockPos3i;
import dev.buildpali.core.logic.shape.MeshDeformEngine;
import dev.buildpali.core.platform.fabric.v1_21_1.BuildPaliCoreFabricMod;
import dev.buildpali.core.platform.fabric.v1_21_1.command.categories.UtilCommands;
import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.registry.Registries;
import net.minecraft.server.command.ServerCommandSource;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.hit.HitResult.Type;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.RaycastContext;
import net.minecraft.world.RaycastContext.FluidHandling;
import net.minecraft.world.RaycastContext.ShapeType;

import java.util.List;
import java.util.Locale;
import java.util.function.BiFunction;

/**
 * Handles smooth falloff-weighted mesh deformation commands.
 */
public final class MeshDeformCommandHandler {
    private MeshDeformCommandHandler() {}

    public static int executeDeform(
            CommandContext<ServerCommandSource> ctx,
            String opName, int radius, double strength,
            String falloffName, int[] coords, String material) {

        ServerPlayerEntity player = ctx.getSource().getPlayer();
        if (player == null) {
            ctx.getSource().sendFeedback(() -> BuildPaliCoreFabricMod.msg("error.player_only"), false);
            return 0;
        }

        BlockPos centre;
        if (coords != null) {
            centre = new BlockPos(coords[0], coords[1], coords[2]);
        } else {
            ServerWorld world = player.getServerWorld();
            Vec3d eye = player.getEyePos();
            Vec3d look = player.getRotationVec(1.0f);
            Vec3d end = eye.add(look.multiply(16.0));
            BlockHitResult hit = world.raycast(
                new RaycastContext(eye, end,
                    ShapeType.COLLIDER,
                    FluidHandling.NONE, player));
            centre = (hit != null && hit.getType() != Type.MISS)
                ? hit.getBlockPos() : player.getBlockPos();
        }

        MeshDeformEngine.Op op;
        try {
            op = MeshDeformEngine.Op.valueOf(opName.toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException e) {
            op = MeshDeformEngine.Op.RAISE;
        }

        MeshDeformEngine.Falloff falloff;
        try {
            falloff = MeshDeformEngine.Falloff.valueOf(
                    (falloffName != null ? falloffName : "cosine").toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException e) {
            falloff = MeshDeformEngine.Falloff.COSINE;
        }

        String mat = (material != null && !material.isBlank()) ? material : "grass_block";
        ServerWorld world = player.getServerWorld();

        BlockPos3i centerBp = new BlockPos3i(
            centre.getX(), centre.getY(), centre.getZ());

        int cy = centre.getY();
        int searchTop = Math.min(world.getTopY() - 1, cy + radius + 4);
        int searchBottom = Math.max(world.getBottomY(), cy - radius - 4);
        net.minecraft.util.math.BlockPos.Mutable surfPos = new net.minecraft.util.math.BlockPos.Mutable();

        BiFunction<Integer, Integer, Integer> surfaceFinder = (bx, bz) -> {
            int worldSurfaceY = world.getTopY(net.minecraft.world.Heightmap.Type.WORLD_SURFACE, bx, bz) - 1;
            if (cy >= worldSurfaceY - 4) {
                return worldSurfaceY;
            }
            for (int y = searchTop; y >= searchBottom; y--) {
                if (!world.getBlockState(surfPos.set(bx, y, bz)).isAir()) {
                    return y;
                }
            }
            return worldSurfaceY >= 0 ? worldSurfaceY : -1;
        };

        net.minecraft.util.math.BlockPos.Mutable mutablePos = new net.minecraft.util.math.BlockPos.Mutable();
        MeshDeformEngine.BlockAccessor3i accessor = (x, y, z) -> {
            BlockState bs = world.getBlockState(mutablePos.set(x, y, z));
            return Registries.BLOCK.getId(bs.getBlock()).toString();
        };

        List<MeshDeformEngine.BlockChange> changes = MeshDeformEngine.compute(
            surfaceFinder, accessor, centerBp,
            radius, strength, op, falloff, mat,
            centre.getY());

        boolean fastMode = UtilCommands.isFastMode(player.getUuidAsString());
        // Flags: 2 = NOTIFY_LISTENERS, 16 = SKIP_NEIGHBOR_REACTIONS, 64 = MOVED, 128 = SKIP_LIGHTING
        int notifyFlags = fastMode
            ? (2 | 16 | 64 | 128)
            : (2 | 16);

        java.util.Map<String, BlockState> stateCache = new java.util.HashMap<>(8);
        java.util.Set<net.minecraft.util.math.ChunkPos> affectedChunks = new java.util.HashSet<>();
        BlockPos.Mutable mcPos = new BlockPos.Mutable();

        int applied = 0;
        for (MeshDeformEngine.BlockChange c : changes) {
            BlockPos3i p = c.pos();
            mcPos.set(p.getX(), p.getY(), p.getZ());
            if (!world.isInBuildLimit(mcPos)) continue;
            try {
                String id = c.blockId().contains(":") ? c.blockId() : "minecraft:" + c.blockId();
                BlockState state = stateCache.computeIfAbsent(id, k -> {
                    Block block = Registries.BLOCK.getOrEmpty(Identifier.of(k)).orElse(null);
                    return block != null ? block.getDefaultState() : null;
                });
                if (state == null) continue;
                world.setBlockState(mcPos, state, notifyFlags);
                affectedChunks.add(new net.minecraft.util.math.ChunkPos(mcPos.getX() >> 4, mcPos.getZ() >> 4));
                applied++;
            } catch (Exception ignored) {}
        }

        if (fastMode && !affectedChunks.isEmpty()) {
            for (net.minecraft.util.math.ChunkPos cp : affectedChunks) {
                net.minecraft.world.chunk.WorldChunk wc = world.getWorldChunk(cp.getStartPos());
                if (wc != null) {
                    wc.setNeedsSaving(true);
                }
            }
        }

        final int a = applied;
        final String opStr = opName;
        player.sendMessage(BuildPaliCoreFabricMod.msg("msg.mesh.deform_done",
            "op", opStr, "count", a, "radius", radius, "strength", strength, "falloff", falloffName), false);
        return a > 0 ? 1 : 0;
    }
}