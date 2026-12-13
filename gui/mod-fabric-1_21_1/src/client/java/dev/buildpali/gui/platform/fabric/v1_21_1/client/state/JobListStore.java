package dev.buildpali.gui.platform.fabric.v1_21_1.client.state;

import dev.buildpali.gui.integration.GuiEditorPackets;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * The player's edit jobs and the server's tick time as the server last sent them (core's jobs
 * receiver calls {@link #set} by reflection); the job monitor and the monitoring panel ask again
 * with {@link #requestIfStale} while they are drawn.
 */
public final class JobListStore {

    /** A running job: its number (what /bp system job pause takes), progress, speed and ms left (-1: not known). */
    public record Job(int number, String name, int percent, int completed, int total, boolean paused, long blocksPerSecond,
                      long leftMs) {}

    /** A job not started yet: ms until it should start and be done, from when the server answered (-1: not known). */
    public record Queued(String name, long startsInMs, long finishesInMs) {}

    private static List<Job> jobs = Collections.emptyList();
    private static List<Queued> queued = Collections.emptyList();
    private static long answeredAt = 0;
    private static int waiting = 0;
    private static int msptHundredths = -1;
    private static long version = 0;
    private static long lastAsked = 0;

    private JobListStore() {}

    public static synchronized void set(List<String> rows, int waitingJobs, int mspt) {
        set(rows, waitingJobs, mspt, null);
    }

    /**
     * Rows "number\tname\tpercent\tcompleted\ttotal\tpaused\tblocks/s[\tms left]" and the waiting jobs as
     * "name\tms to start\tms to done".
     */
    public static synchronized void set(List<String> rows, int waitingJobs, int mspt, List<String> waitingRows) {
        List<Job> out = new ArrayList<>();
        if (rows != null) {
            for (String row : rows) {
                String[] f = row == null ? new String[0] : row.split("\t", -1);
                if (f.length < 7) continue;
                try {
                    out.add(new Job(Integer.parseInt(f[0]), f[1], Integer.parseInt(f[2]), Integer.parseInt(f[3]),
                        Integer.parseInt(f[4]), Boolean.parseBoolean(f[5]), Long.parseLong(f[6]),
                        f.length > 7 ? Long.parseLong(f[7]) : -1));
                } catch (NumberFormatException ignored) {
                    // a row this client can't read is left out
                }
            }
        }
        jobs = Collections.unmodifiableList(out);
        List<Queued> q = new ArrayList<>();
        if (waitingRows != null) {
            for (String row : waitingRows) {
                String[] f = row == null ? new String[0] : row.split("\t", -1);
                if (f.length < 3) continue;
                try {
                    q.add(new Queued(f[0], Long.parseLong(f[1]), Long.parseLong(f[2])));
                } catch (NumberFormatException ignored) {
                    // left out, like a running row
                }
            }
        }
        queued = Collections.unmodifiableList(q);
        answeredAt = System.currentTimeMillis();
        waiting = Math.max(0, waitingJobs);
        msptHundredths = mspt;
        version++;
    }

    public static synchronized List<Job> jobs() {
        return jobs;
    }

    /** The waiting jobs in the order they should start, with their times. */
    public static synchronized List<Queued> queued() {
        return queued;
    }

    /** When the server's last answer came, for turning its "ms from now" into clock times. */
    public static synchronized long answeredAt() {
        return answeredAt;
    }

    /** Jobs queued behind the running ones. */
    public static synchronized int waiting() {
        return waiting;
    }

    /** The server's ticks per second (20 at most), or -1 before it has answered. */
    public static synchronized double tps() {
        if (msptHundredths < 0) return -1;
        return Math.min(20.0, 1000.0 / Math.max(0.01, msptHundredths / 100.0));
    }

    /** Bumps on every answer. */
    public static synchronized long version() {
        return version;
    }

    /** Asks the server now (after a button changed the jobs). */
    public static void request() {
        synchronized (JobListStore.class) {
            lastAsked = System.currentTimeMillis();
        }
        GuiEditorPackets.jobList();
    }

    /** Asks the server again unless it was asked within {@code ms}. */
    public static void requestIfStale(long ms) {
        long now = System.currentTimeMillis();
        synchronized (JobListStore.class) {
            if (now - lastAsked < ms) return;
            lastAsked = now;
        }
        GuiEditorPackets.jobList();
    }
}
