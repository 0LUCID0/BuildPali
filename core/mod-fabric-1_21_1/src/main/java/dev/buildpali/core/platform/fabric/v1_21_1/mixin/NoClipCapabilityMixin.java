package dev.buildpali.core.platform.fabric.v1_21_1.mixin;

import dev.buildpali.core.platform.fabric.v1_21_1.service.Capabilities;
import net.minecraft.entity.player.PlayerEntity;
import org.objectweb.asm.Opcodes;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * No Clip (Axiom's capability): a flying player with it on passes through blocks, like a
 * spectator. The player's tick resets {@code noClip} to "is spectator"; this sets it again
 * right after, so the server takes the moves (its move check skips no-clip players).
 */
@Mixin(PlayerEntity.class)
public abstract class NoClipCapabilityMixin {

    @Inject(method = "tick", at = @At(value = "FIELD", target = "Lnet/minecraft/entity/player/PlayerEntity;noClip:Z",
            opcode = Opcodes.PUTFIELD, shift = At.Shift.AFTER), require = 1)
    private void buildpali$noClip(CallbackInfo ci) {
        PlayerEntity self = (PlayerEntity) (Object) this;
        if (self.getAbilities().flying && Capabilities.noClip(self)) {
            self.noClip = true;
        }
    }
}
