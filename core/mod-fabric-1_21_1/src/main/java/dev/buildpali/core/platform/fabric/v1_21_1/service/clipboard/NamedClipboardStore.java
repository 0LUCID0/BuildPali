package dev.buildpali.core.platform.fabric.v1_21_1.service.clipboard;

import dev.buildpali.api.clipboard.Clipboard;
import dev.buildpali.api.clipboard.ClipboardMetadata;
import dev.buildpali.core.logic.clipboard.ClipboardImpl;
import dev.buildpali.core.logic.clipboard.ClipboardMetadataImpl;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Per-player named clipboard slots backed by the active {@link Clipboard} model so
 * {@code /bp clipboard copy}, named slots, history, sharing, and ghost previews read and write one store.
 */
public final class NamedClipboardStore {

    public static final int MAX_SLOTS_PER_PLAYER = 20;

    private static final Map<String, Map<String, Clipboard>> SLOTS = new ConcurrentHashMap<>();

    private NamedClipboardStore() {}

    /** Materializes {@code source} (including lazy clipboards) into an isolated snapshot preserving origin. */
    public static Clipboard snapshot(Clipboard source) {
        if (source == null) return null;
        ClipboardMetadata meta = source.getMetadata() != null ? source.getMetadata() : new ClipboardMetadataImpl();
        ClipboardImpl copy = new ClipboardImpl(meta);
        source.streamBlocks().forEach(entry -> {
            if (entry.position() != null && entry.block() != null) {
                copy.set(entry.position(), entry.block(), entry.entityData());
            }
        });
        return source.getOrigin() != null ? copy.withOrigin(source.getOrigin()) : copy;
    }

    /**
     * Saves {@code source} under {@code name} for {@code playerId}.
     *
     * @return saved block count, {@code -1} when empty/invalid, or {@code -2} when slot limit is reached
     */
    public static int save(String playerId, String name, Clipboard source) {
        if (playerId == null || name == null || name.isBlank() || source == null) return -1;
        Clipboard snap = snapshot(source);
        if (snap == null || snap.getBlockCount() == 0) return -1;
        Map<String, Clipboard> slots = SLOTS.computeIfAbsent(playerId, k -> new ConcurrentHashMap<>());
        if (!slots.containsKey(name) && slots.size() >= MAX_SLOTS_PER_PLAYER) {
            return -2;
        }
        slots.put(name, snap);
        return snap.getBlockCount();
    }

    /** Returns an isolated snapshot stored under {@code name}, or {@code null} when absent. */
    public static Clipboard load(String playerId, String name) {
        if (playerId == null || name == null) return null;
        Map<String, Clipboard> slots = SLOTS.get(playerId);
        if (slots == null) return null;
        return snapshot(slots.get(name));
    }

    /** Sorted list of slot names saved for {@code playerId}. */
    public static List<String> list(String playerId) {
        if (playerId == null) return Collections.emptyList();
        Map<String, Clipboard> slots = SLOTS.get(playerId);
        if (slots == null || slots.isEmpty()) return Collections.emptyList();
        List<String> names = new ArrayList<>(slots.keySet());
        Collections.sort(names);
        return names;
    }

    /** Block count for {@code name}, or {@code -1} when not found. */
    public static int size(String playerId, String name) {
        if (playerId == null || name == null) return -1;
        Map<String, Clipboard> slots = SLOTS.get(playerId);
        Clipboard cb = slots != null ? slots.get(name) : null;
        return cb != null ? cb.getBlockCount() : -1;
    }

    /** Deletes {@code name} for {@code playerId}; {@code true} if an entry was removed. */
    public static boolean delete(String playerId, String name) {
        if (playerId == null || name == null) return false;
        Map<String, Clipboard> slots = SLOTS.get(playerId);
        return slots != null && slots.remove(name) != null;
    }

    /** Clears all named slots for {@code playerId}. */
    public static void clearPlayer(String playerId) {
        if (playerId != null) SLOTS.remove(playerId);
    }
}
