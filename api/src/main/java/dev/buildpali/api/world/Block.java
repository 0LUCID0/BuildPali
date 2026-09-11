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

    /**
     * Identifies per-instance data beyond id and properties, such as a block entity's
     * contents; null when the block is fully described by its state. Anything that
     * interns blocks by state must include this in its key, or a chest's contents get
     * shared with, or dropped from, every other chest in the same state.
     *
     * <p>For block entities the key <em>is</em> the data, as SNBT text (including its
     * {@code id}), so storing the key stores the data and a platform can parse it back.</p>
     */
    default String getDataKey() {
        return null;
    }
}

