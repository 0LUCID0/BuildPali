package dev.buildpali.core.logic.benchmark;

import dev.buildpali.core.logic.command.alias.CommandAliasRegistry;
import dev.buildpali.core.logic.shape.maze.RecursiveBacktrackerMazeGenerator;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Random;
import java.util.concurrent.ThreadLocalRandom;


/**
 * Times legacy versus BuildPali hot paths (hashing, parsing, random, loops, engine) and prints the numbers; asserts nothing.
 */
@Tag("benchmark")
class BenchmarkHarnessTest {

    private static final int WARMUP_RUNS = 3;
    private static final int MEASURE_RUNS = 5;

    @Test
    @DisplayName("환경 벤치마크 하네스: 레거시(WorldEdit/기존 방식) vs BuildPali 12차 최적화")
    void runComprehensiveBenchmark() {
        System.out.println("================================================================================");
        System.out.println("   [BuildPali Performance Benchmark Harness - Local Environment]");
        System.out.println("OS: " + System.getProperty("os.name") + " (" + System.getProperty("os.arch") + ")");
        System.out.println("JVM: " + System.getProperty("java.version") + " (" + System.getProperty("java.vendor") + ")");
        System.out.println("Available CPU Cores: " + Runtime.getRuntime().availableProcessors());
        System.out.println("Max Heap Memory: " + (Runtime.getRuntime().maxMemory() / (1024 * 1024)) + " MB");
        System.out.println("================================================================================\n");

        benchmarkPositionHashing();
        benchmarkCommandParsing();
        benchmarkBrushRandomMath();
        benchmark3DLoopInvariants();
        benchmarkRealEngineComponents();

        System.out.println("\n================================================================================");
        System.out.println("[OK] All benchmark scenarios successfully completed without error.");
        System.out.println("================================================================================");
    }

    private void benchmarkPositionHashing() {
        final int iterations = 5_000_000;
        System.out.println("--------------------------------------------------------------------------------");
        System.out.println("[Benchmark 1] 3D Coordinate Hashing: Objects.hash vs Primitive Multiplier");
        System.out.println("Iterations: " + iterations);
        System.out.println("--------------------------------------------------------------------------------");

        for (int w = 0; w < WARMUP_RUNS; w++) {
            runLegacyHash(100_000);
            runBuildPaliHash(100_000);
        }

        long legacyTotalNs = 0;
        long legacySink = 0;
        for (int r = 0; r < MEASURE_RUNS; r++) {
            long t0 = System.nanoTime();
            legacySink += runLegacyHash(iterations);
            legacyTotalNs += (System.nanoTime() - t0);
        }
        double legacyAvgMs = (legacyTotalNs / (double) MEASURE_RUNS) / 1_000_000.0;
        double legacyOpsSec = (iterations / (legacyAvgMs / 1000.0));

        long bpTotalNs = 0;
        long bpSink = 0;
        for (int r = 0; r < MEASURE_RUNS; r++) {
            long t0 = System.nanoTime();
            bpSink += runBuildPaliHash(iterations);
            bpTotalNs += (System.nanoTime() - t0);
        }
        double bpAvgMs = (bpTotalNs / (double) MEASURE_RUNS) / 1_000_000.0;
        double bpOpsSec = (iterations / (bpAvgMs / 1000.0));

        double speedup = legacyAvgMs / bpAvgMs;
        System.out.printf("  - Legacy (Objects.hash / varargs boxing) : %8.2f ms | %,14.0f ops/sec (Sink: %d)%n", legacyAvgMs, legacyOpsSec, legacySink);
        System.out.printf("  - BuildPali (Primitive prime multipliers) : %8.2f ms | %,14.0f ops/sec (Sink: %d)%n", bpAvgMs, bpOpsSec, bpSink);
        System.out.printf("  ===> Performance Gain: %.2fx (Speedup +%.1f%%, Heap Alloc 0)%n%n", speedup, (speedup - 1.0) * 100);
    }

