package dev.buildpali.core.platform.fabric.v1_21_1.mixin;

import net.minecraft.block.BlockState;
import net.minecraft.block.StairsBlock;
import net.minecraft.block.enums.StairShape;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.BlockView;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

/** The game's own rule for the shape stairs take from the stairs beside them, for the slices of a symmetry. */
@Mixin(StairsBlock.class)
public interface StairsBlockInvoker {

    @Invoker("getStairShape")
    static StairShape buildpali$shape(BlockState state, BlockView world, BlockPos pos) {
        throw new AssertionError();
    }
}
