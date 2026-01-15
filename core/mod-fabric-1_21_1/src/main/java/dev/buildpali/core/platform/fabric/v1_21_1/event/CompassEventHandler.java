package dev.buildpali.core.platform.fabric.v1_21_1.event;

import net.fabricmc.fabric.api.event.player.AttackBlockCallback;
import net.fabricmc.fabric.api.event.player.UseBlockCallback;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.Items;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.MinecraftServer;
import net.minecraft.util.ActionResult;
import net.minecraft.util.Hand;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.world.World;

/**
 * Handles compass interactions mapping to navigation commands:
 * - Left click (attack) with compass -> /bp nav jumpto <x> <y> <z>
 * - Right click (use) with compass -> /bp nav thru <x> <y> <z>
 *
 * Commands are executed as the player so permission checks apply.
 */
public final class CompassEventHandler {
    private CompassEventHandler() {}

    public static void register() {
        AttackBlockCallback.EVENT.register(CompassEventHandler::onAttackBlock);
        UseBlockCallback.EVENT.register(CompassEventHandler::onUseBlock);
    }

    private static ActionResult onAttackBlock(PlayerEntity player, World world, Hand hand, BlockPos pos, Direction direction) {
        if (world.isClient()) return ActionResult.PASS;
        if (!(player instanceof ServerPlayerEntity serverPlayer)) return ActionResult.PASS;
        if (hand != Hand.MAIN_HAND) return ActionResult.PASS;

        var stack = serverPlayer.getStackInHand(hand);
        if (!stack.isOf(Items.COMPASS)) return ActionResult.PASS;

        MinecraftServer server = serverPlayer.getServer();
        if (server == null) return ActionResult.PASS;

        // Use the clicked block position as the target
        int tx = pos.getX();
        int ty = pos.getY();
        int tz = pos.getZ();

        // Build command with coords and execute as player
        final String cmd = String.format("/bp nav jumpto %d %d %d", tx, ty, tz);
        try {
            server.execute(() -> {
                try {
                    server.getCommandManager().executeWithPrefix(serverPlayer.getCommandSource(), cmd);
                } catch (Throwable ignored) {}
            });
        } catch (Throwable ignored) {}

        // do not send local feedback here — the command executor will send feedback (avoids duplicates)

        return ActionResult.SUCCESS;
    }

    private static ActionResult onUseBlock(PlayerEntity player, World world, Hand hand, BlockHitResult hitResult) {
        if (world.isClient()) return ActionResult.PASS;
        if (!(player instanceof ServerPlayerEntity serverPlayer)) return ActionResult.PASS;
        if (hand != Hand.MAIN_HAND) return ActionResult.PASS;

        var stack = serverPlayer.getStackInHand(hand);
        if (!stack.isOf(Items.COMPASS)) return ActionResult.PASS;

        MinecraftServer server = serverPlayer.getServer();
        if (server == null) return ActionResult.PASS;

        BlockPos pos = hitResult.getBlockPos();
        int tx = pos.getX();
        int ty = pos.getY();
        int tz = pos.getZ();

        final String cmd = String.format("/bp nav thru %d %d %d", tx, ty, tz);
        try {
            server.execute(() -> {
                try {
                    server.getCommandManager().executeWithPrefix(serverPlayer.getCommandSource(), cmd);
                } catch (Throwable ignored) {}
            });
        } catch (Throwable ignored) {}

        // do not send local feedback here — the command executor will send feedback (avoids duplicates)

        return ActionResult.SUCCESS;
    }
}
