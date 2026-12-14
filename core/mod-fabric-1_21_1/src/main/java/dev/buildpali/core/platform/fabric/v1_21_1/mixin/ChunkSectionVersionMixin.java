package dev.buildpali.core.platform.fabric.v1_21_1.mixin;

import dev.buildpali.core.platform.fabric.v1_21_1.io.SectionVersioned;
import net.minecraft.block.BlockState;
import net.minecraft.world.chunk.ChunkSection;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Increments a per-section version counter whenever {@code ChunkSection.setBlockState} mutates a block.
 */
@Mixin(ChunkSection.class)
public abstract class ChunkSectionVersionMixin implements SectionVersioned {

    @Unique
    private volatile long buildpali$sectionVersion = SectionVersioned.nextInitialVersion();

    @Inject(method = "setBlockState(IIILnet/minecraft/block/BlockState;Z)Lnet/minecraft/block/BlockState;", at = @At("RETURN"))
    private void buildpali$bumpVersionOnSet(int x, int y, int z, BlockState state, boolean lock,
                                            CallbackInfoReturnable<BlockState> cir) {
        buildpali$sectionVersion++;
    }

    @Override
    public long buildpali$getSectionVersion() {
        return buildpali$sectionVersion;
    }

    @Override
    public void buildpali$bumpSectionVersion() {
        buildpali$sectionVersion++;
    }
}
