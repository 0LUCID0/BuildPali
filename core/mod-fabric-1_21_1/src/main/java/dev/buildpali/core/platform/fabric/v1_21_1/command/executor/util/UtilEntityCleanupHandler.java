package dev.buildpali.core.platform.fabric.v1_21_1.command.executor.util;

import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.context.CommandContext;
import dev.buildpali.api.world.BlockPos3i;
import dev.buildpali.core.platform.fabric.v1_21_1.BuildPaliCoreFabricMod;
import dev.buildpali.core.platform.fabric.v1_21_1.service.EditLimits;
import net.minecraft.entity.Entity;
import net.minecraft.entity.ExperienceOrbEntity;
import net.minecraft.entity.ItemEntity;
import net.minecraft.entity.decoration.ArmorStandEntity;
import net.minecraft.entity.decoration.ItemFrameEntity;
import net.minecraft.entity.decoration.painting.PaintingEntity;
import net.minecraft.entity.mob.HostileEntity;
import net.minecraft.entity.mob.MobEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.entity.projectile.ArrowEntity;
import net.minecraft.entity.projectile.ProjectileEntity;
import net.minecraft.entity.vehicle.AbstractMinecartEntity;
import net.minecraft.entity.vehicle.BoatEntity;
import net.minecraft.server.command.ServerCommandSource;
import net.minecraft.server.network.ServerPlayerEntity;
import java.util.Locale;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Vec3d;

/**
 * Handles butcher and entity cleanup commands.
 */
public final class UtilEntityCleanupHandler {
    private UtilEntityCleanupHandler() {}

    public static int executeButcher(CommandContext<ServerCommandSource> ctx, int radius, String flags) {
        return executeButcher(ctx, radius, flags, null);
    }

    public static int executeButcher(CommandContext<ServerCommandSource> ctx, int radius, String flags, BlockPos3i center) {
        ServerCommandSource source = ctx.getSource();
        try {
            ServerPlayerEntity player = source.getPlayerOrThrow();
            var world = source.getWorld();
            Vec3d c = center != null
                ? new Vec3d(center.getX() + 0.5, center.getY() + 0.5, center.getZ() + 0.5)
                : player.getPos();

            double searchRadius = radius <= 0 ? EditLimits.searchRadius() : radius;
            var box = new Box(
                c.x - searchRadius, c.y - searchRadius, c.z - searchRadius,
                c.x + searchRadius, c.y + searchRadius, c.z + searchRadius
            );

            int killed = 0;
            var entities = world.getEntitiesByClass(MobEntity.class, box, e -> e instanceof HostileEntity);

            for (var entity : entities) {
                entity.kill();
                killed++;
            }

            if (flags.contains("-r")) {
                var armorStands = world.getEntitiesByClass(ArmorStandEntity.class, box, e -> true);
                for (var e : armorStands) {
                    e.kill();
                    killed++;
                }
            }

            final int finalKilled = killed;
            source.sendFeedback(() -> BuildPaliCoreFabricMod.msg("msg.butcher.complete",
                "count", String.valueOf(finalKilled)), false);
            return 1;
        } catch (Exception e) {
            source.sendError(BuildPaliCoreFabricMod.msg("error.player_only"));
            return 0;
        }
    }

    public static int executeRemove(CommandContext<ServerCommandSource> ctx) {
        return executeRemove(ctx, EditLimits.searchRadius(), null);
    }

    public static int executeRemove(CommandContext<ServerCommandSource> ctx, BlockPos3i center) {
        return executeRemove(ctx, EditLimits.searchRadius(), center);
    }

    public static int executeRemove(CommandContext<ServerCommandSource> ctx, int radius, BlockPos3i center) {
        ServerCommandSource source = ctx.getSource();
        try {
            ServerPlayerEntity player = source.getPlayerOrThrow();
            String type = StringArgumentType.getString(ctx, "type").toLowerCase(Locale.ROOT);

            var world = source.getWorld();
            Vec3d c = center != null
                ? new Vec3d(center.getX() + 0.5, center.getY() + 0.5, center.getZ() + 0.5)
                : player.getPos();
            double searchRadius = radius <= 0 ? EditLimits.searchRadius() : radius;

            var box = new Box(
                c.x - searchRadius, c.y - searchRadius, c.z - searchRadius,
                c.x + searchRadius, c.y + searchRadius, c.z + searchRadius
            );

            int removed = 0;

            switch (type) {
                case "items" -> {
                    var items = world.getEntitiesByClass(ItemEntity.class, box, e -> true);
                    for (var e : items) { e.discard(); removed++; }
                }
                case "arrows" -> {
                    var arrows = world.getEntitiesByClass(ArrowEntity.class, box, e -> true);
                    for (var e : arrows) { e.discard(); removed++; }
                }
                case "xp" -> {
                    var xp = world.getEntitiesByClass(ExperienceOrbEntity.class, box, e -> true);
                    for (var e : xp) { e.discard(); removed++; }
                }
                case "boats" -> {
                    var boats = world.getEntitiesByClass(BoatEntity.class, box, e -> true);
                    for (var e : boats) { e.discard(); removed++; }
                }
                case "minecarts" -> {
                    var minecarts = world.getEntitiesByClass(AbstractMinecartEntity.class, box, e -> true);
                    for (var e : minecarts) { e.discard(); removed++; }
                }
                case "paintings" -> {
                    var paintings = world.getEntitiesByClass(PaintingEntity.class, box, e -> true);
                    for (var e : paintings) { e.discard(); removed++; }
                }
                case "itemframes" -> {
                    var itemFrames = world.getEntitiesByClass(ItemFrameEntity.class, box, e -> true);
                    for (var e : itemFrames) { e.discard(); removed++; }
                }
                case "projectiles" -> {
                    var projectiles = world.getEntitiesByClass(ProjectileEntity.class, box, e -> true);
                    for (var e : projectiles) { e.discard(); removed++; }
                }
                case "all" -> {
                    var all = world.getEntitiesByClass(Entity.class, box, e -> !(e instanceof PlayerEntity));
                    for (var e : all) { e.discard(); removed++; }
                }
                default -> {
                    source.sendError(BuildPaliCoreFabricMod.msg("msg.remove.invalid_type", "type", type));
                    return 0;
                }
            }

            final int finalRemoved = removed;
            source.sendFeedback(() -> BuildPaliCoreFabricMod.msg("msg.remove.complete",
                "type", type, "count", String.valueOf(finalRemoved)), false);
            return 1;
        } catch (Exception e) {
            source.sendError(BuildPaliCoreFabricMod.msg("error.player_only"));
            return 0;
        }
    }
}