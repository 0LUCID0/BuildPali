package dev.buildpali.gui.platform.fabric.v1_21_1.client.mixin;

import dev.buildpali.gui.platform.fabric.v1_21_1.client.gizmo.EntityGizmoPreview;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.render.WorldRenderer;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Lets the entity gizmo draw the entities it drags where they are going, without changing the entities themselves.
 */
@Mixin(WorldRenderer.class)
public class WorldRendererEntityPreviewMixin {

    @Inject(method = "renderEntity", at = @At("HEAD"))
    private void bp$beforeEntity(Entity entity, double cameraX, double cameraY, double cameraZ, float tickDelta,
                                 MatrixStack matrices, VertexConsumerProvider vertexConsumers, CallbackInfo ci) {
        EntityGizmoPreview.before(entity, cameraX, cameraY, cameraZ, tickDelta, matrices);
    }

    @Inject(method = "renderEntity", at = @At("RETURN"))
    private void bp$afterEntity(Entity entity, double cameraX, double cameraY, double cameraZ, float tickDelta,
                                MatrixStack matrices, VertexConsumerProvider vertexConsumers, CallbackInfo ci) {
        EntityGizmoPreview.after(matrices);
    }
}
