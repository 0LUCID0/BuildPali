package dev.buildpali.gui.platform.fabric.v1_21_1.client.mixin;

import dev.buildpali.gui.platform.fabric.v1_21_1.client.ui.EditorFont;
import net.minecraft.client.font.FontStorage;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.util.Identifier;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Redirects vanilla default font lookups to the bundled SUIT TTF or user custom font while the editor is open. */
@Mixin(TextRenderer.class)
public abstract class TextRendererEditorFontMixin {

    @Inject(method = "getFontStorage", at = @At("HEAD"), cancellable = true)
    private void buildpali$customUserFont(Identifier id, CallbackInfoReturnable<FontStorage> cir) {
        FontStorage custom = EditorFont.resolveCustomStorage(id);
        if (custom != null) {
            cir.setReturnValue(custom);
        }
    }

    @ModifyVariable(method = "getFontStorage", at = @At("HEAD"), argsOnly = true)
    private Identifier buildpali$editorFont(Identifier id) {
        return EditorFont.resolveFontId(id);
    }
}
