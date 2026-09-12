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

    /**
     * Whether {@code id} names air — air, cave_air or void_air, with or without a namespace
     * or a state suffix. A null id is air. Testing {@code id.contains("air")} instead also
     * matched every {@code *_stairs} block.
     */
    static boolean isAirId(String id) {
        if (id == null) return true;
        int colon = id.indexOf(':');
        String name = colon >= 0 ? id.substring(colon + 1) : id;
        int bracket = name.indexOf('[');
        if (bracket >= 0) name = name.substring(0, bracket);
        return name.equals("air") || name.equals("cave_air") || name.equals("void_air");
    }
}

