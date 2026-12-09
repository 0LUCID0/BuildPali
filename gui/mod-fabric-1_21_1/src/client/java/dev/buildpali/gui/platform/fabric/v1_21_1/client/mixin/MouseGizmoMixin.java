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
import dev.buildpali.gui.platform.fabric.v1_21_1.client.camera.EditorCameraManager;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.input.SculptModeHandler;
import net.minecraft.client.MinecraftClient;

/**
 * Intercepts mouse cursor position updates to drive the selection-gizmo drag.
 *
 * <p>When {@link SelectionGrabHandler#isGrabbing()} returns {@code true},
 * each cursor-position callback supplies a pixel delta to
 * {@link SelectionGrabHandler#onMouseMove(double, double)}, which translates
 * accumulated pixel movement into {@code /bp selection expand/contract} commands.</p>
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

    @Shadow @org.spongepowered.asm.mixin.Final private MinecraftClient client;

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

    /**
     * 에디터 카메라 활성화 시 마우스 회전 입력을 플레이어가 아닌 에디터 카메라로 라우팅 (인게임 화면에서만)
     */
    @Inject(method = "updateMouse", at = @At("HEAD"), cancellable = true)
    private void bp$onUpdateMouse(CallbackInfo ci) {
        if (EditorCameraManager.isActive() && this.client.currentScreen == null) {
            ci.cancel();
            double sens = this.client.options.getMouseSensitivity().getValue() * 0.6 + 0.2;
            double mult = sens * sens * sens * 8.0;
            EditorCameraManager.handleLook(this.cursorDeltaX * mult, this.cursorDeltaY * mult);
        }
    }

    /**
     * 에디터 카메라 또는 복셀 스컬프트 활성화 시 인게임 마우스 휠로 비행 속도 / 브러시 반경 및 강도 조절
     */
    @Inject(method = "onMouseScroll", at = @At("HEAD"), cancellable = true)
    private void bp$onMouseScroll(long window, double horizontal, double vertical, CallbackInfo ci) {
        // When both free-cam (F4) and Sculpt (V) are active, Ctrl/Shift+wheel belongs to sculpt radius/strength
        if (SculptModeHandler.isActive() && this.client.currentScreen == null
                && (net.minecraft.client.gui.screen.Screen.hasControlDown()
                    || net.minecraft.client.gui.screen.Screen.hasShiftDown())) {
            if (SculptModeHandler.handleMouseScroll(vertical)) {
                ci.cancel();
                return;
            }
        }

        if (EditorCameraManager.isActive() && this.client.currentScreen == null) {
            EditorCameraManager.handleScrollSpeed(vertical, this.client);
            ci.cancel();
            return;
        }

        if (SculptModeHandler.isActive() && this.client.currentScreen == null) {
            if (SculptModeHandler.handleMouseScroll(vertical)) {
                ci.cancel();
            }
        }
    }
}
