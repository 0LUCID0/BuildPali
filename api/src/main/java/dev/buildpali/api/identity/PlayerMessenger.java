package dev.buildpali.api.identity;

/**
 * Service for sending messages to players.
 */
public interface PlayerMessenger {
    /**
     * Send a message to a player.
     */
    void sendMessage(Player player, String message);

    /**
     * Send a formatted message to a player.
     */
    void sendFormattedMessage(Player player, String format, Object... args);
}

