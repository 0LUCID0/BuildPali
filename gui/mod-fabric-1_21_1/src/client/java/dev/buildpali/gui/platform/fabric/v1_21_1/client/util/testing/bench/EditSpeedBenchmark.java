package dev.buildpali.gui.platform.fabric.v1_21_1.client.util.testing.bench;

import static dev.buildpali.gui.platform.fabric.v1_21_1.client.util.testing.EditorInteractionTestHarness.*;

import dev.buildpali.gui.platform.fabric.v1_21_1.client.util.testing.bench.EditSpeedBenchmarkReport.Box;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.client.MinecraftClient;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.BlockPos;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.*;

/**
 * Integrated server benchmark execution coordinator.
 * Benchmarks large edits between WorldEdit, BuildPali fast-edits, and vanilla pipelines.
 *
 * Fully decoupled following SRP:
 * - {@link BenchmarkStepPlanner}: Plans test boxes, engines, and forceload ranges.
 * - {@link BenchmarkWorldSampler}: Samples blocks, verifies accuracy, and detects completion.
 * - {@link BenchmarkEtaTracker}: Tracks action bar ETA curves and timing stats.
 * - {@link EditSpeedBenchmarkReport}: Formats and writes benchmark result tables.
 */
public final class EditSpeedBenchmark {
    private EditSpeedBenchmark() {}

    private static final Logger LOGGER = LoggerFactory.getLogger("buildpali-editor-bench");
    private static final long STEP_TIMEOUT_NS = 300_000_000_000L;

    public record Step(String engine, String name, Box box, boolean select, String command, String expect, boolean warmup,
                       String setup, int run) {}

    /**
     * One run: {@code ms} until the samples show the result, {@code settledMs} until light, history and the tick's block
     * updates are done too (-1 if that did not happen in time), the GC between start and settle, and the blocks recorded.
     */
    public record Timing(String engine, String name, int run, long blocks, double ms, double longestGapMs, int ticks, boolean ok,
                         long wrong, long liveMb, int chunks, double settledMs, long gcCount, long gcMs, long historyBlocks,
                         long sentBytes, long sentPackets, double longestFrameMs) {}

    private static final List<Step> STEPS = new ArrayList<>();
    private static final List<Timing> RESULTS = new ArrayList<>();
    private static final List<String> NOTES = new ArrayList<>();
    private static final Map<BlockPos, String> ORIGINAL = new HashMap<>();
    private static final Map<Box, int[]> BEFORE = new HashMap<>();
    private static final Set<Box> FRESH = new HashSet<>();
    private static final boolean FRESH_MODE = Boolean.getBoolean("buildpali.editorTest.bench_fresh");

    private static int stage = -1;
    private static long readySince;
    private static int readyQuiet;
    private static int stepIdx = 0;
    private static int wait = 0;
    private static final List<int[]> FORCELOAD = new ArrayList<>();

    // the running step, shared with the server thread's tick listener
    private static volatile Step current;
    private static volatile boolean running;
    private static volatile boolean finished;
    private static volatile long opStart;
    private static volatile long opEnd;
    private static volatile long lastTickEnd;
    private static volatile long longestGap;
    private static volatile long lastFrameEnd;
    private static volatile long longestFrameNs;
    private static volatile int ticks;
    private static volatile int peakChunks;
    private static final List<String> ETA_ROWS = new ArrayList<>();
    private static final long SETTLE_TIMEOUT_NS = 120_000_000_000L;
    private static volatile long gcCountAtStart, gcMsAtStart;
    private static volatile long recordedBlocks;
    private static volatile boolean recorded;
    private static int settleQuiet;
    private static double lightQuietMs = -1, jobQuietMs = -1, recordedMs = -1;
    private static boolean editEventsHooked;

