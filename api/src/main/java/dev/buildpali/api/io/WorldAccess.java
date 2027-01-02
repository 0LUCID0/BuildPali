package dev.buildpali.api.io;

import dev.buildpali.api.annotations.SPI;
import dev.buildpali.api.world.Block;
import dev.buildpali.api.world.BlockPos3i;
import dev.buildpali.api.world.EntityData;

/**
 * Interface for accessing and modifying blocks in the world.
 */
@SPI
public interface WorldAccess {
    /**
     * Get the block at the specified position.
     */
    Block getBlock(BlockPos3i pos);

    /**
     * Reads the block at {@code (x, y, z)} from a prefetched/cached snapshot without waiting to flush
     * unrelated writes and without allocating a {@link BlockPos3i}. Callers must flush prior edits
     * before starting a snapshot pass.
     */
    default Block getBlockSnapshot(int x, int y, int z) {
        return getBlock(BlockPos3i.of(x, y, z));
    }

    /**
     * Returns the single block filling section {@code (sectionX, sectionY, sectionZ)} if it can be read as uniform
     * from a snapshot in O(1), or {@code null} when mixed, unknown, or unsupported.
     */
    default Block uniformSectionSnapshot(int sectionX, int sectionY, int sectionZ) {
        return null;
    }

    /**
     * The biome id at {@code pos} ("minecraft:plains"), or null when this world can't tell.
     * Biome masks ({@code $plains}) read it.
     */
    default String getBiome(BlockPos3i pos) {
        return null;
    }

    /** The y of the world's lowest layer, or {@link Integer#MIN_VALUE} when this world can't tell. */
    default int lowestY() {
        return Integer.MIN_VALUE;
    }

    /** The light lamps and lava give the cell at {@code pos} (0-15), or -1 when this world can't tell. */
    default int getBlockLight(BlockPos3i pos) {
        return -1;
    }

    /** The light the sky gives the cell at {@code pos} (0-15, whatever the time of day), or -1 when this world can't tell. */
    default int getSkyLight(BlockPos3i pos) {
        return -1;
    }

    /**
     * Set the block at the specified position.
     */
    void setBlock(BlockPos3i pos, Block block);

    /**
     * Fills an axis-aligned box ({@code [minX..maxX] x [minY..maxY] x [minZ..maxZ]}) with a single {@code block}.
     * Default implementation delegates block-by-block to {@link #setBlock}; platform implementations may override to
     * replace interior chunk sections directly without per-block allocations.
     *
     * @return number of blocks handled (written or already matching)
     */
    default int fillBox(int minX, int minY, int minZ, int maxX, int maxY, int maxZ, Block block) {
        if (block == null || minX > maxX || minY > maxY || minZ > maxZ) return 0;
        int handled = 0;
        for (int x = minX; x <= maxX; x++) {
            for (int y = minY; y <= maxY; y++) {
                for (int z = minZ; z <= maxZ; z++) {
                    setBlock(new BlockPos3i(x, y, z), block);
                    handled++;
                }
            }
        }
        return handled;
    }

    /**
     * Get the world's name or identifier.
     */
    String getWorldName();

    /**
     * The same access to the world called {@code worldName} (as {@link #getWorldName} says it): an undo goes to where the
     * edit was made, wherever the player is now. {@link #flush} here covers what was written through it.
     */
    default WorldAccess in(String worldName) {
        return this;
    }

    /**
     * Flush any pending changes to the world.
     */
    void flush();

    /**
     * About to read the blocks of this box, chunk column by chunk column (x, then z; the order a cuboid walked a
     * section at a time reads them). A world whose reads wait on something per chunk (a server thread) can fetch the
     * chunks ahead of the reads. By default, nothing.
     */
    default void prefetch(int minX, int minY, int minZ, int maxX, int maxY, int maxZ) {
    }

    /**
     * Same as {@link #prefetch(int, int, int, int, int, int)}, optionally skipping block-entity NBT capture when the
     * caller only inspects block states (e.g. a mask-filtered replace).
     */
    default void prefetch(int minX, int minY, int minZ, int maxX, int maxY, int maxZ, boolean includeBlockEntities) {
        prefetch(minX, minY, minZ, maxX, maxY, maxZ);
    }

    /**
     * Reads a snapshot of the axis-aligned box {@code [x0, x0+nx) x [y0, y0+ny) x [z0, z0+nz)} into {@code out} in
     * {@code (x * ny + y) * nz + z} order (z fastest). Implementations backed by chunk sections can read each chunk
     * copy and palette container once per section instead of once per cell.
     */
    default void readBox(int x0, int y0, int z0, int nx, int ny, int nz, Block[] out) {
        int idx = 0;
        for (int x = 0; x < nx; x++) {
            int wx = x0 + x;
            for (int y = 0; y < ny; y++) {
                int wy = y0 + y;
                for (int z = 0; z < nz; z++, idx++) {
                    out[idx] = getBlockSnapshot(wx, wy, z0 + z);
                }
            }
        }
    }

    /**
     * Spawn an entity in the world.
     */
    default void spawnEntity(EntityData entity) {
        // Default implementation does nothing
    }

    /**
     * Remove an entity from the world.
     */
    default void removeEntity(EntityData entity) {
        // Default implementation does nothing
    }

    /**
     * Modify an entity in the world.
     */
    default void modifyEntity(EntityData before, EntityData after) {
        removeEntity(before);
        spawnEntity(after);
    }
}
