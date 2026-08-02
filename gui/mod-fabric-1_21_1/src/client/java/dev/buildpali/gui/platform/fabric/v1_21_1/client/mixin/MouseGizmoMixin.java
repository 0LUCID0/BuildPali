package dev.buildpali.gui.platform.fabric.v1_21_1.client.mixin;

import dev.buildpali.gui.platform.fabric.v1_21_1.client.gizmo.SelectionGrabHandler;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.Mouse;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Intercepts mouse cursor position updates to drive the selection-gizmo drag.
 *
 * <p>When {@link SelectionGrabHandler#isGrabbing()} returns {@code true},
 * each cursor-position callback supplies a pixel delta to
 * {@link SelectionGrabHandler#onMouseMove(double, double)}, which translates
 * accumulated pixel movement into {@code /bp sel expand/contract} commands.</p>
 */
@Environment(EnvType.CLIENT)
@Mixin(Mouse.class)
public class MouseGizmoMixin {

    /**
     * The horizontal delta (pixels) computed by Minecraft between cursor callbacks.
     * Exposed via {@code @Shadow} to avoid duplicate delta tracking.
     */
    @Shadow private double cursorDeltaX;

    /**
     * The vertical delta (pixels) computed by Minecraft between cursor callbacks.
     */
    @Shadow private double cursorDeltaY;

    /**
     * Called by GLFW after {@link Mouse} has updated its internal position.
     * We forward the delta to the gizmo grab handler if it is currently active.
     */
    @Inject(method = "onCursorPos", at = @At("TAIL"))
    private void bp$onGizmoDrag(long window, double x, double y, CallbackInfo ci) {
        if (SelectionGrabHandler.isGrabbing()) {
            SelectionGrabHandler.onMouseMove(cursorDeltaX, cursorDeltaY);
        }
    }
}
