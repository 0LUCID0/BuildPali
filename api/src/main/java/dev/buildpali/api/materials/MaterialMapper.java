package dev.buildpali.api.materials;

import dev.buildpali.api.annotations.SPI;

/**
 * Maps platform-specific material representations (for example id:meta from legacy
 * Minecraft versions) to canonical material IDs (e.g. "minecraft:stone" + properties).
 */
@SPI
public interface MaterialMapper {

    /**
     * Map a legacy identifier (for example "5:2" or "minecraft:wood:2") to a canonical
     * block id string such as "minecraft:oak_log". The implementation may also return
     * a block id with properties encoded in a canonical form (e.g. "minecraft:oak_stairs[facing=north]").
     *
     * @param legacy raw platform-specific representation (never null)
     * @return canonical id string, or null if mapping is not available and policy is to reject
     * @throws MappingException when mapping failed and policy is to throw
     */
    String mapLegacyToCanonical(String legacy) throws MappingException;

}

