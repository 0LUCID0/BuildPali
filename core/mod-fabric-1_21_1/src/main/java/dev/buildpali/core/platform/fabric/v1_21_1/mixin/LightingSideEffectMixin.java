package dev.buildpali.core.platform.fabric.v1_21_1.mixin;

import dev.buildpali.core.platform.fabric.v1_21_1.util.PlacementPhysics;
import net.minecraft.server.world.ServerLightingProvider;
import net.minecraft.util.math.BlockPos;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Lighting side effect off or delayed ({@code /bp system performance lighting}): the light check a chunk
 * queues for every changed block, whatever the setBlockState flags, is dropped while BuildPali
 * places a block for that player. Thread-local and per call, like the other suppressions.
 */
@Mixin(ServerLightingProvider.class)
public abstract class LightingSideEffectMixin {

    @Inject(method = "checkBlock", at = @At("HEAD"), cancellable = true, require = 1)
    private void buildpali$skipLightCheck(BlockPos pos, CallbackInfo ci) {
        if (PlacementPhysics.dropLighting()) ci.cancel();
    }
}
