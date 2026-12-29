package dev.buildpali.gui.platform.fabric.v1_21_1.client.mixin;

import dev.buildpali.gui.platform.fabric.v1_21_1.client.camera.EditorBackdrop;
import net.minecraft.client.render.WorldRenderer;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.world.HeightLimitView;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/**
 * Leaves out the black disc the game draws under the camera when the player is below sea level: the editor camera may
 * be high above, where it shows as a black circle outside the chunks. Optional (require 0): a mod may replace the sky.
 */
@Mixin(WorldRenderer.class)
public abstract class WorldRendererDarkSkyMixin {

    @Redirect(method = "renderSky(Lorg/joml/Matrix4f;Lorg/joml/Matrix4f;FLnet/minecraft/client/render/Camera;ZLjava/lang/Runnable;)V",
        at = @At(value = "INVOKE", target = "Lnet/minecraft/client/world/ClientWorld$Properties;getSkyDarknessHeight(Lnet/minecraft/world/HeightLimitView;)D"),
        require = 0)
    private double buildpali$noDarkDisc(ClientWorld.Properties properties, HeightLimitView world) {
        return EditorBackdrop.isOn() ? Double.NEGATIVE_INFINITY : properties.getSkyDarknessHeight(world);
    }
}
