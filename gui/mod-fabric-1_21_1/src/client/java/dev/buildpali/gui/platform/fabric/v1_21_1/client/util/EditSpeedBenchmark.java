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

/**
 * -PeditorTest -PeditorTestFlag=bench: the same big edits by WorldEdit (the Fabric one in the dev mods) and by
 * BuildPali on the integrated server, each timed from its command to the moment the world holds the result —
 * BuildPali's job queue empty and every sample point the expected block — with the longest gap between server ticks
 * while it ran (an edit done inside one tick freezes the server for all of it). Boxes are far from the player, so the
 * client draws none of it, and in forceloaded chunks. The world seed and boxes go in editor-bench-report.txt, for the
 * FastAsyncWorldEdit side on a Paper server with the same terrain.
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

    /** One timed command: {@code expect} is a block id, or null for what was there before the first edit. */
    private record Step(String engine, String name, Box box, boolean select, String command, String expect, boolean warmup) {}

    /** {@code wrong}: blocks in the box that aren't what the step should have left, counted after it (-1: not counted). */
    private record Timing(String engine, String name, long blocks, double ms, double longestGapMs, int ticks, boolean ok, long wrong) {}

    private static final List<Step> STEPS = new ArrayList<>();
    private static final List<Timing> RESULTS = new ArrayList<>();
    private static final List<String> NOTES = new ArrayList<>();
    private static final java.util.Map<BlockPos, String> ORIGINAL = new java.util.HashMap<>();

    private static int stage = -1;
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
            case 0 -> {   // the boxes' chunks loaded and kept loaded
                if (!chunksLoaded(server)) {
                    wait = 20;
                    return false;
                }
                onServer(server, () -> {
                    ServerWorld w = server.getOverworld();
                    for (Step s : STEPS) for (BlockPos p : s.box().samples()) ORIGINAL.putIfAbsent(p, id(w, p));
                });
                long notAir = ORIGINAL.values().stream().filter(v -> !v.equals("minecraft:air")).count();
                NOTES.add("samples not air before the edits: " + notAir + (notAir > 0 ? " (terrain, or a run cut short: the times may be off)" : ""));
                stage = 1;
                wait = 40;
            }
            case 1 -> {   // next step: its selection
                if (stepIdx >= STEPS.size()) return report(client);
                Step s = STEPS.get(stepIdx);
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
                server.execute(() -> {
                    ServerPlayerEntity sp = server.getPlayerManager().getPlayer(client.player.getUuid());
                    ticks = 0;
                    longestGap = 0;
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
                Timing t = new Timing(s.engine(), s.name(), s.box().volume(), ms, longestGap / 1e6, ticks, finished, wrong[0]);
                if (!s.warmup()) RESULTS.add(t);
                LOGGER.info("[Bench] {} {} ({} blocks): {} ms, longest tick gap {} ms over {} ticks, {} wrong{}", s.engine(), s.name(),
                    s.box().volume(), String.format("%.0f", ms), String.format("%.0f", longestGap / 1e6), ticks, wrong[0],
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
        seed = server.getOverworld().getSeed();
        BlockPos p = client.player.getBlockPos();
        // a new strip each run: a run cut short leaves its blocks behind, and a box already full looks done at once
        int strip = (int) ((System.currentTimeMillis() / 1000) % 64);
        int bx = ((p.getX() + 640) >> 4) << 4;
        int bz = ((p.getZ() + 640 + strip * 256) >> 4) << 4;
        String[][] engines = {
            {"WorldEdit", "//set stone", "//replace stone dirt", "//undo"},
            {"BuildPali", "/bp edit set stone", "/bp edit replace stone dirt", "/bp history undo"},
        };
        for (int e = 0; e < engines.length; e++) {
            String name = engines[e][0];
            int x0 = bx + e * 512;
            Box warm = new Box(x0, 211, bz, x0 + 9, 220, bz + 9);
            Box a = new Box(x0 + 32, 211, bz, x0 + 131, 310, bz + 99);
            Box b = new Box(x0 + 160, 211, bz, x0 + 359, 310, bz + 199);
            STEPS.add(new Step(name, "warm-up set 1k", warm, true, engines[e][1], "minecraft:stone", true));
            STEPS.add(new Step(name, "warm-up undo", warm, false, engines[e][3], null, true));
            STEPS.add(new Step(name, "set 1M", a, true, engines[e][1], "minecraft:stone", false));
            STEPS.add(new Step(name, "replace 1M", a, false, engines[e][2], "minecraft:dirt", false));
            STEPS.add(new Step(name, "undo replace 1M", a, false, engines[e][3], "minecraft:stone", false));
            STEPS.add(new Step(name, "undo set 1M", a, false, engines[e][3], null, false));
            STEPS.add(new Step(name, "set 4M", b, true, engines[e][1], "minecraft:stone", false));
            STEPS.add(new Step(name, "undo set 4M", b, false, engines[e][3], null, false));
            // kept loaded: vanilla takes 256 chunks per forceload, so two strips
            FORCELOAD.add(new int[]{x0, bz, x0 + 175, bz + 199});
            FORCELOAD.add(new int[]{x0 + 176, bz, x0 + 359, bz + 199});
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
        NOTES.add("seed " + seed + "; boxes start at x=" + bx + " z=" + bz + " (WorldEdit), x=" + (bx + 512) + " (BuildPali)");
        NOTES.add("max heap " + Runtime.getRuntime().maxMemory() / (1024 * 1024) + " MB, " + Runtime.getRuntime().availableProcessors() + " threads");
        LOGGER.info("[Bench] {} steps; {}", STEPS.size(), NOTES);
    }

    private static boolean chunksLoaded(MinecraftServer server) {
        boolean[] ok = {true};
        onServer(server, () -> {
            ServerWorld w = server.getOverworld();
            for (int[] f : FORCELOAD) {
                for (int cx = f[0] >> 4; cx <= f[2] >> 4; cx++) {
                    for (int cz = f[1] >> 4; cz <= f[3] >> 4; cz++) {
                        if (!w.getChunkManager().isChunkLoaded(cx, cz)) ok[0] = false;
                    }
                }
            }
        });
        return ok[0];
    }

    /** Every server tick while a step runs: the gap since the last one, and whether the world holds the result yet. */
    private static void onTickEnd(MinecraftServer server) {
        if (!running || finished) return;
        long now = System.nanoTime();
        longestGap = Math.max(longestGap, now - lastTickEnd);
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

    /** Blocks in the step's box that aren't what it should have left (an undo of a set: air, the boxes start empty). */
    private static long wrongBlocks(ServerWorld w, Step s) {
        net.minecraft.block.Block want = Registries.BLOCK.get(net.minecraft.util.Identifier.of(s.expect() != null ? s.expect() : "minecraft:air"));
        Box b = s.box();
        BlockPos.Mutable p = new BlockPos.Mutable();
        long wrong = 0;
        for (int x = b.x1(); x <= b.x2(); x++) {
            for (int y = b.y1(); y <= b.y2(); y++) {
                for (int z = b.z1(); z <= b.z2(); z++) {
                    if (w.getBlockState(p.set(x, y, z)).getBlock() != want) wrong++;
                }
            }
        }
        return wrong;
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
        sb.append(String.format("  %-10s %-16s %10s %10s %12s %6s %10s  %s%n", "engine", "step", "blocks", "ms", "longest gap", "ticks", "wrong", "done"));
        for (Timing t : RESULTS) {
            sb.append(String.format("  %-10s %-16s %,10d %,10.0f %9.0f ms %6d %,10d  %s%n", t.engine(), t.name(), t.blocks(), t.ms(),
                t.longestGapMs(), t.ticks(), t.wrong(), t.ok() ? "yes" : "TIMED OUT"));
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
