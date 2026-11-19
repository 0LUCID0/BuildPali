package dev.buildpali.gui.platform.fabric.v1_21_1.client.accessor;

import net.minecraft.client.font.Font;
import net.minecraft.client.font.FontStorage;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

import java.util.List;

/** The providers a font storage was built from (the editor font borrows the vanilla fallbacks of buildpali:editor). */
@Mixin(FontStorage.class)
public interface FontStorageAccessor {

    @Accessor("allFonts")
    List<Font.FontFilterPair> buildpali$getAllFonts();
}
