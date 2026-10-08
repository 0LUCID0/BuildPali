package dev.buildpali.ai.platform.fabric.v1_21_1.mixin;

import dev.buildpali.ai.platform.fabric.v1_21_1.command.support.AiObjectInference;
import net.minecraft.block.BlockState;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Keeps model-recognised objects in sync with the world: every block write on the server funnels through
 * {@code World.setBlockState(pos, state, flags, maxUpdateDepth)}, so invalidating remembered objects here covers
 * <em>all</em> destruction/placement causes — manual mining, {@code /fill}/{@code /setblock}, BuildPali edit
 * commands, explosions, pistons, other mods — not just player-driven breaks.
 *
 * <p>The hook is on a very hot path, so {@link AiObjectInference#invalidateAround} returns immediately when no
 * objects are remembered; real work only happens once a player has run {@code /bp ai objectify}.</p>
 */
@Mixin(World.class)
public abstract class WorldSetBlockStateMixin {

    @Inject(method = "setBlockState(Lnet/minecraft/util/math/BlockPos;Lnet/minecraft/block/BlockState;II)Z",
            at = @At("HEAD"))
    private void buildpali$ai$invalidateObjects(BlockPos pos, BlockState state, int flags, int maxUpdateDepth,
                                                CallbackInfoReturnable<Boolean> cir) {
        if ((Object) this instanceof ServerWorld world) {
            AiObjectInference.invalidateAround(
                    world.getRegistryKey().getValue().toString(), pos.getX(), pos.getY(), pos.getZ());
        }
    }
}
