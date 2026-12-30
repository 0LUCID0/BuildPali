package dev.buildpali.core.platform.fabric.v1_21_1.event;

import dev.buildpali.core.platform.fabric.v1_21_1.service.system.PermissionService;
import dev.buildpali.core.platform.fabric.v1_21_1.service.WandItems;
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
 * - Left click (attack) with compass -> /bp navigate jumpto <x> <y> <z>
 * - Right click (use) with compass -> /bp navigate through <x> <y> <z>
 *
 * Clicks into the air reach far blocks through {@link LongRangeClickHandler}.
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
        if (!PermissionService.mayUse(serverPlayer, PermissionService.NAVIGATE_NODE)) return ActionResult.PASS;   // survival, or no permission: the plain item
        if (hand != Hand.MAIN_HAND) return ActionResult.PASS;
        if (!WandItems.isNavWand(serverPlayer, serverPlayer.getStackInHand(hand))) return ActionResult.PASS;
        navigate(serverPlayer, pos, true);
        return ActionResult.SUCCESS;
    }

    private static ActionResult onUseBlock(PlayerEntity player, World world, Hand hand, BlockHitResult hitResult) {
        if (world.isClient()) return ActionResult.PASS;
        if (!(player instanceof ServerPlayerEntity serverPlayer)) return ActionResult.PASS;
        if (!PermissionService.mayUse(serverPlayer, PermissionService.NAVIGATE_NODE)) return ActionResult.PASS;   // survival, or no permission: the plain item
        if (hand != Hand.MAIN_HAND) return ActionResult.PASS;
        if (!WandItems.isNavWand(serverPlayer, serverPlayer.getStackInHand(hand))) return ActionResult.PASS;
        navigate(serverPlayer, hitResult.getBlockPos(), false);
        return ActionResult.SUCCESS;
    }

    /**
     * Left: jump to {@code pos}; right: pass through the wall towards it. The command sends
     * its own feedback (none here, to avoid duplicates).
     */
    public static void navigate(ServerPlayerEntity player, BlockPos pos, boolean left) {
        MinecraftServer server = player.getServer();
        if (server == null) return;
        final String cmd = String.format("/bp navigate %s %d %d %d", left ? "jumpto" : "through",
                pos.getX(), pos.getY(), pos.getZ());
        try {
            server.execute(() -> {
                try {
                    server.getCommandManager().executeWithPrefix(player.getCommandSource(), cmd);
                } catch (Throwable ignored) {}
            });
        } catch (Throwable ignored) {}
    }
}
