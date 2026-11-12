package dev.buildpali.api.world;

/**
 * Read-only interface for querying voxels, blocks, and elevation in the world.
 */
public interface WorldVoxelReader {

    /**
     * Get the block resource identifier at the specified absolute coordinate (e.g., "minecraft:stone", "minecraft:air").
     *
     * @param x absolute X coordinate
     * @param y absolute Y coordinate
     * @param z absolute Z coordinate
     * @return block identifier string, never null (defaults to "minecraft:air" if unloaded)
     */
    String getBlockId(int x, int y, int z);

    /**
     * Check if the block at the specified absolute coordinate is air.
     */
    default boolean isAir(int x, int y, int z) {
        return Block.isAirId(getBlockId(x, y, z));
    }

    /**
     * Scan downward from maxY to minY to find the highest non-air block Y at (x, z).
     *
     * @param x absolute X coordinate
     * @param z absolute Z coordinate
     * @param minY lowest Y to scan
     * @param maxY highest Y to scan
     * @return highest non-air Y, or minY if all blocks are air
     */
    default int getTopNonAirY(int x, int z, int minY, int maxY) {
        for (int y = maxY; y >= minY; y--) {
            if (!isAir(x, y, z)) {
                return y;
            }
        }
        return minY;
    }
}
