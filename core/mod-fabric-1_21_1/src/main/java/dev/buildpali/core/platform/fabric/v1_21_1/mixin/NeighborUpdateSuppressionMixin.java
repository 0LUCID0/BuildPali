package dev.buildpali.core.platform.fabric.v1_21_1.mixin;

import dev.buildpali.core.platform.fabric.v1_21_1.util.PlacementPhysics;
import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Drops neighbor updates raised while BuildPali places a block with physics off
 * ({@link PlacementPhysics#withoutPhysics}). Placement itself skips them through its
 * setBlockState flags; these are the ones a block raises on its own from onBlockAdded
 * or onStateReplaced (redstone wire, rails, observers...). Left running, they rewrite
 * cells the edit never touched, which history can't put back. Thread-local and per
 * call: nothing else on the server is affected.
 */
@Mixin(ServerWorld.class)
public abstract class NeighborUpdateSuppressionMixin {

    @Inject(method = "updateNeighborsAlways", at = @At("HEAD"), cancellable = true, require = 1)
    private void buildpali$quietAlways(BlockPos pos, Block sourceBlock, CallbackInfo ci) {
        if (PlacementPhysics.dropNeighborUpdates()) ci.cancel();
    }

    @Inject(method = "updateNeighborsExcept", at = @At("HEAD"), cancellable = true, require = 1)
    private void buildpali$quietExcept(BlockPos pos, Block sourceBlock, Direction direction, CallbackInfo ci) {
        if (PlacementPhysics.dropNeighborUpdates()) ci.cancel();
    }

    @Inject(method = "updateNeighbor(Lnet/minecraft/util/math/BlockPos;Lnet/minecraft/block/Block;Lnet/minecraft/util/math/BlockPos;)V",
            at = @At("HEAD"), cancellable = true, require = 1)
    private void buildpali$quietOne(BlockPos pos, Block sourceBlock, BlockPos sourcePos, CallbackInfo ci) {
        if (PlacementPhysics.dropNeighborUpdates()) ci.cancel();
    }

    @Inject(method = "updateNeighbor(Lnet/minecraft/block/BlockState;Lnet/minecraft/util/math/BlockPos;Lnet/minecraft/block/Block;Lnet/minecraft/util/math/BlockPos;Z)V",
            at = @At("HEAD"), cancellable = true, require = 1)
    private void buildpali$quietOneState(BlockState state, BlockPos pos, Block sourceBlock, BlockPos sourcePos,
                                         boolean notify, CallbackInfo ci) {
        if (PlacementPhysics.dropNeighborUpdates()) ci.cancel();
    }
}
