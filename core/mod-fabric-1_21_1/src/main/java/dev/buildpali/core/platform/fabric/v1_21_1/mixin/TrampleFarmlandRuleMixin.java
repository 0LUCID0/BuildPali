package dev.buildpali.core.platform.fabric.v1_21_1.mixin;

import dev.buildpali.core.platform.fabric.v1_21_1.service.BuildRules;
import net.minecraft.block.BlockState;
import net.minecraft.block.FarmlandBlock;
import net.minecraft.entity.Entity;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * With {@code buildpaliDoTrampleFarmland} off, nothing tramples farmland. {@code setToDirt}
 * gets an entity only from a landing; the block's own reasons (dried out, covered) pass a
 * null entity and still apply. The landing itself (fall damage) is untouched.
 */
@Mixin(FarmlandBlock.class)
public abstract class TrampleFarmlandRuleMixin {

    @Inject(method = "setToDirt", at = @At("HEAD"), cancellable = true, require = 1)
    private static void buildpali$noTrample(Entity entity, BlockState state, World world, BlockPos pos, CallbackInfo ci) {
        if (entity != null && !world.isClient
                && !BuildRules.get(world.getGameRules(), BuildRules.TRAMPLE_FARMLAND, true)) {
            ci.cancel();
        }
    }
}
