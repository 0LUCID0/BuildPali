package dev.buildpali.gui.platform.fabric.v1_21_1.client.mixin;

import dev.buildpali.gui.platform.fabric.v1_21_1.client.ui.EditorFontHinting;
import net.minecraft.client.texture.NativeImage;
import org.lwjgl.util.freetype.FT_Face;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

/**
 * The editor's glyph bitmaps render with the same light hinting as their metrics
 * ({@link TrueTypeFontLightHintMixin}), so the bitmap matches the size and bearing it was measured at.
 */
@Mixin(NativeImage.class)
public abstract class NativeImageGlyphLightHintMixin {

    @ModifyArg(method = "makeGlyphBitmapSubpixel",
        at = @At(value = "INVOKE",
            target = "Lorg/lwjgl/util/freetype/FreeType;FT_Load_Glyph(Lorg/lwjgl/util/freetype/FT_Face;II)I"),
        index = 2)
    private int buildpali$lightHint(FT_Face face, int glyphIndex, int flags) {
        return EditorFontHinting.loadFlags(face.address(), flags);
    }
}
