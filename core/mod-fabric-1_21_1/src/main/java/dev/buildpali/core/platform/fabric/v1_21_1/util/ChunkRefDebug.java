package dev.buildpali.core.platform.fabric.v1_21_1.util;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.ArrayList;
import java.util.List;

/**
 * DEBUG: the last loads and reference releases of each chunk holder, with who asked for the load, for
 * ChunkUnloadStallDebugMixin to print when a chunk's unload never gets through (the "Saving worlds" hang).
 * On with -Dbuildpali.debug.chunkRef=true (or the editor harness's -PeditorTestFlag=chunkRef); off otherwise.
 */
public final class ChunkRefDebug {

    public static final boolean ON = Boolean.getBoolean("buildpali.debug.chunkRef") || Boolean.getBoolean("buildpali.editorTest.chunkRef");
    private static final Map<Long, Deque<String>> EVENTS = new ConcurrentHashMap<>();

    private ChunkRefDebug() {}

    public static void record(long chunkPos, String event) {
        Deque<String> q = EVENTS.computeIfAbsent(chunkPos, k -> new ArrayDeque<>());
        synchronized (q) {
            q.addLast(Thread.currentThread().getName() + ": " + event);
            while (q.size() > 40) q.removeFirst();
        }
    }

    public static List<String> events(long chunkPos) {
        Deque<String> q = EVENTS.get(chunkPos);
        if (q == null) return List.of();
        synchronized (q) {
            return new ArrayList<>(q);
        }
    }

    /** The first frames below Minecraft's chunk holder, plus the first BuildPali frame anywhere in the stack. */
    public static String caller() {
        StackTraceElement[] st = new Throwable().getStackTrace();
        StringBuilder sb = new StringBuilder();
        int shown = 0;
        for (StackTraceElement e : st) {
            String c = e.getClassName();
            if (c.contains("ChunkRefDebug") || c.contains("ChunkLoadRefDebugMixin") || c.contains("AbstractChunkHolder")
                    || c.startsWith("java.")) continue;
            if (shown++ >= 5) break;
            sb.append(c.substring(c.lastIndexOf('.') + 1)).append('.').append(e.getMethodName()).append(':')
                .append(e.getLineNumber()).append(" < ");
        }
        for (StackTraceElement e : st) {
            String c = e.getClassName();
            if (c.startsWith("dev.buildpali") && !c.contains("ChunkRefDebug") && !c.contains("DebugMixin")) {
                sb.append(" ... BUILDPALI ").append(c.substring(c.lastIndexOf('.') + 1)).append('.')
                    .append(e.getMethodName()).append(':').append(e.getLineNumber());
                break;
            }
        }
        return sb.toString();
    }
}
