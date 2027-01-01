package dev.buildpali.core.platform.fabric.v1_21_1.bench;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import dev.buildpali.api.history.EditEvents;
import dev.buildpali.core.platform.fabric.v1_21_1.command.CommandServices;
import dev.buildpali.core.platform.fabric.v1_21_1.command.PlayerWorkQueue;
import dev.buildpali.core.platform.fabric.v1_21_1.config.BuildPaliConfig;
import dev.buildpali.core.logic.edit.operation.ClientUpdateBudget;
import dev.buildpali.core.platform.fabric.v1_21_1.io.FabricChunkUpdatePacer;
import dev.buildpali.core.platform.fabric.v1_21_1.util.DeferredLighting;
import dev.buildpali.core.platform.fabric.v1_21_1.util.StarlightChunkRelighter;
import dev.buildpali.core.platform.fabric.v1_21_1.util.VanillaBulkRelighter;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.block.Block;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.command.CommandManager;
import net.minecraft.server.command.ServerCommandSource;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.text.Text;
import net.minecraft.util.math.BlockPos;

import java.lang.management.GarbageCollectorMXBean;
import java.lang.management.ManagementFactory;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.TreeMap;

/**
 * Opt-in dedicated-server `/bpbench` probe measuring nanosecond edit settle times, tick gaps, GC, and heap allocation.
 * <p>Parts: `/bpbench` command registration · tick settle observation and sample matching · GC and heap telemetry
 */
public final class DedicatedBenchProbe {

    private DedicatedBenchProbe() {}

    public static boolean isEnabled() {
        return Boolean.getBoolean("buildpali.serverBench");
    }

    private static final int REQUIRED_IDLE_TICKS = 10;

    private static boolean eventsRegistered;
    private static long tickStartNs;
    private static long prevTickEndNs;

    // Active run state (server thread only)
    private static boolean active;
    private static boolean sampleDone;
    private static boolean settled;
    private static long t0Ns;
    private static long sampleDoneNs;
    private static long idleSinceNs;
    private static long settledNs;
    private static int ticks;
    private static int ticksToSample;
    private static int stableIdleTicks;
    private static double sampleMaxTickGapMs;
    private static double sampleMaxMsptMs;
    private static double settleMaxTickGapMs;
    private static double settleMaxMsptMs;
    private static final List<Double> SETTLE_MSPTS = new ArrayList<>();
    private static long gcCount0;
    private static long gcMs0;
    private static long gcCountEnd;
    private static long gcMsEnd;
    private static long heapStartMb;
    private static long heapPeakMb;
    private static long allocationStart;
    private static long allocatedBytes;
    private static double tickSumMs;
    private static double gapSumMs;
    private static int wholeTicks;
    private static int fullGaps;
    private static long confirmedNs;
    private static long liveMbEnd;
    private static double lightIdleMs = -1;
    /** Per light-wait source, the elapsed ms it was last seen busy (shows which one held the settle). */
    private static final Map<String, Double> LIGHT_LAST_BUSY = new TreeMap<>();
    private static double queueIdleMs = -1;
    private static double pacerIdleMs = -1;
    private static volatile boolean historyRecorded;
    private static boolean needRecord;

    private static List<BlockPos> samplePositions = Collections.emptyList();
    private static List<String> sampleExpectIds = Collections.emptyList();

    public static synchronized void registerEvents() {
        if (!isEnabled() || eventsRegistered) {
            return;
        }
        eventsRegistered = true;
        ServerTickEvents.START_SERVER_TICK.register(server -> tickStartNs = System.nanoTime());
        ServerTickEvents.END_SERVER_TICK.register(DedicatedBenchProbe::onEndTick);
        EditEvents.addListener(new EditEvents.Listener() {
            @Override
            public void finished(String sourceId, String editId, EditEvents.Status status, int changed) {
                if (active) {
                    historyRecorded = true;
                }
            }
        });
    }

