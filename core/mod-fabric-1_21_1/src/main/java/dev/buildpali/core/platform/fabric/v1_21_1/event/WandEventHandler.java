package dev.buildpali.core.platform.fabric.v1_21_1.event;

import dev.buildpali.api.world.BlockPos3i;
import dev.buildpali.core.platform.fabric.v1_21_1.BuildPaliCoreFabricMod;
import net.fabricmc.fabric.api.event.player.AttackBlockCallback;
import net.fabricmc.fabric.api.event.player.UseBlockCallback;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.Items;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.util.ActionResult;
import net.minecraft.util.Hand;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.world.World;
import dev.buildpali.api.world.BlockPos3i;

/**
 * Handles wand (wooden axe) interactions for selection.
 * - Left click: set pos1
 * - Right click: set pos2
 */
public class WandEventHandler {

    public static void register() {
        // Server-side: Left click (attack) = pos1
        AttackBlockCallback.EVENT.register(WandEventHandler::onAttackBlock);
        // Server-side: Right click (use) = pos2 (on block)
        UseBlockCallback.EVENT.register(WandEventHandler::onUseBlock);
    }

    /**
     * Left click with wand = set pos1
     */
    private static ActionResult onAttackBlock(PlayerEntity player, World world, Hand hand, BlockPos pos, Direction direction) {
        if (world.isClient()) {
            return ActionResult.PASS;
        }

        if (!(player instanceof ServerPlayerEntity serverPlayer)) {
            return ActionResult.PASS;
        }

        if (hand != Hand.MAIN_HAND) {
            return ActionResult.PASS;
        }

        // Only wooden axe acts as wand here (compass handled by CompassEventHandler)
        if (!serverPlayer.getStackInHand(hand).isOf(Items.WOODEN_AXE)) {
            return ActionResult.PASS;
        }

        // New coordinate we intend to set
        BlockPos3i newPos = BlockPos3i.of(pos.getX(), pos.getY(), pos.getZ());
        String playerId = serverPlayer.getUuidAsString();

        // ── Interactive selection mode (sphere/cylinder/ellipsoid) ──
        if (dev.buildpali.core.platform.fabric.v1_21_1.command.categories.SelCommands
                .handleInteractiveClick(playerId, newPos, true, serverPlayer)) {
            return ActionResult.SUCCESS;
        }

        // Attempt to set pos1; only notify if an actual change occurred
        boolean changed = BuildPaliCoreFabricMod.setPlayerPos1(playerId, newPos);
        if (changed) {
            BuildPaliCoreFabricMod.sendCompassMessage(serverPlayer, "msg.pos1.set",
                "x", String.valueOf(pos.getX()), "y", String.valueOf(pos.getY()), "z", String.valueOf(pos.getZ()));
            // Show selection info if both positions are set
            showSelectionInfo(serverPlayer, playerId);
        }

        return ActionResult.SUCCESS; // Prevent block breaking
    }

    /**
     * Right click with wand = set pos2 (on block)
     */
    private static ActionResult onUseBlock(PlayerEntity player, World world, Hand hand, BlockHitResult hitResult) {
        if (world.isClient()) {
            return ActionResult.PASS;
        }

        if (!(player instanceof ServerPlayerEntity serverPlayer)) {
            return ActionResult.PASS;
        }

        if (hand != Hand.MAIN_HAND) {
            return ActionResult.PASS;
        }

        // Only wooden axe acts as wand here (compass handled by CompassEventHandler)
        if (!serverPlayer.getStackInHand(hand).isOf(Items.WOODEN_AXE)) {
            return ActionResult.PASS;
        }

        // New coordinate we intend to set
        BlockPos pos = hitResult.getBlockPos();
        BlockPos3i newPos = BlockPos3i.of(pos.getX(), pos.getY(), pos.getZ());
        String playerId = serverPlayer.getUuidAsString();

        // ── Interactive selection mode (sphere/cylinder/ellipsoid) ──
        if (dev.buildpali.core.platform.fabric.v1_21_1.command.categories.SelCommands
                .handleInteractiveClick(playerId, newPos, false, serverPlayer)) {
            return ActionResult.SUCCESS;
        }

        // Attempt to set pos2; only notify if an actual change occurred
        boolean changed2 = BuildPaliCoreFabricMod.setPlayerPos2(playerId, newPos);
        if (changed2) {
            BuildPaliCoreFabricMod.sendCompassMessage(serverPlayer, "msg.pos2.set",
                "x", String.valueOf(pos.getX()), "y", String.valueOf(pos.getY()), "z", String.valueOf(pos.getZ()));
            // Show selection info if both positions are set
            showSelectionInfo(serverPlayer, playerId);
        }

        return ActionResult.SUCCESS; // Prevent block interaction
    }

    /**
     * Show selection info (detailed) if selection is complete
     */
    private static void showSelectionInfo(ServerPlayerEntity player, String playerId) {
        var selection = BuildPaliCoreFabricMod.getPlayerSelection(playerId);
        if (selection != null && selection.isComplete()) {
            BlockPos3i p1 = selection.getPos1();
            BlockPos3i p2 = selection.getPos2();
            if (p1 != null && p2 != null) {
                int sizeX = Math.abs(p2.getX() - p1.getX()) + 1;
                int sizeY = Math.abs(p2.getY() - p1.getY()) + 1;
                int sizeZ = Math.abs(p2.getZ() - p1.getZ()) + 1;
                long blocks = (long) sizeX * sizeY * sizeZ;
                // Send detailed selection info: coordinates, sizes, block count
                BuildPaliCoreFabricMod.sendCompassMessage(player, "msg.sel.info",
                    "x1", String.valueOf(p1.getX()), "y1", String.valueOf(p1.getY()), "z1", String.valueOf(p1.getZ()),
                    "x2", String.valueOf(p2.getX()), "y2", String.valueOf(p2.getY()), "z2", String.valueOf(p2.getZ()),
                    "sizeX", String.valueOf(sizeX), "sizeY", String.valueOf(sizeY), "sizeZ", String.valueOf(sizeZ),
                    "blocks", String.valueOf(blocks));
             }
         }
     }
 }


