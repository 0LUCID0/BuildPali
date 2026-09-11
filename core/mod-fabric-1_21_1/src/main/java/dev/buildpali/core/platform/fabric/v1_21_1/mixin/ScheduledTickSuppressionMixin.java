package dev.buildpali.core.platform.fabric.v1_21_1.mixin;

import dev.buildpali.core.platform.fabric.v1_21_1.util.PlacementPhysics;
import net.minecraft.world.tick.OrderedTick;
import net.minecraft.world.tick.WorldTickScheduler;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Drops block and fluid ticks scheduled while BuildPali places a block with physics off
 * ({@link PlacementPhysics#withoutScheduledTicks}). Sand, water, lava and friends schedule
 * their tick from onBlockAdded whatever the setBlockState flags, so flags alone can't
 * stop a paste from collapsing or flooding. Thread-local and per call: nothing else on
 * the server is affected.
 */
@Mixin(WorldTickScheduler.class)
public abstract class ScheduledTickSuppressionMixin {

    @Inject(method = "scheduleTick", at = @At("HEAD"), cancellable = true, require = 1)
    private void buildpali$dropTicksDuringPlacement(OrderedTick<?> tick, CallbackInfo ci) {
        if (PlacementPhysics.suppressing()) {
            ci.cancel();
        }
    }
}
