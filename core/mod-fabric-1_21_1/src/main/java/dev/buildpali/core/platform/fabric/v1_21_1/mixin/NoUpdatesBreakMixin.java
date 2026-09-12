package dev.buildpali.core.platform.fabric.v1_21_1.mixin;

import dev.buildpali.core.platform.fabric.v1_21_1.service.Capabilities;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.network.ServerPlayerInteractionManager;
import net.minecraft.util.math.BlockPos;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * No Updates (Axiom's capability), breaking: a block the player breaks leaves its
 * neighbours as they are — a torch on it stays, water beside it doesn't flow in.
 */
@Mixin(ServerPlayerInteractionManager.class)
public abstract class NoUpdatesBreakMixin {

    @Shadow @Final protected ServerPlayerEntity player;

    @Inject(method = "tryBreakBlock", at = @At("HEAD"), require = 1)
    private void buildpali$quietStart(BlockPos pos, CallbackInfoReturnable<Boolean> cir) {
        if (Capabilities.noUpdates(this.player)) Capabilities.beginQuiet();
    }

    @Inject(method = "tryBreakBlock", at = @At("RETURN"), require = 1)
    private void buildpali$quietEnd(BlockPos pos, CallbackInfoReturnable<Boolean> cir) {
        if (Capabilities.noUpdates(this.player)) Capabilities.endQuiet();
    }
}