    public static void registerCommand(CommandDispatcher<ServerCommandSource> dispatcher) {
        if (!isEnabled()) {
            return;
        }
        dispatcher.register(CommandManager.literal("bpbench")
            .requires(src -> src.hasPermissionLevel(2))
            .then(CommandManager.literal("info")
                .executes(ctx -> info(ctx.getSource())))
            .then(CommandManager.literal("status")
                .executes(ctx -> status(ctx.getSource())))
            .then(CommandManager.literal("idle")
                .executes(ctx -> idle(ctx.getSource())))
            .then(CommandManager.literal("snapshot")
                .then(CommandManager.argument("x1", IntegerArgumentType.integer())
                .then(CommandManager.argument("y1", IntegerArgumentType.integer())
                .then(CommandManager.argument("z1", IntegerArgumentType.integer())
                .then(CommandManager.argument("x2", IntegerArgumentType.integer())
                .then(CommandManager.argument("y2", IntegerArgumentType.integer())
                .then(CommandManager.argument("z2", IntegerArgumentType.integer())
                    .executes(ctx -> BenchBoxVerifier.snapshot(ctx.getSource(),
                        IntegerArgumentType.getInteger(ctx, "x1"),
                        IntegerArgumentType.getInteger(ctx, "y1"),
                        IntegerArgumentType.getInteger(ctx, "z1"),
                        IntegerArgumentType.getInteger(ctx, "x2"),
                        IntegerArgumentType.getInteger(ctx, "y2"),
                        IntegerArgumentType.getInteger(ctx, "z2"))))))))))
            .then(CommandManager.literal("source")
                .then(CommandManager.argument("x1", IntegerArgumentType.integer())
                .then(CommandManager.argument("y1", IntegerArgumentType.integer())
                .then(CommandManager.argument("z1", IntegerArgumentType.integer())
                .then(CommandManager.argument("x2", IntegerArgumentType.integer())
                .then(CommandManager.argument("y2", IntegerArgumentType.integer())
                .then(CommandManager.argument("z2", IntegerArgumentType.integer())
                    .executes(ctx -> BenchBoxVerifier.source(ctx.getSource(),
                        IntegerArgumentType.getInteger(ctx, "x1"),
                        IntegerArgumentType.getInteger(ctx, "y1"),
                        IntegerArgumentType.getInteger(ctx, "z1"),
                        IntegerArgumentType.getInteger(ctx, "x2"),
                        IntegerArgumentType.getInteger(ctx, "y2"),
                        IntegerArgumentType.getInteger(ctx, "z2"))))))))))
            .then(CommandManager.literal("start")
                .then(CommandManager.argument("x1", IntegerArgumentType.integer())
                .then(CommandManager.argument("y1", IntegerArgumentType.integer())
                .then(CommandManager.argument("z1", IntegerArgumentType.integer())
                .then(CommandManager.argument("x2", IntegerArgumentType.integer())
                .then(CommandManager.argument("y2", IntegerArgumentType.integer())
                .then(CommandManager.argument("z2", IntegerArgumentType.integer())
                .then(CommandManager.argument("mode", StringArgumentType.word())
                .then(CommandManager.argument("expect", StringArgumentType.string())
                    .executes(ctx -> start(ctx.getSource(),
                        IntegerArgumentType.getInteger(ctx, "x1"),
                        IntegerArgumentType.getInteger(ctx, "y1"),
                        IntegerArgumentType.getInteger(ctx, "z1"),
                        IntegerArgumentType.getInteger(ctx, "x2"),
                        IntegerArgumentType.getInteger(ctx, "y2"),
                        IntegerArgumentType.getInteger(ctx, "z2"),
                        StringArgumentType.getString(ctx, "mode"),
                        StringArgumentType.getString(ctx, "expect"))))))))))))
            .then(CommandManager.literal("verify")
                .then(CommandManager.argument("x1", IntegerArgumentType.integer())
                .then(CommandManager.argument("y1", IntegerArgumentType.integer())
                .then(CommandManager.argument("z1", IntegerArgumentType.integer())
                .then(CommandManager.argument("x2", IntegerArgumentType.integer())
                .then(CommandManager.argument("y2", IntegerArgumentType.integer())
                .then(CommandManager.argument("z2", IntegerArgumentType.integer())
                .then(CommandManager.argument("expect", StringArgumentType.string())
                    .executes(ctx -> BenchBoxVerifier.verify(ctx.getSource(),
                        IntegerArgumentType.getInteger(ctx, "x1"),
                        IntegerArgumentType.getInteger(ctx, "y1"),
                        IntegerArgumentType.getInteger(ctx, "z1"),
                        IntegerArgumentType.getInteger(ctx, "x2"),
                        IntegerArgumentType.getInteger(ctx, "y2"),
                        IntegerArgumentType.getInteger(ctx, "z2"),
                        StringArgumentType.getString(ctx, "expect")))))))))))
            .then(CommandManager.literal("loaded")
                .then(CommandManager.argument("x1", IntegerArgumentType.integer())
                .then(CommandManager.argument("z1", IntegerArgumentType.integer())
                .then(CommandManager.argument("x2", IntegerArgumentType.integer())
                .then(CommandManager.argument("z2", IntegerArgumentType.integer())
                    .executes(ctx -> BenchBoxVerifier.loaded(ctx.getSource(),
                        IntegerArgumentType.getInteger(ctx, "x1"),
                        IntegerArgumentType.getInteger(ctx, "z1"),
                        IntegerArgumentType.getInteger(ctx, "x2"),
                        IntegerArgumentType.getInteger(ctx, "z2"))))))))
            .then(CommandManager.literal("lighthash")
                .then(CommandManager.argument("x1", IntegerArgumentType.integer())
                .then(CommandManager.argument("y1", IntegerArgumentType.integer())
                .then(CommandManager.argument("z1", IntegerArgumentType.integer())
                .then(CommandManager.argument("x2", IntegerArgumentType.integer())
                .then(CommandManager.argument("y2", IntegerArgumentType.integer())
                .then(CommandManager.argument("z2", IntegerArgumentType.integer())
                    .executes(ctx -> BenchBoxVerifier.lightHash(ctx.getSource(),
                        IntegerArgumentType.getInteger(ctx, "x1"),
                        IntegerArgumentType.getInteger(ctx, "y1"),
                        IntegerArgumentType.getInteger(ctx, "z1"),
                        IntegerArgumentType.getInteger(ctx, "x2"),
                        IntegerArgumentType.getInteger(ctx, "y2"),
                        IntegerArgumentType.getInteger(ctx, "z2")))))))))));
    }

