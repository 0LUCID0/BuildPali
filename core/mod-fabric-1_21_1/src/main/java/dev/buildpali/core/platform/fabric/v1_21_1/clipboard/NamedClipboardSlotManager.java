package dev.buildpali.core.platform.fabric.v1_21_1.clipboard;

import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Manages player-specific named clipboard slots (save, load, list, delete).
 */
public class NamedClipboardSlotManager {

    /** Named clipboard slots: playerId → (slotName → data) */
    private final Map<String, Map<String, PlayerClipboardRecord>> namedClipboards = new ConcurrentHashMap<>();

    /**
     * Returns an immutable list of named slot names for the given player, sorted alphabetically.
     */
    public List<String> listSlots(String playerId) {
        Map<String, PlayerClipboardRecord> playerSlots = namedClipboards.get(playerId);
        if (playerSlots == null || playerSlots.isEmpty()) return Collections.emptyList();
        List<String> names = new ArrayList<>(playerSlots.keySet());
        Collections.sort(names);
        return Collections.unmodifiableList(names);
    }
}
