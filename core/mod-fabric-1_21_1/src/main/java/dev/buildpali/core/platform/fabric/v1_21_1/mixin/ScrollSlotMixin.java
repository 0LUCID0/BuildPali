package dev.buildpali.core.platform.fabric.v1_21_1.mixin;

import dev.buildpali.core.platform.fabric.v1_21_1.service.macro.ScrollActions;
import net.minecraft.network.packet.c2s.play.UpdateSelectedSlotC2SPacket;
import net.minecraft.network.packet.s2c.play.UpdateSelectedSlotS2CPacket;
import net.minecraft.server.network.ServerPlayNetworkHandler;
import net.minecraft.server.network.ServerPlayerEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * FastAsyncWorldEdit's /scroll: the mouse wheel reaches the server only as a hotbar change.
 * With a scroll action on the held tool, a one-slot change goes to the tool instead, and the
 * player is sent back to the slot they had. Injected after the handler's move to the server
 * thread, before it sets the slot.
 */
@Mixin(ServerPlayNetworkHandler.class)
public abstract class ScrollSlotMixin {

    @Shadow public ServerPlayerEntity player;

    @Inject(method = "onUpdateSelectedSlot", at = @At(value = "INVOKE",
        target = "Lnet/minecraft/network/NetworkThreadUtils;forceMainThread(Lnet/minecraft/network/packet/Packet;Lnet/minecraft/network/listener/PacketListener;Lnet/minecraft/server/world/ServerWorld;)V",
        shift = At.Shift.AFTER), cancellable = true, require = 1)
    private void buildpali$scroll(UpdateSelectedSlotC2SPacket packet, CallbackInfo ci) {
        int from = this.player.getInventory().selectedSlot;
        if (ScrollActions.onSlotChange(this.player, from, packet.getSelectedSlot())) {
            this.player.networkHandler.sendPacket(new UpdateSelectedSlotS2CPacket(from));
            ci.cancel();
        }
    }
}
