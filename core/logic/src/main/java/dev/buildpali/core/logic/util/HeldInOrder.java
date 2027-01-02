package dev.buildpali.core.logic.util;

import java.util.ArrayDeque;
import java.util.HashMap;
import java.util.Map;
import java.util.Queue;

/**
 * Keeps what a player asks next waiting, in order, while the answer it may build on is still being worked out. For one
 * thread.
 */
public final class HeldInOrder<K> {

    private final Map<K, Queue<Runnable>> held = new HashMap<>();
    private final int most;

    /** @param most how many may wait for one player */
    public HeldInOrder(int most) {
        this.most = most;
    }

    /** From now on what {@code key} asks waits, until {@link #settled}. */
    public void begin(K key) {
        held.computeIfAbsent(key, k -> new ArrayDeque<>());
    }

    /** Whether an answer is awaited and nothing waits for it, so that a new question may take the old one's place. */
    public boolean mayReplace(K key) {
        Queue<Runnable> waiting = held.get(key);
        return waiting != null && waiting.isEmpty();
    }

    public boolean isFull(K key) {
        Queue<Runnable> waiting = held.get(key);
        return waiting != null && waiting.size() >= most;
    }

    /** Runs {@code next} now, or after the answer when one is awaited. */
    public void run(K key, Runnable next) {
        Queue<Runnable> waiting = held.get(key);
        if (waiting == null) next.run();
        else waiting.add(next);
    }

    /** The answer is there: runs what waited, up to one that begins another wait. */
    public void settled(K key) {
        Queue<Runnable> waiting = held.remove(key);
        if (waiting == null) return;
        Runnable next;
        while ((next = waiting.poll()) != null) {
            next.run();
            if (held.containsKey(key)) {
                held.get(key).addAll(waiting);
                return;
            }
        }
    }

    /** Discards commands that relied on a failed answer, reporting whether any were dropped. */
    public boolean failed(K key) {
        Queue<Runnable> waiting = held.remove(key);
        return waiting != null && !waiting.isEmpty();
    }

    /** Drops what waits (the player left). */
    public void forget(K key) {
        held.remove(key);
    }
}
