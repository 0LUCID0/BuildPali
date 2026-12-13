package dev.buildpali.core.platform.fabric.v1_21_1.command;

import dev.buildpali.core.platform.fabric.v1_21_1.BuildPaliCoreFabricMod;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * How long a player's jobs have left and when the waiting ones should start and end, for /bp system job list and the
 * job monitor. A running job's remaining time comes from its own progress so far; a waiting job's length from its
 * selection's size at the speed finished jobs went (blocks of selection per second, averaged). Waiting jobs are
 * laid out as {@link PlayerWorkQueue} admits them: in the order issued, each after its player's previous job and
 * after every earlier job it overlaps. Behind a job whose size isn't known (a brush, a paste), times are unknown.
 */
public final class JobEta {

    public static final long UNKNOWN = -1;

    /** Selection blocks per second of finished jobs (a moving average); 0 until one has finished. */
    private static volatile double blocksPerSecond = 0;

    /** A waiting job: when it should start and end, in ms from now ({@link #UNKNOWN} if that can't be told). */
    public record Queued(String label, long volume, long startsInMs, long finishesInMs) {}

    /** The player's running job's remaining ms ({@link #UNKNOWN} if none or not known) and their waiting jobs. */
    public record Plan(long runningLeftMs, List<Queued> queued) {}

    private static final java.time.format.DateTimeFormatter CLOCK = java.time.format.DateTimeFormatter.ofPattern("HH:mm:ss");

    private JobEta() {}

    /** A job ended: its size and how long it ran feed the speed waiting jobs are timed with. */
    static void finished(PlayerWorkQueue.Slot slot) {
        long ms = System.currentTimeMillis() - slot.startedAt();
        if (slot.estimatedBlocks() <= 0 || ms < 50) return;
        double sample = slot.estimatedBlocks() * 1000.0 / ms;
        double old = blocksPerSecond;
        blocksPerSecond = old <= 0 ? sample : old * 0.7 + sample * 0.3;
    }

    public static Plan forPlayer(String playerId) {
        double rate = blocksPerSecond;
        if (rate <= 0) rate = runningRate();   // nothing finished yet: the speed the running jobs go at
        List<JobFootprint> footprints = new ArrayList<>();
        List<Long> ends = new ArrayList<>();
        Map<PlayerWorkQueue, Long> playerFree = new HashMap<>();
        long mine = UNKNOWN;
        for (PlayerWorkQueue.Slot s : PlayerWorkQueue.runningJobs()) {
            long left = runningLeft(s, rate);
            footprints.add(s.footprint());
            ends.add(left);
            PlayerWorkQueue q = PlayerWorkQueue.get(s.playerId());
            if (q != null) playerFree.merge(q, left, JobEta::later);
            if (s.playerId().equals(playerId)) mine = mine == UNKNOWN && left != UNKNOWN ? left : later(mine, left);
        }
        List<Queued> queued = new ArrayList<>();
        for (PlayerWorkQueue.Waiting w : PlayerWorkQueue.waitingJobs()) {
            long start = playerFree.getOrDefault(w.queue(), 0L);
            for (int i = 0; i < footprints.size(); i++) {
                if (w.footprint().overlaps(footprints.get(i))) start = later(start, ends.get(i));
            }
            long length = w.estimatedBlocks() > 0 && rate > 0 ? Math.round(w.estimatedBlocks() * 1000.0 / rate) : UNKNOWN;
            long end = start == UNKNOWN || length == UNKNOWN ? UNKNOWN : start + length;
            footprints.add(w.footprint());
            ends.add(end);
            playerFree.put(w.queue(), end);
            if (w.queue().playerId().equals(playerId)) {
                queued.add(new Queued(w.label(), w.estimatedBlocks(), start, end));
            }
        }
        return new Plan(mine, queued);
    }

    /** Selection blocks per second of the running jobs whose size and progress are known; 0 if none. */
    private static double runningRate() {
        double sum = 0;
        int n = 0;
        for (PlayerWorkQueue.Slot s : PlayerWorkQueue.runningJobs()) {
            PlayerWorkQueue q = PlayerWorkQueue.get(s.playerId());
            if (s.estimatedBlocks() <= 0 || q == null) continue;
            for (PlayerWorkQueue.JobView j : q.jobs()) {
                double p = j.progress() / 100.0;
                if (!measured(j, p)) continue;
                sum += s.estimatedBlocks() * p * 1000.0 / j.elapsedMs();
                n++;
                break;
            }
        }
        return n == 0 ? 0 : sum / n;
    }

    /**
     * Whether a job has gone far enough for its own speed to say anything: a thousand blocks placed, over some time.
     * (It was 2% of the job, which a big job paused early - 1.3% of 1.4M - never reached, so nothing behind it had
     * a time.)
     */
    private static boolean measured(PlayerWorkQueue.JobView j, double p) {
        return p > 0 && j.completed() >= 1000 && j.elapsedMs() > 0;
    }

    /** Remaining ms of a running job: from its progress, or its size at the average speed. */
    private static long runningLeft(PlayerWorkQueue.Slot s, double rate) {
        PlayerWorkQueue q = PlayerWorkQueue.get(s.playerId());
        long elapsed = System.currentTimeMillis() - s.startedAt();
        if (q != null) {
            for (PlayerWorkQueue.JobView j : q.jobs()) {
                double p = j.progress() / 100.0;
                if (measured(j, p) && p < 1) return Math.round(j.elapsedMs() * (1 - p) / p);
                if (p >= 1) return 0;
            }
        }
        if (s.estimatedBlocks() > 0 && rate > 0) return Math.max(0, Math.round(s.estimatedBlocks() * 1000.0 / rate) - elapsed);
        return UNKNOWN;
    }

    /** The later of two times, either of which may be unknown (then so is the result). */
    private static long later(long a, long b) {
        return a == UNKNOWN || b == UNKNOWN ? UNKNOWN : Math.max(a, b);
    }

    /** "12s", "3m 5s", "1h 2m" in the player's language. */
    public static String duration(long ms) {
        long s = Math.max(1, (ms + 999) / 1000);
        if (s < 60) return BuildPaliCoreFabricMod.getLocalizedString("job.eta.seconds", "s", String.valueOf(s));
        long m = s / 60;
        if (m < 60) return BuildPaliCoreFabricMod.getLocalizedString("job.eta.minutes", "m", String.valueOf(m),
            "s", String.valueOf(s % 60));
        return BuildPaliCoreFabricMod.getLocalizedString("job.eta.hours", "h", String.valueOf(m / 60),
            "m", String.valueOf(m % 60));
    }

    /** The clock time {@code ms} from now, "14:03:22". */
    public static String clock(long ms) {
        return java.time.LocalTime.now().plusNanos(ms * 1_000_000L).format(CLOCK);
    }
}
