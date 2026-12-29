package dev.buildpali.gui.platform.fabric.v1_21_1.client.input;

import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.ClientPermissionStore;
import dev.buildpali.gui.integration.GuiEditorPackets;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.accessor.MinecraftClientAccessor;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.CapabilityState;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.event.player.UseBlockCallback;
import net.fabricmc.fabric.api.event.player.UseItemCallback;
import net.minecraft.item.BlockItem;
import net.minecraft.item.ItemStack;
import net.minecraft.util.ActionResult;
import net.minecraft.util.Hand;
import net.minecraft.util.TypedActionResult;
import net.minecraft.util.math.BlockPos;

/**
 * The capabilities' client side: clicks for Replace Mode, Force Place, Tinker and Angel Placement become
 * editor packets (the vanilla click is cancelled, so nothing is placed twice), and Fast Place
 * clears the item-use cooldown each tick. Bulldozer lives in a mixin.
 */
public final class CapabilityClient {

    private CapabilityClient() {}

    public static void register() {
        UseBlockCallback.EVENT.register((player, world, hand, hit) -> {
            if (!world.isClient || hand != Hand.MAIN_HAND) return ActionResult.PASS;
            ItemStack held = player.getStackInHand(hand);
            if (CapabilityState.tinker && held.isEmpty() && !ClientPermissionStore.modeLocked()) {
                GuiEditorPackets.capTinker(hit.getBlockPos(), player.isSneaking());
                player.swingHand(hand);
                return ActionResult.FAIL;
            }
            if (CapabilityState.replaceMode && held.getItem() instanceof BlockItem && player.isCreative()) {
                GuiEditorPackets.capReplace(hit.getBlockPos(), hit.getSide());
                player.swingHand(hand);
                return ActionResult.FAIL;
            }
            if (CapabilityState.forcePlace && held.getItem() instanceof BlockItem && player.isCreative() && !player.isSneaking()) {
                GuiEditorPackets.capForce(hit.getBlockPos(), hit.getSide());
                player.swingHand(hand);
                return ActionResult.FAIL;
            }
            return ActionResult.PASS;
        });
        UseItemCallback.EVENT.register((player, world, hand) -> {
            ItemStack held = player.getStackInHand(hand);
            if (!world.isClient || hand != Hand.MAIN_HAND) return TypedActionResult.pass(held);
            BlockPos at = CapabilityState.angelTarget();
            if (at == null) return TypedActionResult.pass(held);
            GuiEditorPackets.capAngel(at);
            player.swingHand(hand);
            return TypedActionResult.fail(held);
        });
        ClientTickEvents.END_CLIENT_TICK.register(mc -> {
            if (CapabilityState.fastPlace && mc.player != null && mc.player.isCreative()
                    && mc instanceof MinecraftClientAccessor acc && acc.buildpali$getItemUseCooldown() > 0) {
                acc.buildpali$setItemUseCooldown(0);
            }
        });
    }
}
