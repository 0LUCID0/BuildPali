package dev.buildpali.core.logic.util;

import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.Executor;
import java.util.function.BooleanSupplier;

/**
 * Work beside the server of which only the newest counts: for each key one runs at a time, a newer one tells it to stop
 * and takes its place, and the ones between are never begun.
 */
public final class NewestOnly<K> {

    /** One piece of work; it gives up as soon as {@code outdated} is true. */
    public interface Work {
        void run(BooleanSupplier outdated);
    }

    private final class Line implements Runnable {
        private final K key;
        private Work next;
        private volatile boolean outdated;

        Line(K key) {
            this.key = key;
        }

        @Override
        public void run() {
            while (true) {
                Work work;
                synchronized (lines) {
                    work = next;
                    next = null;
                    if (work == null) {
                        lines.remove(key, this);
                        return;
                    }
                    outdated = false;
                }
                try {
                    work.run(() -> outdated);
                } catch (RuntimeException | Error e) {
                    failed.accept(e);
                }
            }
        }
    }

    /** Told of work that threw. */
    public interface Failed {
        void accept(Throwable error);
    }

    private final Map<K, Line> lines = new HashMap<>();
    private final Executor beside;
    private final Failed failed;

    public NewestOnly(Executor beside, Failed failed) {
        this.beside = beside;
        this.failed = failed;
    }

    /** Has {@code work} done for {@code key}, in place of whatever was asked for it before. */
    public void ask(K key, Work work) {
        Line line;
        synchronized (lines) {
            line = lines.get(key);
            if (line != null) {
                line.next = work;
                line.outdated = true;
                return;
            }
            line = new Line(key);
            line.next = work;
            lines.put(key, line);
        }
        beside.execute(line);
    }

    /** Stops what {@code key} asked for (the player left). */
    public void forget(K key) {
        synchronized (lines) {
            Line line = lines.get(key);
            if (line == null) return;
            line.next = null;
            line.outdated = true;
        }
    }
}
