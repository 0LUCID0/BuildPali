package dev.buildpali.gui.platform.fabric.v1_21_1.client.mixin;

import dev.buildpali.gui.platform.fabric.v1_21_1.client.input.HeldKeys;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.input.InputGate;
import net.minecraft.client.util.InputUtil;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * While the harness runs, "is this key held" is what the harness's key events said, not the real keyboard: a key held
 * by someone at the computer (Shift, Alt...) changed what a drag or a click did (Screen.hasShiftDown and the editor's
 * held keys read it).
 */
@Mixin(InputUtil.class)
public abstract class InputUtilGateMixin {

    // Mouse.lockCursor/unlockCursor still update Minecraft's state around this native operation.
    @Inject(method = "setCursorParameters", at = @At("HEAD"), cancellable = true)
    private static void bp$gateCursor(long handle, int mode, double x, double y, CallbackInfo ci) {
        if (InputGate.blocksCursorChanges()) ci.cancel();
    }

    @Inject(method = "isKeyPressed", at = @At("HEAD"), cancellable = true)
    private static void bp$gateHeld(long handle, int code, CallbackInfoReturnable<Boolean> cir) {
        if (InputGate.harness) cir.setReturnValue(HeldKeys.heldByEvents(code));
    }
}
