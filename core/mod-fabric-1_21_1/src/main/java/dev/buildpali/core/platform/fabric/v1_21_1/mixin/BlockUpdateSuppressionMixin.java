package dev.buildpali.core.platform.fabric.v1_21_1.mixin;

import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.BlockPos;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import dev.buildpali.core.platform.fabric.v1_21_1.util.BlockUpdateSuppressor;

/**
 * Mixin to suppress block updates during BuildPali placement operations.
 * This prevents physics updates (sand falling, torches breaking, etc.)
 * across tick boundaries during multi-tick placements.
 */
@Mixin(ServerWorld.class)
public abstract class BlockUpdateSuppressionMixin {

    /**
     * Intercepts neighbor block updates and cancels them if suppression is active.
     */
    @Inject(method = "updateNeighbor(Lnet/minecraft/util/math/BlockPos;Lnet/minecraft/block/Block;Lnet/minecraft/util/math/BlockPos;)V",
            at = @At("HEAD"),
            cancellable = true)
    private void buildpali$onUpdateNeighbor(BlockPos pos, net.minecraft.block.Block sourceBlock, BlockPos sourcePos, CallbackInfo ci) {
        if (BlockUpdateSuppressor.isSuppressionActive()) {
            ci.cancel();
        }
    }

    /**
     * Intercepts block state neighbor updates and cancels them if suppression is active.
     */
    @Inject(method = "updateNeighborsAlways", at = @At("HEAD"), cancellable = true)
    private void buildpali$onUpdateNeighborsAlways(BlockPos pos, net.minecraft.block.Block block, CallbackInfo ci) {
        if (BlockUpdateSuppressor.isSuppressionActive()) {
            ci.cancel();
        }
    }
}
