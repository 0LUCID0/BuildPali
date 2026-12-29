package dev.buildpali.core.platform.fabric.v1_21_1.event;

import dev.buildpali.core.platform.fabric.v1_21_1.service.system.PermissionService;
import dev.buildpali.api.world.BlockPos3i;
import dev.buildpali.core.logic.brush.BrushManager;
import dev.buildpali.core.logic.brush.BrushTool;
import dev.buildpali.core.platform.fabric.v1_21_1.BuildPaliCoreFabricMod;
import dev.buildpali.core.platform.fabric.v1_21_1.command.executor.BrushApplyExecutor;
import net.fabricmc.fabric.api.event.player.UseBlockCallback;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.registry.Registries;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.util.ActionResult;
import net.minecraft.util.Hand;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import dev.buildpali.core.platform.fabric.v1_21_1.service.ToolTrace;
import dev.buildpali.core.platform.fabric.v1_21_1.service.WandItems;
import dev.buildpali.core.platform.fabric.v1_21_1.util.ActionTrace;
import net.minecraft.util.math.Direction;

/**
 * Handles brush tool interactions.
 * When a player right-clicks with a brush-bound item, applies the brush.
 *
 * <p>The edit is routed through {@link BrushApplyExecutor} (→ AsyncEditSession →
 * batch queue → HistoryAwareBatchQueue) so brush strokes are batched and
 * undoable — the same non-destructive path the editor GUI uses.</p>
 */
public class BrushEventHandler {

    /**
     * Appended to an item id for its left-click brush (FastAsyncWorldEdit's /secondary); the
     * plain item id is its right-click brush.
     */
    public static final String SECONDARY = "#secondary";

    public static void register() {
        UseBlockCallback.EVENT.register(BrushEventHandler::onUseBlock);
        net.fabricmc.fabric.api.event.player.AttackBlockCallback.EVENT.register(BrushEventHandler::onAttackBlock);
    }

    /** A left click with an item that has a left-click brush: the brush, instead of breaking the block. */
    private static ActionResult onAttackBlock(PlayerEntity player, World world, Hand hand, BlockPos pos, Direction direction) {
        if (world.isClient() || !(player instanceof ServerPlayerEntity serverPlayer) || hand != Hand.MAIN_HAND) {
            return ActionResult.PASS;
        }
        if (!PermissionService.mayUse(serverPlayer, "buildpali.brush")) return ActionResult.PASS;   // survival, or no permission: the plain item
        ItemStack heldItem = serverPlayer.getStackInHand(hand);
        BrushManager brushManager = BuildPaliCoreFabricMod.getBrushManager();
        if (heldItem.isEmpty() || brushManager == null) return ActionResult.PASS;
        String itemId = Registries.ITEM.getId(heldItem.getItem()).toString();
        BrushTool brush = brushManager.getPlayerBrush(serverPlayer.getUuidAsString(), itemId + SECONDARY);
        if (brush == null) return ActionResult.PASS;
        ActionTrace.note(serverPlayer, true, "left brush " + brush.getBrushId(), pos);
        BrushApplyExecutor.applyAt(serverPlayer, brush, BlockPos3i.of(pos.getX(), pos.getY(), pos.getZ()));
        return ActionResult.SUCCESS;   // the block isn't broken
    }

    private static ActionResult onUseBlock(PlayerEntity player, World world, Hand hand, BlockHitResult hitResult) {
        if (world.isClient() || !(player instanceof ServerPlayerEntity serverPlayer)) {
            return ActionResult.PASS;
        }
        if (!PermissionService.mayUse(serverPlayer, "buildpali.brush")) return ActionResult.PASS;   // survival, or no permission: the plain item
        if (hand != Hand.MAIN_HAND) {
            return ActionResult.PASS;
        }

        ItemStack heldItem = serverPlayer.getStackInHand(hand);
        if (heldItem.isEmpty()) {
            return ActionResult.PASS;
        }
        // Skip wand when active (configured wand or SEL_WAND tool)
        if (WandItems.isSelWand(serverPlayer, heldItem) && WandEventHandler.wandActive(serverPlayer)) {
            return ActionResult.PASS;
        }

        BrushManager brushManager = BuildPaliCoreFabricMod.getBrushManager();
        if (brushManager == null) {
            return ActionResult.PASS;
        }

        String playerId = serverPlayer.getUuidAsString();
        String itemId = Registries.ITEM.getId(heldItem.getItem()).toString();

        BrushTool brush = brushManager.getPlayerBrush(playerId, itemId);
        if (brush == null) {
            return ActionResult.PASS;
        }

        // the player's /bp tool target and targetoffset (FastAsyncWorldEdit's //target, //targetoffset)
        BlockPos hitPos = ToolTrace.brushTarget(serverPlayer, hitResult);
        if (hitPos == null) hitPos = hitResult.getBlockPos();
        ActionTrace.note(serverPlayer, false, "brush " + brush.getBrushId(), hitPos);
        int placed = BrushApplyExecutor.applyAt(
            serverPlayer, brush, BlockPos3i.of(hitPos.getX(), hitPos.getY(), hitPos.getZ()));
        if (placed > 0) {   // 0: queued behind the player's running edit, or nothing to place
            serverPlayer.sendMessage(BuildPaliCoreFabricMod.msg("msg.brush.applied",
                "count", String.valueOf(placed)), false);
        }

        return ActionResult.SUCCESS;
    }
}
