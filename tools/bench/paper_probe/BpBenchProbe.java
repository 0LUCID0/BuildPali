package dev.buildpali.bench.paper;

import com.destroystokyo.paper.event.server.ServerTickEndEvent;
import com.destroystokyo.paper.event.server.ServerTickStartEvent;
import org.bukkit.Bukkit;
import org.bukkit.Chunk;
import org.bukkit.ChunkSnapshot;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.block.BlockState;
import org.bukkit.block.Container;
import org.bukkit.inventory.ItemStack;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.plugin.java.JavaPlugin;

import java.io.File;
import java.lang.management.GarbageCollectorMXBean;
import java.lang.management.ManagementFactory;
import java.lang.reflect.Method;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Random;
import java.util.Set;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.ForkJoinPool;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Paper counterpart to DedicatedBenchProbe exposing `/bpbench` for identical-clock A/B benchmarks against FAWE.
 *
 * <p>Parts: Paper light and FAWE queue reflection bindings, server tick timing loop, `/bpbench` subcommands, and full-box chunk verification.
 */
public final class BpBenchProbe extends JavaPlugin implements Listener, CommandExecutor {

    private static final int REQUIRED_IDLE_TICKS = 10;

    private Object lightEngine;
    private Method hasLightWorkMethod;
    private boolean lightHookOk;

    private Object faweQueueHandler;
    private Method isUnderutilizedMethod;
    private Method getPrimaryPoolMethod;
    private Method getSecondaryPoolMethod;
    private Method getBlockingExecMethod;
    private boolean queueHookOk;

    private long tickStartNs;
    private long prevTickEndNs;

    private boolean active;
    private boolean sampleDone;
    private boolean settled;
    private long t0Ns;
    private long sampleDoneNs;
    private long idleSinceNs;
    private long settledNs;
    private int ticks;
    private int ticksToSample;
    private int stableIdleTicks;
    private double sampleMaxTickGapMs;
    private double sampleMaxMsptMs;
    private double settleMaxTickGapMs;
    private double settleMaxMsptMs;
    private final List<Double> settleMspts = new ArrayList<>();
    private long gcCount0;
    private long gcMs0;
    private long gcCountEnd;
    private long gcMsEnd;
    private long heapStartMb;
    private long heapPeakMb;
    private long allocationStart;
    private long allocatedBytes;
    private double tickSumMs;
    private double gapSumMs;
    private int wholeTicks;
    private int fullGaps;
    private long confirmedNs;
    private long liveMbEnd;
    private double lightIdleMs = -1;
    private double queueIdleMs = -1;

    private int minX, minY, minZ, maxX, maxY, maxZ;
    private List<int[]> samplePositions = Collections.emptyList();
    private List<String> sampleExpectIds = Collections.emptyList();
    private final List<String> originalSamples = new ArrayList<>();
    private String[] originalBoxIds;
    /** Block ids of the last `source` box (x, then y, then z), for `copyof` checks of a paste. */
    private String[] sourceIds;
    private int sourceDx, sourceDy, sourceDz;
    private boolean originalBoxAllAir;

    @Override
    public void onEnable() {
        Bukkit.getPluginManager().registerEvents(this, this);
        if (getCommand("bpbench") != null) {
            getCommand("bpbench").setExecutor(this);
        }
        bindHooks();
    }

    private void bindHooks() {
        try {
            World world = primaryWorld();
            if (world != null) {
                Object level = world.getClass().getMethod("getHandle").invoke(world);
                Object chunkSource = level.getClass().getMethod("getChunkSource").invoke(level);
                lightEngine = chunkSource.getClass().getMethod("getLightEngine").invoke(chunkSource);
                try {
                    hasLightWorkMethod = lightEngine.getClass().getMethod("hasLightWork");
                } catch (NoSuchMethodException e) {
                    hasLightWorkMethod = lightEngine.getClass().getMethod("hasUpdates");
                }
                lightHookOk = hasLightWorkMethod != null;
            }
        } catch (Throwable t) {
            lightHookOk = false;
            getLogger().warning("Light probe hook unavailable: " + t);
        }

        try {
            Class<?> faweClass = Class.forName("com.fastasyncworldedit.core.Fawe");
            Object fawe = faweClass.getMethod("instance").invoke(null);
            if (fawe != null) {
                faweQueueHandler = faweClass.getMethod("getQueueHandler").invoke(fawe);
                if (faweQueueHandler != null) {
                    Class<?> qhClass = faweQueueHandler.getClass();
                    isUnderutilizedMethod = findMethod(qhClass, "isUnderutilized");
                    getPrimaryPoolMethod = findMethod(qhClass, "getForkJoinPoolPrimary");
                    getSecondaryPoolMethod = findMethod(qhClass, "getForkJoinPoolSecondary");
                    getBlockingExecMethod = findMethod(qhClass, "getBlockingExecutor");
                    queueHookOk = isUnderutilizedMethod != null || getPrimaryPoolMethod != null;
                }
            }
        } catch (Throwable t) {
            queueHookOk = false;
            getLogger().warning("FAWE queue hook unavailable: " + t);
        }
        getLogger().info("BpBenchProbe enabled: lightHookOk=" + lightHookOk + " queueHookOk=" + queueHookOk);
    }