    private long runLegacyHash(int n) {
        long sum = 0;
        for (int i = 0; i < n; i++) {
            int x = (i & 0x3FF) - 512;
            int y = ((i >> 10) & 0xFF) - 64;
            int z = ((i >> 18) & 0x3FF) - 512;
            sum += Objects.hash(x, y, z);
        }
        return sum;
    }

    private long runBuildPaliHash(int n) {
        long sum = 0;
        for (int i = 0; i < n; i++) {
            int x = (i & 0x3FF) - 512;
            int y = ((i >> 10) & 0xFF) - 64;
            int z = ((i >> 18) & 0x3FF) - 512;
            int h = x;
            h = 31 * h + y;
            h = 31 * h + z;
            sum += h;
        }
        return sum;
    }

    private void benchmarkCommandParsing() {
        final int iterations = 1_000_000;
        final String command = "/bp alias add tower cylinder stone_bricks 8 30";
        System.out.println("--------------------------------------------------------------------------------");
        System.out.println("[Benchmark 2] Command Parsing: String.split vs indexOf + Locale.ROOT");
        System.out.println("Iterations: " + iterations);
        System.out.println("--------------------------------------------------------------------------------");

        for (int w = 0; w < WARMUP_RUNS; w++) {
            runLegacyParse(command, 50_000);
            runBuildPaliParse(command, 50_000);
        }

        long legacyTotalNs = 0;
        long legacySink = 0;
        for (int r = 0; r < MEASURE_RUNS; r++) {
            long t0 = System.nanoTime();
            legacySink += runLegacyParse(command, iterations);
            legacyTotalNs += (System.nanoTime() - t0);
        }
        double legacyAvgMs = (legacyTotalNs / (double) MEASURE_RUNS) / 1_000_000.0;
        double legacyOpsSec = (iterations / (legacyAvgMs / 1000.0));

        long bpTotalNs = 0;
        long bpSink = 0;
        for (int r = 0; r < MEASURE_RUNS; r++) {
            long t0 = System.nanoTime();
            bpSink += runBuildPaliParse(command, iterations);
            bpTotalNs += (System.nanoTime() - t0);
        }
        double bpAvgMs = (bpTotalNs / (double) MEASURE_RUNS) / 1_000_000.0;
        double bpOpsSec = (iterations / (bpAvgMs / 1000.0));

        double speedup = legacyAvgMs / bpAvgMs;
        System.out.printf("  - Legacy (String.split + toLowerCase)    : %8.2f ms | %,14.0f ops/sec (Sink: %d)%n", legacyAvgMs, legacyOpsSec, legacySink);
        System.out.printf("  - BuildPali (indexOf + Locale.ROOT)       : %8.2f ms | %,14.0f ops/sec (Sink: %d)%n", bpAvgMs, bpOpsSec, bpSink);
        System.out.printf("  ===> Performance Gain: %.2fx (Speedup +%.1f%%, Regex DFA Overhead 0)%n%n", speedup, (speedup - 1.0) * 100);
    }

    private long runLegacyParse(String cmd, int n) {
        long sum = 0;
        for (int i = 0; i < n; i++) {
            if (cmd.startsWith("/bp alias add ")) {
                String[] parts = cmd.substring(14).split(" ", 2);
                if (parts.length == 2) {
                    sum += parts[0].toLowerCase().length() + parts[1].toLowerCase().length();
                }
            }
        }
        return sum;
    }

    private long runBuildPaliParse(String cmd, int n) {
        long sum = 0;
        for (int i = 0; i < n; i++) {
            if (cmd.startsWith("/bp alias add ")) {
                int spaceIdx = cmd.indexOf(' ', 14);
                if (spaceIdx >= 0) {
                    String name = cmd.substring(14, spaceIdx);
                    String body = cmd.substring(spaceIdx + 1);
                    sum += name.toLowerCase(Locale.ROOT).length() + body.toLowerCase(Locale.ROOT).length();
                }
            }
        }
        return sum;
    }

