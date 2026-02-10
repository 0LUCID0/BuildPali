package dev.buildpali.gui.platform.fabric.v1_21_1.client.mixin;

import dev.buildpali.gui.platform.fabric.v1_21_1.client.CameraOffsetHelper;
import net.minecraft.client.render.GameRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

/**
 * FOV를 조정하여 줌 효과를 구현하는 Mixin
 */
@Mixin(GameRenderer.class)
public class GameRendererFovMixin {

    /**
     * getFov 메서드의 반환값을 수정하여 줌 효과 적용
     */
    @ModifyVariable(
        method = "getFov",
        at = @At("RETURN"),
        ordinal = 0
    )
    private double modifyFov(double originalFov) {
        float fovMultiplier = CameraOffsetHelper.getFovMultiplier();

        // FOV를 배율로 나누어 줌 효과 구현
        // 배율이 크면 FOV가 작아져서 줌인
        // 배율이 작으면 FOV가 커져서 줌아웃
        return originalFov / fovMultiplier;
    }
}

