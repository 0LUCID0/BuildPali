package dev.buildpali.core.logic.command.worldedit;

import dev.buildpali.api.world.Block;

/**
 * Interface for providing block instances by name.
 * Implementations should handle block name resolution (e.g., "stone", "glass").
 */
public interface BlockProvider {
    /**
     * Gets a block by name (e.g., "stone", "glass", "oak_planks").
     *
     * @param blockName block name
     * @return block instance, or null if not found
     */
    Block getBlock(String blockName);
}
