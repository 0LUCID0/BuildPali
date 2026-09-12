package dev.buildpali.core.platform.fabric.v1_21_1.mixin;

import dev.buildpali.core.platform.fabric.v1_21_1.service.Capabilities;
import net.minecraft.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Phantom (Axiom's capability): a player with it on sets nothing off by touch — pressure
 * plates and tripwires don't see them, and stepping or landing effects (farmland, turtle
 * eggs, redstone ore, sculk) don't happen — the same hooks vanilla uses for sneaking.
 */
@Mixin(Entity.class)
public abstract class PhantomCapabilityMixin {

    @Inject(method = "canAvoidTraps", at = @At("HEAD"), cancellable = true, require = 1)
    private void buildpali$phantomTraps(CallbackInfoReturnable<Boolean> cir) {
        if (Capabilities.phantom((Entity) (Object) this)) cir.setReturnValue(true);
    }

    @Inject(method = "bypassesSteppingEffects", at = @At("HEAD"), cancellable = true, require = 1)
    private void buildpali$phantomSteps(CallbackInfoReturnable<Boolean> cir) {
        if (Capabilities.phantom((Entity) (Object) this)) cir.setReturnValue(true);
    }

    @Inject(method = "bypassesLandingEffects", at = @At("HEAD"), cancellable = true, require = 1)
    private void buildpali$phantomLanding(CallbackInfoReturnable<Boolean> cir) {
        if (Capabilities.phantom((Entity) (Object) this)) cir.setReturnValue(true);
    }
}
