package dev.buildpali.core.logic.history;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Where each source's kept steps, undone ones too, lie: an edit asks it whether another's undo or redo could ever come to its cells. Says yes when it cannot tell.
 *
 * <p>Takes no lock of the history: the server thread asks while an undo, which holds those, waits for the server thread.</p>
 */
public final class OthersReach {

    /** Boxes kept for one source; past it the two oldest become one, which reaches more than they did, never less. */
    private static final int MOST = 128;

    private static final class Reach {
        final String world;   // null: not known, so any
        final int[] box;

        Reach(String world, int[] box) {
            this.world = world;
            this.box = box;
        }
    }

    /** The others' boxes as of one version; null: anywhere, as one of them is editing. */
    private static final class Seen {
        final int version;
        final List<int[]> boxes;

        Seen(int version, List<int[]> boxes) {
            this.version = version;
            this.boxes = boxes;
        }
    }

    private final Map<String, List<Reach>> done = new ConcurrentHashMap<>();
    /** Edits and compounds of a source under way: where they write is not known yet. */
    private final Map<String, Integer> open = new ConcurrentHashMap<>();
    private volatile int version;

    /** {@code source} has a step in the box (null: it changed no blocks). */
    void add(String source, String world, int[] box) {
        if (box == null) return;
        done.compute(source, (k, old) -> {
            List<Reach> now = old == null ? new ArrayList<>() : new ArrayList<>(old);
            now.add(new Reach(world, box));
            if (now.size() > MOST) {
                Reach a = now.remove(0), b = now.remove(0);
                int[] both = new int[6];
                for (int i = 0; i < 3; i++) {
                    both[i] = Math.min(a.box[i], b.box[i]);
                    both[i + 3] = Math.max(a.box[i + 3], b.box[i + 3]);
                }
                now.add(0, new Reach(a.world != null && a.world.equals(b.world) ? a.world : null, both));
            }
            return Collections.unmodifiableList(now);
        });
        changed();
    }

    void forget(String source) {
        done.remove(source);
        changed();
    }

    void clear() {
        done.clear();
        open.clear();
        changed();
    }

    /** An edit of {@code source} starts; {@link #closed} ends it, after its step was recorded. */
    public void opened(String source) {
        open.merge(source, 1, Integer::sum);
        changed();
    }

    public void closed(String source) {
        open.computeIfPresent(source, (k, n) -> n > 1 ? n - 1 : null);
        changed();
    }

    private synchronized void changed() {
        version++;
    }

    /** What one edit asks: the others' boxes in its world, looked up again only after one was added. */
    public final class View {
        private final String source, world;
        private volatile Seen last;

        View(String source, String world) {
            this.source = source;
            this.world = world;
        }

        public boolean mayReach(int x0, int y0, int z0, int x1, int y1, int z1) {
            int now = version;
            Seen seen = last;
            if (seen == null || seen.version != now) last = seen = look(now);
            if (seen.boxes == null) return true;
            for (int[] b : seen.boxes) {
                if (b[0] <= x1 && b[3] >= x0 && b[1] <= y1 && b[4] >= y0 && b[2] <= z1 && b[5] >= z0) return true;
            }
            return false;
        }

        private Seen look(int now) {
            for (String other : open.keySet()) if (!other.equals(source)) return new Seen(now, null);
            List<int[]> found = new ArrayList<>();
            done.forEach((other, reaches) -> {
                if (other.equals(source)) return;
                for (Reach r : reaches) if (r.world == null || world == null || r.world.equals(world)) found.add(r.box);
            });
            return new Seen(now, found);
        }
    }

    public View view(String source, String world) {
        return new View(source, world);
    }
}
