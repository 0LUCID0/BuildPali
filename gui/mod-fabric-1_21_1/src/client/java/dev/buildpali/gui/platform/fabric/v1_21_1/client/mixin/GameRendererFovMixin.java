package dev.buildpali.gui.platform.fabric.v1_21_1.client.mixin;

import dev.buildpali.gui.platform.fabric.v1_21_1.client.camera.CameraOffsetHelper;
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
    private void modifyFov(CallbackInfoReturnable<Double> cir) {
        float fovMultiplier = CameraOffsetHelper.getFovMultiplier();
        if (fovMultiplier <= 0.0f) {
            return;
        }
        double originalFov = cir.getReturnValue();
        cir.setReturnValue(originalFov / fovMultiplier);
    }
}
