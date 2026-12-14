package dev.buildpali.gui.platform.fabric.v1_21_1.client.util.testing.bench;

import dev.buildpali.gui.platform.fabric.v1_21_1.client.util.testing.bench.EditSpeedBenchmark.Step;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.util.testing.bench.EditSpeedBenchmarkReport.Box;
import net.minecraft.client.MinecraftClient;
import net.minecraft.server.MinecraftServer;
import net.minecraft.util.math.BlockPos;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.List;
import java.util.Set;
import java.util.Arrays;

/**
 * Plans benchmark test boxes, engines, steps, and chunk forceload ranges.
 */
public final class BenchmarkStepPlanner {

    private static final Logger LOGGER = LoggerFactory.getLogger("buildpali-editor-bench");

    private BenchmarkStepPlanner() {}

    public static void plan(
            MinecraftClient client,
            MinecraftServer server,
            List<Step> steps,
            List<String> notes,
            List<int[]> forceload,
            Set<Box> freshSet,
            boolean freshMode
    ) {
        long seed = server.getOverworld().getSeed();
        BlockPos spawn = client.player.getWorld().getSpawnPos();
        int strip = (int) ((System.currentTimeMillis() / 1000) % 64);
        int bx = ((spawn.getX() + 640) >> 4) << 4;
        int bz = ((spawn.getZ() + 640 + strip * 256) >> 4) << 4;

        String[][] engines = {
            {"WorldEdit", "//set stone", "//replace stone dirt", "//undo", null},
            {"BuildPali", "/bp edit set stone", "/bp edit replace stone dirt", "/bp history undo", "/bp system configuration fast on"},
            {"BPvanilla", "/bp edit set stone", "/bp edit replace stone dirt", "/bp history undo", "/bp system configuration fast off"},
        };

        String only = System.getProperty("buildpali.bench.engines", "");
        int repeats = Math.max(1, Math.min(10, Integer.getInteger("buildpali.bench.repeats", 3)));
        notes.add("each step " + repeats + " times (-Dbuildpali.bench.repeats); the set, replace and undos of a box in turn, "
            + "each round leaving it as it was");

        for (int e = 0; e < engines.length; e++) {
            String name = engines[e][0];
            if (!only.isEmpty() && !Arrays.asList(only.split(",")).contains(name)) continue;
            int x0 = bx + e * 512;
            Box warm = new Box(x0, 224, bz, x0 + 31, 255, bz + 31);
            Box a = new Box(x0 + 32, 211, bz, x0 + 131, 310, bz + 99);
            Box b = new Box(x0 + 160, 211, bz, x0 + 359, 310, bz + 199);

            steps.add(new Step(name, "warm-up set 32k", warm, true, engines[e][1], "minecraft:stone", true, engines[e][4], 0));
            steps.add(new Step(name, "warm-up replace", warm, false, engines[e][2], "minecraft:dirt", true, null, 0));
            steps.add(new Step(name, "warm-up undo", warm, false, engines[e][3], "minecraft:stone", true, null, 0));
            steps.add(new Step(name, "warm-up undo", warm, false, engines[e][3], null, true, null, 0));

            Box warmBig = new Box(x0 + 32, 211, bz + 112, x0 + 131, 310, bz + 211);
            steps.add(new Step(name, "warm-up set 1M", warmBig, true, engines[e][1], "minecraft:stone", true, null, 0));
            steps.add(new Step(name, "warm-up replace 1M", warmBig, false, engines[e][2], "minecraft:dirt", true, null, 0));
            steps.add(new Step(name, "warm-up undo", warmBig, false, engines[e][3], "minecraft:stone", true, null, 0));
            steps.add(new Step(name, "warm-up undo", warmBig, false, engines[e][3], null, true, null, 0));

            if (freshMode) {
                String replaceAir = engines[e][2].replace("stone dirt", "air stone");
                for (int r = 1; r <= repeats; r++) {
                    steps.add(new Step(name, "set 1M, chunks generated", a, true, engines[e][1], "minecraft:stone", false, null, r));
                    steps.add(new Step(name, "undo set 1M, chunks generated", a, false, engines[e][3], null, false, null, r));

                    Box f = new Box(x0 + 30_000 + r * 2_048, 211, bz, x0 + 30_099 + r * 2_048, 310, bz + 99);
                    freshSet.add(f);
                    steps.add(new Step(name, "set 1M, chunks never generated", f, true, engines[e][1], "minecraft:stone", false, null, r));
                    steps.add(new Step(name, "undo set 1M, chunks never generated", f, false, engines[e][3], null, false, null, r));
                    steps.add(new Step(name, "replace 1M, chunks generated", a, true, replaceAir, "minecraft:stone", false, null, r));
                    steps.add(new Step(name, "undo replace 1M, chunks generated", a, false, engines[e][3], null, false, null, r));

                    Box g = new Box(x0 + 30_256 + r * 2_048, 211, bz, x0 + 30_355 + r * 2_048, 310, bz + 99);
                    freshSet.add(g);
                    steps.add(new Step(name, "replace 1M, chunks never generated", g, true, replaceAir, "minecraft:stone", false, null, r));
                    steps.add(new Step(name, "undo replace 1M, chunks never generated", g, false, engines[e][3], null, false, null, r));

                    if (!name.equals("BuildPali")) continue;
                    Box wide = new Box(x0 + 60_000 + r * 2_048, 211, bz, x0 + 61_023 + r * 2_048, 211, bz + 1_023);
                    freshSet.add(wide);
                    steps.add(new Step(name, "set 1M flat (4k chunks), never generated", wide, true, engines[e][1], "minecraft:stone", false, null, r));
                    steps.add(new Step(name, "undo set 1M flat (4k chunks), never generated", wide, false, engines[e][3], null, false, null, r));
                }
                forceload.add(new int[]{x0, bz, x0 + 175, bz + 211});
                continue;
            }

            if (System.getProperty("buildpali.bench.suite", "").equals("small")) {
                // 4M cells in a box on section boundaries (160 = 10 sections a side), one block
                Box s4 = new Box(x0 + 160, 160, bz, x0 + 319, 319, bz + 159);
                for (int r = 1; r <= repeats; r++) {
                    steps.add(new Step(name, "set 4M aligned", s4, true, engines[e][1], "minecraft:stone", false, null, r));
                    steps.add(new Step(name, "undo 4M aligned", s4, false, engines[e][3], null, false, null, r));
                }
                // a mask that reads the cell below and holds everywhere here (no bedrock under the box): past 2M changes the edit writes on and reads remembered old blocks
                for (int r = 1; r <= repeats; r++) {
                    steps.add(new Step(name, "set 4M, neighbour mask", s4, true, engines[e][1] + " mask=!above(bedrock)", "minecraft:stone", false, null, r));
                    steps.add(new Step(name, "undo 4M, neighbour mask", s4, false, engines[e][3], null, false, null, r));
                }
                // the player above the box's middle: the chunks it changes are sent (the first such step moves it there)
                String above = "/tp @s " + (x0 + 240) + " 330 " + (bz + 80);
                for (int r = 1; r <= repeats; r++) {
                    steps.add(new Step(name, "set 4M, watched", s4, true, engines[e][1], "minecraft:stone", false, r == 1 ? above : null, r));
                    steps.add(new Step(name, "undo 4M, watched", s4, false, engines[e][3], null, false, null, r));
                }
                forceload.add(new int[]{x0, bz, x0 + 175, bz + 211});
                forceload.add(new int[]{x0 + 176, bz, x0 + 359, bz + 211});
                continue;
            }
            if (System.getProperty("buildpali.bench.suite", "").equals("large")) {
                Box s4 = new Box(x0 + 160, 160, bz, x0 + 319, 319, bz + 159);
                for (int r = 1; r <= repeats; r++) {
                    steps.add(new Step(name, "set 4M mixed", s4, true, engines[e][1].replace("stone", "stone,cobblestone"),
                        "minecraft:stone,minecraft:cobblestone", false, null, r));
                    steps.add(new Step(name, "undo 4M mixed", s4, false, engines[e][3], null, false, null, r));
                }
                Box u4 = new Box(x0 + 160, 211, bz, x0 + 359, 310, bz + 199);
                for (int r = 1; r <= repeats; r++) {
                    steps.add(new Step(name, "set 4M unaligned", u4, true, engines[e][1], "minecraft:stone", false, null, r));
                    steps.add(new Step(name, "undo 4M unaligned", u4, false, engines[e][3], null, false, null, r));
                }
                Box s10 = new Box(x0 + 160, 160, bz, x0 + 399, 319, bz + 255);
                for (int r = 1; r <= repeats; r++) {
                    steps.add(new Step(name, "set 9.8M aligned", s10, true, engines[e][1], "minecraft:stone", false, null, r));
                    steps.add(new Step(name, "undo 9.8M aligned", s10, false, engines[e][3], null, false, null, r));
                }
                for (int r = 1; r <= repeats; r++) {
                    steps.add(new Step(name, "set 9.8M mixed", s10, true, engines[e][1].replace("stone", "stone,cobblestone"),
                        "minecraft:stone,minecraft:cobblestone", false, null, r));
                    steps.add(new Step(name, "undo 9.8M mixed", s10, false, engines[e][3], null, false, null, r));
                }
                forceload.add(new int[]{x0, bz, x0 + 159, bz + 223});
                forceload.add(new int[]{x0 + 160, bz, x0 + 287, bz + 255});
                forceload.add(new int[]{x0 + 288, bz, x0 + 399, bz + 255});
                continue;
            }
            for (int r = 1; r <= repeats; r++) {
                steps.add(new Step(name, "set 1M", a, true, engines[e][1], "minecraft:stone", false, null, r));
                steps.add(new Step(name, "set 1M to air", a, false, engines[e][1].replace("stone", "air"), "minecraft:air", false, null, r));
                steps.add(new Step(name, "undo set 1M to air", a, false, engines[e][3], "minecraft:stone", false, null, r));
                steps.add(new Step(name, "replace 1M", a, false, engines[e][2], "minecraft:dirt", false, null, r));
                steps.add(new Step(name, "undo replace 1M", a, false, engines[e][3], "minecraft:stone", false, null, r));
                steps.add(new Step(name, "undo set 1M", a, false, engines[e][3], null, false, null, r));
            }
            for (int r = 1; r <= repeats; r++) {
                steps.add(new Step(name, "set 4M", b, true, engines[e][1], "minecraft:stone", false, null, r));
                steps.add(new Step(name, "undo set 4M", b, false, engines[e][3], null, false, null, r));
            }

            forceload.add(new int[]{x0, bz, x0 + 175, bz + 211});
            forceload.add(new int[]{x0 + 176, bz, x0 + 359, bz + 211});
        }

        if (freshMode) notes.add(EditSpeedBenchmarkReport.freshGroundNote(server, freshSet));
        EditSpeedBenchmarkReport.runCommand(server, "/forceload remove all");
        for (int[] f : forceload) EditSpeedBenchmarkReport.runCommand(server, "/forceload add " + f[0] + " " + f[1] + " " + f[2] + " " + f[3]);

        EditSpeedBenchmarkReport.onServer(server, () -> {
            var root = server.getCommandManager().getDispatcher().getRoot();
            for (String c : new String[]{"/pos1", "/pos2", "/set", "/replace", "/undo"}) {
                var node = root.getChild(c);
                String owner = node == null || node.getCommand() == null ? "none" : node.getCommand().getClass().getName();
                notes.add("/" + c + " is handled by " + owner);
            }
        });

        notes.add("seed " + seed + "; boxes start at x=" + bx + " z=" + bz + " (WorldEdit), x=" + (bx + 512) + " (BuildPali), x="
            + (bx + 1024) + " (BPvanilla: BuildPali with /bp system configuration fast off)");
        notes.add("heap " + java.lang.management.ManagementFactory.getMemoryMXBean().getHeapMemoryUsage().getInit() / (1024 * 1024)
            + " MB at start (the bench's run sets -Xms), max " + Runtime.getRuntime().maxMemory() / (1024 * 1024) + " MB, "
            + Runtime.getRuntime().availableProcessors() + " threads");
        LOGGER.info("[Bench] {} steps; {}", steps.size(), notes);
    }
}

