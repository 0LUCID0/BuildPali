package dev.buildpali.gui.platform.fabric.v1_21_1.client.mixin;

import dev.buildpali.gui.platform.fabric.v1_21_1.client.input.HeldKeys;
import net.minecraft.client.Keyboard;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Every key event the game takes, for {@link HeldKeys} (the held keys as the events said). */
@Mixin(Keyboard.class)
public abstract class KeyboardHeldKeysMixin {

    @Inject(method = "onKey", at = @At("HEAD"))
    private void bp$trackHeld(long window, int key, int scancode, int action, int modifiers, CallbackInfo ci) {
        HeldKeys.onKey(key, action, modifiers);
    }
}