    /** One client tick of the benchmark; true once the report is written and the client is stopping. */
    public static boolean tick(MinecraftClient client) {
        MinecraftServer server = client.getServer();
        if (server == null || client.player == null) {
            NOTES.add("no integrated server");
            return EditSpeedBenchmarkReport.report(client, NOTES, RESULTS, ETA_ROWS);
        }
        if (wait > 0) {
            wait--;
            return false;
        }
        switch (stage) {
            case -1 -> {
                ServerTickEvents.END_SERVER_TICK.register(EditSpeedBenchmark::onTickEnd);
                net.fabricmc.fabric.api.client.rendering.v1.WorldRenderEvents.END.register(ctx -> onClientFrame());
                if (!editEventsHooked) {
                    editEventsHooked = true;
                    String pid = client.player.getUuidAsString();
                    dev.buildpali.api.history.EditEvents.addListener(new dev.buildpali.api.history.EditEvents.Listener() {
                        @Override
                        public void finished(String sourceId, String editId, dev.buildpali.api.history.EditEvents.Status status, int changed) {
                            if (!running || !pid.equals(sourceId)) return;
                            recordedBlocks += Math.max(0, changed);
                            recorded = true;
                        }
                    });
                }
                net.fabricmc.fabric.api.client.message.v1.ClientReceiveMessageEvents.GAME.register((message, overlay) -> {
                    Step s = current;
                    if (!overlay || !running || finished || s == null || s.engine().equals("WorldEdit")) return;
                    BenchmarkEtaTracker.recordActionBar(message.getString(), opStart);
                });
                BenchmarkStepPlanner.plan(client, server, STEPS, NOTES, FORCELOAD, FRESH, FRESH_MODE);
                stage = 0;
            }
            case 0 -> {
                int[] c = chunkCounts(server);
                boolean[] lightBusy = {true};
                EditSpeedBenchmarkReport.onServer(server, () -> {
                    ServerWorld w = server.getOverworld();
                    lightBusy[0] = w.getChunkManager().getLightingProvider().hasUpdates() || relightPending(w);
                });
                if (readySince == 0) {
                    readySince = System.nanoTime();
                    NOTES.add("chunks generated when their tickets were in place (all the old check waited for): " + c[1] + " of " + c[0]);
                }
                readyQuiet = c[1] == c[0] && !lightBusy[0] ? readyQuiet + 1 : 0;
                if (readyQuiet < 3) {
                    wait = 10;
                    return false;
                }
                NOTES.add(String.format("all %d chunks generated and the light engine idle %.1f s after the forceload", c[0],
                    (System.nanoTime() - readySince) / 1e9));
                EditSpeedBenchmarkReport.onServer(server, () -> {
                    ServerWorld w = server.getOverworld();
                    for (Step s : STEPS) {
                        if (FRESH.contains(s.box())) continue;
                        for (BlockPos p : s.box().samples()) ORIGINAL.putIfAbsent(p, BenchmarkWorldSampler.id(w, p));
                    }
                    for (Step s : STEPS) if (!FRESH.contains(s.box())) BEFORE.computeIfAbsent(s.box(), b -> BenchmarkWorldSampler.states(w, b));
                });
                long notAir = ORIGINAL.values().stream().filter(v -> !v.equals("minecraft:air")).count();
                NOTES.add("samples not air before the edits: " + notAir + (notAir > 0 ? " (terrain, or a run cut short: the times may be off)" : ""));
                stage = 1;
                wait = 40;
            }
            case 1 -> {
                if (stepIdx >= STEPS.size()) return EditSpeedBenchmarkReport.report(client, NOTES, RESULTS, ETA_ROWS);
                Step s = STEPS.get(stepIdx);
                if (s.setup() != null) EditSpeedBenchmarkReport.runCommand(server, s.setup());
                if (s.select()) {
                    if (s.engine().equals("WorldEdit")) {
                        EditSpeedBenchmarkReport.runCommand(server, "//pos1 " + s.box().weFrom());
                        EditSpeedBenchmarkReport.runCommand(server, "//pos2 " + s.box().weTo());
                    } else {
                        EditSpeedBenchmarkReport.runCommand(server, "/bp selection pos1 " + s.box().bpFrom());
                        EditSpeedBenchmarkReport.runCommand(server, "/bp selection pos2 " + s.box().bpTo());
                    }
                }
                stage = 2;
                // a step that moves the player waits for the chunks around it to arrive, so they are not counted as sent
                wait = s.setup() != null && s.setup().startsWith("/tp ") ? 300 : 10;
            }
            case 2 -> {
                Step s = STEPS.get(stepIdx);
                finished = false;
                current = s;
                BenchmarkEtaTracker.clear();
                server.execute(() -> {
                    ServerPlayerEntity sp = server.getPlayerManager().getPlayer(client.player.getUuid());
                    ticks = 0;
                    longestGap = 0;
                    longestFrameNs = 0;
                    recordedBlocks = 0;
                    recorded = false;
                    long[] gc = gcTotals();
                    gcCountAtStart = gc[0];
                    gcMsAtStart = gc[1];
                    peakChunks = 0;
                    BenchPacketBytes.start(server.getRegistryManager());
                    opStart = System.nanoTime();
                    BenchLightProbe.start(opStart);
                    lastTickEnd = opStart;
                    lastFrameEnd = opStart;
                    running = true;
                    try {
                        server.getCommandManager().executeWithPrefix(sp != null ? sp.getCommandSource() : server.getCommandSource(), s.command());
                    } catch (Throwable t) {
                        LOGGER.warn("[Bench] {} threw {}", s.command(), t.toString());
                    }
                    long after = System.nanoTime();
                    if (BenchmarkWorldSampler.isDone(server, s, ORIGINAL)) finish(after);
                });
                stage = 3;
            }
            case 3 -> {
                Step s = STEPS.get(stepIdx);
                boolean timedOut = running && System.nanoTime() - opStart > STEP_TIMEOUT_NS;
                if (!finished && !timedOut) return false;
                // settled: light idle, no job of the player's running, a set's history recorded, then two quiet checks
                // (block updates go to clients at the end of each tick, so a quiet tick has sent them)
                double settledMs = -1;
                if (finished) {
                    boolean[] light = {false};
                    int[] jobs = {0};
                    int[] paced = {0};
                    EditSpeedBenchmarkReport.onServer(server, () -> {
                        ServerWorld w = server.getOverworld();
                        light[0] = !w.getChunkManager().getLightingProvider().hasUpdates() && !relightPending(w);
                        jobs[0] = activeJobs(client);
                        paced[0] = pacerPending(w);
                    });
                    double now = (System.nanoTime() - opStart) / 1e6;
                    if (light[0] && lightQuietMs < 0) lightQuietMs = now;
                    if (!light[0]) lightQuietMs = -1;
                    if (jobs[0] == 0 && jobQuietMs < 0) jobQuietMs = now;
                    if (recorded && recordedMs < 0) recordedMs = now;
                    boolean[] quiet = {light[0] && jobs[0] == 0 && paced[0] == 0};
                    boolean needRecord = !s.command().contains("undo");
                    settleQuiet = quiet[0] && (recorded || !needRecord) ? settleQuiet + 1 : 0;
                    if (settleQuiet < 2 && System.nanoTime() - opStart < SETTLE_TIMEOUT_NS) {
                        wait = 1;
                        return false;
                    }
                    if (settleQuiet >= 2) settledMs = (System.nanoTime() - opStart) / 1e6;
                }
                LOGGER.info("[Bench] {} #{} settle parts: light idle from {} ms, no job from {} ms, recorded at {} ms", s.name(), s.run(),
                    String.format("%.0f", lightQuietMs), String.format("%.0f", jobQuietMs), String.format("%.0f", recordedMs));
                NOTES.add(String.format("%s #%d settle parts: light idle from %.0f ms, no job from %.0f ms, history recorded at %.0f ms",
                    s.name(), s.run(), lightQuietMs, jobQuietMs, recordedMs));
                lightQuietMs = -1;
                jobQuietMs = -1;
                recordedMs = -1;
                settleQuiet = 0;
                running = false;
                long[] gc = gcTotals();
                long[] sent = BenchPacketBytes.stop();
                NOTES.add(s.name() + " #" + s.run() + " " + BenchLightProbe.stop());
                if (sent[2] > 0) NOTES.add(s.name() + " #" + s.run() + ": " + sent[2] + " packets could not be encoded (not counted)");
                double ms = ((finished ? opEnd : System.nanoTime()) - opStart) / 1e6;
                long[] wrong = {-1};
                EditSpeedBenchmarkReport.onServer(server, () -> wrong[0] = BenchmarkWorldSampler.wrongBlocks(server.getOverworld(), s, BEFORE));
                Timing t = new Timing(s.engine(), s.name(), s.run(), s.box().volume(), ms, longestGap / 1e6, ticks, finished, wrong[0],
                    EditSpeedBenchmarkReport.liveHeapMb(), peakChunks, settledMs, gc[0] - gcCountAtStart, gc[1] - gcMsAtStart,
                    recordedBlocks, sent[0], sent[1], longestFrameNs / 1e6);
                if (!s.warmup()) RESULTS.add(t);
                if (!s.warmup() && s.run() == 1 && !s.engine().equals("WorldEdit")) ETA_ROWS.add(BenchmarkEtaTracker.etaRow(s, ms));
                LOGGER.info("[Bench] {} {} #{} ({} blocks): {} ms, longest tick gap {} ms over {} ticks, max frame {} ms, {} wrong{}", s.engine(), s.name(),
                    s.run(), s.box().volume(), String.format("%.0f", ms), String.format("%.0f", longestGap / 1e6), ticks,
                    String.format("%.0f", longestFrameNs / 1e6), wrong[0], finished ? "" : " — TIMED OUT");
                stepIdx++;
                stage = 1;
                wait = 60;
            }
            default -> { }
        }
        return false;
    }