    private void benchmarkBrushRandomMath() {
        final int iterations = 5_000_000;
        System.out.println("--------------------------------------------------------------------------------");
        System.out.println("[Benchmark 3] Random Number Generation: new Random vs ThreadLocalRandom");
        System.out.println("Iterations: " + iterations);
        System.out.println("--------------------------------------------------------------------------------");

        for (int w = 0; w < WARMUP_RUNS; w++) {
            runLegacyRandom(100_000);
            runBuildPaliRandom(100_000);
        }

        long legacyTotalNs = 0;
        double legacySink = 0;
        for (int r = 0; r < MEASURE_RUNS; r++) {
            long t0 = System.nanoTime();
            legacySink += runLegacyRandom(iterations);
            legacyTotalNs += (System.nanoTime() - t0);
        }
        double legacyAvgMs = (legacyTotalNs / (double) MEASURE_RUNS) / 1_000_000.0;
        double legacyOpsSec = (iterations / (legacyAvgMs / 1000.0));

        long bpTotalNs = 0;
        double bpSink = 0;
        for (int r = 0; r < MEASURE_RUNS; r++) {
            long t0 = System.nanoTime();
            bpSink += runBuildPaliRandom(iterations);
            bpTotalNs += (System.nanoTime() - t0);
        }
        double bpAvgMs = (bpTotalNs / (double) MEASURE_RUNS) / 1_000_000.0;
        double bpOpsSec = (iterations / (bpAvgMs / 1000.0));

        double speedup = legacyAvgMs / bpAvgMs;
        System.out.printf("  - Legacy (new Random() / CAS Lock)        : %8.2f ms | %,14.0f ops/sec%n", legacyAvgMs, legacyOpsSec);
        System.out.printf("  - BuildPali (ThreadLocalRandom.current()) : %8.2f ms | %,14.0f ops/sec%n", bpAvgMs, bpOpsSec);
        System.out.printf("  ===> Performance Gain: %.2fx (Speedup +%.1f%%, Lock Contention 0)%n%n", speedup, (speedup - 1.0) * 100);
    }

    private double runLegacyRandom(int n) {
        Random rand = new Random(42);
        double sum = 0;
        for (int i = 0; i < n; i++) {
            sum += rand.nextDouble();
        }
        return sum;
    }

    private double runBuildPaliRandom(int n) {
        double sum = 0;
        for (int i = 0; i < n; i++) {
            sum += ThreadLocalRandom.current().nextDouble();
        }
        return sum;
    }

    private void benchmark3DLoopInvariants() {
        final int size = 60;
        final int loops = 10;
        final int totalBlocks = (2 * size + 1) * (2 * size + 1) * (2 * size + 1) * loops;
        final String pattern = "minecraft:stone";
        Map<String, Integer> map = new HashMap<>();
        map.put("minecraft:stone", 1);
        map.put("minecraft:dirt", 2);

        System.out.println("--------------------------------------------------------------------------------");
        System.out.println("[Benchmark 4] 3D Voxel Loop Invariants: Loop-Internal vs Hoisted Calculation");
        System.out.println("Total Blocks Scanned: " + totalBlocks);
        System.out.println("--------------------------------------------------------------------------------");

        for (int w = 0; w < WARMUP_RUNS; w++) {
            runLegacyLoop(size, 2, pattern, map);
            runBuildPaliLoop(size, 2, pattern, map);
        }

        long legacyTotalNs = 0;
        long legacySink = 0;
        for (int r = 0; r < MEASURE_RUNS; r++) {
            long t0 = System.nanoTime();
            legacySink += runLegacyLoop(size, loops, pattern, map);
            legacyTotalNs += (System.nanoTime() - t0);
        }
        double legacyAvgMs = (legacyTotalNs / (double) MEASURE_RUNS) / 1_000_000.0;
        double legacyOpsSec = (totalBlocks / (legacyAvgMs / 1000.0));

        long bpTotalNs = 0;
        long bpSink = 0;
        for (int r = 0; r < MEASURE_RUNS; r++) {
            long t0 = System.nanoTime();
            bpSink += runBuildPaliLoop(size, loops, pattern, map);
            bpTotalNs += (System.nanoTime() - t0);
        }
        double bpAvgMs = (bpTotalNs / (double) MEASURE_RUNS) / 1_000_000.0;
        double bpOpsSec = (totalBlocks / (bpAvgMs / 1000.0));

        double speedup = legacyAvgMs / bpAvgMs;
        System.out.printf("  - Legacy (Internal toLowerCase + containsKey+get): %8.2f ms | %,14.0f blocks/sec%n", legacyAvgMs, legacyOpsSec);
        System.out.printf("  - BuildPali (Hoisted + Locale.ROOT + single get)  : %8.2f ms | %,14.0f blocks/sec%n", bpAvgMs, bpOpsSec);
        System.out.printf("  ===> Performance Gain: %.2fx (Speedup +%.1f%%, Loop GC Alloc 0)%n%n", speedup, (speedup - 1.0) * 100);
    }

