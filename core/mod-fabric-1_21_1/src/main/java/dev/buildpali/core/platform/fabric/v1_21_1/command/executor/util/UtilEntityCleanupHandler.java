package dev.buildpali.core.platform.fabric.v1_21_1.command.executor.util;

import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.context.CommandContext;
import dev.buildpali.api.world.BlockPos3i;
import dev.buildpali.core.platform.fabric.v1_21_1.BuildPaliCoreFabricMod;
import dev.buildpali.core.platform.fabric.v1_21_1.service.EditLimits;
import dev.buildpali.core.platform.fabric.v1_21_1.service.EntityHistory;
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
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Vec3d;

/**
 * Handles mob and entity cleanup commands.
 */
public final class UtilEntityCleanupHandler {
    private UtilEntityCleanupHandler() {}

    public static int executeRemoveMobs(CommandContext<ServerCommandSource> ctx, int radius, String flags) {
        return executeRemoveMobs(ctx, radius, flags, null);
    }

    public static int executeRemoveMobs(CommandContext<ServerCommandSource> ctx, int radius, String flags, BlockPos3i center) {
        ServerCommandSource source = ctx.getSource();
        try {
            ServerPlayerEntity player = source.getPlayerOrThrow();
            var world = source.getWorld();
            Vec3d c = center != null
                ? new Vec3d(center.getX() + 0.5, center.getY() + 0.5, center.getZ() + 0.5)
                : player.getPos();

            double searchRadius = radius <= 0 ? EditLimits.of(ctx.getSource()).maxSearchRadius() : radius;
            var box = new Box(
                c.x - searchRadius, c.y - searchRadius, c.z - searchRadius,
                c.x + searchRadius, c.y + searchRadius, c.z + searchRadius
            );

            List<Entity> found = new ArrayList<>(world.getEntitiesByClass(MobEntity.class, box, e -> e instanceof HostileEntity));
            if (flags.contains("-r")) found.addAll(world.getEntitiesByClass(ArmorStandEntity.class, box, e -> true));

            final int finalRemoved = EntityHistory.remove(player, found, "Remove mobs");
            source.sendFeedback(() -> BuildPaliCoreFabricMod.msg("msg.removemobs.complete",
                "count", String.valueOf(finalRemoved)), false);
            return 1;
        } catch (Exception e) {
            source.sendError(BuildPaliCoreFabricMod.msg("error.player_only"));
            return 0;
        }
    }

    public static int executeRemove(CommandContext<ServerCommandSource> ctx) {
        return executeRemove(ctx, EditLimits.of(ctx.getSource()).maxSearchRadius(), null);
    }

    public static int executeRemove(CommandContext<ServerCommandSource> ctx, BlockPos3i center) {
        return executeRemove(ctx, EditLimits.of(ctx.getSource()).maxSearchRadius(), center);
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
            double searchRadius = radius <= 0 ? EditLimits.of(ctx.getSource()).maxSearchRadius() : radius;

            var box = new Box(
                c.x - searchRadius, c.y - searchRadius, c.z - searchRadius,
                c.x + searchRadius, c.y + searchRadius, c.z + searchRadius
            );

            Class<? extends Entity> kind = switch (type) {
                case "items" -> ItemEntity.class;
                case "arrows" -> ArrowEntity.class;
                case "xp" -> ExperienceOrbEntity.class;
                case "boats" -> BoatEntity.class;
                case "minecarts" -> AbstractMinecartEntity.class;
                case "paintings" -> PaintingEntity.class;
                case "itemframes" -> ItemFrameEntity.class;
                case "projectiles" -> ProjectileEntity.class;
                case "all" -> Entity.class;
                default -> null;
            };
            if (kind == null) {
                source.sendError(BuildPaliCoreFabricMod.msg("msg.remove.invalid_type", "type", type));
                return 0;
            }

            final int finalRemoved = EntityHistory.remove(player,
                world.getEntitiesByClass(kind, box, e -> !(e instanceof PlayerEntity)), "Remove " + type);
            source.sendFeedback(() -> BuildPaliCoreFabricMod.msg("msg.remove.complete",
                "type", type, "count", String.valueOf(finalRemoved)), false);
            return 1;
        } catch (Exception e) {
            source.sendError(BuildPaliCoreFabricMod.msg("error.player_only"));
            return 0;
        }
    }
}