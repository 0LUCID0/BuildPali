package dev.buildpali.api.world;

import java.util.Map;

/**
 * Represents a block in the world with its type and properties.
 */
public interface Block {
    /**
     * Get the block's resource identifier (e.g., "minecraft:stone").
     */
    String getId();

    /**
     * Get the block's properties (e.g., facing=north, powered=true).
     */
    Map<String, String> getProperties();

    /**
     * Create a copy of this block with a property changed.
     */
    Block withProperty(String name, String value);
}

