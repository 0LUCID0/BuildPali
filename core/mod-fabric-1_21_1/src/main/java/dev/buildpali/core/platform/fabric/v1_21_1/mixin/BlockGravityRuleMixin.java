package dev.buildpali.core.platform.fabric.v1_21_1.mixin;

import dev.buildpali.core.platform.fabric.v1_21_1.service.BuildRules;
import net.minecraft.block.BlockState;
import net.minecraft.block.FallingBlock;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.random.Random;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * With {@code buildpaliDoBlockGravity} off, a falling block's tick does nothing: sand and
 * gravel stay where they are put. Only cancels, so other mods' hooks here still stack.
 */
@Mixin(FallingBlock.class)
public abstract class BlockGravityRuleMixin {

    @Inject(method = "scheduledTick", at = @At("HEAD"), cancellable = true, require = 1)
    private void buildpali$holdStill(BlockState state, ServerWorld world, BlockPos pos, Random random, CallbackInfo ci) {
        if (!BuildRules.get(world.getGameRules(), BuildRules.BLOCK_GRAVITY, true)) {
            ci.cancel();
        }
    }
}
