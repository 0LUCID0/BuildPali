package dev.buildpali.core.logic.edit.mask;

import dev.buildpali.api.world.BlockPos3i;
import dev.buildpali.core.logic.edit.PlatformBlockInfo;

/**
 * WorldEdit's biome mask, {@code $plains}: blocks in that biome. The biome comes from the
 * bound world; without one nothing matches.
 */
public final class BiomeMask implements WorldAwareMask {

    private final String biomeId;
    private WorldAccessor world;

    public BiomeMask(String biome) {
        this.biomeId = PlatformBlockInfo.namespaced(biome);
    }

    @Override
    public boolean test(BlockPos3i pos, String currentBlockId) {
        String here = world == null ? null : world.getBiomeAt(pos);
        return here != null && biomeId.equals(PlatformBlockInfo.namespaced(here));
    }

    @Override
    public void bindWorld(WorldAccessor accessor) {
        this.world = accessor;
    }

    @Override
    public boolean isWorldBound() {
        return world != null;
    }

    @Override
    public String toString() {
        return "biome(" + biomeId + ")";
    }
}