    private static int info(ServerCommandSource src) {
        long initMb = ManagementFactory.getMemoryMXBean().getHeapMemoryUsage().getInit() / (1024L * 1024L);
        long maxMb = Runtime.getRuntime().maxMemory() / (1024L * 1024L);
        int cpus = Runtime.getRuntime().availableProcessors();
        BuildPaliConfig cfg = CommandServices.getConfigSupplier() != null ? CommandServices.getConfigSupplier().get() : null;
        int tickBudget = BuildPaliConfig.tickTimeBudgetMs(CommandServices.getConfigSupplier());
        int chunkCap = cfg != null ? cfg.getMaxClientChunksPerTick() : ClientUpdateBudget.DEFAULT_CHUNKS_PER_TICK;
        int byteCap = cfg != null ? cfg.getMaxClientBytesPerTick() : ClientUpdateBudget.DEFAULT_BYTES_PER_TICK;
        boolean fast = cfg == null || cfg.isFastEdits();
        String histMode = dev.buildpali.core.platform.fabric.v1_21_1.BuildPaliCoreFabricMod
                .resolveHistoryStorageMode(cfg).name();
        String json = String.format(Locale.ROOT,
            "{\"engine\":\"BuildPali\",\"platform\":\"Fabric 1.21.1\",\"initHeapMb\":%d,\"maxHeapMb\":%d,"
                + "\"cpus\":%d,\"fast\":%s,\"historyMode\":\"%s\",\"tickTimeBudgetMs\":%d,"
                + "\"maxClientChunksPerTick\":%d,\"maxClientBytesPerTick\":%d,\"lightHookOk\":true,\"queueHookOk\":true}",
            initMb, maxMb, cpus, fast, histMode, tickBudget, chunkCap, byteCap);
        src.sendFeedback(() -> Text.literal(json), false);
        return 1;
    }

