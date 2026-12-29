package dev.buildpali.core.platform.fabric.v1_21_1.service.clipboard;

import dev.buildpali.api.clipboard.Clipboard;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Holds each player's current clipboard on the server, by player id.
 */
public final class ServerClipboardHandler {

    private static final Map<String, Clipboard> PLAYER_CLIPBOARDS = new ConcurrentHashMap<>();

    private ServerClipboardHandler() {}

    public static Clipboard getPlayerClipboard(String playerId) {
        return PLAYER_CLIPBOARDS.get(playerId);
    }

    public static void setPlayerClipboard(String playerId, Clipboard clipboard) {
        if (clipboard == null) {
            PLAYER_CLIPBOARDS.remove(playerId);
        } else {
            PLAYER_CLIPBOARDS.put(playerId, clipboard);
        }
    }
}
