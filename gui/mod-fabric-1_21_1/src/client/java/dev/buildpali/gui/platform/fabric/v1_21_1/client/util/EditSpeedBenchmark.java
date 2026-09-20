package dev.buildpali.gui.platform.fabric.v1_21_1.client.util;

import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.client.MinecraftClient;
import net.minecraft.registry.Registries;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.BlockPos;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.util.Identifier;

/**
 * -PeditorTest -PeditorTestFlag=bench: the same big edits by WorldEdit (the Fabric one in the dev mods) and by
 * BuildPali on the integrated server, each timed from its command to the moment the world holds the result —
 * BuildPali's job queue empty and every sample point the expected block — with the longest gap between server ticks
 * while it ran (an edit done inside one tick freezes the server for all of it). Boxes are far from the player, so the
 * client draws none of it, and in forceloaded chunks. The world seed and boxes go in editor-bench-report.txt, for the
 * FastAsyncWorldEdit side on a Paper server with the same terrain.
 *
 * <p>Each step runs {@code -Dbuildpali.bench.repeats} times (3): a run's time swings by whole server ticks and with
 * the machine's load, so the report gives each step's median and range, then every run. Before any of it: the boxes'
 * chunks generated (a ticket isn't enough) and the light engine idle; then untimed, a section-aligned 32³ box and a 1M
 * box of its own edited the way the timed steps are (the first timed run was where that code got compiled, 30-40%
 * slower). The run starts with the heap at full size (-Xms, build.gradle.kts): grown on the way, the first 4M edit
 * paid for it.
 */
public final class EditSpeedBenchmark {
    private EditSpeedBenchmark() {}

    private static final Logger LOGGER = LoggerFactory.getLogger("buildpali-editor-bench");
    private static final long STEP_TIMEOUT_NS = 300_000_000_000L;

    /** A box of blocks, with the points that show whether an edit has reached all of it. */
    private record Box(int x1, int y1, int z1, int x2, int y2, int z2) {
        long volume() { return (long) (x2 - x1 + 1) * (y2 - y1 + 1) * (z2 - z1 + 1); }

        /** The corners, the middle, and a few fixed points inside. */
        List<BlockPos> samples() {
            List<BlockPos> out = new ArrayList<>();
            for (int x : new int[]{x1, x2}) for (int y : new int[]{y1, y2}) for (int z : new int[]{z1, z2}) out.add(new BlockPos(x, y, z));
            out.add(new BlockPos((x1 + x2) / 2, (y1 + y2) / 2, (z1 + z2) / 2));
            Random r = new Random(7);
            for (int i = 0; i < 7; i++) {
                out.add(new BlockPos(x1 + r.nextInt(x2 - x1 + 1), y1 + r.nextInt(y2 - y1 + 1), z1 + r.nextInt(z2 - z1 + 1)));
            }
            return out;
        }

        String weFrom() { return x1 + "," + y1 + "," + z1; }
        String weTo() { return x2 + "," + y2 + "," + z2; }
        String bpFrom() { return x1 + " " + y1 + " " + z1; }
        String bpTo() { return x2 + " " + y2 + " " + z2; }
    }

    /**
     * One timed command: {@code expect} is a block id, or null for what was there before the first edit;
     * {@code setup}, run before it (untimed): the engine's first step switches BuildPali's fast edits on or off.
     */
    private record Step(String engine, String name, Box box, boolean select, String command, String expect, boolean warmup,
                        String setup, int run) {}

    /**
     * {@code wrong}: blocks in the box that aren't what the step should have left, counted after it (-1: not counted).
     * {@code liveMb}: heap still in use after a collection once the step is over (in-use at a tick's end counts its
     * garbage too); {@code chunks}: the most chunks loaded at any tick's end while it ran — a wide edit in land never
     * generated holds every chunk it has loaded ahead of its writes.
     */
    private record Timing(String engine, String name, int run, long blocks, double ms, double longestGapMs, int ticks, boolean ok,
                          long wrong, long liveMb, int chunks) {}

