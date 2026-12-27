package dev.buildpali.core.logic.edit.pattern;

import dev.buildpali.api.edit.pattern.Pattern;
import dev.buildpali.api.edit.pattern.PatternContext;
import dev.buildpali.api.world.Block;
import dev.buildpali.api.world.BlockPos3i;
import dev.buildpali.core.logic.edit.PlayerEditState;

/**
 * FastAsyncWorldEdit's biome pattern, {@code $desert} or {@code #biome[desert]}: sets the biome
 * where it is applied and leaves the block. The biome is noted for the player
 * ({@link PlayerEditState}); the platform paints them all when the edit ends, as one step undo
 * takes back. So {@code replace stone $desert} makes the biome desert where the stone is, and
 * {@code gen sphere $desert 10} paints a ball of it.
 */
public class BiomeApplyPattern implements Pattern {

    private final String biome;

    public BiomeApplyPattern(String biomeId) {
        this.biome = biomeId;
    }

    @Override
    public String getId() {
        return "biome-apply";
    }

    public String getBiome() {
        return biome;
    }

    @Override
    public Block apply(PatternContext ctx, BlockPos3i pos, Block currentBlock) {
        if (ctx != null && ctx.getPlayer() != null) {
            PlayerEditState.setBiome(ctx.getPlayer().getUniqueId().toString(), pos, biome);
        }
        return null;   // the block stays
    }

    @Override
    public String toString() {
        return "biome(" + biome + ")";
    }
}
