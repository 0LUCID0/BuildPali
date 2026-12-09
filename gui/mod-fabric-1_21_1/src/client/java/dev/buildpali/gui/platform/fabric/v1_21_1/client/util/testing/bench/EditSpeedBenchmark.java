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

    public record Timing(String engine, String name, int run, long blocks, double ms, double longestGapMs, int ticks, boolean ok,
                         long wrong, long liveMb, int chunks) {}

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
    private static volatile int ticks;
    private static volatile int peakChunks;
    private static final List<String> ETA_ROWS = new ArrayList<>();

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
                EditSpeedBenchmarkReport.onServer(server, () -> lightBusy[0] = server.getOverworld().getChunkManager().getLightingProvider().hasUpdates());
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
                wait = 10;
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
                    peakChunks = 0;
                    opStart = System.nanoTime();
                    lastTickEnd = opStart;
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
                running = false;
                double ms = ((finished ? opEnd : System.nanoTime()) - opStart) / 1e6;
                long[] wrong = {-1};
                EditSpeedBenchmarkReport.onServer(server, () -> wrong[0] = BenchmarkWorldSampler.wrongBlocks(server.getOverworld(), s, BEFORE));
                Timing t = new Timing(s.engine(), s.name(), s.run(), s.box().volume(), ms, longestGap / 1e6, ticks, finished, wrong[0],
                    EditSpeedBenchmarkReport.liveHeapMb(), peakChunks);
                if (!s.warmup()) RESULTS.add(t);
                if (!s.warmup() && s.run() == 1 && !s.engine().equals("WorldEdit")) ETA_ROWS.add(BenchmarkEtaTracker.etaRow(s, ms));
                LOGGER.info("[Bench] {} {} #{} ({} blocks): {} ms, longest tick gap {} ms over {} ticks, {} wrong{}", s.engine(), s.name(),
                    s.run(), s.box().volume(), String.format("%.0f", ms), String.format("%.0f", longestGap / 1e6), ticks, wrong[0],
                    finished ? "" : " — TIMED OUT");
                stepIdx++;
                stage = 1;
                wait = 60;
            }
            default -> { }
        }
        return false;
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