    private static int start(ServerCommandSource src, int x1, int y1, int z1, int x2, int y2, int z2,
                             String mode, String expect) {
        BenchBoxVerifier.setBoxBounds(x1, y1, z1, x2, y2, z2);
        samplePositions = BenchBoxVerifier.computeSamples(
            BenchBoxVerifier.minX, BenchBoxVerifier.minY, BenchBoxVerifier.minZ,
            BenchBoxVerifier.maxX, BenchBoxVerifier.maxY, BenchBoxVerifier.maxZ);
        sampleExpectIds = new ArrayList<>(samplePositions.size());
        boolean useOriginal = "original".equalsIgnoreCase(expect);
        boolean cellRule = BenchBoxVerifier.isCellRule(expect);
        for (int i = 0; i < samplePositions.size(); i++) {
            if (cellRule) {
                BlockPos sp = samplePositions.get(i);
                int raw = BenchBoxVerifier.expectedRaw(expect, sp.getX(), sp.getY(), sp.getZ());
                sampleExpectIds.add(raw < 0 ? "*" : BenchBoxVerifier.blockId(Block.getStateFromRawId(raw).getBlock()));
            } else if (useOriginal) {
                sampleExpectIds.add(i < BenchBoxVerifier.ORIGINAL_SAMPLES.size()
                    ? BenchBoxVerifier.ORIGINAL_SAMPLES.get(i) : "minecraft:air");
            } else {
                sampleExpectIds.add(expect);
            }
        }
        long[] gc = gcTotals();
        gcCount0 = gc[0];
        gcMs0 = gc[1];
        gcCountEnd = 0;
        gcMsEnd = 0;
        liveMbEnd = usedHeapMb();

        ticks = 0;
        ticksToSample = 0;
        stableIdleTicks = 0;
        sampleMaxTickGapMs = 0;
        sampleMaxMsptMs = 0;
        settleMaxTickGapMs = 0;
        settleMaxMsptMs = 0;
        SETTLE_MSPTS.clear();
        sampleDone = false;
        settled = false;
        sampleDoneNs = 0;
        idleSinceNs = 0;
        settledNs = 0;
        lightIdleMs = -1;
        LIGHT_LAST_BUSY.clear();
        queueIdleMs = -1;
        pacerIdleMs = -1;
        historyRecorded = false;
        needRecord = !"undo".equalsIgnoreCase(mode);
        heapStartMb = heapPeakMb = usedHeapMb();
        allocationStart = allocatedHeapBytes();
        allocatedBytes = -1L;
        tickSumMs = gapSumMs = 0;
        wholeTicks = fullGaps = 0;
        confirmedNs = 0;
        t0Ns = System.nanoTime();
        prevTickEndNs = t0Ns;
        active = true;
        src.sendFeedback(() -> Text.literal("{\"started\":true}"), false);
        return 1;
    }

    /** Pre-measure check: lighting, deferred light work and edit jobs have nothing left (world preparation finished). */
    private static int idle(ServerCommandSource src) {
        ServerWorld world = src.getServer().getOverworld();
        boolean idle = !world.getChunkManager().getLightingProvider().hasUpdates()
            && DeferredLighting.pending(world) == 0
            && !StarlightChunkRelighter.hasPending(world)
            && !VanillaBulkRelighter.hasPending(world)
            && PlayerWorkQueue.getServerActiveJobs().get() == 0;
        src.sendFeedback(() -> Text.literal("{\"idle\":" + idle + "}"), false);
        return 1;
    }

