package dev.buildpali.gui.platform.fabric.v1_21_1.client.mixin;

import dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.BuildPaliOwoMainScreen;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.ui.EditorGuiScale;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.util.Window;
import org.jetbrains.annotations.Nullable;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.input.HeldKeys;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.input.InputGate;

/** While the editor screen is open, the window's GUI scale is the editor's own ({@link EditorGuiScale}); held keys let go on focus loss. */
@Mixin(MinecraftClient.class)
public abstract class MinecraftClientGuiScaleMixin {

    @Shadow @Nullable public Screen currentScreen;
    @Shadow @Final private Window window;

    @Shadow public abstract boolean forcesUnicodeFont();

    @ModifyArg(method = "onResolutionChanged",
        at = @At(value = "INVOKE", target = "Lnet/minecraft/client/util/Window;setScaleFactor(D)V"))
    private double buildpali$editorGuiScale(double gameScale) {
        if (currentScreen instanceof BuildPaliOwoMainScreen) return EditorGuiScale.forWindow(window, forcesUnicodeFont());
        return gameScale;
    }

    /** The window lost focus: the keys held go too (their releases go to another window), as the game's own do. */
    @Inject(method = "onWindowFocusChanged", at = @At("HEAD"))
    private void buildpali$releaseHeldKeys(boolean focused, CallbackInfo ci) {
        // (not during a harness run: its keys are its own events, the window going to the back takes none of them)
        if (!focused && !InputGate.harness)
            HeldKeys.clear();
    }
}
