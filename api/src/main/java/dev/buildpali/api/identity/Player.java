package dev.buildpali.api.identity;

import dev.buildpali.api.world.BlockPos3i;
import dev.buildpali.api.world.Vector3f;

import java.util.UUID;

/**
 * Represents a player in the game.
 */
public interface Player {
    /**
     * Get the player's UUID.
     */
    UUID getUniqueId();

    /**
     * Get the player's name.
     */
    String getName();

    /**
     * Get the player's current position.
     */
    Vector3f getPosition();

    /**
     * Get the player's current block position.
     */
    BlockPos3i getBlockPosition();

    /**
     * Send a message to the player.
     */
    void sendMessage(String message);

    /**
     * Check if the player has a permission.
     */
    boolean hasPermission(String permission);
}