    private static final List<Step> STEPS = new ArrayList<>();
    private static final List<Timing> RESULTS = new ArrayList<>();
    private static final List<String> NOTES = new ArrayList<>();
    private static final java.util.Map<BlockPos, String> ORIGINAL = new java.util.HashMap<>();
    /** Every block of each box before the edits, as raw state ids (x, then y, then z): what an undo must bring back. */
    private static final java.util.Map<Box, int[]> BEFORE = new java.util.HashMap<>();

    /**
     * -PeditorTestFlag=bench_fresh: boxes in terrain never generated (not forceloaded, nothing read before the
     * step), so the edit generates its own chunks: what an edit out in unexplored land costs against the same edit
     * where the chunks exist. Their "before" is air (they are high in the sky).
     */
    private static final java.util.Set<Box> FRESH = new java.util.HashSet<>();
    private static final boolean FRESH_MODE = Boolean.getBoolean("buildpali.editorTest.bench_fresh");

    private static int stage = -1;
    /** When the chunk wait began, and how many polls in a row found every chunk generated and the light idle. */
    private static long readySince;
    private static int readyQuiet;
    private static int stepIdx = 0;
    private static int wait = 0;
    private static long seed;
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

    // BuildPali's action bar while a step runs, to hold its ETA to when the step really ended
    private static final java.util.regex.Pattern BAR = java.util.regex.Pattern.compile("(\\d+)%.*ETA:(--:--|(?:(\\d+):)?(\\d+):(\\d+))");
    /** {ms since the command, progress %, ETA in s or -1 for none}. */
    private static final List<double[]> BARS = java.util.Collections.synchronizedList(new ArrayList<>());
    private static final List<String> ETA_ROWS = new ArrayList<>();

