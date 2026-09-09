package dev.buildpali.gui.platform.fabric.v1_21_1.client.mixin;

import dev.buildpali.gui.platform.fabric.v1_21_1.client.camera.EditorCameraManager;
import net.minecraft.client.render.Camera;
import net.minecraft.entity.Entity;
import net.minecraft.world.BlockView;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * 📷 BuildPali CameraMixin:
 * 에디터 카메라 모드 활성화 시 Minecraft Camera의 위치와 회전을
 * EditorCameraManager의 6DOF 좌표로 오버라이드합니다.
 */
@Mixin(Camera.class)
public abstract class CameraMixin {

    @Shadow protected abstract void setPos(double x, double y, double z);
    @Shadow protected abstract void setRotation(float yaw, float pitch);
    @Shadow private boolean ready;
    @Shadow private BlockView area;
    @Shadow private Entity focusedEntity;
    @Shadow private boolean thirdPerson;

    @Inject(method = "update", at = @At("HEAD"), cancellable = true)
    private void onUpdate(BlockView area, Entity focusedEntity, boolean thirdPerson, boolean inverseView, float tickDelta, CallbackInfo ci) {
        if (EditorCameraManager.isActive()) {
            ci.cancel();
            this.ready = true;
            this.area = area;
            this.focusedEntity = focusedEntity;
            this.thirdPerson = false;

            this.setRotation(EditorCameraManager.getYaw(tickDelta), EditorCameraManager.getPitch(tickDelta));
            this.setPos(
                EditorCameraManager.getX(tickDelta),
                EditorCameraManager.getY(tickDelta),
                EditorCameraManager.getZ(tickDelta)
            );
        }
    }

    /**
     * 에디터 카메라 모드에서는 플레이어 엔티티 본체(마네킹)를 월드에 렌더링하고
     * 1인칭 손 모델을 숨기기 위해 isThirdPerson을 true로 반환합니다.
     */
    @Inject(method = "isThirdPerson", at = @At("HEAD"), cancellable = true)
    private void onIsThirdPerson(CallbackInfoReturnable<Boolean> cir) {
        if (EditorCameraManager.isActive()) {
            cir.setReturnValue(true);
        }
    }
}