    /** Collections and milliseconds spent in GC so far, summed over the JVM's collectors. */
    private static long[] gcTotals() {
        long n = 0, ms = 0;
        for (var gc : java.lang.management.ManagementFactory.getGarbageCollectorMXBeans()) {
            n += Math.max(0, gc.getCollectionCount());
            ms += Math.max(0, gc.getCollectionTime());
        }
        return new long[]{n, ms};
    }

    /** Jobs of the harness player still running in BuildPali's work queue (core by reflection; gui does not depend on it). */
    private static int activeJobs(MinecraftClient client) {
        try {
            Object queue = Class.forName("dev.buildpali.core.platform.fabric.v1_21_1.BuildPaliCoreFabricMod")
                .getMethod("getOrCreatePlayerWorkQueue", String.class).invoke(null, client.player.getUuidAsString());
            return queue == null ? 0 : ((Number) queue.getClass().getMethod("getActiveCount").invoke(queue)).intValue();
        } catch (ReflectiveOperationException e) {
            return 0;
        }
    }

    /** Chunks still queued in FabricChunkUpdatePacer for client delivery (core by reflection). */
    private static int pacerPending(ServerWorld world) {
        try {
            return ((Number) Class.forName("dev.buildpali.core.platform.fabric.v1_21_1.io.FabricChunkUpdatePacer")
                .getMethod("pendingChunks", ServerWorld.class).invoke(null, world)).intValue();
        } catch (ReflectiveOperationException e) {
            return 0;
        }
    }

