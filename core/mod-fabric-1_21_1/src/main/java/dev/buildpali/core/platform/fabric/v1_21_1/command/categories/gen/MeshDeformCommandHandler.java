package dev.buildpali.core.platform.fabric.v1_21_1.command.categories.gen;

import com.mojang.brigadier.context.CommandContext;
import dev.buildpali.api.io.WorldAccess;
import dev.buildpali.api.world.BlockPos3i;
import dev.buildpali.api.edit.pattern.Pattern;
import dev.buildpali.core.logic.edit.mask.Mask;
import dev.buildpali.core.logic.edit.pattern.PatternParser;
import dev.buildpali.core.logic.shape.MeshDeformEngine;
import dev.buildpali.core.platform.fabric.v1_21_1.BuildPaliCoreFabricMod;
import dev.buildpali.core.platform.fabric.v1_21_1.io.FabricWorldAccess;
import dev.buildpali.core.platform.fabric.v1_21_1.service.EditLimits;
import dev.buildpali.core.platform.fabric.v1_21_1.service.UtilEditEngine;
import net.minecraft.block.BlockState;
import net.minecraft.registry.Registries;
import net.minecraft.server.command.ServerCommandSource;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.text.Text;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.hit.HitResult.Type;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.RaycastContext;
import net.minecraft.world.RaycastContext.FluidHandling;
import net.minecraft.world.RaycastContext.ShapeType;

import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.BiFunction;
import dev.buildpali.core.platform.fabric.v1_21_1.command.executor.SessionEditRunner;
import dev.buildpali.core.platform.fabric.v1_21_1.command.executor.ShapeBlockResolver;
import net.minecraft.world.Heightmap;
import java.util.ArrayList;

/**
 * Handles smooth falloff-weighted mesh deformation commands.
 */
public final class MeshDeformCommandHandler {
    private MeshDeformCommandHandler() {}

    public static int executeDeform(
            CommandContext<ServerCommandSource> ctx,
            String opName, int radius, double strength,
            String falloffName, int[] coords, String material) {
        return executeDeform(ctx, opName, radius, strength, falloffName, coords, material, null);
    }

    public static int executeDeform(
            CommandContext<ServerCommandSource> ctx,
            String opName, int radius, double strength,
            String falloffName, int[] coords, String material, String maskExpr) {

        ServerPlayerEntity player = ctx.getSource().getPlayer();
        if (player == null) {
            ctx.getSource().sendFeedback(() -> BuildPaliCoreFabricMod.msg("error.player_only"), false);
            return 0;
        }
        int max = EditLimits.of(ctx.getSource()).maxBrushRadius();
        if (radius > max) {
            ctx.getSource().sendError(BuildPaliCoreFabricMod.msg("arg.number.radius_over_limit",
                "radius", String.valueOf(radius), "max", String.valueOf(max)));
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
            String normalizedOp = "slopepaint".equalsIgnoreCase(opName) ? "SLOPE_PAINT" : opName.toUpperCase(Locale.ROOT);
            op = MeshDeformEngine.Op.valueOf(normalizedOp);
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
        BlockPos.Mutable surfPos = new BlockPos.Mutable();

        BiFunction<Integer, Integer, Integer> surfaceFinder = (bx, bz) -> {
            int worldSurfaceY = world.getTopY(Heightmap.Type.WORLD_SURFACE, bx, bz) - 1;
            if (cy >= worldSurfaceY - 4) {
                return worldSurfaceY;
            }
            for (int y = searchTop; y >= searchBottom; y--) {
                if (!world.getBlockState(surfPos.set(bx, y, bz)).isAir()) {
                    return y;
                }
            }
            return worldSurfaceY >= world.getBottomY() ? worldSurfaceY : null;
        };

        BlockPos.Mutable mutablePos = new BlockPos.Mutable();
        MeshDeformEngine.BlockAccessor3i accessor = (x, y, z) -> {
            BlockState bs = world.getBlockState(mutablePos.set(x, y, z));
            return Registries.BLOCK.getId(bs.getBlock()).toString();
        };

        try {
            PatternParser.parse(mat, ShapeBlockResolver::resolveBlock);
        } catch (IllegalArgumentException e) {
            ctx.getSource().sendError(BuildPaliCoreFabricMod.msg("msg.tool.bad_pattern", "pattern", mat));
            return 0;
        }

        final Mask mask;
        try {
            mask = UtilEditEngine.resolvePlayerMask(player, new FabricWorldAccess(world), centerBp,
                maskExpr, SessionEditRunner.seedFor(player.getUuidAsString()));
        } catch (Exception e) {
            ctx.getSource().sendError(BuildPaliCoreFabricMod.msg("msg.error", "message",
                BuildPaliCoreFabricMod.getLocalizedString("msg.engine.bad_mask", "detail", e)));
            return 0;
        }

        final String opStr = opName;
        final var opFinal = op;
        final var falloffFinal = falloff;
        java.util.function.IntConsumer report = a -> player.sendMessage(BuildPaliCoreFabricMod.msg("msg.mesh.deform_done",
            "op", opStr, "count", Math.max(0, a), "radius", radius, "strength", strength, "falloff", falloffName), false);
        // the surface is read and deformed as the player's next job, after the edits issued before this one
        final String playerId = player.getUuidAsString();
        final long seed = SessionEditRunner.seedFor(playerId);
        int applied = SessionEditRunner.reporting(report, () -> SessionEditRunner.applyReading(player, session -> {
            List<MeshDeformEngine.BlockChange> changes = MeshDeformEngine.compute(
                surfaceFinder, accessor, centerBp,
                radius, strength, opFinal, falloffFinal, mat,
                centre.getY());
            // 비파괴 편집: 직접 world.setBlockState 대신 AsyncEditSession 경유 → 배치 + undo 기록
            WorldAccess maskReads = null;
            if (mask != null) {
                WorldAccess access = FabricWorldAccess.forPlayer(world, playerId);
                maskReads = session.preEditView(access);
                var sel = BuildPaliCoreFabricMod.getPlayerSelection(playerId);
                boolean hasSel = sel != null && sel.isComplete();
                dev.buildpali.core.logic.edit.mask.MaskBinding.bind(mask, maskReads,
                    hasSel ? sel.getMin() : null, hasSel ? sel.getMax() : null, centerBp, playerId, seed);
            }
            BlockPos.Mutable mcPos = new BlockPos.Mutable();
            Map<String, Pattern> patterns = new HashMap<>(4);
            int n = 0;
            for (MeshDeformEngine.BlockChange c : changes) {
                BlockPos3i p = c.pos();
                mcPos.set(p.getX(), p.getY(), p.getZ());
                if (!world.isInBuildLimit(mcPos)) continue;
                if (mask != null) {
                    dev.buildpali.api.world.Block cur = maskReads.getBlock(p);
                    String curId = cur == null || cur.getId() == null ? "minecraft:air" : cur.getId();
                    if (!mask.test(p, curId)) continue;
                }
                // the material, or a block the engine chose itself (rock on a steep slope)
                session.setBlockWithPattern(p, patterns.computeIfAbsent(c.blockId(), spec -> PatternParser.parse(spec, ShapeBlockResolver::resolveBlock)));
                n++;
            }
            return n;
        }));
        if (applied == SessionEditRunner.QUEUED) {
            player.sendMessage(BuildPaliCoreFabricMod.msg("msg.edit.queued"), false);
            return 1;
        }
        report.accept(applied);
        return applied > 0 ? 1 : 0;
    }
}