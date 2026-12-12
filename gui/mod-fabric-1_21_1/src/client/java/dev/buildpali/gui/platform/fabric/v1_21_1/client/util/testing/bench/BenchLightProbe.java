package dev.buildpali.gui.platform.fabric.v1_21_1.client.util.testing.bench;

import net.minecraft.server.MinecraftServer;
import net.minecraft.server.world.ServerLightingProvider;

import java.lang.management.ManagementFactory;
import java.lang.management.ThreadInfo;
import java.lang.management.ThreadMXBean;
import java.lang.reflect.Field;
import java.util.Collection;

/**
 * Splits the light part of a speed-bench step into its pieces (roadmap 1, step 2): when the light engine's task queue
 * filled and emptied, when it stopped having updates, and how much CPU the worker threads (where light runs) and the
 * server thread spent. Sampled at each server tick end while a step runs; only used by the bench.
 */
final class BenchLightProbe {

    private BenchLightProbe() {}

    private static final ThreadMXBean THREADS = ManagementFactory.getThreadMXBean();
    private static Field queueField;
    private static boolean queueLooked;

    private static long start;
    private static int peakQueue;
    private static double peakAtMs, queueFirstMs, queueEmptyMs, busyUntilMs;
    private static long[] cpuAtStart;

    /** Resets the samples; {@code opStart} is the step's start (System.nanoTime). Server thread. */
    static void start(long opStart) {
        start = opStart;
        peakQueue = 0;
        peakAtMs = queueFirstMs = queueEmptyMs = busyUntilMs = -1;
        cpuAtStart = cpu();
    }

    /** One sample at a server tick's end. */
    static void sample(MinecraftServer server) {
        if (cpuAtStart == null) return;
        var light = server.getOverworld().getChunkManager().getLightingProvider();
        double now = (System.nanoTime() - start) / 1e6;
        int q = queueSize(light);
        if (q > 0) {
            if (queueFirstMs < 0) queueFirstMs = now;
            queueEmptyMs = -1;
            if (q > peakQueue) {
                peakQueue = q;
                peakAtMs = now;
            }
        } else if (q == 0 && queueFirstMs >= 0 && queueEmptyMs < 0) {
            queueEmptyMs = now;
        }
        if (light.hasUpdates()) busyUntilMs = now;
    }

    /** One line for the report's notes, then stops sampling. */
    static String stop() {
        long[] now = cpu();
        long[] then = cpuAtStart;
        cpuAtStart = null;
        if (then == null) return "light probe not started";
        return String.format("light: queue first at %.0f ms, peak %,d tasks at %.0f ms, empty from %.0f ms, engine busy until %.0f ms;"
                + " CPU worker threads %.0f ms, light threads %.0f ms, server thread %.0f ms",
            queueFirstMs, peakQueue, peakAtMs, queueEmptyMs, busyUntilMs,
            (now[0] - then[0]) / 1e6, (now[1] - then[1]) / 1e6, (now[2] - then[2]) / 1e6);
    }

    // the game's provider keeps its pending tasks in a list; a light mod's own provider may not (-1: not known)
    private static int queueSize(Object light) {
        if (!queueLooked) {
            queueLooked = true;
            for (Class<?> c = light.getClass(); c != null && queueField == null; c = c.getSuperclass()) {
                for (Field f : c.getDeclaredFields()) {
                    if (Collection.class.isAssignableFrom(f.getType()) && (c == ServerLightingProvider.class
                            || f.getName().toLowerCase().contains("task"))) {
                        f.setAccessible(true);
                        queueField = f;
                        break;
                    }
                }
            }
        }
        if (queueField == null) return -1;
        try {
            Object v = queueField.get(light);
            return v instanceof Collection<?> col ? col.size() : -1;
        } catch (ReflectiveOperationException | RuntimeException e) {
            return -1;
        }
    }

    // CPU nanoseconds: [worker threads, threads named for light, the server thread]
    private static long[] cpu() {
        long[] out = new long[3];
        if (!THREADS.isThreadCpuTimeSupported()) return out;
        for (ThreadInfo t : THREADS.getThreadInfo(THREADS.getAllThreadIds())) {
            if (t == null) continue;
            long ns = THREADS.getThreadCpuTime(t.getThreadId());
            if (ns < 0) continue;
            String n = t.getThreadName().toLowerCase();
            if (n.startsWith("worker-main")) out[0] += ns;
            if (n.contains("light")) out[1] += ns;
            if (n.equals("server thread")) out[2] += ns;
        }
        return out;
    }
}
