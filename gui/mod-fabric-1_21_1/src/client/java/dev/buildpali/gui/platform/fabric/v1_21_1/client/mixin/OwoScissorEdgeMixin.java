package dev.buildpali.gui.platform.fabric.v1_21_1.client.mixin;

import dev.buildpali.gui.platform.fabric.v1_21_1.client.ui.ScissorEdges;
import io.wispforest.owo.ui.core.PositionedRectangle;
import io.wispforest.owo.ui.util.ScissorStack;
import net.minecraft.client.MinecraftClient;
import org.lwjgl.opengl.GL11;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.Deque;

/** owo's clip rectangle with its edges rounded, not truncated ({@link ScissorEdges}): no pixel gap at fractional scales. */
@Mixin(value = ScissorStack.class, remap = false)
public abstract class OwoScissorEdgeMixin {

    @Shadow @Final private static Deque<PositionedRectangle> STACK;

    @Inject(method = "applyState", at = @At("HEAD"), cancellable = true)
    private static void buildpali$roundedEdges(CallbackInfo ci) {
        if (STACK.isEmpty() || !GL11.glIsEnabled(GL11.GL_SCISSOR_TEST)) return;   // owo's own (the whole window / nothing)
        var frame = STACK.peek();
        var window = MinecraftClient.getInstance().getWindow();
        int[] r = ScissorEdges.toWindow(frame.x(), frame.y(), frame.width(), frame.height(), window.getScaleFactor(),
            window.getFramebufferWidth(), window.getFramebufferHeight());
        GL11.glScissor(r[0], r[1], r[2], r[3]);
        ci.cancel();
    }
}
