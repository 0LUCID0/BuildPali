package dev.buildpali.gui.platform.fabric.v1_21_1.client.mixin;

import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.CapabilityState;
import net.minecraft.client.MinecraftClient;
import net.minecraft.entity.player.PlayerEntity;
import org.objectweb.asm.Opcodes;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * No Clip, this client's side: the local player, flying, moves through blocks. The server's
 * side (so it accepts those moves) is core's NoClipCapabilityMixin.
 */
@Mixin(PlayerEntity.class)
public abstract class ClientNoClipMixin {

    @Inject(method = "tick", at = @At(value = "FIELD", target = "Lnet/minecraft/entity/player/PlayerEntity;noClip:Z",
            opcode = Opcodes.PUTFIELD, shift = At.Shift.AFTER), require = 1)
    private void buildpali$clientNoClip(CallbackInfo ci) {
        PlayerEntity self = (PlayerEntity) (Object) this;
        if (CapabilityState.noClip && self.getAbilities().flying && self == MinecraftClient.getInstance().player) {
            self.noClip = true;
        }
    }
}
