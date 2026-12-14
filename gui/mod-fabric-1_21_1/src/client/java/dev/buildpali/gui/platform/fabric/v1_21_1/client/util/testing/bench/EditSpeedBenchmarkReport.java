package dev.buildpali.gui.platform.fabric.v1_21_1.client.util.testing.bench;

import net.minecraft.client.MinecraftClient;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.util.math.BlockPos;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.TimeUnit;
import net.minecraft.util.WorldSavePath;

/**
 * 벤치마크 결과 레포트 생성 및 파일 출력 유틸리티.
 */
public final class EditSpeedBenchmarkReport {
    private static final Logger LOGGER = LoggerFactory.getLogger("buildpali-editor-bench");

    private EditSpeedBenchmarkReport() {}

    /** A box of blocks, with the points that show whether an edit has reached all of it. */
    public record Box(int x1, int y1, int z1, int x2, int y2, int z2) {
        public long volume() { return (long) (x2 - x1 + 1) * (y2 - y1 + 1) * (z2 - z1 + 1); }

        /** The corners, the middle, and a few fixed points inside. */
        public List<BlockPos> samples() {
            List<BlockPos> out = new ArrayList<>();
            for (int x : new int[]{x1, x2}) for (int y : new int[]{y1, y2}) for (int z : new int[]{z1, z2}) out.add(new BlockPos(x, y, z));
            out.add(new BlockPos((x1 + x2) / 2, (y1 + y2) / 2, (z1 + z2) / 2));
            Random r = new Random(7);
            for (int i = 0; i < 7; i++) {
                out.add(new BlockPos(x1 + r.nextInt(x2 - x1 + 1), y1 + r.nextInt(y2 - y1 + 1), z1 + r.nextInt(z2 - z1 + 1)));
            }
            return out;
        }

        public String weFrom() { return x1 + "," + y1 + "," + z1; }
        public String weTo() { return x2 + "," + y2 + "," + z2; }
        public String bpFrom() { return x1 + " " + y1 + " " + z1; }
        public String bpTo() { return x2 + " " + y2 + " " + z2; }
    }

