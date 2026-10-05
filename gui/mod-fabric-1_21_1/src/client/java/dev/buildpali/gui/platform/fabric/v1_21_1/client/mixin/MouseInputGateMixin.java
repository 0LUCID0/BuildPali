package dev.buildpali.gui.platform.fabric.v1_21_1.client.mixin;

import dev.buildpali.gui.platform.fabric.v1_21_1.client.input.InputGate;
import net.minecraft.client.Mouse;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** The real mouse left out while the harness runs ({@link InputGate}). */
@Mixin(Mouse.class)
public abstract class MouseInputGateMixin {

    @Inject(method = "onCursorPos", at = @At("HEAD"), cancellable = true)
    private void bp$gateCursor(long window, double x, double y, CallbackInfo ci) {
        if (InputGate.blocksReal()) ci.cancel();
    }

    @Inject(method = "onMouseButton", at = @At("HEAD"), cancellable = true)
    private void bp$gateButton(long window, int button, int action, int mods, CallbackInfo ci) {
        if (InputGate.blocksReal()) ci.cancel();
    }

    @Inject(method = "onMouseScroll", at = @At("HEAD"), cancellable = true)
    private void bp$gateScroll(long window, double horizontal, double vertical, CallbackInfo ci) {
        if (InputGate.blocksReal()) ci.cancel();
    }
}
