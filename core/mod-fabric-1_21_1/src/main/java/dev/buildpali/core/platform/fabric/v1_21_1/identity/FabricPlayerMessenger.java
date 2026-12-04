package dev.buildpali.core.platform.fabric.v1_21_1.identity;

import dev.buildpali.api.identity.PlayerMessenger;
import dev.buildpali.api.identity.Player;
import java.util.Objects;

/**
 * Sends plain or formatted chat messages from core logic to a player on the Fabric server.
 * Sends messages to Minecraft players.
 */
public class FabricPlayerMessenger implements PlayerMessenger {

    @Override
    public void sendMessage(Player player, String message) {
        Objects.requireNonNull(player, "player");
        Objects.requireNonNull(message, "message");
        player.sendMessage(message);
    }

    @Override
    public void sendFormattedMessage(Player player, String format, Object... args) {
        Objects.requireNonNull(player, "player");
        Objects.requireNonNull(format, "format");
        String text = String.format(format, args);
        player.sendMessage(text);
    }
}
