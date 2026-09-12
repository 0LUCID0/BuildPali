package dev.buildpali.gui.platform.fabric.v1_21_1.client.accessor;

import net.minecraft.client.MinecraftClient;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/** Fast Place: the ticks until right-click may use the held item again. */
@Mixin(MinecraftClient.class)
public interface MinecraftClientAccessor {

    @Accessor("itemUseCooldown")
    int buildpali$getItemUseCooldown();

    @Accessor("itemUseCooldown")
    void buildpali$setItemUseCooldown(int ticks);
}
