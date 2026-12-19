package dev.buildpali.core.platform.fabric.v1_21_1.mixin;

import net.minecraft.world.chunk.light.ChunkLightProvider;
import net.minecraft.world.chunk.light.LightStorage;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;
import org.spongepowered.asm.mixin.gen.Invoker;

/**
 * Lets the light thread zero sky cells below a new roof and queue Vanilla's own decrease from their edge (see SkyShadowPrezero).
 */
@Mixin(ChunkLightProvider.class)
public interface SkyLightProviderAccess {

    @Accessor("lightStorage")
    LightStorage<?> buildpali$lightStorage();

    /** Vanilla's decrease queue entry: the cell's old level plus the directions to spread the decrease to. */
    @Invoker("method_51565")
    void buildpali$queueDecrease(long blockPos, long flags);
}
