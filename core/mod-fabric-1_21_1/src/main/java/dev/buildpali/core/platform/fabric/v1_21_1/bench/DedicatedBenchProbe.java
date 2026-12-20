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
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.block.entity.BlockEntity;
import net.minecraft.inventory.Inventory;
import net.minecraft.item.ItemStack;
import net.minecraft.registry.Registries;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.command.CommandManager;
import net.minecraft.server.command.ServerCommandSource;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.LightType;
import net.minecraft.world.chunk.ChunkSection;
import net.minecraft.world.chunk.WorldChunk;

import java.lang.management.GarbageCollectorMXBean;
import java.lang.management.ManagementFactory;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Random;
import java.util.Set;

/**
 * Opt-in dedicated-server `/bpbench` probe measuring nanosecond edit settle times, tick gaps, GC, and full-box accuracy.
 *
 * Parts:
 * - Command registration and snapshots establish the edit bounds and expected block states.
 * - Tick observations record completion timing and server load.
 * - Full-box scans check the final block states independently of timing samples.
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
    private static final java.util.Map<String, Double> LIGHT_LAST_BUSY = new java.util.TreeMap<>();
    private static double queueIdleMs = -1;
    private static double pacerIdleMs = -1;
    private static volatile boolean historyRecorded;
    private static boolean needRecord;

    private static int minX, minY, minZ, maxX, maxY, maxZ;
    private static List<BlockPos> samplePositions = Collections.emptyList();
    private static List<String> sampleExpectIds = Collections.emptyList();
    private static final List<String> ORIGINAL_SAMPLES = new ArrayList<>();
    private static int[] originalBoxRawIds;
    /** The snapshot box's container contents by packed position, to check that an undo brings them back. */
    private static final java.util.Map<Long, String> ORIGINAL_CONTENTS = new java.util.HashMap<>();
    /** The one-block shell around the snapshot box (raw ids, in shell order), to see damage outside the box. */
    private static int[] ORIGINAL_SHELL;
    /** Largest box whose every cell the snapshot keeps (raw ids, 4 bytes a cell). */
    private static final long SNAPSHOT_MAX_CELLS = 32_000_000L;
    private static boolean originalBoxAllAir;
    /** Raw state ids of the last `source` box (x, then y, then z), for `copyof` checks of a paste. */
    private static int[] sourceRawIds;
    private static int sourceDx, sourceDy, sourceDz;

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
                    .executes(ctx -> snapshot(ctx.getSource(),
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
                    .executes(ctx -> source(ctx.getSource(),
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
                    .executes(ctx -> verify(ctx.getSource(),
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
                    .executes(ctx -> loaded(ctx.getSource(),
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
                    .executes(ctx -> lightHash(ctx.getSource(),
                        IntegerArgumentType.getInteger(ctx, "x1"),
                        IntegerArgumentType.getInteger(ctx, "y1"),
                        IntegerArgumentType.getInteger(ctx, "z1"),
                        IntegerArgumentType.getInteger(ctx, "x2"),
                        IntegerArgumentType.getInteger(ctx, "y2"),
                        IntegerArgumentType.getInteger(ctx, "z2")))))))))));
    }

    /** Hashes the stored sky and block light of a box so two edit paths can be compared cell for cell. */
    private static int lightHash(ServerCommandSource src, int x1, int y1, int z1, int x2, int y2, int z2) {
        ServerWorld world = src.getWorld();
        long sky = 1469598103934665603L, block = 1469598103934665603L, lit = 0;
        BlockPos.Mutable m = new BlockPos.Mutable();
        for (int y = Math.min(y1, y2); y <= Math.max(y1, y2); y++) {
            for (int z = Math.min(z1, z2); z <= Math.max(z1, z2); z++) {
                for (int x = Math.min(x1, x2); x <= Math.max(x1, x2); x++) {
                    m.set(x, y, z);
                    int s = world.getLightLevel(LightType.SKY, m);
                    int b = world.getLightLevel(LightType.BLOCK, m);
                    sky = (sky ^ s) * 1099511628211L;
                    block = (block ^ b) * 1099511628211L;
                    if (s > 0) lit++;
                }
            }
        }
        String json = String.format(Locale.ROOT, "{\"sky\":\"%016x\",\"block\":\"%016x\",\"skyLit\":%d}", sky, block, lit);
        src.sendFeedback(() -> Text.literal(json), false);
        return 1;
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

    private static int snapshot(ServerCommandSource src, int x1, int y1, int z1, int x2, int y2, int z2) {
        ServerWorld world = src.getWorld();
        setBoxBounds(x1, y1, z1, x2, y2, z2);
        List<BlockPos> pts = computeSamples(minX, minY, minZ, maxX, maxY, maxZ);
        ORIGINAL_SAMPLES.clear();
        int nonAir = 0;
        for (BlockPos p : pts) {
            String id = blockId(world.getBlockState(p).getBlock());
            ORIGINAL_SAMPLES.add(id);
            if (!"minecraft:air".equals(id)) {
                nonAir++;
            }
        }
        originalBoxAllAir = isAllSectionsEmpty(world, minX, minY, minZ, maxX, maxY, maxZ);
        if (originalBoxAllAir) {
            originalBoxRawIds = null;
        } else {
            long vol = (long) (maxX - minX + 1) * (maxY - minY + 1) * (maxZ - minZ + 1);
            if (vol > 0 && vol <= SNAPSHOT_MAX_CELLS) {
                int[] raw = new int[(int) vol];
                int idx = 0;
                BlockPos.Mutable m = new BlockPos.Mutable();
                for (int x = minX; x <= maxX; x++) {
                    for (int y = minY; y <= maxY; y++) {
                        for (int z = minZ; z <= maxZ; z++) {
                            raw[idx++] = Block.getRawIdFromState(world.getBlockState(m.set(x, y, z)));
                        }
                    }
                }
                originalBoxRawIds = raw;
            } else {
                originalBoxRawIds = null;
            }
        }
        ORIGINAL_CONTENTS.clear();
        ORIGINAL_CONTENTS.putAll(containerContents(world));
        ORIGINAL_SHELL = shellRawIds(world);
        String json = String.format(Locale.ROOT,
            "{\"nonAir\":%d,\"samples\":%d,\"allAir\":%s,\"containers\":%d}", nonAir, pts.size(),
            originalBoxAllAir, ORIGINAL_CONTENTS.size());
        src.sendFeedback(() -> Text.literal(json), false);
        return 1;
    }

    private static int source(ServerCommandSource src, int x1, int y1, int z1, int x2, int y2, int z2) {
        ServerWorld world = src.getWorld();
        int ax = Math.min(x1, x2), ay = Math.min(y1, y2), az = Math.min(z1, z2);
        sourceDx = Math.abs(x2 - x1) + 1;
        sourceDy = Math.abs(y2 - y1) + 1;
        sourceDz = Math.abs(z2 - z1) + 1;
        long vol = (long) sourceDx * sourceDy * sourceDz;
        sourceRawIds = null;
        if (vol <= 12_000_000L) {
            int[] raw = new int[(int) vol];
            int idx = 0;
            BlockPos.Mutable m = new BlockPos.Mutable();
            for (int x = 0; x < sourceDx; x++) {
                for (int y = 0; y < sourceDy; y++) {
                    for (int z = 0; z < sourceDz; z++) {
                        raw[idx++] = Block.getRawIdFromState(world.getBlockState(m.set(ax + x, ay + y, az + z)));
                    }
                }
            }
            sourceRawIds = raw;
        }
        String json = String.format(Locale.ROOT, "{\"source\":%d,\"stored\":%s}", vol, sourceRawIds != null);
        src.sendFeedback(() -> Text.literal(json), false);
        return 1;
    }

    /**
     * Whether {@code expect} names a per-cell rule instead of fixed blocks: {@code map:A=B} (the original with A
     * replaced by B), {@code sphere:cx,cy,cz,r:B} (B where a block centre is within r+0.5 of the centre, the
     * original elsewhere) or {@code copyof} (the last {@code source} box cell for cell).
     */
    private static boolean isCellRule(String expect) {
        return expect.startsWith("map:") || expect.startsWith("sphere:") || expect.startsWith("spheres:")
            || expect.startsWith("walls:") || expect.startsWith("hcyl:") || expect.startsWith("overlay:")
            || expect.equals("copyof") || expect.equals("tilex") || expect.equals("any");
    }

    /** The raw state id a box cell must hold under a cell rule; -2 when any block is fine, -1 when it is unknown. */
    private static int expectedRaw(String expect, int x, int y, int z) {
        int idx = ((x - minX) * (maxY - minY + 1) + (y - minY)) * (maxZ - minZ + 1) + (z - minZ);
        int original = originalBoxAllAir ? Block.getRawIdFromState(Blocks.AIR.getDefaultState())
            : originalBoxRawIds != null ? originalBoxRawIds[idx] : -1;
        if (expect.equals("copyof")) {
            boolean sameSize = sourceRawIds != null && sourceDx == maxX - minX + 1
                && sourceDy == maxY - minY + 1 && sourceDz == maxZ - minZ + 1;
            return sameSize ? sourceRawIds[idx] : -1;
        }
        if (expect.startsWith("map:")) {
            String[] pair = expect.substring(4).split("=", 2);
            Block from = Registries.BLOCK.get(Identifier.of(normalizeId(pair[0])));
            Block to = Registries.BLOCK.get(Identifier.of(normalizeId(pair[1])));
            if (original < 0) return -1;
            return Block.getStateFromRawId(original).getBlock() == from
                ? Block.getRawIdFromState(to.getDefaultState()) : original;
        }
        if (expect.equals("any")) {
            return -2;   // a result engines may shape differently (smooth): only its undo and the outside are checked
        }
        if (expect.equals("tilex")) {
            // the last source box repeated along +x (a stack): same height and depth as the box
            if (sourceRawIds == null || sourceDy != maxY - minY + 1 || sourceDz != maxZ - minZ + 1) return -1;
            int sx = (x - minX) % sourceDx;
            return sourceRawIds[(sx * sourceDy + (y - minY)) * sourceDz + (z - minZ)];
        }
        if (expect.startsWith("walls:")) {
            // walls:B - B on the four side faces of the box, the original inside
            boolean side = x == minX || x == maxX || z == minZ || z == maxZ;
            return side ? Block.getRawIdFromState(Registries.BLOCK.get(Identifier.of(normalizeId(expect.substring(6)))).getDefaultState())
                : original;
        }
        if (expect.startsWith("hcyl:")) {
            // hcyl:cx,y0,cz,r,h[,caps]:B - a hollow cylinder from y0 up h blocks: a cell within r+0.5 of the axis
            // with a side neighbour outside it, plus the whole bottom and top layers with caps
            String[] hp = expect.substring(5).split(":", 2);
            String[] c = hp[0].split(",");
            int hx = Integer.parseInt(c[0]), y0 = Integer.parseInt(c[1]), hz = Integer.parseInt(c[2]);
            double lim = (Double.parseDouble(c[3]) + 0.5) * (Double.parseDouble(c[3]) + 0.5);
            int h = Integer.parseInt(c[4]);
            if (y < y0 || y >= y0 + h || !inDisc(x - hx, z - hz, lim)) return original;
            boolean edge = !inDisc(x + 1 - hx, z - hz, lim) || !inDisc(x - 1 - hx, z - hz, lim)
                || !inDisc(x - hx, z + 1 - hz, lim) || !inDisc(x - hx, z - 1 - hz, lim)
                || (c.length > 5 && (y == y0 || y == y0 + h - 1));
            return edge ? Block.getRawIdFromState(Registries.BLOCK.get(Identifier.of(normalizeId(hp[1]))).getDefaultState())
                : original;
        }
        if (expect.startsWith("overlay:")) {
            // overlay:B - B on the cell above each column's highest non-air block in the box
            if (originalBoxRawIds == null && !originalBoxAllAir) return -1;
            if (originalBoxAllAir || y == minY) return original;
            int column = ((x - minX) * (maxY - minY + 1)) * (maxZ - minZ + 1) + (z - minZ);
            int stride = maxZ - minZ + 1;
            int top = -1;
            for (int yy = maxY; yy >= minY; yy--) {
                if (!Block.getStateFromRawId(originalBoxRawIds[column + (yy - minY) * stride]).isAir()) {
                    top = yy;
                    break;
                }
            }
            return top >= 0 && y == top + 1
                ? Block.getRawIdFromState(Registries.BLOCK.get(Identifier.of(normalizeId(expect.substring(8)))).getDefaultState())
                : original;
        }
        if (expect.startsWith("spheres:")) {
            // spheres:r:B:x,y,z;x,y,z;... - B where a block centre is within r+0.5 of any centre
            // the block id holds a colon itself, so the centres follow the last one
            String rest = expect.substring(8);
            int a = rest.indexOf(':'), b = rest.lastIndexOf(':');
            String[] sp = {rest.substring(0, a), rest.substring(a + 1, b), rest.substring(b + 1)};
            double r = Double.parseDouble(sp[0]);
            for (String cs : sp[2].split(";")) {
                String[] c = cs.split(",");
                double dx = x - Integer.parseInt(c[0]), dy = y - Integer.parseInt(c[1]), dz = z - Integer.parseInt(c[2]);
                if (dx * dx + dy * dy + dz * dz <= (r + 0.5) * (r + 0.5)) {
                    return Block.getRawIdFromState(Registries.BLOCK.get(Identifier.of(normalizeId(sp[1]))).getDefaultState());
                }
            }
            return original;
        }
        String[] parts = expect.substring(7).split(":", 2);
        String[] c = parts[0].split(",");
        double dx = x - Integer.parseInt(c[0]), dy = y - Integer.parseInt(c[1]), dz = z - Integer.parseInt(c[2]);
        double r = Double.parseDouble(c[3]);
        double d2 = dx * dx + dy * dy + dz * dz;
        // Both engines fill the blocks whose centre is within r + 0.5 of the centre block's centre.
        if (d2 <= (r + 0.5) * (r + 0.5)) {
            return Block.getRawIdFromState(Registries.BLOCK.get(Identifier.of(normalizeId(parts[1]))).getDefaultState());
        }
        return original;
    }

    private static int start(ServerCommandSource src, int x1, int y1, int z1, int x2, int y2, int z2,
                             String mode, String expect) {
        setBoxBounds(x1, y1, z1, x2, y2, z2);
        samplePositions = computeSamples(minX, minY, minZ, maxX, maxY, maxZ);
        sampleExpectIds = new ArrayList<>(samplePositions.size());
        boolean useOriginal = "original".equalsIgnoreCase(expect);
        boolean cellRule = isCellRule(expect);
        for (int i = 0; i < samplePositions.size(); i++) {
            if (cellRule) {
                BlockPos sp = samplePositions.get(i);
                int raw = expectedRaw(expect, sp.getX(), sp.getY(), sp.getZ());
                sampleExpectIds.add(raw < 0 ? "*" : blockId(Block.getStateFromRawId(raw).getBlock()));
            } else if (useOriginal) {
                sampleExpectIds.add(i < ORIGINAL_SAMPLES.size() ? ORIGINAL_SAMPLES.get(i) : "minecraft:air");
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

    private static int verify(ServerCommandSource src, int x1, int y1, int z1, int x2, int y2, int z2, String expect) {
        ServerWorld world = src.getWorld();
        setBoxBounds(x1, y1, z1, x2, y2, z2);
        long total = (long) (maxX - minX + 1) * (maxY - minY + 1) * (maxZ - minZ + 1);
        long wrong = 0;
        boolean verifiedAll = true;
        String counts = "{}";
        StringBuilder mismatches = new StringBuilder();

        long wrongContents = 0;
        long wrongOutside = -1;
        if (ORIGINAL_SHELL != null) {
            int[] now = shellRawIds(world);
            wrongOutside = 0;
            for (int i = 0; i < now.length; i++) if (now[i] != ORIGINAL_SHELL[i]) wrongOutside++;
        }
        if ("original".equalsIgnoreCase(expect)) {
            java.util.Map<Long, String> now = containerContents(world);
            for (var e : ORIGINAL_CONTENTS.entrySet()) {
                if (!e.getValue().equals(now.get(e.getKey()))) wrongContents++;
            }
            for (Long k : now.keySet()) {
                if (!ORIGINAL_CONTENTS.containsKey(k)) wrongContents++;
            }
            if (originalBoxAllAir) {
                wrong = countWrongSingleBlock(world, Blocks.AIR);
            } else if (originalBoxRawIds != null && originalBoxRawIds.length == total) {
                int idx = 0;
                BlockPos.Mutable m = new BlockPos.Mutable();
                for (int x = minX; x <= maxX; x++) {
                    for (int y = minY; y <= maxY; y++) {
                        for (int z = minZ; z <= maxZ; z++) {
                            int actual = Block.getRawIdFromState(world.getBlockState(m.set(x, y, z)));
                            int want = originalBoxRawIds[idx++];
                            if (actual != want) {
                                wrong++;
                                noteMismatch(mismatches, x, y, z, want, actual);
                            }
                        }
                    }
                }
            } else {
                verifiedAll = false;
                List<BlockPos> pts = computeSamples(minX, minY, minZ, maxX, maxY, maxZ);
                for (int i = 0; i < pts.size(); i++) {
                    String want = i < ORIGINAL_SAMPLES.size() ? ORIGINAL_SAMPLES.get(i) : "minecraft:air";
                    if (!blockId(world.getBlockState(pts.get(i)).getBlock()).equals(want)) {
                        wrong++;
                    }
                }
            }
        } else if (isCellRule(expect)) {
            BlockPos.Mutable m = new BlockPos.Mutable();
            for (int x = minX; x <= maxX && verifiedAll; x++) {
                for (int y = minY; y <= maxY && verifiedAll; y++) {
                    for (int z = minZ; z <= maxZ; z++) {
                        int want = expectedRaw(expect, x, y, z);
                        if (want == -1) {
                            verifiedAll = false;
                            break;
                        }
                        int actual = Block.getRawIdFromState(world.getBlockState(m.set(x, y, z)));
                        if (want >= 0 && actual != want) {
                            wrong++;
                            noteMismatch(mismatches, x, y, z, want, actual);
                        }
                    }
                }
            }
        } else if (expect.contains(",")) {
            Set<Block> allowed = new HashSet<>();
            for (String s : expect.split(",")) {
                allowed.add(Registries.BLOCK.get(Identifier.of(normalizeId(s))));
            }
            wrong = countWrongAllowedSet(world, allowed);
            counts = countBlocks(world, allowed);
        } else {
            Block want = Registries.BLOCK.get(Identifier.of(normalizeId(expect)));
            wrong = countWrongSingleBlock(world, want);
        }

        String json = String.format(Locale.ROOT,
            "{\"total\":%d,\"wrong\":%d,\"wrongContents\":%d,\"wrongOutside\":%d,\"verifiedAll\":%s,\"counts\":%s,\"mismatches\":[%s]}",
            total, wrong, wrongContents, wrongOutside, verifiedAll, counts, mismatches);
        src.sendFeedback(() -> Text.literal(json), false);
        return 1;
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
            String actual = blockId(world.getBlockState(samplePositions.get(i)).getBlock());
            String want = sampleExpectIds.get(i);
            if (want.equals("*")) continue;
            boolean ok = false;
            if (want.contains(",")) {
                for (String part : want.split(",")) {
                    if (actual.equals(normalizeId(part))) {
                        ok = true;
                        break;
                    }
                }
            } else {
                ok = actual.equals(normalizeId(want));
            }
            if (!ok) {
                return false;
            }
        }
        return true;
    }

    /** The one-block shell around the box (faces, edges and corners), or null past 8M cells. */
    private static int[] shellRawIds(ServerWorld world) {
        long dx = maxX - minX + 3, dy = maxY - minY + 3, dz = maxZ - minZ + 3;
        long n = dx * dy * dz - (dx - 2) * (dy - 2) * (dz - 2);
        if (n > 8_000_000L) return null;
        int[] out = new int[(int) n];
        int i = 0;
        BlockPos.Mutable m = new BlockPos.Mutable();
        for (int x = minX - 1; x <= maxX + 1; x++) {
            for (int y = minY - 1; y <= maxY + 1; y++) {
                for (int z = minZ - 1; z <= maxZ + 1; z++) {
                    boolean inside = x >= minX && x <= maxX && y >= minY && y <= maxY && z >= minZ && z <= maxZ;
                    if (!inside) out[i++] = Block.getRawIdFromState(world.getBlockState(m.set(x, y, z)));
                }
            }
        }
        return out;
    }

    private static boolean inDisc(int dx, int dz, double lim) {
        return (double) dx * dx + (double) dz * dz <= lim;
    }

    /** How many chunks of the column range are loaded, so a step can start with its chunks unloaded. */
    private static int loaded(ServerCommandSource src, int x1, int z1, int x2, int z2) {
        ServerWorld world = src.getWorld();
        int n = 0;
        for (int cx = Math.min(x1, x2) >> 4; cx <= Math.max(x1, x2) >> 4; cx++) {
            for (int cz = Math.min(z1, z2) >> 4; cz <= Math.max(z1, z2) >> 4; cz++) {
                if (world.getChunkManager().isChunkLoaded(cx, cz)) n++;
            }
        }
        int count = n;
        src.sendFeedback(() -> Text.literal("{\"loaded\":" + count + "}"), false);
        return 1;
    }

    /** The box's containers as "slot:item:count" lists, by packed position (engine-neutral, like the Paper probe). */
    private static java.util.Map<Long, String> containerContents(ServerWorld world) {
        java.util.Map<Long, String> out = new java.util.HashMap<>();
        for (int cx = minX >> 4; cx <= maxX >> 4; cx++) {
            for (int cz = minZ >> 4; cz <= maxZ >> 4; cz++) {
                WorldChunk chunk = world.getChunk(cx, cz);
                for (BlockEntity be : chunk.getBlockEntities().values()) {
                    BlockPos p = be.getPos();
                    if (p.getX() < minX || p.getX() > maxX || p.getY() < minY || p.getY() > maxY
                        || p.getZ() < minZ || p.getZ() > maxZ || !(be instanceof Inventory inv)) continue;
                    StringBuilder s = new StringBuilder();
                    for (int slot = 0; slot < inv.size(); slot++) {
                        ItemStack st = inv.getStack(slot);
                        if (st.isEmpty()) continue;
                        s.append(slot).append(':').append(Registries.ITEM.getId(st.getItem())).append(':')
                            .append(st.getCount()).append(';');
                    }
                    out.put(p.asLong(), s.toString());
                }
            }
        }
        return out;
    }

    /** Adds one of the first five wrong cells (position, wanted and actual state) to the verify report. */
    private static void noteMismatch(StringBuilder out, int x, int y, int z, int want, int actual) {
        if (out.toString().split("\"pos\"", -1).length > 5) return;
        if (out.length() > 0) out.append(',');
        out.append(String.format(Locale.ROOT, "{\"pos\":\"%d %d %d\",\"want\":\"%s\",\"actual\":\"%s\"}", x, y, z,
            Block.getStateFromRawId(want), Block.getStateFromRawId(actual)));
    }

    /** How many cells of the box hold each block of {@code blocks}, as a JSON object, to check a pattern's mix. */
    private static String countBlocks(ServerWorld world, Set<Block> blocks) {
        java.util.Map<Block, Long> n = new java.util.LinkedHashMap<>();
        for (Block b : blocks) n.put(b, 0L);
        BlockPos.Mutable m = new BlockPos.Mutable();
        for (int x = minX; x <= maxX; x++) {
            for (int y = minY; y <= maxY; y++) {
                for (int z = minZ; z <= maxZ; z++) {
                    Block b = world.getBlockState(m.set(x, y, z)).getBlock();
                    Long c = n.get(b);
                    if (c != null) n.put(b, c + 1);
                }
            }
        }
        StringBuilder sb = new StringBuilder("{");
        for (java.util.Map.Entry<Block, Long> e : n.entrySet()) {
            if (sb.length() > 1) sb.append(',');
            sb.append('"').append(blockId(e.getKey())).append("\":").append(e.getValue());
        }
        return sb.append('}').toString();
    }

    private static long countWrongSingleBlock(ServerWorld world, Block want) {
        boolean wantAir = want == Blocks.AIR;
        long wrong = 0;
        int minCx = minX >> 4, maxCx = maxX >> 4;
        int minCz = minZ >> 4, maxCz = maxZ >> 4;
        int bottomSec = world.getBottomSectionCoord();
        for (int cx = minCx; cx <= maxCx; cx++) {
            int sx0 = Math.max(minX, cx << 4), sx1 = Math.min(maxX, (cx << 4) + 15);
            for (int cz = minCz; cz <= maxCz; cz++) {
                int sz0 = Math.max(minZ, cz << 4), sz1 = Math.min(maxZ, (cz << 4) + 15);
                WorldChunk chunk = world.getChunk(cx, cz);
                ChunkSection[] sections = chunk.getSectionArray();
                for (int sy = minY >> 4; sy <= maxY >> 4; sy++) {
                    int idx = sy - bottomSec;
                    int sy0 = Math.max(minY, sy << 4), sy1 = Math.min(maxY, (sy << 4) + 15);
                    if (idx < 0 || idx >= sections.length || sections[idx].isEmpty()) {
                        if (!wantAir) {
                            wrong += (long) (sx1 - sx0 + 1) * (sy1 - sy0 + 1) * (sz1 - sz0 + 1);
                        }
                        continue;
                    }
                    ChunkSection sec = sections[idx];
                    for (int y = sy0; y <= sy1; y++) {
                        int ly = y & 15;
                        for (int z = sz0; z <= sz1; z++) {
                            int lz = z & 15;
                            for (int x = sx0; x <= sx1; x++) {
                                if (sec.getBlockState(x & 15, ly, lz).getBlock() != want) {
                                    wrong++;
                                }
                            }
                        }
                    }
                }
            }
        }
        return wrong;
    }

    private static long countWrongAllowedSet(ServerWorld world, Set<Block> allowed) {
        boolean allowAir = allowed.contains(Blocks.AIR);
        long wrong = 0;
        int minCx = minX >> 4, maxCx = maxX >> 4;
        int minCz = minZ >> 4, maxCz = maxZ >> 4;
        int bottomSec = world.getBottomSectionCoord();
        for (int cx = minCx; cx <= maxCx; cx++) {
            int sx0 = Math.max(minX, cx << 4), sx1 = Math.min(maxX, (cx << 4) + 15);
            for (int cz = minCz; cz <= maxCz; cz++) {
                int sz0 = Math.max(minZ, cz << 4), sz1 = Math.min(maxZ, (cz << 4) + 15);
                WorldChunk chunk = world.getChunk(cx, cz);
                ChunkSection[] sections = chunk.getSectionArray();
                for (int sy = minY >> 4; sy <= maxY >> 4; sy++) {
                    int idx = sy - bottomSec;
                    int sy0 = Math.max(minY, sy << 4), sy1 = Math.min(maxY, (sy << 4) + 15);
                    if (idx < 0 || idx >= sections.length || sections[idx].isEmpty()) {
                        if (!allowAir) {
                            wrong += (long) (sx1 - sx0 + 1) * (sy1 - sy0 + 1) * (sz1 - sz0 + 1);
                        }
                        continue;
                    }
                    ChunkSection sec = sections[idx];
                    for (int y = sy0; y <= sy1; y++) {
                        int ly = y & 15;
                        for (int z = sz0; z <= sz1; z++) {
                            int lz = z & 15;
                            for (int x = sx0; x <= sx1; x++) {
                                if (!allowed.contains(sec.getBlockState(x & 15, ly, lz).getBlock())) {
                                    wrong++;
                                }
                            }
                        }
                    }
                }
            }
        }
        return wrong;
    }

    private static boolean isAllSectionsEmpty(ServerWorld world, int loX, int loY, int loZ, int hiX, int hiY, int hiZ) {
        int bottomSec = world.getBottomSectionCoord();
        for (int cx = loX >> 4; cx <= hiX >> 4; cx++) {
            for (int cz = loZ >> 4; cz <= hiZ >> 4; cz++) {
                ChunkSection[] sections = world.getChunk(cx, cz).getSectionArray();
                for (int sy = loY >> 4; sy <= hiY >> 4; sy++) {
                    int idx = sy - bottomSec;
                    if (idx >= 0 && idx < sections.length && !sections[idx].isEmpty()) {
                        return false;
                    }
                }
            }
        }
        return true;
    }

    private static void setBoxBounds(int x1, int y1, int z1, int x2, int y2, int z2) {
        minX = Math.min(x1, x2); maxX = Math.max(x1, x2);
        minY = Math.min(y1, y2); maxY = Math.max(y1, y2);
        minZ = Math.min(z1, z2); maxZ = Math.max(z1, z2);
    }

    private static List<BlockPos> computeSamples(int x1, int y1, int z1, int x2, int y2, int z2) {
        List<BlockPos> out = new ArrayList<>(16);
        for (int x : new int[]{x1, x2}) {
            for (int y : new int[]{y1, y2}) {
                for (int z : new int[]{z1, z2}) {
                    out.add(new BlockPos(x, y, z));
                }
            }
        }
        out.add(new BlockPos((x1 + x2) / 2, (y1 + y2) / 2, (z1 + z2) / 2));
        Random r = new Random(7);
        for (int i = 0; i < 7; i++) {
            out.add(new BlockPos(
                x1 + r.nextInt(x2 - x1 + 1),
                y1 + r.nextInt(y2 - y1 + 1),
                z1 + r.nextInt(z2 - z1 + 1)));
        }
        return out;
    }

    private static String blockId(Block b) {
        return Registries.BLOCK.getId(b).toString();
    }

    private static String normalizeId(String id) {
        String t = id.trim().toLowerCase(Locale.ROOT);
        return t.contains(":") ? t : "minecraft:" + t;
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
