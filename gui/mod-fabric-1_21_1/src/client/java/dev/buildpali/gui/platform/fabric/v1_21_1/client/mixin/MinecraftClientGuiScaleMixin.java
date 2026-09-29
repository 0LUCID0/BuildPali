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
import org.spongepowered.asm.mixin.injection.ModifyArg;

/** While the editor screen is open, the window's GUI scale is the editor's own ({@link EditorGuiScale}). */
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
}