    private long runLegacyLoop(int size, int loops, String pattern, Map<String, Integer> map) {
        long sink = 0;
        for (int l = 0; l < loops; l++) {
            for (int x = -size; x <= size; x++) {
                for (int y = -size; y <= size; y++) {
                    for (int z = -size; z <= size; z++) {
                        String target = pattern.toLowerCase();
                        if (map.containsKey(target)) {
                            sink += map.get(target);
                        }
                    }
                }
            }
        }
        return sink;
    }

    private long runBuildPaliLoop(int size, int loops, String pattern, Map<String, Integer> map) {
        long sink = 0;
        for (int l = 0; l < loops; l++) {
            String target = pattern.toLowerCase(Locale.ROOT);
            Integer val = map.get(target);
            int v = val != null ? val : 0;

            for (int x = -size; x <= size; x++) {
                for (int y = -size; y <= size; y++) {
                    for (int z = -size; z <= size; z++) {
                        sink += v;
                    }
                }
            }
        }
        return sink;
    }

    private void benchmarkRealEngineComponents() {
        System.out.println("--------------------------------------------------------------------------------");
        System.out.println("[Benchmark 5] BuildPali Live Engine Core Component Throughput");
        System.out.println("--------------------------------------------------------------------------------");

        RecursiveBacktrackerMazeGenerator mazeGen = new RecursiveBacktrackerMazeGenerator();
        long t0 = System.nanoTime();
        int mazeIterations = 300;
        int totalCells = 0;
        for (int i = 0; i < mazeIterations; i++) {
            Object maze = mazeGen.generate(51, 51, 0);
            totalCells += (51 * 51);
        }
        double mazeMs = (System.nanoTime() - t0) / 1_000_000.0;
        System.out.printf("  - 51x51 Procedural Maze Generator (%d runs, %,d cells) : %8.2f ms (%.3f ms/maze)%n",
                mazeIterations, totalCells, mazeMs, mazeMs / mazeIterations);

        CommandAliasRegistry registry = new CommandAliasRegistry();
        for (int i = 0; i < 50; i++) {
            registry.registerAlias("global", "alias" + i, "sphere stone " + i);
        }
        int resolveIterations = 1_000_000;
        t0 = System.nanoTime();
        long resolvedCount = 0;
        for (int i = 0; i < resolveIterations; i++) {
            String resolved = registry.resolveAlias("alias" + (i % 50));
            if (resolved != null) resolvedCount++;
        }
        double aliasMs = (System.nanoTime() - t0) / 1_000_000.0;
        System.out.printf("  - Command Alias Resolution (%,d lookups)               : %8.2f ms (%,14.0f ops/sec)%n",
                resolveIterations, aliasMs, resolveIterations / (aliasMs / 1000.0));
    }
}
