package dev.buildpali.core.platform.fabric.v1_21_1.service.clipboard;

import dev.buildpali.api.clipboard.Clipboard;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Per-player clipboard history: the last {@value #MAX_SLOTS} clipboards, with a
 * cursor that {@code /bp clipboard history undo|redo|slot} moves.
 *
 * <p>The {@code /bp clipboard history} commands were registered but routed to a
 * selection command that does not exist, and no history store existed anywhere —
 * {@code ClipboardStoreImpl} is a named store, not a history. This is that store.</p>
 */
public final class ClipboardHistory {

    /** Matches the {@code index 0..9} bound of the {@code slot} argument. */
    public static final int MAX_SLOTS = 10;

    private static final class Ring {
        final List<Clipboard> slots = new ArrayList<>();
        /** When each slot's clipboard was taken (epoch ms), parallel to {@code slots}. */
        final List<Long> times = new ArrayList<>();
        int cursor = -1;
    }

    private static final Map<String, Ring> RINGS = new ConcurrentHashMap<>();

    private ClipboardHistory() {}

    /**
     * Records a new clipboard. Anything "ahead" of the cursor is discarded, the
     * same way an edit after an undo discards the redo branch.
     */
    public static synchronized void push(String playerId, Clipboard clipboard) {
        if (playerId == null || clipboard == null) return;
        Ring r = RINGS.computeIfAbsent(playerId, k -> new Ring());
        while (r.slots.size() > r.cursor + 1) {
            r.slots.remove(r.slots.size() - 1);
            r.times.remove(r.times.size() - 1);
        }
        r.slots.add(clipboard);
        r.times.add(System.currentTimeMillis());
        while (r.slots.size() > MAX_SLOTS) {
            r.slots.remove(0);
            r.times.remove(0);
        }
        r.cursor = r.slots.size() - 1;
    }

    /** Steps back one clipboard; returns it, or null if already at the oldest. */
    public static synchronized Clipboard undo(String playerId) {
        Ring r = RINGS.get(playerId);
        if (r == null || r.cursor <= 0) return null;
        r.cursor--;
        return r.slots.get(r.cursor);
    }

    /** Steps forward one clipboard; returns it, or null if already at the newest. */
    public static synchronized Clipboard redo(String playerId) {
        Ring r = RINGS.get(playerId);
        if (r == null || r.cursor >= r.slots.size() - 1) return null;
        r.cursor++;
        return r.slots.get(r.cursor);
    }

    /** Jumps to {@code index}; returns that clipboard, or null if out of range. */
    public static synchronized Clipboard select(String playerId, int index) {
        Ring r = RINGS.get(playerId);
        if (r == null || index < 0 || index >= r.slots.size()) return null;
        r.cursor = index;
        return r.slots.get(index);
    }

    /** Snapshot of the ring, oldest first. */
    public static synchronized List<Clipboard> list(String playerId) {
        Ring r = RINGS.get(playerId);
        return r == null ? Collections.emptyList() : new ArrayList<>(r.slots);
    }

    /** When each slot's clipboard was taken (epoch ms), oldest first like {@link #list}. */
    public static synchronized List<Long> times(String playerId) {
        Ring r = RINGS.get(playerId);
        return r == null ? Collections.emptyList() : new ArrayList<>(r.times);
    }

    public static synchronized int cursor(String playerId) {
        Ring r = RINGS.get(playerId);
        return r == null ? -1 : r.cursor;
    }

    public static synchronized void clear(String playerId) {
        RINGS.remove(playerId);
    }
}
