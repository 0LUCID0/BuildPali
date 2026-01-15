package dev.buildpali.api.world;

import java.util.Map;

/**
 * Represents entity data including position, type, and NBT data.
 */
public interface EntityData {
    /**
     * Get the entity type (e.g., "minecraft:zombie").
     */
    String getEntityType();

    /**
     * Get the entity's position.
     */
    Vector3f getPosition();

    /**
     * Get the entity's velocity.
     */
    Vector3f getVelocity();

    /**
     * Get the entity's NBT data.
     */
    Map<String, Object> getNbtData();

    /**
     * Create a copy with modified NBT data.
     */
    EntityData withNbt(Object nbtData);
}