    private static int status(ServerCommandSource src) {
        double sampleMs = sampleDone ? (sampleDoneNs - t0Ns) / 1e6 : -1.0;
        double settledMs = settled ? (settledNs - t0Ns) / 1e6 : -1.0;
        double p99 = settled ? percentile(SETTLE_MSPTS, 0.99) : -1.0;
        long gcC = settled ? gcCountEnd : (gcTotals()[0] - gcCount0);
        long gcM = settled ? gcMsEnd : (gcTotals()[1] - gcMs0);
        long liveMb = settled ? liveMbEnd : usedHeapMb();
        String json = String.format(Locale.ROOT,
            "{\"done\":%s,\"settled\":%s,\"sampleMs\":%.2f,\"settledMs\":%.2f,\"ticks\":%d,"
                + "\"sampleMaxTickGapMs\":%.2f,\"settleMaxTickGapMs\":%.2f,"
                + "\"sampleMaxMsptMs\":%.2f,\"settleMaxMsptMs\":%.2f,\"p99MsptMs\":%.2f,"
                + "\"lightIdleMs\":%.2f,\"queueIdleMs\":%.2f,\"pacerIdleMs\":%.2f,"
                + "\"meanMsptMs\":%.3f,\"meanGapMs\":%.3f,\"confirmedMs\":%.2f,\"observedTicks\":%d,"
                + "\"heapStartMb\":%d,\"heapPeakMb\":%d,\"allocatedBytes\":%d,"
                + "\"gcCount\":%d,\"gcMs\":%d,\"liveMb\":%d,\"lightHookOk\":true,\"queueHookOk\":true,\"lightLastBusy\":%s,\"clientChunkRate\":%.2f}",
            sampleDone, settled, sampleMs, settledMs, sampleDone ? ticksToSample : ticks,
            sampleMaxTickGapMs, settleMaxTickGapMs, sampleMaxMsptMs, settleMaxMsptMs, p99,
            lightIdleMs, queueIdleMs, pacerIdleMs, wholeTicks == 0 ? -1 : tickSumMs / wholeTicks,
            fullGaps == 0 ? -1 : gapSumMs / fullGaps, settled ? (confirmedNs - t0Ns) / 1e6 : -1,
            ticks, heapStartMb, heapPeakMb, allocatedBytes, gcC, gcM, liveMb, lastBusyJson(),
            FabricChunkUpdatePacer.slowestClientRate(src.getServer().getOverworld()));
        src.sendFeedback(() -> Text.literal(json), false);
        return 1;
    }

    private static String lastBusyJson() {
        StringBuilder sb = new StringBuilder("{");
        for (var e : LIGHT_LAST_BUSY.entrySet()) {
            if (sb.length() > 1) sb.append(',');
            sb.append('"').append(e.getKey()).append("\":").append(String.format(Locale.ROOT, "%.1f", e.getValue()));
        }
        return sb.append('}').toString();
    }

    private static void onEndTick(MinecraftServer server) {
        if (!active || settled) {
            prevTickEndNs = System.nanoTime();
            return;
        }
        long now = System.nanoTime();
        double mspt = tickStartNs > t0Ns && now >= tickStartNs ? (now - tickStartNs) / 1e6 : 0.0;
        double gap = prevTickEndNs >= t0Ns ? (now - prevTickEndNs) / 1e6 : 0.0;
        // Exclude the partial tick in which the probe was armed from the new means.
        if (tickStartNs > t0Ns) {
            tickSumMs += mspt;
            wholeTicks++;
        }
        if (ticks > 0) {
            gapSumMs += gap;
            fullGaps++;
        }
        heapPeakMb = Math.max(heapPeakMb, usedHeapMb());
        prevTickEndNs = now;

        ticks++;
        SETTLE_MSPTS.add(mspt);
        if (gap > settleMaxTickGapMs) settleMaxTickGapMs = gap;
        if (mspt > settleMaxMsptMs) settleMaxMsptMs = mspt;

        ServerWorld world = server.getOverworld();
        if (!sampleDone) {
            if (gap > sampleMaxTickGapMs) sampleMaxTickGapMs = gap;
            if (mspt > sampleMaxMsptMs) sampleMaxMsptMs = mspt;
            if (allSamplesMatch(world)) {
                sampleDone = true;
                sampleDoneNs = now;
                ticksToSample = ticks;
            }
        }

        if (sampleDone) {
            double elapsedMs = (now - t0Ns) / 1e6;
            boolean providerBusy = world.getChunkManager().getLightingProvider().hasUpdates();
            boolean deferredBusy = DeferredLighting.pending(world) > 0;
            String starlightReason = StarlightChunkRelighter.pendingReason(world);
            boolean bulkBusy = VanillaBulkRelighter.hasPending(world);
            boolean lightIdle = !providerBusy && !deferredBusy && starlightReason == null && !bulkBusy;
            if (providerBusy) LIGHT_LAST_BUSY.put("provider", elapsedMs);
            if (deferredBusy) LIGHT_LAST_BUSY.put("deferred", elapsedMs);
            if (starlightReason != null) LIGHT_LAST_BUSY.put("starlight_" + starlightReason, elapsedMs);
            if (bulkBusy) LIGHT_LAST_BUSY.put("vanillaBulk", elapsedMs);
            int activeJobs = PlayerWorkQueue.getServerActiveJobs().get();
            int waitingJobs = PlayerWorkQueue.waitingJobs().size();
            boolean queueIdle = (activeJobs + waitingJobs) == 0 && (!needRecord || historyRecorded);
            boolean pacerIdle = FabricChunkUpdatePacer.pendingChunks(world) == 0;

            if (lightIdle && lightIdleMs < 0) lightIdleMs = elapsedMs;
            if (!lightIdle) lightIdleMs = -1;
            if (queueIdle && queueIdleMs < 0) queueIdleMs = elapsedMs;
            if (!queueIdle) queueIdleMs = -1;
            if (pacerIdle && pacerIdleMs < 0) pacerIdleMs = elapsedMs;
            if (!pacerIdle) pacerIdleMs = -1;

            if (lightIdle && queueIdle && pacerIdle) {
                if (stableIdleTicks == 0) {
                    idleSinceNs = now;
                }
                stableIdleTicks++;
                if (stableIdleTicks >= REQUIRED_IDLE_TICKS) {
                    settled = true;
                    settledNs = idleSinceNs;
                    long[] gc = gcTotals();
                    gcCountEnd = gc[0] - gcCount0;
                    gcMsEnd = gc[1] - gcMs0;
                    liveMbEnd = usedHeapMb();
                    confirmedNs = now;
                    long allocated = allocatedHeapBytes();
                    if (allocationStart >= 0 && allocated >= allocationStart) allocatedBytes = allocated - allocationStart;
                    active = false;
                }
            } else {
                stableIdleTicks = 0;
            }
        }
    }

