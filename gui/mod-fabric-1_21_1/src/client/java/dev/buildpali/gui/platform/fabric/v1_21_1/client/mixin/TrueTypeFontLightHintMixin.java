package dev.buildpali.gui.platform.fabric.v1_21_1.client.mixin;

import dev.buildpali.gui.platform.fabric.v1_21_1.client.ui.EditorFontHinting;
import net.minecraft.client.font.TrueTypeFont;
import org.lwjgl.util.freetype.FT_Face;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

/** Glyph metrics of the editor's fonts load with light hinting ({@link EditorFontHinting}). */
@Mixin(TrueTypeFont.class)
public abstract class TrueTypeFontLightHintMixin {

    @ModifyArg(method = "getGlyph",
        at = @At(value = "INVOKE",
            target = "Lorg/lwjgl/util/freetype/FreeType;FT_Load_Glyph(Lorg/lwjgl/util/freetype/FT_Face;II)I"),
        index = 2)
    private int buildpali$lightHint(FT_Face face, int glyphIndex, int flags) {
        return EditorFontHinting.loadFlags(face.address(), flags);
    }
}
