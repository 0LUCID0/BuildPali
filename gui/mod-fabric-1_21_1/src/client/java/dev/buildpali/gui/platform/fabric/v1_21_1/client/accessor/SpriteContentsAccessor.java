package dev.buildpali.gui.platform.fabric.v1_21_1.client.accessor;

import net.minecraft.client.texture.NativeImage;
import net.minecraft.client.texture.SpriteContents;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/** A sprite's pixels, kept on the CPU for animation uploads: the blueprint picture samples them. */
@Mixin(SpriteContents.class)
public interface SpriteContentsAccessor {

    @Accessor("image")
    NativeImage buildpali$getImage();
}
