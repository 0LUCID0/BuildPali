package dev.buildpali.gui.platform.fabric.v1_21_1.client.mixin;

import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.CapabilityState;
import net.minecraft.client.network.ClientPlayerInteractionManager;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Bulldozer (Axiom's): in creative, breaking a block starts a 5-tick cooldown before the next
 * one; with Bulldozer on it's cleared, so holding left-click breaks a block every tick.
 */
@Mixin(ClientPlayerInteractionManager.class)
public abstract class BulldozerMixin {

    @Shadow private int blockBreakingCooldown;

    @Inject(method = "updateBlockBreakingProgress", at = @At("HEAD"))
    private void buildpali$bulldozer(BlockPos pos, Direction direction, CallbackInfoReturnable<Boolean> cir) {
        if (CapabilityState.bulldozer) blockBreakingCooldown = 0;
    }
}