    private static Method findMethod(Class<?> type, String name) {
        try {
            return type.getMethod(name);
        } catch (NoSuchMethodException e) {
            return null;
        }
    }

    @EventHandler
    public void onTickStart(ServerTickStartEvent event) {
        tickStartNs = System.nanoTime();
    }

    @EventHandler
    public void onTickEnd(ServerTickEndEvent event) {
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
        settleMspts.add(mspt);
        if (gap > settleMaxTickGapMs) settleMaxTickGapMs = gap;
        if (mspt > settleMaxMsptMs) settleMaxMsptMs = mspt;

        World world = primaryWorld();
        if (!sampleDone && world != null) {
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
            boolean lightIdle = isLightIdle();
            boolean queueIdle = isFaweQueueIdle();

            if (lightIdle && lightIdleMs < 0) lightIdleMs = elapsedMs;
            if (!lightIdle) lightIdleMs = -1;
            if (queueIdle && queueIdleMs < 0) queueIdleMs = elapsedMs;
            if (!queueIdle) queueIdleMs = -1;

            if (lightIdle && queueIdle) {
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

    @Override
    public boolean onCommand(CommandSender sender, Command cmd, String label, String[] args) {
        if (args.length == 0) {
            sender.sendMessage("{\"error\":\"missing subcommand\"}");
            return true;
        }
        switch (args[0].toLowerCase(Locale.ROOT)) {
            case "info":
                sender.sendMessage(cmdInfo());
                return true;
            case "status":
                sender.sendMessage(cmdStatus());
                return true;
            case "idle":
                // Pre-measure check: lighting and the FAWE queue have nothing left (world preparation finished).
                sender.sendMessage("{\"idle\":" + (isLightIdle() && isFaweQueueIdle()) + "}");
                return true;
            case "snapshot":
                if (args.length < 7) {
                    sender.sendMessage("{\"error\":\"usage: snapshot x1 y1 z1 x2 y2 z2\"}");
                    return true;
                }
                sender.sendMessage(cmdSnapshot(
                    Integer.parseInt(args[1]), Integer.parseInt(args[2]), Integer.parseInt(args[3]),
                    Integer.parseInt(args[4]), Integer.parseInt(args[5]), Integer.parseInt(args[6])));
                return true;
            case "source":
                if (args.length < 7) {
                    sender.sendMessage("{\"error\":\"usage: source x1 y1 z1 x2 y2 z2\"}");
                    return true;
                }
                sender.sendMessage(cmdSource(
                    Integer.parseInt(args[1]), Integer.parseInt(args[2]), Integer.parseInt(args[3]),
                    Integer.parseInt(args[4]), Integer.parseInt(args[5]), Integer.parseInt(args[6])));
                return true;
            case "start":
                if (args.length < 9) {
                    sender.sendMessage("{\"error\":\"usage: start x1 y1 z1 x2 y2 z2 mode expect\"}");
                    return true;
                }
                sender.sendMessage(cmdStart(
                    Integer.parseInt(args[1]), Integer.parseInt(args[2]), Integer.parseInt(args[3]),
                    Integer.parseInt(args[4]), Integer.parseInt(args[5]), Integer.parseInt(args[6]),
                    args[8]));
                return true;
            case "loaded":
                if (args.length < 5) {
                    sender.sendMessage("{\"error\":\"usage: loaded x1 z1 x2 z2\"}");
                    return true;
                }
                sender.sendMessage(cmdLoaded(Integer.parseInt(args[1]), Integer.parseInt(args[2]),
                    Integer.parseInt(args[3]), Integer.parseInt(args[4])));
                return true;
            case "verify":
                if (args.length < 8) {
                    sender.sendMessage("{\"error\":\"usage: verify x1 y1 z1 x2 y2 z2 expect\"}");
                    return true;
                }
                sender.sendMessage(cmdVerify(
                    Integer.parseInt(args[1]), Integer.parseInt(args[2]), Integer.parseInt(args[3]),
                    Integer.parseInt(args[4]), Integer.parseInt(args[5]), Integer.parseInt(args[6]),
                    args[7]));
                return true;
            default:
                sender.sendMessage("{\"error\":\"unknown subcommand\"}");
                return true;
        }
    }

    private String cmdInfo() {
        long initMb = ManagementFactory.getMemoryMXBean().getHeapMemoryUsage().getInit() / (1024L * 1024L);
        long maxMb = Runtime.getRuntime().maxMemory() / (1024L * 1024L);
        int cpus = Runtime.getRuntime().availableProcessors();
        String faweVersion = Bukkit.getPluginManager().getPlugin("FastAsyncWorldEdit") != null
            ? Bukkit.getPluginManager().getPlugin("FastAsyncWorldEdit").getPluginMeta().getVersion() : "unknown";
        String faweLightingMode = readFaweSetting("lighting", "mode");
        String faweHistoryDisk = readFaweSetting("history", "use-disk");
        return String.format(Locale.ROOT,
            "{\"engine\":\"FAWE\",\"platform\":\"Paper 1.21.1\",\"faweVersion\":\"%s\",\"serverVersion\":\"%s\","
                + "\"initHeapMb\":%d,\"maxHeapMb\":%d,\"cpus\":%d,"
                + "\"faweLightingMode\":\"%s\",\"faweHistoryUseDisk\":\"%s\","
                + "\"lightHookOk\":%s,\"queueHookOk\":%s}",
            esc(faweVersion), esc(Bukkit.getVersion()), initMb, maxMb, cpus,
            esc(faweLightingMode), esc(faweHistoryDisk), lightHookOk, queueHookOk);
    }

    private String cmdSnapshot(int x1, int y1, int z1, int x2, int y2, int z2) {
        World world = primaryWorld();
        setBoxBounds(x1, y1, z1, x2, y2, z2);
        List<int[]> pts = computeSamples(minX, minY, minZ, maxX, maxY, maxZ);
        originalSamples.clear();
        int nonAir = 0;
        for (int[] p : pts) {
            Block b = world.getBlockAt(p[0], p[1], p[2]);
            String id = materialId(b.getType());
            originalSamples.add(id);
            if (!"minecraft:air".equals(id)) {
                nonAir++;
            }
        }
        originalBoxAllAir = isAllSectionsEmpty(world, minX, minY, minZ, maxX, maxY, maxZ);
        if (originalBoxAllAir) {
            originalBoxIds = null;
        } else {
            long vol = (long) (maxX - minX + 1) * (maxY - minY + 1) * (maxZ - minZ + 1);
            if (vol > 0 && vol <= SNAPSHOT_MAX_CELLS) {
                String[] ids = new String[(int) vol];
                int idx = 0;
                for (int x = minX; x <= maxX; x++) {
                    for (int y = minY; y <= maxY; y++) {
                        for (int z = minZ; z <= maxZ; z++) {
                            ids[idx++] = materialId(world.getBlockAt(x, y, z).getType());
                        }
                    }
                }
                originalBoxIds = ids;
            } else {
                originalBoxIds = null;
            }
        }
        originalContents.clear();
        originalContents.putAll(containerContents(world));
        originalShell = shellIds(world);
        return String.format(Locale.ROOT,
            "{\"nonAir\":%d,\"samples\":%d,\"allAir\":%s,\"containers\":%d}", nonAir, pts.size(),
            originalBoxAllAir, originalContents.size());
    }

    private String cmdSource(int x1, int y1, int z1, int x2, int y2, int z2) {
        World world = primaryWorld();
        int ax = Math.min(x1, x2), ay = Math.min(y1, y2), az = Math.min(z1, z2);
        sourceDx = Math.abs(x2 - x1) + 1;
        sourceDy = Math.abs(y2 - y1) + 1;
        sourceDz = Math.abs(z2 - z1) + 1;
        long vol = (long) sourceDx * sourceDy * sourceDz;
        sourceIds = null;
        if (vol <= 12_000_000L) {
            String[] ids = new String[(int) vol];
            int idx = 0;
            for (int x = 0; x < sourceDx; x++) {
                for (int y = 0; y < sourceDy; y++) {
                    for (int z = 0; z < sourceDz; z++) {
                        ids[idx++] = materialId(world.getBlockAt(ax + x, ay + y, az + z).getType());
                    }
                }
            }
            sourceIds = ids;
        }
        return String.format(Locale.ROOT, "{\"source\":%d,\"stored\":%s}", vol, sourceIds != null);
    }

    /**
     * Whether {@code expect} names a per-cell rule instead of fixed blocks: {@code map:A=B} (the original with A
     * replaced by B), {@code sphere:cx,cy,cz,r:B} (B where a block centre is within r+0.5 of the centre, the
     * original elsewhere) or {@code copyof} (the last {@code source} box cell for cell). Same rules as the Fabric probe.
     */
    private static boolean isCellRule(String expect) {
        return expect.startsWith("map:") || expect.startsWith("sphere:") || expect.startsWith("spheres:")
            || expect.startsWith("walls:") || expect.startsWith("hcyl:") || expect.startsWith("overlay:")
            || expect.equals("copyof") || expect.equals("tilex") || expect.equals("any");
    }

    /** Largest box whose every cell the snapshot keeps. */
    private static final long SNAPSHOT_MAX_CELLS = 32_000_000L;
    /** The snapshot box's container contents by position key, to check that an undo brings them back. */
    private final java.util.Map<String, String> originalContents = new java.util.HashMap<>();

    /** The box's containers as "slot:item:count" lists, by "x y z" (engine-neutral, like the Fabric probe). */
    private java.util.Map<String, String> containerContents(World world) {
        java.util.Map<String, String> out = new java.util.HashMap<>();
        for (int cx = minX >> 4; cx <= maxX >> 4; cx++) {
            for (int cz = minZ >> 4; cz <= maxZ >> 4; cz++) {
                for (BlockState bs : world.getChunkAt(cx, cz).getTileEntities()) {
                    if (bs.getX() < minX || bs.getX() > maxX || bs.getY() < minY || bs.getY() > maxY
                        || bs.getZ() < minZ || bs.getZ() > maxZ || !(bs instanceof Container c)) continue;
                    StringBuilder s = new StringBuilder();
                    ItemStack[] items = c.getSnapshotInventory().getContents();
                    for (int slot = 0; slot < items.length; slot++) {
                        ItemStack st = items[slot];
                        if (st == null || st.getType().isAir() || st.getAmount() == 0) continue;
                        s.append(slot).append(':').append(st.getType().getKey()).append(':').append(st.getAmount()).append(';');
                    }
                    out.put(bs.getX() + " " + bs.getY() + " " + bs.getZ(), s.toString());
                }
            }
        }
        return out;
    }

    private static boolean inDisc(int dx, int dz, double lim) {
        return (double) dx * dx + (double) dz * dz <= lim;
    }

    private static boolean isAirId(String id) {
        return id.equals("minecraft:air") || id.equals("minecraft:cave_air") || id.equals("minecraft:void_air");
    }

    /** The one-block shell around the box (faces, edges and corners), or null past 8M cells. */
    private String[] shellIds(World world) {
        long dx = maxX - minX + 3, dy = maxY - minY + 3, dz = maxZ - minZ + 3;
        long n = dx * dy * dz - (dx - 2) * (dy - 2) * (dz - 2);
        if (n > 8_000_000L) return null;
        String[] out = new String[(int) n];
        int i = 0;
        for (int x = minX - 1; x <= maxX + 1; x++) {
            for (int y = minY - 1; y <= maxY + 1; y++) {
                for (int z = minZ - 1; z <= maxZ + 1; z++) {
                    boolean inside = x >= minX && x <= maxX && y >= minY && y <= maxY && z >= minZ && z <= maxZ;
                    if (!inside) out[i++] = materialId(world.getBlockAt(x, y, z).getType());
                }
            }
        }
        return out;
    }

    /** The one-block shell around the snapshot box, to see damage outside the box. */
    private String[] originalShell;

    /** How many chunks of the column range are loaded, so a step can start with its chunks unloaded. */
    private String cmdLoaded(int x1, int z1, int x2, int z2) {
        World world = primaryWorld();
        int n = 0;
        for (int cx = Math.min(x1, x2) >> 4; cx <= Math.max(x1, x2) >> 4; cx++) {
            for (int cz = Math.min(z1, z2) >> 4; cz <= Math.max(z1, z2) >> 4; cz++) {
                if (world.isChunkLoaded(cx, cz)) n++;
            }
        }
        return "{\"loaded\":" + n + "}";
    }

    /** The block id a box cell must hold under a cell rule; "*" when any block is fine, null when it is unknown. */
    private String expectedId(String expect, int x, int y, int z) {
        int idx = ((x - minX) * (maxY - minY + 1) + (y - minY)) * (maxZ - minZ + 1) + (z - minZ);
        String original = originalBoxAllAir ? "minecraft:air" : originalBoxIds != null ? originalBoxIds[idx] : null;
        if (expect.equals("copyof")) {
            boolean sameSize = sourceIds != null && sourceDx == maxX - minX + 1
                && sourceDy == maxY - minY + 1 && sourceDz == maxZ - minZ + 1;
            return sameSize ? sourceIds[idx] : null;
        }
        if (expect.startsWith("map:")) {
            String[] pair = expect.substring(4).split("=", 2);
            if (original == null) return null;
            return original.equals(normalizeId(pair[0])) ? normalizeId(pair[1]) : original;
        }
        if (expect.equals("any")) {
            return "*";   // a result engines may shape differently (smooth): only its undo and the outside are checked
        }
        if (expect.equals("tilex")) {
            // the last source box repeated along +x (a stack): same height and depth as the box
            if (sourceIds == null || sourceDy != maxY - minY + 1 || sourceDz != maxZ - minZ + 1) return null;
            int sx = (x - minX) % sourceDx;
            return sourceIds[(sx * sourceDy + (y - minY)) * sourceDz + (z - minZ)];
        }
        if (expect.startsWith("walls:")) {
            boolean side = x == minX || x == maxX || z == minZ || z == maxZ;
            return side ? normalizeId(expect.substring(6)) : original;
        }
        if (expect.startsWith("hcyl:")) {
            String[] hp = expect.substring(5).split(":", 2);
            String[] hc = hp[0].split(",");
            int hx = Integer.parseInt(hc[0]), y0 = Integer.parseInt(hc[1]), hz = Integer.parseInt(hc[2]);
            double lim = (Double.parseDouble(hc[3]) + 0.5) * (Double.parseDouble(hc[3]) + 0.5);
            int h = Integer.parseInt(hc[4]);
            if (y < y0 || y >= y0 + h || !inDisc(x - hx, z - hz, lim)) return original;
            boolean edge = !inDisc(x + 1 - hx, z - hz, lim) || !inDisc(x - 1 - hx, z - hz, lim)
                || !inDisc(x - hx, z + 1 - hz, lim) || !inDisc(x - hx, z - 1 - hz, lim)
                || (hc.length > 5 && (y == y0 || y == y0 + h - 1));
            return edge ? normalizeId(hp[1]) : original;
        }
        if (expect.startsWith("overlay:")) {
            if (originalBoxIds == null && !originalBoxAllAir) return null;
            if (originalBoxAllAir || y == minY) return original;
            int column = ((x - minX) * (maxY - minY + 1)) * (maxZ - minZ + 1) + (z - minZ);
            int stride = maxZ - minZ + 1;
            int top = -1;
            for (int yy = maxY; yy >= minY; yy--) {
                if (!isAirId(originalBoxIds[column + (yy - minY) * stride])) {
                    top = yy;
                    break;
                }
            }
            return top >= 0 && y == top + 1 ? normalizeId(expect.substring(8)) : original;
        }
        if (expect.startsWith("spheres:")) {
            // spheres:r:B:x,y,z;x,y,z;... - B where a block centre is within r+0.5 of any centre
            // the block id holds a colon itself, so the centres follow the last one
            String rest = expect.substring(8);
            int a = rest.indexOf(':'), b = rest.lastIndexOf(':');
            String[] sp = {rest.substring(0, a), rest.substring(a + 1, b), rest.substring(b + 1)};
            double rr = Double.parseDouble(sp[0]);
            for (String cs : sp[2].split(";")) {
                String[] cc = cs.split(",");
                double ex = x - Integer.parseInt(cc[0]), ey = y - Integer.parseInt(cc[1]), ez = z - Integer.parseInt(cc[2]);
                if (ex * ex + ey * ey + ez * ez <= (rr + 0.5) * (rr + 0.5)) return normalizeId(sp[1]);
            }
            return original;
        }
        String[] parts = expect.substring(7).split(":", 2);
        String[] c = parts[0].split(",");
        double dx = x - Integer.parseInt(c[0]), dy = y - Integer.parseInt(c[1]), dz = z - Integer.parseInt(c[2]);
        double r = Double.parseDouble(c[3]);
        double d2 = dx * dx + dy * dy + dz * dz;
        // Both engines fill the blocks whose centre is within r + 0.5 of the centre block's centre.
        return d2 <= (r + 0.5) * (r + 0.5) ? normalizeId(parts[1]) : original;
    }

    private String cmdStart(int x1, int y1, int z1, int x2, int y2, int z2, String expect) {
        expect = expect.replace("\"", "").trim();
        setBoxBounds(x1, y1, z1, x2, y2, z2);
        samplePositions = computeSamples(minX, minY, minZ, maxX, maxY, maxZ);
        sampleExpectIds = new ArrayList<>(samplePositions.size());
        boolean useOriginal = "original".equalsIgnoreCase(expect);
        boolean cellRule = isCellRule(expect);
        for (int i = 0; i < samplePositions.size(); i++) {
            if (cellRule) {
                int[] sp = samplePositions.get(i);
                String want = expectedId(expect, sp[0], sp[1], sp[2]);
                sampleExpectIds.add(want == null ? "*" : want);
            } else if (useOriginal) {
                sampleExpectIds.add(i < originalSamples.size() ? originalSamples.get(i) : "minecraft:air");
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
        settleMspts.clear();
        sampleDone = false;
        settled = false;
        sampleDoneNs = 0;
        idleSinceNs = 0;
        settledNs = 0;
        lightIdleMs = -1;
        queueIdleMs = -1;
        heapStartMb = heapPeakMb = usedHeapMb();
        allocationStart = allocatedHeapBytes();
        allocatedBytes = -1L;
        tickSumMs = gapSumMs = 0;
        wholeTicks = fullGaps = 0;
        confirmedNs = 0;
        t0Ns = System.nanoTime();
        prevTickEndNs = t0Ns;
        active = true;
        return "{\"started\":true}";
    }

    private String cmdStatus() {
        double sampleMs = sampleDone ? (sampleDoneNs - t0Ns) / 1e6 : -1.0;
        double settledMs = settled ? (settledNs - t0Ns) / 1e6 : -1.0;
        double p99 = settled ? percentile(settleMspts, 0.99) : -1.0;
        long gcC = settled ? gcCountEnd : (gcTotals()[0] - gcCount0);
        long gcM = settled ? gcMsEnd : (gcTotals()[1] - gcMs0);
        long liveMb = settled ? liveMbEnd : usedHeapMb();
        return String.format(Locale.ROOT,
            "{\"done\":%s,\"settled\":%s,\"sampleMs\":%.2f,\"settledMs\":%.2f,\"ticks\":%d,"
                + "\"sampleMaxTickGapMs\":%.2f,\"settleMaxTickGapMs\":%.2f,"
                + "\"sampleMaxMsptMs\":%.2f,\"settleMaxMsptMs\":%.2f,\"p99MsptMs\":%.2f,"
                + "\"lightIdleMs\":%.2f,\"queueIdleMs\":%.2f,\"pacerIdleMs\":-1.0,"
                + "\"meanMsptMs\":%.3f,\"meanGapMs\":%.3f,\"confirmedMs\":%.2f,\"observedTicks\":%d,"
                + "\"heapStartMb\":%d,\"heapPeakMb\":%d,\"allocatedBytes\":%d,"
                + "\"gcCount\":%d,\"gcMs\":%d,\"liveMb\":%d,\"lightHookOk\":%s,\"queueHookOk\":%s}",
            sampleDone, settled, sampleMs, settledMs, sampleDone ? ticksToSample : ticks,
            sampleMaxTickGapMs, settleMaxTickGapMs, sampleMaxMsptMs, settleMaxMsptMs, p99,
            lightIdleMs, queueIdleMs, wholeTicks == 0 ? -1 : tickSumMs / wholeTicks,
            fullGaps == 0 ? -1 : gapSumMs / fullGaps, settled ? (confirmedNs - t0Ns) / 1e6 : -1,
            ticks, heapStartMb, heapPeakMb, allocatedBytes, gcC, gcM, liveMb, lightHookOk, queueHookOk);
    }

    private String cmdVerify(int x1, int y1, int z1, int x2, int y2, int z2, String expect) {
        expect = expect.replace("\"", "").trim();
        World world = primaryWorld();
        setBoxBounds(x1, y1, z1, x2, y2, z2);
        long total = (long) (maxX - minX + 1) * (maxY - minY + 1) * (maxZ - minZ + 1);
        long wrong = 0;
        boolean verifiedAll = true;
        String counts = "{}";
        StringBuilder mismatches = new StringBuilder();

        long wrongContents = 0;
        long wrongOutside = -1;
        if (originalShell != null) {
            String[] now = shellIds(world);
            wrongOutside = 0;
            for (int i = 0; i < now.length; i++) if (!now[i].equals(originalShell[i])) wrongOutside++;
        }
        if ("original".equalsIgnoreCase(expect)) {
            java.util.Map<String, String> now = containerContents(world);
            for (var e : originalContents.entrySet()) {
                if (!e.getValue().equals(now.get(e.getKey()))) wrongContents++;
            }
            for (String k : now.keySet()) {
                if (!originalContents.containsKey(k)) wrongContents++;
            }
            if (originalBoxAllAir) {
                wrong = countWrongAllowed(world, Collections.singleton(Material.AIR));
            } else if (originalBoxIds != null && originalBoxIds.length == total) {
                int idx = 0;
                for (int x = minX; x <= maxX; x++) {
                    for (int y = minY; y <= maxY; y++) {
                        for (int z = minZ; z <= maxZ; z++) {
                            String actual = materialId(world.getBlockAt(x, y, z).getType());
                            String want = originalBoxIds[idx++];
                            if (!actual.equals(want)) {
                                wrong++;
                                noteMismatch(mismatches, x, y, z, want, actual);
                            }
                        }
                    }
                }
            } else {
                verifiedAll = false;
                List<int[]> pts = computeSamples(minX, minY, minZ, maxX, maxY, maxZ);
                for (int i = 0; i < pts.size(); i++) {
                    String want = i < originalSamples.size() ? originalSamples.get(i) : "minecraft:air";
                    int[] p = pts.get(i);
                    if (!materialId(world.getBlockAt(p[0], p[1], p[2]).getType()).equals(want)) {
                        wrong++;
                    }
                }
            }
        } else if (isCellRule(expect)) {
            for (int x = minX; x <= maxX && verifiedAll; x++) {
                for (int y = minY; y <= maxY && verifiedAll; y++) {
                    for (int z = minZ; z <= maxZ; z++) {
                        String want = expectedId(expect, x, y, z);
                        if (want == null) {
                            verifiedAll = false;
                            break;
                        }
                        String actual = materialId(world.getBlockAt(x, y, z).getType());
                        if (!want.equals("*") && !actual.equals(want)) {
                            wrong++;
                            noteMismatch(mismatches, x, y, z, want, actual);
                        }
                    }
                }
            }
        } else {
            Set<Material> allowed = new HashSet<>();
            for (String s : expect.split(",")) {
                Material m = Material.matchMaterial(normalizeId(s));
                if (m != null) {
                    allowed.add(m);
                }
            }
            wrong = countWrongAllowed(world, allowed);
            if (allowed.size() > 1) counts = countMaterials(world, allowed);
        }
        return String.format(Locale.ROOT,
            "{\"total\":%d,\"wrong\":%d,\"wrongContents\":%d,\"wrongOutside\":%d,\"verifiedAll\":%s,\"counts\":%s,\"mismatches\":[%s]}",
            total, wrong, wrongContents, wrongOutside, verifiedAll, counts, mismatches);
    }

    /** Adds one of the first five wrong cells (position, wanted and actual block) to the verify report. */
    private void noteMismatch(StringBuilder out, int x, int y, int z, String want, String actual) {
        if (out.toString().split("\"pos\"", -1).length > 5) return;
        if (out.length() > 0) out.append(',');
        out.append(String.format(Locale.ROOT, "{\"pos\":\"%d %d %d\",\"want\":\"%s\",\"actual\":\"%s\",\"column\":\"%s\"}", x, y, z,
            want, actual, columnTop(x, z)));
    }

    /** The snapshot's highest non-air blocks of a column, top first, to tell which block a shape rule stood on. */
    private String columnTop(int x, int z) {
        if (originalBoxIds == null || x < minX || x > maxX || z < minZ || z > maxZ) return "";
        int stride = maxZ - minZ + 1;
        int column = ((x - minX) * (maxY - minY + 1)) * stride + (z - minZ);
        StringBuilder top = new StringBuilder();
        int n = 0;
        for (int yy = maxY; yy >= minY && n < 4; yy--) {
            String id = originalBoxIds[column + (yy - minY) * stride];
            if (isAirId(id)) continue;
            top.append(yy).append('=').append(id).append(' ');
            n++;
        }
        return top.toString().trim();
    }

    /** How many cells of the box hold each material of {@code materials}, as a JSON object, to check a pattern's mix. */
    private String countMaterials(World world, Set<Material> materials) {
        java.util.Map<Material, Long> n = new java.util.LinkedHashMap<>();
        for (Material m : materials) n.put(m, 0L);
        for (int x = minX; x <= maxX; x++) {
            for (int y = minY; y <= maxY; y++) {
                for (int z = minZ; z <= maxZ; z++) {
                    Material m = world.getBlockAt(x, y, z).getType();
                    Long c = n.get(m);
                    if (c != null) n.put(m, c + 1);
                }
            }
        }
        StringBuilder sb = new StringBuilder("{");
        for (java.util.Map.Entry<Material, Long> e : n.entrySet()) {
            if (sb.length() > 1) sb.append(',');
            sb.append('"').append(materialId(e.getKey())).append("\":").append(e.getValue());
        }
        return sb.append('}').toString();
    }

    private long countWrongAllowed(World world, Set<Material> allowed) {
        boolean allowAir = allowed.contains(Material.AIR);
        long wrong = 0;
        int minCx = minX >> 4, maxCx = maxX >> 4;
        int minCz = minZ >> 4, maxCz = maxZ >> 4;
        int minSy = minY >> 4, maxSy = maxY >> 4;
        for (int cx = minCx; cx <= maxCx; cx++) {
            int sx0 = Math.max(minX, cx << 4) - (cx << 4);
            int sx1 = Math.min(maxX, (cx << 4) + 15) - (cx << 4);
            for (int cz = minCz; cz <= maxCz; cz++) {
                int sz0 = Math.max(minZ, cz << 4) - (cz << 4);
                int sz1 = Math.min(maxZ, (cz << 4) + 15) - (cz << 4);
                ChunkSnapshot snap = world.getChunkAt(cx, cz).getChunkSnapshot(false, false, false);
                for (int sy = minSy; sy <= maxSy; sy++) {
                    int sy0 = Math.max(minY, sy << 4), sy1 = Math.min(maxY, (sy << 4) + 15);
                    int secIdx = sy - (world.getMinHeight() >> 4);
                    if (secIdx >= 0 && snap.isSectionEmpty(secIdx)) {
                        if (!allowAir) {
                            wrong += (long) (sx1 - sx0 + 1) * (sy1 - sy0 + 1) * (sz1 - sz0 + 1);
                        }
                        continue;
                    }
                    for (int y = sy0; y <= sy1; y++) {
                        for (int z = sz0; z <= sz1; z++) {
                            for (int x = sx0; x <= sx1; x++) {
                                if (!allowed.contains(snap.getBlockType(x, y, z))) {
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

    private static boolean isAllSectionsEmpty(World world, int loX, int loY, int loZ, int hiX, int hiY, int hiZ) {
        int minSec = world.getMinHeight() >> 4;
        for (int cx = loX >> 4; cx <= hiX >> 4; cx++) {
            for (int cz = loZ >> 4; cz <= hiZ >> 4; cz++) {
                Chunk c = world.getChunkAt(cx, cz);
                ChunkSnapshot snap = c.getChunkSnapshot(false, false, false);
                for (int sy = loY >> 4; sy <= hiY >> 4; sy++) {
                    int idx = sy - minSec;
                    if (idx >= 0 && !snap.isSectionEmpty(idx)) {
                        return false;
                    }
                }
            }
        }
        return true;
    }

    private boolean isLightIdle() {
        if (!lightHookOk || lightEngine == null || hasLightWorkMethod == null) {
            return true;
        }
        try {
            Object res = hasLightWorkMethod.invoke(lightEngine);
            return !(res instanceof Boolean && (Boolean) res);
        } catch (Throwable ignored) {
            return true;
        }
    }

    private boolean isFaweQueueIdle() {
        if (!queueHookOk || faweQueueHandler == null) {
            return true;
        }
        try {
            if (isUnderutilizedMethod != null) {
                Object under = isUnderutilizedMethod.invoke(faweQueueHandler);
                if (under instanceof Boolean && !((Boolean) under)) {
                    return false;
                }
            }
            if (!isPoolIdle(getPrimaryPoolMethod) || !isPoolIdle(getSecondaryPoolMethod) || !isExecIdle(getBlockingExecMethod)) {
                return false;
            }
            return true;
        } catch (Throwable ignored) {
            return true;
        }
    }

    private boolean isPoolIdle(Method m) throws Exception {
        if (m == null) return true;
        Object obj = m.invoke(faweQueueHandler);
        if (obj instanceof ForkJoinPool) {
            ForkJoinPool p = (ForkJoinPool) obj;
            return p.getActiveThreadCount() == 0 && p.getQueuedSubmissionCount() == 0 && p.getQueuedTaskCount() == 0;
        }
        return true;
    }

    private boolean isExecIdle(Method m) throws Exception {
        if (m == null) return true;
        Object obj = m.invoke(faweQueueHandler);
        if (obj instanceof ThreadPoolExecutor) {
            ThreadPoolExecutor e = (ThreadPoolExecutor) obj;
            return e.getActiveCount() == 0 && e.getQueue().isEmpty();
        }
        if (obj instanceof ExecutorService) {
            return isExecIdleFallback((ExecutorService) obj);
        }
        return true;
    }

    private static boolean isExecIdleFallback(ExecutorService exec) {
        return !exec.isShutdown();
    }

    private boolean allSamplesMatch(World world) {
        boolean jobsRunning = !isFaweQueueIdle();
        for (int i = 0; i < samplePositions.size(); i++) {
            int[] p = samplePositions.get(i);
            // reading an unloaded chunk would load it for the engine: wait until the engine has finished instead
            if (jobsRunning && !world.isChunkLoaded(p[0] >> 4, p[2] >> 4)) return false;
            String actual = materialId(world.getBlockAt(p[0], p[1], p[2]).getType());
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

    private World primaryWorld() {
        World w = Bukkit.getWorld("bench");
        if (w != null) return w;
        return Bukkit.getWorlds().isEmpty() ? null : Bukkit.getWorlds().get(0);
    }

    private String readFaweSetting(String section, String key) {
        try {
            File cfg = new File("plugins/FastAsyncWorldEdit/config.yml");
            if (!cfg.isFile()) return "missing";
            String text = new String(Files.readAllBytes(cfg.toPath()), StandardCharsets.UTF_8);
            Pattern secPat = Pattern.compile("(?ms)^" + Pattern.quote(section) + ":\\s*\\r?\\n((?:\\s+.*\\r?\\n)*)");
            Matcher sm = secPat.matcher(text);
            if (!sm.find()) return "unset";
            Matcher km = Pattern.compile("(?m)^\\s+" + Pattern.quote(key) + ":\\s*([^\\r\\n#]+)").matcher(sm.group(1));
            return km.find() ? km.group(1).trim().replace("\"", "") : "unset";
        } catch (Throwable t) {
            return "error";
        }
    }

    private void setBoxBounds(int x1, int y1, int z1, int x2, int y2, int z2) {
        minX = Math.min(x1, x2); maxX = Math.max(x1, x2);
        minY = Math.min(y1, y2); maxY = Math.max(y1, y2);
        minZ = Math.min(z1, z2); maxZ = Math.max(z1, z2);
    }

    private static List<int[]> computeSamples(int x1, int y1, int z1, int x2, int y2, int z2) {
        List<int[]> out = new ArrayList<>(16);
        for (int x : new int[]{x1, x2}) {
            for (int y : new int[]{y1, y2}) {
                for (int z : new int[]{z1, z2}) {
                    out.add(new int[]{x, y, z});
                }
            }
        }
        out.add(new int[]{(x1 + x2) / 2, (y1 + y2) / 2, (z1 + z2) / 2});
        Random r = new Random(7);
        for (int i = 0; i < 7; i++) {
            out.add(new int[]{
                x1 + r.nextInt(x2 - x1 + 1),
                y1 + r.nextInt(y2 - y1 + 1),
                z1 + r.nextInt(z2 - z1 + 1)});
        }
        return out;
    }

    private static String materialId(Material m) {
        return "minecraft:" + m.name().toLowerCase(Locale.ROOT);
    }

    private static String normalizeId(String id) {
        String t = id.replace("\"", "").trim().toLowerCase(Locale.ROOT);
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

    private static String esc(String s) {
        return s == null ? "" : s.replace("\\", "\\\\").replace("\"", "\\\"");
    }
}
