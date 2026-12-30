package dev.buildpali.core.logic.clipboard;

import dev.buildpali.api.clipboard.Clipboard;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Deque;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Holds clipboards shared by other players in a separate per-receiver inbox.
 *
 * <p>Shared clipboards never overwrite the receiver's active clipboard and never enter the receiver's own clipboard
 * history, so nothing is pushed out. The receiver takes an entry explicitly when wanted.
 */
public final class ReceivedClipboards {

    public static final int DEFAULT_MAX_PER_PLAYER = 20;

    /** One shared clipboard received from another player. */
    public static final class Entry {
        private final String senderName;
        private final Clipboard clipboard;
        private final long receivedAtMs;

        public Entry(String senderName, Clipboard clipboard, long receivedAtMs) {
            this.senderName = senderName;
            this.clipboard = clipboard;
            this.receivedAtMs = receivedAtMs;
        }

        public String senderName() { return senderName; }
        public Clipboard clipboard() { return clipboard; }
        public long receivedAtMs() { return receivedAtMs; }
        public int blockCount() { return clipboard == null ? 0 : clipboard.getBlockCount(); }
    }

    private final int maxPerPlayer;
    private final Map<String, Deque<Entry>> inbox = new ConcurrentHashMap<>();

    public ReceivedClipboards() {
        this(DEFAULT_MAX_PER_PLAYER);
    }

    public ReceivedClipboards(int maxPerPlayer) {
        this.maxPerPlayer = Math.max(1, maxPerPlayer);
    }

    /** Adds a received snapshot to the front of {@code receiverId}'s inbox without touching active state or history. */
    public void add(String receiverId, String senderName, Clipboard clipboard) {
        add(receiverId, senderName, clipboard, System.currentTimeMillis());
    }

    /** Adds a received snapshot with an explicit timestamp (useful for deterministic tests). */
    public void add(String receiverId, String senderName, Clipboard clipboard, long receivedAtMs) {
        if (receiverId == null || clipboard == null) return;
        Deque<Entry> list = inbox.computeIfAbsent(receiverId, k -> new ArrayDeque<>());
        synchronized (list) {
            list.addFirst(new Entry(senderName == null ? "" : senderName, clipboard, receivedAtMs));
            while (list.size() > maxPerPlayer) {
                list.removeLast();
            }
        }
    }

    /** Returns an immutable snapshot of {@code receiverId}'s received clipboards, newest first. */
    public List<Entry> list(String receiverId) {
        if (receiverId == null) return Collections.emptyList();
        Deque<Entry> list = inbox.get(receiverId);
        if (list == null) return Collections.emptyList();
        synchronized (list) {
            return Collections.unmodifiableList(new ArrayList<>(list));
        }
    }

    /**
     * Takes and removes the entry at {@code index} (0 = newest) from {@code receiverId}'s inbox, or {@code null} when
     * out of range.
     */
    public Entry take(String receiverId, int index) {
        if (receiverId == null || index < 0) return null;
        Deque<Entry> list = inbox.get(receiverId);
        if (list == null) return null;
        synchronized (list) {
            if (index >= list.size()) return null;
            List<Entry> copy = new ArrayList<>(list);
            Entry picked = copy.remove(index);
            list.clear();
            list.addAll(copy);
            return picked;
        }
    }

    /** Clears {@code receiverId}'s inbox (for example on disconnect cleanup if configured). */
    public void clear(String receiverId) {
        if (receiverId != null) inbox.remove(receiverId);
    }
}