    /** One client tick of the benchmark; true once the report is written and the client is stopping. */
    public static boolean tick(MinecraftClient client) {
        MinecraftServer server = client.getServer();
        if (server == null || client.player == null) {
            NOTES.add("no integrated server");
            return report(client);
        }
        if (wait > 0) {
            wait--;
            return false;
        }
        switch (stage) {
            case -1 -> {
                plan(client, server);
                stage = 0;
            }
            case 0 -> {   // the boxes' chunks generated (not just ticketed), and the light engine idle
                int[] c = chunkCounts(server);
                boolean[] lightBusy = {true};
                onServer(server, () -> lightBusy[0] = server.getOverworld().getChunkManager().getLightingProvider().hasUpdates());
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
                onServer(server, () -> {
                    ServerWorld w = server.getOverworld();
                    // a fresh box read now would be generated now, before its step
                    for (Step s : STEPS) {
                        if (FRESH.contains(s.box())) continue;
                        for (BlockPos p : s.box().samples()) ORIGINAL.putIfAbsent(p, id(w, p));
                    }
                    for (Step s : STEPS) if (!FRESH.contains(s.box())) BEFORE.computeIfAbsent(s.box(), b -> states(w, b));
                });
                long notAir = ORIGINAL.values().stream().filter(v -> !v.equals("minecraft:air")).count();
                NOTES.add("samples not air before the edits: " + notAir + (notAir > 0 ? " (terrain, or a run cut short: the times may be off)" : ""));
                stage = 1;
                wait = 40;
            }
            case 1 -> {   // next step: its selection
                if (stepIdx >= STEPS.size()) return report(client);
                Step s = STEPS.get(stepIdx);
                if (s.setup() != null) run(server, s.setup());
                if (s.select()) {
                    if (s.engine().equals("WorldEdit")) {
                        run(server, "//pos1 " + s.box().weFrom());
                        run(server, "//pos2 " + s.box().weTo());
                    } else {
                        run(server, "/bp sel pos1 " + s.box().bpFrom());
                        run(server, "/bp sel pos2 " + s.box().bpTo());
                    }
                }
                stage = 2;
                wait = 10;
            }
            case 2 -> {   // the timed command
                Step s = STEPS.get(stepIdx);
                finished = false;
                current = s;
                BARS.clear();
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
                    if (isDone(server, s)) finish(after);   // done inside the command: the server didn't tick meanwhile
                });
                stage = 3;
            }
            case 3 -> {   // until the world holds it
                Step s = STEPS.get(stepIdx);
                boolean timedOut = running && System.nanoTime() - opStart > STEP_TIMEOUT_NS;
                if (!finished && !timedOut) return false;
                running = false;
                double ms = ((finished ? opEnd : System.nanoTime()) - opStart) / 1e6;
                // the samples say when; every block of the box says whether it all happened (an undo that missed
                // part of an edit passed on 16 samples)
                long[] wrong = {-1};
                onServer(server, () -> wrong[0] = wrongBlocks(server.getOverworld(), s));
                Timing t = new Timing(s.engine(), s.name(), s.run(), s.box().volume(), ms, longestGap / 1e6, ticks, finished, wrong[0],
                    liveHeapMb(), peakChunks);
                if (!s.warmup()) RESULTS.add(t);
                if (!s.warmup() && s.run() == 1 && !s.engine().equals("WorldEdit")) ETA_ROWS.add(etaRow(s, ms));
                LOGGER.info("[Bench] {} {} #{} ({} blocks): {} ms, longest tick gap {} ms over {} ticks, {} wrong{}", s.engine(), s.name(),
                    s.run(), s.box().volume(), String.format("%.0f", ms), String.format("%.0f", longestGap / 1e6), ticks, wrong[0],
                    finished ? "" : " — TIMED OUT");
                stepIdx++;
                stage = 1;
                wait = 60;   // let the chunk saves and garbage from the last one settle
            }
            default -> { }
        }
        return false;
    }

    /** The boxes, far from the player on chunk lines, the steps for both engines, and the chunks to keep loaded. */
    private static void plan(MinecraftClient client, MinecraftServer server) {
        ServerTickEvents.END_SERVER_TICK.register(EditSpeedBenchmark::onTickEnd);
        net.fabricmc.fabric.api.client.message.v1.ClientReceiveMessageEvents.GAME.register((message, overlay) -> {
            Step s = current;
            if (!overlay || !running || finished || s == null || s.engine().equals("WorldEdit")) return;
            var m = BAR.matcher(message.getString().replaceAll("§.", ""));
            if (!m.find()) return;
            double eta = m.group(2).equals("--:--") ? -1
                : (m.group(3) == null ? 0 : Integer.parseInt(m.group(3)) * 3600) + Integer.parseInt(m.group(4)) * 60 + Integer.parseInt(m.group(5));
            BARS.add(new double[]{(System.nanoTime() - opStart) / 1e6, Integer.parseInt(m.group(1)), eta});
        });
        seed = server.getOverworld().getSeed();
        BlockPos p = client.player.getBlockPos();
        // a new strip each run: a run cut short leaves its blocks behind, and a box already full looks done at once
        int strip = (int) ((System.currentTimeMillis() / 1000) % 64);
        int bx = ((p.getX() + 640) >> 4) << 4;
        int bz = ((p.getZ() + 640 + strip * 256) >> 4) << 4;
        // BuildPali: fast edits (straight into chunk sections, the default); BPvanilla: /bp util fast off
        String[][] engines = {
            {"WorldEdit", "//set stone", "//replace stone dirt", "//undo", null},
            {"BuildPali", "/bp edit set stone", "/bp edit replace stone dirt", "/bp history undo", "/bp util fast on"},
            {"BPvanilla", "/bp edit set stone", "/bp edit replace stone dirt", "/bp history undo", "/bp util fast off"},
        };
        // -Dbuildpali.bench.engines=BuildPali: just those (a profiling run needn't wait on WorldEdit too)
        String only = System.getProperty("buildpali.bench.engines", "");
        int repeats = Math.max(1, Math.min(10, Integer.getInteger("buildpali.bench.repeats", 3)));
        NOTES.add("each step " + repeats + " times (-Dbuildpali.bench.repeats); the set, replace and undos of a box in turn, "
            + "each round leaving it as it was");
        for (int e = 0; e < engines.length; e++) {
            String name = engines[e][0];
            if (!only.isEmpty() && !java.util.Arrays.asList(only.split(",")).contains(name)) continue;
            int x0 = bx + e * 512;
            // 2x2x2 whole sections: warms up what the timed steps run (a 10³ box had no whole section in it)
            Box warm = new Box(x0, 224, bz, x0 + 31, 255, bz + 31);
            Box a = new Box(x0 + 32, 211, bz, x0 + 131, 310, bz + 99);
            Box b = new Box(x0 + 160, 211, bz, x0 + 359, 310, bz + 199);
            STEPS.add(new Step(name, "warm-up set 32k", warm, true, engines[e][1], "minecraft:stone", true, engines[e][4], 0));
            STEPS.add(new Step(name, "warm-up replace", warm, false, engines[e][2], "minecraft:dirt", true, null, 0));
            STEPS.add(new Step(name, "warm-up undo", warm, false, engines[e][3], "minecraft:stone", true, null, 0));
            STEPS.add(new Step(name, "warm-up undo", warm, false, engines[e][3], null, true, null, 0));
            // a 1M round of its own, untimed, in chunks the timed boxes don't share: the first timed run was still
            // 30-40% slower at writing than the ones after it, in its own chunks and in fresh ones alike
            Box warmBig = new Box(x0 + 32, 211, bz + 112, x0 + 131, 310, bz + 211);
            STEPS.add(new Step(name, "warm-up set 1M", warmBig, true, engines[e][1], "minecraft:stone", true, null, 0));
            STEPS.add(new Step(name, "warm-up replace 1M", warmBig, false, engines[e][2], "minecraft:dirt", true, null, 0));
            STEPS.add(new Step(name, "warm-up undo", warmBig, false, engines[e][3], "minecraft:stone", true, null, 0));
            STEPS.add(new Step(name, "warm-up undo", warmBig, false, engines[e][3], null, true, null, 0));
            if (FRESH_MODE) {
                // the same 1M set, and a replace (which reads every block first), where the chunks exist and where they
                // were never generated, in turn. The boxes are air, so the replace is air to stone.
                String replaceAir = engines[e][2].replace("stone dirt", "air stone");
                for (int r = 1; r <= repeats; r++) {
                    STEPS.add(new Step(name, "set 1M, chunks generated", a, true, engines[e][1], "minecraft:stone", false, null, r));
                    STEPS.add(new Step(name, "undo set 1M, chunks generated", a, false, engines[e][3], null, false, null, r));
                    // far out: 30k blocks past the boxes, a new place each run (strip) and each repeat. The engines'
                    // boxes are 512 apart, so a repeat steps 2048 (at 1024, BPvanilla's landed on WorldEdit's last
                    // ones), and the replace's box is 256 past the set's
                    Box f = new Box(x0 + 30_000 + r * 2_048, 211, bz, x0 + 30_099 + r * 2_048, 310, bz + 99);
                    FRESH.add(f);
                    STEPS.add(new Step(name, "set 1M, chunks never generated", f, true, engines[e][1], "minecraft:stone", false, null, r));
                    STEPS.add(new Step(name, "undo set 1M, chunks never generated", f, false, engines[e][3], null, false, null, r));
                    STEPS.add(new Step(name, "replace 1M, chunks generated", a, true, replaceAir, "minecraft:stone", false, null, r));
                    STEPS.add(new Step(name, "undo replace 1M, chunks generated", a, false, engines[e][3], null, false, null, r));
                    Box g = new Box(x0 + 30_256 + r * 2_048, 211, bz, x0 + 30_355 + r * 2_048, 310, bz + 99);
                    FRESH.add(g);
                    STEPS.add(new Step(name, "replace 1M, chunks never generated", g, true, replaceAir, "minecraft:stone", false, null, r));
                    STEPS.add(new Step(name, "undo replace 1M, chunks never generated", g, false, engines[e][3], null, false, null, r));
                    // the same million blocks as one flat layer: 4,096 chunks instead of 49, all of them to generate,
                    // which is what the look-ahead (128 loading at once) and the chunks' tickets have to hold up under.
                    // BuildPali only: WorldEdit would sit on the server thread for all of it.
                    if (!name.equals("BuildPali")) continue;
                    Box wide = new Box(x0 + 60_000 + r * 2_048, 211, bz, x0 + 61_023 + r * 2_048, 211, bz + 1_023);
                    FRESH.add(wide);
                    STEPS.add(new Step(name, "set 1M flat (4k chunks), never generated", wide, true, engines[e][1], "minecraft:stone", false, null, r));
                    STEPS.add(new Step(name, "undo set 1M flat (4k chunks), never generated", wide, false, engines[e][3], null, false, null, r));
                }
                FORCELOAD.add(new int[]{x0, bz, x0 + 175, bz + 211});
                continue;
            }
            for (int r = 1; r <= repeats; r++) {
                STEPS.add(new Step(name, "set 1M", a, true, engines[e][1], "minecraft:stone", false, null, r));
                // an undo takes about twice as long as the set it undoes: this says which half of that is the undo's
                // way of writing and which is what it writes — the same box emptied by a set, and that set undone
                STEPS.add(new Step(name, "set 1M to air", a, false, engines[e][1].replace("stone", "air"), "minecraft:air", false, null, r));
                STEPS.add(new Step(name, "undo set 1M to air", a, false, engines[e][3], "minecraft:stone", false, null, r));
                STEPS.add(new Step(name, "replace 1M", a, false, engines[e][2], "minecraft:dirt", false, null, r));
                STEPS.add(new Step(name, "undo replace 1M", a, false, engines[e][3], "minecraft:stone", false, null, r));
                STEPS.add(new Step(name, "undo set 1M", a, false, engines[e][3], null, false, null, r));
            }
            for (int r = 1; r <= repeats; r++) {
                STEPS.add(new Step(name, "set 4M", b, true, engines[e][1], "minecraft:stone", false, null, r));
                STEPS.add(new Step(name, "undo set 4M", b, false, engines[e][3], null, false, null, r));
            }
            // kept loaded: vanilla takes 256 chunks per forceload, so two strips
            FORCELOAD.add(new int[]{x0, bz, x0 + 175, bz + 211});
            FORCELOAD.add(new int[]{x0 + 176, bz, x0 + 359, bz + 211});
        }
        run(server, "/forceload remove all");   // an earlier run's, if it was cut short
        for (int[] f : FORCELOAD) run(server, "/forceload add " + f[0] + " " + f[1] + " " + f[2] + " " + f[3]);
        // WorldEdit's //set must be WorldEdit's: BuildPali's preset takes a // name only where WorldEdit has none
        onServer(server, () -> {
            var root = server.getCommandManager().getDispatcher().getRoot();
            for (String c : new String[]{"/pos1", "/pos2", "/set", "/replace", "/undo"}) {
                var node = root.getChild(c);
                String owner = node == null || node.getCommand() == null ? "none" : node.getCommand().getClass().getName();
                NOTES.add("/" + c + " is handled by " + owner);
            }
        });
        NOTES.add("seed " + seed + "; boxes start at x=" + bx + " z=" + bz + " (WorldEdit), x=" + (bx + 512) + " (BuildPali), x="
            + (bx + 1024) + " (BPvanilla: BuildPali with /bp util fast off)");
        NOTES.add("heap " + java.lang.management.ManagementFactory.getMemoryMXBean().getHeapMemoryUsage().getInit() / (1024 * 1024)
            + " MB at start (the bench's run sets -Xms), max " + Runtime.getRuntime().maxMemory() / (1024 * 1024) + " MB, "
            + Runtime.getRuntime().availableProcessors() + " threads");
        LOGGER.info("[Bench] {} steps; {}", STEPS.size(), NOTES);
    }

    /**
     * {forceloaded chunks, how many of them are generated and loaded}. isChunkLoaded only says a chunk's ticket is high
     * enough, which it is as soon as /forceload runs; getWorldChunk has the chunk only once it is FULL.
     */
    private static int[] chunkCounts(MinecraftServer server) {
        int[] n = {0, 0};
        onServer(server, () -> {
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

    /** Every server tick while a step runs: the gap since the last one, and whether the world holds the result yet. */
    private static void onTickEnd(MinecraftServer server) {
        if (!running || finished) return;
        long now = System.nanoTime();
        longestGap = Math.max(longestGap, now - lastTickEnd);
        peakChunks = Math.max(peakChunks, server.getOverworld().getChunkManager().getLoadedChunkCount());
        lastTickEnd = now;
        ticks++;
        Step s = current;
        if (s != null && isDone(server, s)) finish(now);
    }

    private static void finish(long at) {
        if (finished) return;
        longestGap = Math.max(longestGap, at - lastTickEnd);
        opEnd = at;
        finished = true;
    }

    /** No BuildPali job left, and every sample point the block the step expects. On the server thread. */
    private static boolean isDone(MinecraftServer server, Step s) {
        if (bpJobs() > 0) return false;
        ServerWorld w = server.getOverworld();
        for (BlockPos p : s.box().samples()) {
            String want = s.expect() != null ? s.expect() : ORIGINAL.getOrDefault(p, "minecraft:air");
            if (!id(w, p).equals(want)) return false;
        }
        return true;
    }

    /**
     * Blocks in the step's box that aren't what it should have left: its block, or for an undo of the first edit, the
     * very state each block had before (not air: a box that cut into a hill counted the hill as wrong).
     */
    private static long wrongBlocks(ServerWorld w, Step s) {
        Block want = s.expect() != null ? Registries.BLOCK.get(Identifier.of(s.expect())) : null;
        int[] before = BEFORE.get(s.box());
        Box b = s.box();
        BlockPos.Mutable p = new BlockPos.Mutable();
        long wrong = 0;
        int i = 0;
        for (int x = b.x1(); x <= b.x2(); x++) {
            for (int y = b.y1(); y <= b.y2(); y++) {
                for (int z = b.z1(); z <= b.z2(); z++, i++) {
                    BlockState st = w.getBlockState(p.set(x, y, z));
                    boolean ok = want != null ? st.getBlock() == want
                        : before != null ? Block.getRawIdFromState(st) == before[i] : st.isAir();
                    if (!ok) wrong++;
                }
            }
        }
        return wrong;
    }

    /** A box's block states, x then y then z. */
    private static int[] states(ServerWorld w, Box b) {
        int[] out = new int[(int) b.volume()];
        BlockPos.Mutable p = new BlockPos.Mutable();
        int i = 0;
        for (int x = b.x1(); x <= b.x2(); x++) {
            for (int y = b.y1(); y <= b.y2(); y++) {
                for (int z = b.z1(); z <= b.z2(); z++) out[i++] = Block.getRawIdFromState(w.getBlockState(p.set(x, y, z)));
            }
        }
        return out;
    }

    /**
     * One BuildPali step's action bar held to its real end: when an ETA first showed, how far off the ETA was when a
     * quarter, half and three quarters of the step had run (+: it said longer than was left; it's in whole seconds),
     * the most progress shown, and how often progress went back.
     */
    private static String etaRow(Step s, double ms) {
        List<double[]> bars;
        synchronized (BARS) {
            bars = new ArrayList<>(BARS);
        }
        double firstEta = -1, lastPct = -1, topPct = 0;
        int back = 0;
        // the curve, a bar a second, in the log: "2.0s 12% eta 20"
        StringBuilder curve = new StringBuilder();
        double nextAt = 0;
        for (double[] b : bars) {
            if (b[0] < nextAt) continue;
            curve.append(String.format(" %.1fs %.0f%% eta %.0f;", b[0] / 1000, b[1], b[2]));
            nextAt = b[0] + 1000;
        }
        LOGGER.info("[Bench] {} {} bars over {} ms:{}", s.engine(), s.name(), String.format("%.0f", ms), curve);
        for (double[] b : bars) {
            if (firstEta < 0 && b[2] >= 0) firstEta = b[0];
            if (b[1] < lastPct) back++;
            lastPct = b[1];
            topPct = Math.max(topPct, b[1]);
        }
        StringBuilder errs = new StringBuilder();
        for (double f : new double[]{0.25, 0.5, 0.75}) {
            double[] shown = null;   // the ETA on screen at that moment, and when it was worked out
            for (double[] b : bars) if (b[0] <= ms * f && b[2] >= 0) shown = b;
            errs.append(String.format(" %8s", shown == null ? "-" : String.format("%+.1f s", shown[2] - (ms - shown[0]) / 1000.0)));
        }
        return String.format("  %-10s %-16s %5d %12s%s %6.0f%% %5d", s.engine(), s.name(), bars.size(),
            firstEta < 0 ? "never" : String.format("%.1f s", firstEta / 1000.0), errs, topPct, back);
    }

    /** The middle of sorted {@code v} (the mean of the two middle ones for an even count). */
    private static double median(double[] v) {
        if (v.length == 0) return 0;
        int m = v.length / 2;
        return v.length % 2 == 1 ? v[m] : (v[m - 1] + v[m]) / 2;
    }

    /** BuildPali's running and waiting jobs, server-wide. */
    private static int bpJobs() {
        try {
            Class<?> q = Class.forName("dev.buildpali.core.platform.fabric.v1_21_1.command.PlayerWorkQueue");
            int active = ((java.util.concurrent.atomic.AtomicInteger) q.getMethod("getServerActiveJobs").invoke(null)).get();
            int waiting = ((java.util.Queue<?>) q.getMethod("getServerWaitingQueue").invoke(null)).size();
            return active + waiting;
        } catch (ReflectiveOperationException e) {
            return 0;
        }
    }

    private static String id(ServerWorld w, BlockPos p) {
        return Registries.BLOCK.getId(w.getBlockState(p).getBlock()).toString();
    }

    private static void run(MinecraftServer server, String command) {
        server.execute(() -> {
            try {
                ServerPlayerEntity sp = server.getPlayerManager().getPlayer(MinecraftClient.getInstance().player.getUuid());
                server.getCommandManager().executeWithPrefix(sp != null ? sp.getCommandSource() : server.getCommandSource(), command);
            } catch (Throwable t) {
                LOGGER.warn("[Bench] {} threw {}", command, t.toString());
            }
        });
    }

    /** Heap still in use once a step's garbage is collected: what it left behind (loaded chunks, history). */
    private static long liveHeapMb() {
        Runtime rt = Runtime.getRuntime();
        System.gc();
        try {
            Thread.sleep(50);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
        return (rt.totalMemory() - rt.freeMemory()) >> 20;
    }

    private static void onServer(MinecraftServer server, Runnable r) {
        try {
            server.submit(r).get(10, java.util.concurrent.TimeUnit.SECONDS);
        } catch (Exception e) {
            LOGGER.warn("[Bench] server task failed: {}", e.toString());
        }
    }

    private static boolean report(MinecraftClient client) {
        StringBuilder sb = new StringBuilder();
        sb.append("BuildPali edit speed benchmark (integrated server)\n");
        sb.append("==================================================\n");
        for (String n : NOTES) sb.append("  ").append(n).append('\n');
        // per step: the median of its runs and how far they spread (max - min against the median)
        sb.append(String.format("  %-10s %-16s %10s %4s %8s %8s %8s %7s %6s %12s %8s %8s %10s  %s%n", "engine", "step", "blocks", "runs",
            "median", "min", "max", "spread", "ticks", "longest gap", "live MB", "chunks", "wrong", "done"));
        java.util.Map<String, List<Timing>> bySteps = new java.util.LinkedHashMap<>();
        for (Timing t : RESULTS) bySteps.computeIfAbsent(t.engine() + "|" + t.name(), k -> new ArrayList<>()).add(t);
        for (List<Timing> runs : bySteps.values()) {
            Timing first = runs.get(0);
            double[] ms = runs.stream().mapToDouble(Timing::ms).sorted().toArray();
            double[] tk = runs.stream().mapToDouble(Timing::ticks).sorted().toArray();
            double med = median(ms);
            sb.append(String.format("  %-10s %-16s %,10d %4d %,8.0f %,8.0f %,8.0f %6.0f%% %6.0f %9.0f ms %,8d %,8d %,10d  %s%n", first.engine(),
                first.name(), first.blocks(), runs.size(), med, ms[0], ms[ms.length - 1], med > 0 ? 100 * (ms[ms.length - 1] - ms[0]) / med : 0,
                median(tk), runs.stream().mapToDouble(Timing::longestGapMs).max().orElse(0),
                runs.stream().mapToLong(Timing::liveMb).max().orElse(0), runs.stream().mapToInt(Timing::chunks).max().orElse(0),
                runs.stream().mapToLong(Timing::wrong).sum(), runs.stream().allMatch(Timing::ok) ? "yes" : "TIMED OUT"));
        }
        sb.append("  each run:\n");
        sb.append(String.format("  %-10s %-16s %3s %10s %10s %12s %6s %8s %8s %10s  %s%n", "engine", "step", "#", "blocks", "ms",
            "longest gap", "ticks", "live MB", "chunks", "wrong", "done"));
        for (Timing t : RESULTS) {
            sb.append(String.format("  %-10s %-16s %3d %,10d %,10.0f %9.0f ms %6d %,8d %,8d %,10d  %s%n", t.engine(), t.name(), t.run(),
                t.blocks(), t.ms(), t.longestGapMs(), t.ticks(), t.liveMb(), t.chunks(), t.wrong(), t.ok() ? "yes" : "TIMED OUT"));
        }
        if (!ETA_ROWS.isEmpty()) {
            sb.append("  BuildPali's action bar (first run of each step): its ETA against what was really left, a quarter / half / three quarters in\n");
            sb.append(String.format("  %-10s %-16s %5s %12s %8s %8s %8s %7s %5s%n", "engine", "step", "bars", "first ETA at", "25%", "50%", "75%", "top", "back"));
            for (String row : ETA_ROWS) sb.append(row).append('\n');
        }
        // nothing of ours stays loaded: forceloaded chunks outlive the run, and the next one ticked both
        MinecraftServer server = client.getServer();
        if (server != null) run(server, "/forceload remove all");
        String text = sb.toString();
        for (String line : text.split("\n")) LOGGER.info("[Bench] {}", line);
        try {
            Files.write(new File("editor-bench-report.txt").toPath(), text.getBytes(StandardCharsets.UTF_8));
        } catch (Exception e) {
            LOGGER.warn("[Bench] could not write the report: {}", e.toString());
        }
        client.scheduleStop();
        return true;
    }
}
