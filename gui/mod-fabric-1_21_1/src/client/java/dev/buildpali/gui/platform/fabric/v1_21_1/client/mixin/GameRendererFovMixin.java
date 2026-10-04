package dev.buildpali.gui.platform.fabric.v1_21_1.client.mixin;

import dev.buildpali.gui.platform.fabric.v1_21_1.client.camera.CameraOffsetHelper;
import net.minecraft.client.render.Camera;
import net.minecraft.client.render.GameRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * FOV를 조정하여 줌 효과를 구현하는 Mixin
 */
@Mixin(GameRenderer.class)
public class GameRendererFovMixin {

    /**
     * getFov 메서드의 반환값을 수정하여 줌 효과 적용
     */
    @Inject(method = "getFov", at = @At("RETURN"), cancellable = true)
    private void modifyFov(Camera camera, float tickDelta, boolean changingFov, CallbackInfoReturnable<Double> cir) {
        if (changingFov) CameraOffsetHelper.recordBaseFov(cir.getReturnValue());
        float fovMultiplier = CameraOffsetHelper.getFovMultiplier();
        if (fovMultiplier > 0.0f) {
            cir.setReturnValue(cir.getReturnValue() / fovMultiplier);
        }
        // changingFov is true for the world's projection (false for the held item's): the cursor ray uses it
        if (changingFov) CameraOffsetHelper.recordWorldFov(cir.getReturnValue());
    }
}
