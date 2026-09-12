package dev.buildpali.core.platform.fabric.v1_21_1.mixin;

import dev.buildpali.core.platform.fabric.v1_21_1.service.Capabilities;
import net.minecraft.item.BlockItem;
import net.minecraft.item.ItemPlacementContext;
import net.minecraft.util.ActionResult;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * No Updates (Axiom's capability), placing: a block the player places sets off nothing —
 * sand stays in the air, a fence beside it doesn't reconnect, redstone doesn't react.
 */
@Mixin(BlockItem.class)
public abstract class NoUpdatesPlaceMixin {

    @Inject(method = "place(Lnet/minecraft/item/ItemPlacementContext;)Lnet/minecraft/util/ActionResult;",
            at = @At("HEAD"), require = 1)
    private void buildpali$quietStart(ItemPlacementContext ctx, CallbackInfoReturnable<ActionResult> cir) {
        if (Capabilities.noUpdates(ctx.getPlayer())) Capabilities.beginQuiet();
    }

    @Inject(method = "place(Lnet/minecraft/item/ItemPlacementContext;)Lnet/minecraft/util/ActionResult;",
            at = @At("RETURN"), require = 1)
    private void buildpali$quietEnd(ItemPlacementContext ctx, CallbackInfoReturnable<ActionResult> cir) {
        if (Capabilities.noUpdates(ctx.getPlayer())) Capabilities.endQuiet();
    }
}