    /** Whether Starlight or Vanilla bulk relighting has pending or running batches (core by reflection). */
    private static boolean relightPending(ServerWorld world) {
        boolean pending = false;
        try {
            pending = (boolean) Class.forName("dev.buildpali.core.platform.fabric.v1_21_1.util.StarlightChunkRelighter")
                .getMethod("hasPending", ServerWorld.class).invoke(null, world);
        } catch (ReflectiveOperationException ignored) {}
        if (pending) return true;
        try {
            return (boolean) Class.forName("dev.buildpali.core.platform.fabric.v1_21_1.util.VanillaBulkRelighter")
                .getMethod("hasPending", ServerWorld.class).invoke(null, world);
        } catch (ReflectiveOperationException e) {
            return false;
        }
    }

    private static void onClientFrame() {
        if (!running) return;
        long now = System.nanoTime();
        long prev = lastFrameEnd;
        if (prev > 0L) {
            longestFrameNs = Math.max(longestFrameNs, now - prev);
        }
        lastFrameEnd = now;
    }

    private static int[] chunkCounts(MinecraftServer server) {
        int[] n = {0, 0};
        EditSpeedBenchmarkReport.onServer(server, () -> {
            ServerWorld w = server.getOverworld();
            for (int[] f : FORCELOAD) {
                for (int cx = f[0] >> 4; cx <= f[2] >> 4; cx++) {
                    for (int cz = f[1] >> 4; cz <= f[3] >> 4; cz++) {
                        n[0]++;
                        if (w.getChunkManager().getWorldChunk(cx, cz) != null) n[1]++;
                    }
                }
            }
        });
        return n;
    }

    private static void onTickEnd(MinecraftServer server) {
        if (running) BenchLightProbe.sample(server);   // also while settling: light goes on after the result shows
        if (!running || finished) return;
        long now = System.nanoTime();
        longestGap = Math.max(longestGap, now - lastTickEnd);
        peakChunks = Math.max(peakChunks, server.getOverworld().getChunkManager().getLoadedChunkCount());
        lastTickEnd = now;
        ticks++;
        Step s = current;
        if (s != null && BenchmarkWorldSampler.isDone(server, s, ORIGINAL)) finish(now);
    }

    private static void finish(long at) {
        if (finished) return;
        longestGap = Math.max(longestGap, at - lastTickEnd);
        opEnd = at;
        finished = true;
    }
}