    public static boolean report(MinecraftClient client, List<String> notes,
                                  List<EditSpeedBenchmark.Timing> results,
                                  List<String> etaRows) {
        StringBuilder sb = new StringBuilder();
        sb.append("BuildPali edit speed benchmark (integrated server)\n");
        sb.append("==================================================\n");
        for (String n : notes) sb.append("  ").append(n).append('\n');

        sb.append(String.format("  %-10s %-16s %10s %4s %8s %8s %8s %7s %6s %12s %11s %8s %8s %10s  %s%n", "engine", "step", "blocks", "runs",
            "median", "min", "max", "spread", "ticks", "longest gap", "max frame", "live MB", "chunks", "wrong", "done"));

        Map<String, List<EditSpeedBenchmark.Timing>> bySteps = new LinkedHashMap<>();
        for (EditSpeedBenchmark.Timing t : results) bySteps.computeIfAbsent(t.engine() + "|" + t.name(), k -> new ArrayList<>()).add(t);
        for (List<EditSpeedBenchmark.Timing> runs : bySteps.values()) {
            EditSpeedBenchmark.Timing first = runs.get(0);
            double[] ms = runs.stream().mapToDouble(EditSpeedBenchmark.Timing::ms).sorted().toArray();
            double[] tk = runs.stream().mapToDouble(EditSpeedBenchmark.Timing::ticks).sorted().toArray();
            double med = median(ms);
            sb.append(String.format("  %-10s %-16s %,10d %4d %,8.0f %,8.0f %,8.0f %6.0f%% %6.0f %9.0f ms %8.0f ms %,8d %,8d %,10d  %s%n", first.engine(),
                first.name(), first.blocks(), runs.size(), med, ms[0], ms[ms.length - 1], med > 0 ? 100 * (ms[ms.length - 1] - ms[0]) / med : 0,
                median(tk), runs.stream().mapToDouble(EditSpeedBenchmark.Timing::longestGapMs).max().orElse(0),
                runs.stream().mapToDouble(EditSpeedBenchmark.Timing::longestFrameMs).max().orElse(0),
                runs.stream().mapToLong(EditSpeedBenchmark.Timing::liveMb).max().orElse(0), runs.stream().mapToInt(EditSpeedBenchmark.Timing::chunks).max().orElse(0),
                runs.stream().mapToLong(EditSpeedBenchmark.Timing::wrong).sum(), runs.stream().allMatch(EditSpeedBenchmark.Timing::ok) ? "yes" : "TIMED OUT"));
        }
        sb.append("  each run:\n");
        sb.append("  ms = until the samples show the result; settled = until light, history and block updates are done too\n");
        sb.append(String.format("  %-10s %-16s %3s %10s %10s %10s %12s %6s %8s %8s %5s %7s %10s %10s  %s%n", "engine", "step", "#", "blocks", "ms",
            "settled", "longest gap", "ticks", "live MB", "chunks", "GCs", "GC ms", "recorded", "wrong", "done"));
        sb.append("  sent = bytes the server sent players from start to settle, encoded as for a real client (before compression)\n");
        for (EditSpeedBenchmark.Timing t : results) {
            sb.append(String.format("  %-10s %-16s %3d %,10d %,10.0f %10s %9.0f ms %6d %,8d %,8d %5d %,7d %,10d %,10d  %s%n", t.engine(), t.name(), t.run(),
                t.blocks(), t.ms(), t.settledMs() < 0 ? "-" : String.format("%,.0f", t.settledMs()), t.longestGapMs(), t.ticks(),
                t.liveMb(), t.chunks(), t.gcCount(), t.gcMs(), t.historyBlocks(), t.wrong(), t.ok() ? "yes" : "TIMED OUT"));
            sb.append(String.format("      sent %,d bytes in %,d packets (max client frame %.0f ms)%n",
                t.sentBytes(), t.sentPackets(), t.longestFrameMs()));
        }
        if (!etaRows.isEmpty()) {
            sb.append("  BuildPali's action bar (first run of each step): its ETA against what was really left, a quarter / half / three quarters in\n");
            sb.append(String.format("  %-10s %-16s %5s %12s %8s %8s %8s %7s %5s%n", "engine", "step", "bars", "first ETA at", "25%", "50%", "75%", "top", "back"));
            for (String row : etaRows) sb.append(row).append('\n');
        }

        MinecraftServer server = client.getServer();
        if (server != null) runCommand(server, "/forceload remove all");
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

    public static void runCommand(MinecraftServer server, String command) {
        server.execute(() -> {
            try {
                ServerPlayerEntity sp = server.getPlayerManager().getPlayer(MinecraftClient.getInstance().player.getUuid());
                server.getCommandManager().executeWithPrefix(sp != null ? sp.getCommandSource() : server.getCommandSource(), command);
            } catch (Throwable t) {
                LOGGER.warn("[Bench] {} threw {}", command, t.toString());
            }
        });
    }

    public static void onServer(MinecraftServer server, Runnable r) {
        try {
            server.submit(r).get(10, TimeUnit.SECONDS);
        } catch (Exception e) {
            LOGGER.warn("[Bench] server task failed: {}", e.toString());
        }
    }

    public static long liveHeapMb() {
        Runtime rt = Runtime.getRuntime();
        System.gc();
        try {
            Thread.sleep(50);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
        return (rt.totalMemory() - rt.freeMemory()) >> 20;
    }

    public static String freshGroundNote(MinecraftServer server, Set<Box> fresh) {
        Path save = server.getSavePath(WorldSavePath.ROOT);
        int already = 0;
        for (Box f : fresh) {
            int rx = (f.x1() >> 4) >> 5, rz = (f.z1() >> 4) >> 5;
            if (save.resolve("region").resolve("r." + rx + "." + rz + ".mca").toFile().isFile()) already++;
        }
        return already == 0
            ? "the " + fresh.size() + " boxes for land never generated are all in fresh ground"
            : already + " of the " + fresh.size() + " \"never generated\" boxes are in land an earlier run already"
                + " generated (their steps measure loading, not generating — delete the run's world, or wait for"
                + " another lane)";
    }

    private static double median(double[] sorted) {
        int n = sorted.length;
        if (n == 0) return 0;
        return (n % 2 == 1) ? sorted[n / 2] : (sorted[n / 2 - 1] + sorted[n / 2]) / 2.0;
    }
}

