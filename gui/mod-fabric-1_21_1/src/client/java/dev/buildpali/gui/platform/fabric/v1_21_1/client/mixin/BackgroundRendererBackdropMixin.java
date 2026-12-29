package dev.buildpali.gui.platform.fabric.v1_21_1.client.mixin;

import com.mojang.blaze3d.systems.RenderSystem;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.camera.EditorBackdrop;
import net.minecraft.client.render.BackgroundRenderer;
import net.minecraft.client.render.Camera;
import net.minecraft.client.render.DimensionEffects;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.util.math.Vec3d;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * While EditorBackdrop says so, moves the fog out of sight and paints the background in the sky's own colour: the sky
 * is a flat disc over the background, and with two colours its edge shows as a ring round the loaded chunks.
 */
@Mixin(BackgroundRenderer.class)
public abstract class BackgroundRendererBackdropMixin {

    /** Beyond any render distance, and small enough that shaders can still subtract the two. */
    private static final float BUILDPALI$FOG_START = 1_000_000f, BUILDPALI$FOG_END = 2_000_000f;

    @Shadow private static float red;
    @Shadow private static float green;
    @Shadow private static float blue;

    @Inject(method = "render", at = @At("TAIL"))
    private static void buildpali$skyColourBehind(Camera camera, float tickDelta, ClientWorld world, int viewDistance,
                                                  float skyDarkness, CallbackInfo ci) {
        // the Nether and the End draw no sky disc: their background is one colour already
        if (!EditorBackdrop.isClear(camera) || world.getDimensionEffects().getSkyType() != DimensionEffects.SkyType.NORMAL) return;
        Vec3d sky = world.getSkyColor(camera.getPos(), tickDelta);
        red = (float) sky.x;
        green = (float) sky.y;
        blue = (float) sky.z;
        RenderSystem.clearColor(red, green, blue, 0f);
    }

    @Inject(method = "applyFog", at = @At("TAIL"))
    private static void buildpali$noDistanceFog(Camera camera, BackgroundRenderer.FogType fogType, float viewDistance,
                                                boolean thickFog, float tickDelta, CallbackInfo ci) {
        if (!EditorBackdrop.isClear(camera)) return;
        RenderSystem.setShaderFogStart(BUILDPALI$FOG_START);
        RenderSystem.setShaderFogEnd(BUILDPALI$FOG_END);
    }
}
