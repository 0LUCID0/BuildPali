package dev.buildpali.core.platform.fabric.v1_21_1.mixin;

import dev.buildpali.core.platform.fabric.v1_21_1.event.LongRangeClickHandler;
import net.minecraft.network.packet.c2s.play.HandSwingC2SPacket;
import net.minecraft.server.network.ServerPlayNetworkHandler;
import net.minecraft.server.network.ServerPlayerEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * A left click into the air sends nothing but the arm swing, so this is where the server
 * learns of it (WorldEdit hooks the same packet). Runs on the server thread: the handler
 * re-dispatches the packet there before its body, and this injects at the end of the body.
 */
@Mixin(ServerPlayNetworkHandler.class)
public abstract class HandSwingMixin {

    @Shadow public ServerPlayerEntity player;

    @Inject(method = "onHandSwing", at = @At("TAIL"), require = 1)
    private void buildpali$longRangeLeftClick(HandSwingC2SPacket packet, CallbackInfo ci) {
        LongRangeClickHandler.onSwing(this.player, packet.getHand());
    }
}
