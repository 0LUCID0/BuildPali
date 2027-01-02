package dev.buildpali.gui.platform.fabric.v1_21_1.client.mixin;

import net.minecraft.client.util.Window;
import org.lwjgl.glfw.GLFW;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

/** Keeps the harness window from taking focus at creation or when Minecraft first shows it. */
@Mixin(Window.class)
public abstract class HarnessWindowMixin {
    // Set both hints after Minecraft resets the defaults and before GLFW consumes them.
    @ModifyArg(method = "<init>", index = 0, at = @At(value = "INVOKE",
            target = "Lorg/lwjgl/glfw/GLFW;glfwCreateWindow(IILjava/lang/CharSequence;JJ)J", remap = false))
    private int bp$startUnfocused(int width) {
        GLFW.glfwWindowHint(GLFW.GLFW_FOCUSED, GLFW.GLFW_FALSE);
        GLFW.glfwWindowHint(GLFW.GLFW_FOCUS_ON_SHOW, GLFW.GLFW_FALSE);
        return width;
    }
}
