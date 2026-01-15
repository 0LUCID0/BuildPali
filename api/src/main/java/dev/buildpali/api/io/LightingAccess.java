package dev.buildpali.api.io;

import dev.buildpali.api.annotations.SPI;
import dev.buildpali.api.region.Region;
import dev.buildpali.api.world.BlockPos3i;

/**
 * Provides platform-level access to lighting manipulation.
 *
 * This SPI abstracts all light-related operations so that the Core module
 * can request relighting or direct light changes without depending on
 * Minecraft-specific engine classes.
 *
 * Platform implementations (Fabric/Forge/Velocity/etc.) must handle:
 *   - Chunk relighting
 *   - Region-wide relighting
 *   - Optional per-block lighting edits
 *   - Synchronization and thread-safety on platforms that require main-thread
 *     execution for lighting updates
 */
@SPI
public interface LightingAccess {

    /**
     * Indicates whether lighting operations are supported by the current platform.
     * If false, all other methods should be treated as no-ops or throw
     * UnsupportedOperationException depending on implementation policy.
     *
     * @return true if lighting APIs are available
     */
    boolean isSupported();

    /**
     * Recomputes lighting for the entire region.  
     * Platform implementations may choose chunk-aligned relighting or full
     * incremental propagation depending on engine capabilities.
     *
     * @param region the area for which lighting should be recalculated
     */
    void relightRegion(Region region);

    /**
     * Recomputes lighting for a specific chunk at (chunkX, chunkZ).
     *
     * @param chunkX chunk coordinate X
     * @param chunkZ chunk coordinate Z
     */
    void relightChunk(int chunkX, int chunkZ);

    /**
     * Indicates whether the platform supports editing individual block light
     * levels directly. Some engines require chunk-wide recalculations instead.
     *
     * @return true if direct per-block light modification is supported
     */
    boolean supportsPerBlockLightEdit();

    /**
     * Sets the artificial (block) light level at the given position.
     * Range: 0–15
     *
     * @param pos   block position
     * @param level light level to apply (0–15)
     */
    void setBlockLight(BlockPos3i pos, int level);

    /**
     * Sets the skylight level at the given position.
     * Range: 0–15
     *
     * @param pos   block position
     * @param level skylight level to apply (0–15)
     */
    void setSkyLight(BlockPos3i pos, int level);
}