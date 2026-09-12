package dev.buildpali.core.platform.fabric.v1_21_1.mixin;

import dev.buildpali.core.platform.fabric.v1_21_1.service.Capabilities;
import net.minecraft.block.Block;
import net.minecraft.world.World;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

/**
 * No Updates: inside a player's quiet placement or break, block writes skip shape updates
 * (the neighbours' "does this still fit" pass). Neighbour updates and scheduled ticks are
 * dropped by the physics-off scope the same placement opens.
 */
@Mixin(World.class)
public abstract class NoUpdatesFlagsMixin {

    @ModifyVariable(method = "setBlockState(Lnet/minecraft/util/math/BlockPos;Lnet/minecraft/block/BlockState;II)Z",
            at = @At("HEAD"), argsOnly = true, ordinal = 0, require = 1)
    private int buildpali$quietFlags(int flags) {
        return Capabilities.quiet() ? (flags | Block.FORCE_STATE) & ~Block.NOTIFY_NEIGHBORS : flags;
    }
}