    private static boolean allSamplesMatch(ServerWorld world) {
        boolean jobsRunning = PlayerWorkQueue.getServerActiveJobs().get() + PlayerWorkQueue.waitingJobs().size() > 0;
        for (int i = 0; i < samplePositions.size(); i++) {
            BlockPos sp = samplePositions.get(i);
            // reading an unloaded chunk would load it for the engine: wait until the engine has finished instead
            if (jobsRunning && !world.getChunkManager().isChunkLoaded(sp.getX() >> 4, sp.getZ() >> 4)) return false;
            String actual = BenchBoxVerifier.blockId(world.getBlockState(samplePositions.get(i)).getBlock());
            String want = sampleExpectIds.get(i);
            if (want.equals("*")) continue;
            boolean ok = false;
            if (want.contains(",")) {
                for (String part : want.split(",")) {
                    if (actual.equals(BenchBoxVerifier.normalizeId(part))) {
                        ok = true;
                        break;
                    }
                }
            } else {
                ok = actual.equals(BenchBoxVerifier.normalizeId(want));
            }
            if (!ok) {
                return false;
            }
        }
        return true;
    }

    private static long[] gcTotals() {
        long count = 0;
        long ms = 0;
        for (GarbageCollectorMXBean bean : ManagementFactory.getGarbageCollectorMXBeans()) {
            long c = bean.getCollectionCount();
            long t = bean.getCollectionTime();
            if (c > 0) count += c;
            if (t > 0) ms += t;
        }
        return new long[]{count, ms};
    }

    private static long allocatedHeapBytes() {
        if (ManagementFactory.getThreadMXBean() instanceof com.sun.management.ThreadMXBean bean
                && bean.isThreadAllocatedMemorySupported() && bean.isThreadAllocatedMemoryEnabled()) {
            return bean.getTotalThreadAllocatedBytes();
        }
        return -1;
    }

    private static long usedHeapMb() {
        Runtime rt = Runtime.getRuntime();
        return (rt.totalMemory() - rt.freeMemory()) / (1024L * 1024L);
    }

    private static double percentile(List<Double> values, double p) {
        if (values.isEmpty()) return 0.0;
        List<Double> sorted = new ArrayList<>(values);
        Collections.sort(sorted);
        int idx = (int) Math.ceil(p * sorted.size()) - 1;
        return sorted.get(Math.max(0, Math.min(sorted.size() - 1, idx)));
    }
}
