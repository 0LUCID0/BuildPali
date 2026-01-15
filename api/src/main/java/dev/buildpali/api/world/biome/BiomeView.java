// dev/buildpali/api/world/biome/BiomeView.java
package dev.buildpali.api.world.biome;

import dev.buildpali.api.world.BlockPos3i;

/**
 * SPI for biome access on a per-block basis.
 *
 * <p>Platform implementations provide a view into the world’s biome storage.
 * All operations must obey platform threading rules (main-thread-only unless documented otherwise).</p>
 */
public interface BiomeView {

    /** Returns the biome at the given block position. Never null. */
    BiomeRef getBiome(BlockPos3i pos);

    /**
     * Sets the biome at the given block position.
     * Implementations may clamp or chunk-normalize coordinates.
     */
    void setBiome(BlockPos3i pos, BiomeRef biome);
}