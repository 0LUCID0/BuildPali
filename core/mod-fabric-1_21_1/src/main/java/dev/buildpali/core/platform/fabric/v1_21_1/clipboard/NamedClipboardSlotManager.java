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
     * Saves the player clipboard under {@code slotName}.
     * Deep-copies the record so subsequent edits to the active clipboard do not affect the saved slot.
     */
    public int saveSlot(String playerId, String slotName, PlayerClipboardRecord src) {
        if (src == null || src.positions == null) return 0;

        String key = slotName.toLowerCase(Locale.ROOT);
        Map<String, PlayerClipboardRecord> playerSlots =
                namedClipboards.computeIfAbsent(playerId, k -> new ConcurrentHashMap<>());

        // Discard old slot
        PlayerClipboardRecord old = playerSlots.remove(key);
        if (old != null) old.cleanup();

        // Deep copy
        PlayerClipboardRecord copy = src.deepCopy();
        playerSlots.put(key, copy);
        return copy.positions.length;
    }

    /**
     * Retrieves a deep copy of a saved named slot, or null if not found.
     */
    public PlayerClipboardRecord loadSlot(String playerId, String slotName) {
        String key = slotName.toLowerCase(Locale.ROOT);
        Map<String, PlayerClipboardRecord> playerSlots = namedClipboards.get(playerId);
        if (playerSlots == null) return null;

        PlayerClipboardRecord src = playerSlots.get(key);
        if (src == null) return null;

        return src.deepCopy();
    }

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

    /**
     * Deletes a named clipboard slot.
     */
    public boolean deleteSlot(String playerId, String slotName) {
        String key = slotName.toLowerCase(Locale.ROOT);
        Map<String, PlayerClipboardRecord> playerSlots = namedClipboards.get(playerId);
        if (playerSlots == null) return false;
        PlayerClipboardRecord removed = playerSlots.remove(key);
        if (removed != null) {
            removed.cleanup();
            return true;
        }
        return false;
    }

    /**
     * Returns the block count for a named slot without loading it, or -1 if absent.
     */
    public int getSlotSize(String playerId, String slotName) {
        String key = slotName.toLowerCase(Locale.ROOT);
        Map<String, PlayerClipboardRecord> playerSlots = namedClipboards.get(playerId);
        if (playerSlots == null) return -1;
        PlayerClipboardRecord data = playerSlots.get(key);
        if (data == null) return -1;
        return data.positions != null ? data.positions.length : data.blockCount;
    }

    /**
     * Clears all named slots for a player.
     */
    public void clearPlayerSlots(String playerId) {
        Map<String, PlayerClipboardRecord> slots = namedClipboards.remove(playerId);
        if (slots != null) {
            slots.values().forEach(PlayerClipboardRecord::cleanup);
            slots.clear();
        }
    }
}
