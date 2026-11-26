package dev.buildpali.gui.platform.fabric.v1_21_1.client.mixin;

import dev.buildpali.gui.platform.fabric.v1_21_1.client.ui.GlyphPixelSnap;
import net.minecraft.client.font.GlyphRenderer;
import net.minecraft.client.render.VertexConsumer;
import org.joml.Matrix4f;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * At a fractional editor GUI scale, draws each glyph from a whole screen pixel ({@link GlyphPixelSnap}).
 *
 * <p>Sodium also injects at the head of {@code draw}, writes the quad itself and cancels, so a handler placed after
 * its one never runs. The lower priority applies this mixin first, which puts this handler ahead of Sodium's; the
 * snapped call then goes through Sodium as usual.</p>
 */
@Mixin(value = GlyphRenderer.class, priority = 900)
public abstract class GlyphRendererPixelSnapMixin {

    @Shadow @Final private float minX;
    @Shadow @Final private float minY;

    @Shadow
    public abstract void draw(boolean italic, float x, float y, Matrix4f matrix, VertexConsumer vertexConsumer,
                              float red, float green, float blue, float alpha, int light);

    /** Set while the snapped call runs, so it draws instead of snapping again (render thread only). */
    @Unique private static boolean buildpali$snapping;

    @Inject(method = "draw", at = @At("HEAD"), cancellable = true)
    private void buildpali$snapToPixel(boolean italic, float x, float y, Matrix4f matrix, VertexConsumer vertexConsumer,
                                       float red, float green, float blue, float alpha, int light, CallbackInfo ci) {
        if (buildpali$snapping) return;
        double scale = GlyphPixelSnap.activeScale();
        // rotated or sheared text has no single pixel grid to snap to
        if (scale <= 0.0 || matrix.m10() != 0.0f || matrix.m01() != 0.0f) return;
        float sx = GlyphPixelSnap.snap(x, minX, matrix.m00(), matrix.m30(), scale);
        float sy = GlyphPixelSnap.snap(y, minY, matrix.m11(), matrix.m31(), scale);
        if (sx == x && sy == y) return;
        buildpali$snapping = true;
        try {
            draw(italic, sx, sy, matrix, vertexConsumer, red, green, blue, alpha, light);
        } finally {
            buildpali$snapping = false;
        }
        ci.cancel();
    }
}
