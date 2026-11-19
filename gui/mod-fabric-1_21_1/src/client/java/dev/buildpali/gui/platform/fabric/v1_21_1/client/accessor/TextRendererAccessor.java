package dev.buildpali.gui.platform.fabric.v1_21_1.client.accessor;

import net.minecraft.client.font.FontStorage;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.util.Identifier;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

/** The resource-loaded storage of a font id (buildpali:editor), to reuse its vanilla fallback providers. */
@Mixin(TextRenderer.class)
public interface TextRendererAccessor {

    @Invoker("getFontStorage")
    FontStorage buildpali$invokeGetFontStorage(Identifier id);
}
