package dev.buildpali.core.platform.fabric.v1_21_1.mixin;

import dev.buildpali.core.platform.fabric.v1_21_1.service.VanillaChanges;
import net.minecraft.block.BlockState;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import net.minecraft.world.chunk.WorldChunk;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Every block the game itself writes passes here: {@code /bp run} notes what stood there before. */
@Mixin(WorldChunk.class)
public abstract class ChunkWriteRecordMixin {

    @Shadow @Final World world;

    @Inject(method = "setBlockState", at = @At("HEAD"), require = 1)
    private void buildpali$beforeWrite(BlockPos pos, BlockState state, boolean moved, CallbackInfoReturnable<BlockState> cir) {
        VanillaChanges.beforeBlock(this.world, (WorldChunk) (Object) this, pos);
    }
}
