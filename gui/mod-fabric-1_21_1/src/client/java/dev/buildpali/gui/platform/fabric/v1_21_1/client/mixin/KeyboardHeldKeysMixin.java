package dev.buildpali.gui.platform.fabric.v1_21_1.client.mixin;

import dev.buildpali.gui.platform.fabric.v1_21_1.client.input.HeldKeys;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.input.InputGate;
import net.minecraft.client.Keyboard;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Every key event the game takes, for {@link HeldKeys} (the held keys as the events said); while the harness runs, the
 * real keyboard's events are left out ({@link InputGate}).
 */
@Mixin(Keyboard.class)
public abstract class KeyboardHeldKeysMixin {

    @Inject(method = "onKey", at = @At("HEAD"), cancellable = true)
    private void bp$trackHeld(long window, int key, int scancode, int action, int modifiers, CallbackInfo ci) {
        if (InputGate.blocksReal()) {
            ci.cancel();
            return;
        }
        HeldKeys.onKey(key, action, modifiers);
    }

    @Inject(method = "onChar", at = @At("HEAD"), cancellable = true)
    private void bp$gateChar(long window, int codePoint, int modifiers, CallbackInfo ci) {
        if (InputGate.blocksReal()) ci.cancel();
    }
}
