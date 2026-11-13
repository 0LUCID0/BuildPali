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
import dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.BuildPaliOwoMainScreen;
import net.minecraft.client.MinecraftClient;

/**
 *  BuildPali CameraMixin:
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
     * 에디터 카메라 모드에서 뷰포트 시야 차단 방지:
     * 메인 에디터 화면(BuildPaliOwoMainScreen)이 열려 있거나 카메라가 플레이어 위치와 가까운 경우(3블록 이내),
     * 플레이어 3D 모델(마네킹)이 중앙 뷰포트를 가리지 않도록 1인칭(false)으로 처리합니다.
     */
    @Inject(method = "isThirdPerson", at = @At("HEAD"), cancellable = true)
    private void onIsThirdPerson(CallbackInfoReturnable<Boolean> cir) {
        if (EditorCameraManager.isActive()) {
            MinecraftClient client = MinecraftClient.getInstance();
            if (client != null) {
                if (client.currentScreen instanceof BuildPaliOwoMainScreen) {
                    cir.setReturnValue(false);
                    return;
                }
                if (client.player != null) {
                    double distSq = EditorCameraManager.getPos().squaredDistanceTo(client.player.getEyePos());
                    if (distSq < 9.0) { // 3블록 이내에서는 시야 방해 방지
                        cir.setReturnValue(false);
                        return;
                    }
                }
            }
            cir.setReturnValue(true);
        }
    }
}
