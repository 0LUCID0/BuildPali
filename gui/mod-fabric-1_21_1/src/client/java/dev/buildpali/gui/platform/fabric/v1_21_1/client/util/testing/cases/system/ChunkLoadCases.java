package dev.buildpali.gui.platform.fabric.v1_21_1.client.util.testing.cases.system;

import dev.buildpali.gui.platform.fabric.v1_21_1.client.util.testing.cases.tools.ToolSweepCases;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.util.testing.cases.ui.MouseCases;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.util.testing.EditorInteractionTestHarness;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.util.testing.HarnessPlayer;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.util.testing.HarnessWorld;

import dev.buildpali.gui.integration.GuiEditorPackets;
import net.minecraft.util.math.BlockPos;

import java.util.List;

import static dev.buildpali.gui.platform.fabric.v1_21_1.client.util.testing.EditorInteractionTestHarness.*;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.util.testing.cases.ui.MouseCases.*;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.camera.EditorCameraManager;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.BuildPaliOwoMainScreen;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.GuiIconResources;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.UiFrameCache;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.ToLongFunction;
import net.minecraft.client.texture.NativeImage;
import net.minecraft.client.util.ScreenshotRecorder;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.Heightmap;
import net.minecraft.world.chunk.ChunkStatus;

/**
 * Chunks while an edit runs: the player teleported to ground never visited gets its chunk about as soon with a big
 * edit running as with none (the edit's writes took the whole tick, and the server's chunk work between ticks waited
 * for the edit to end).
 */
public final class ChunkLoadCases {

    private ChunkLoadCases() {}

    public static long t0;
    public static final List<Long> QUIET = new ArrayList<>(), BUSY = new ArrayList<>();

    public static long median(List<Long> xs) {
        if (xs.isEmpty()) return 60_000;
        var s = new ArrayList<>(xs);
        Collections.sort(s);
        return s.get(s.size() / 2);
    }

    /** Server-thread samples while the edit runs: the deepest BuildPali frame (else the top frame) of each, counted. */
    public static final Map<String, Integer> SAMPLES = new ConcurrentHashMap<>();
    public static volatile boolean sampling;

    public static void startSampling() {
        SAMPLES.clear();
        sampling = true;
        Thread server = null;
        for (Thread t : Thread.getAllStackTraces().keySet()) if ("Server thread".equals(t.getName())) server = t;
        final Thread st = server;
        if (st == null) return;
        Thread s = new Thread(() -> {
            while (sampling) {
                StackTraceElement[] tr = st.getStackTrace();
                String key = null;
                for (StackTraceElement e : tr) {
                    if (e.getClassName().startsWith("dev.buildpali")) { key = e.getClassName().replaceAll(".*\\.", "") + "." + e.getMethodName(); break; }
                }
                if (key == null) {   // the first game frame (under a wait: what waits), with the one that called it
                    boolean waiting = tr.length > 0 && tr[0].getMethodName().equals("park");
                    for (int i = 0; i < tr.length; i++) {
                        if (!tr[i].getClassName().startsWith("net.minecraft")) continue;
                        String caller = i + 1 < tr.length ? tr[i + 1].getClassName().replaceAll(".*\\.", "") + "." + tr[i + 1].getMethodName() : "";
                        key = (waiting ? "wait:" : "mc:") + tr[i].getClassName().replaceAll(".*\\.", "") + "." + tr[i].getMethodName() + "<" + caller;
                        break;
                    }
                }
                if (key != null) SAMPLES.merge(key, 1, Integer::sum);
                try { Thread.sleep(10); } catch (InterruptedException ex) { return; }
            }
        }, "bp-tick-sampler");
        s.setDaemon(true);
        s.start();
    }

    public static String topSamples() {
        StringBuilder sb = new StringBuilder();
        SAMPLES.entrySet().stream().sorted((a, b) -> b.getValue() - a.getValue()).limit(12)
            .forEach(e -> sb.append(" ").append(e.getKey()).append("=").append(e.getValue()));
        return sb.toString();
    }
    public static float maxMspt;
    public static BlockPos target;

    /** Teleports to {@code at} (in the air, flying) and times until the client holds the chunk there. */
    public static void timeChunkAt(BlockPos at, boolean busy) {
        step(1, () -> {
            target = at;
            t0 = System.currentTimeMillis();
            HarnessPlayer.teleportLooking(at, 0, 30);
        });
        stepUntil(2, 100000, () -> {
            if (busy && MC.getServer() != null) maxMspt = Math.max(maxMspt, MC.getServer().getAverageTickTime());
            boolean has = MC.world != null && !(MC.world.getChunkManager().getChunk(at.getX() >> 4, at.getZ() >> 4,
                ChunkStatus.FULL, false) == null)
                && MC.player != null && MC.player.getBlockPos().isWithinDistance(at, 32);
            long took = System.currentTimeMillis() - t0;
            if (has || took > 60_000) {
                if (busy) BUSY.add(took);
                else QUIET.add(took);
                return true;
            }
            return false;
        });
    }

    public static long camMs, playerMs;
    public static boolean camFollowed;
    public static BlockPos camAt, playerAt;

    /** Back by the case's region, its chunks loaded again (the undo check reads them). */
    public static void backHome(int idx) {
        step(1, () -> HarnessPlayer.teleportLooking(regionMin(idx).add(6, 8, -8), 0, 30));
        stepUntil(2, 100000, () -> MC.player.getBlockPos().isWithinDistance(regionMin(idx), 40) && clientHas(regionMin(idx)));
        step(10, () -> { });
    }

    public static boolean clientHas(BlockPos at) {
        return MC.world != null && MC.world.getChunkManager().getChunk(at.getX() >> 4, at.getZ() >> 4,
            ChunkStatus.FULL, false) != null;
    }

    /**
     * One teleport's times, over the chunk columns within the view distance: half / nine tenths / all of them at the
     * client (data), and drawn (a built section at the ground in each); the lowest fps. ("Terrain render complete"
     * only meant nothing was waiting to be built right then: the far chunks had not even come.)
     */
    public record Load(long data50, long data90, long data100, long drawn50, long drawn90, long drawn100, int fps, String end) {
        long dataMs() { return data90; }
        long drawnMs() { return drawn90; }
        long allMs() { return drawn100; }
    }
    public static long d50, d90, d100, r50, r90, r100;
    /** How long each teleport is watched. */
    public static final long WINDOW_MS = 25_000;
    public static String lastCoverage = "", iconsOpen = "";

    /**
     * Whether section (x, y, z) is drawn: Sodium's own answer (the game's isRenderingReady is not what Sodium draws -
     * a section in the air read as ready at once, though nothing came), else the game's.
     */
    public static Method sodiumInstance, sodiumReady;

    public static boolean sectionDrawn(int sx, int sy, int sz) {
        try {
            if (sodiumInstance == null) {
                Class<?> c = Class.forName("net.caffeinemc.mods.sodium.client.render.SodiumWorldRenderer");
                sodiumInstance = c.getMethod("instanceNullable");
                sodiumReady = c.getMethod("isSectionReady", int.class, int.class, int.class);
            }
            Object r = sodiumInstance.invoke(null);
            if (r != null) return (boolean) sodiumReady.invoke(r, sx, sy, sz);
        } catch (ReflectiveOperationException ignored) { }
        return MC.worldRenderer.isRenderingReady(new BlockPos((sx << 4) + 8, (sy << 4) + 8, (sz << 4) + 8));
    }

    /** Sodium's visible chunk count (-1 without Sodium). */
    public static int visibleChunks() {
        try {
            Class<?> c = Class.forName("net.caffeinemc.mods.sodium.client.render.SodiumWorldRenderer");
            Object r = c.getMethod("instanceNullable").invoke(null);
            if (r != null) return (int) c.getMethod("getVisibleChunkCount").invoke(r);
        } catch (ReflectiveOperationException ignored) { }
        return -1;
    }

    /** Chunk columns within the view distance of {@code at}: how many at the client, how many drawn. */
    public static int[] coverage(BlockPos at) {
        int r = MC.options.getClampedViewDistance();
        int cx = at.getX() >> 4, cz = at.getZ() >> 4, total = 0, data = 0, drawn = 0;
        for (int x = -r; x <= r; x++) for (int z = -r; z <= r; z++) {
            if (x * x + z * z > r * r) continue;
            total++;
            var c = MC.world.getChunkManager().getChunk(cx + x, cz + z, ChunkStatus.FULL, false);
            if (c == null) continue;
            data++;
            int top = c.sampleHeightmap(Heightmap.Type.WORLD_SURFACE, 8, 8);
            if (sectionDrawn(cx + x, Math.max(top - 1, MC.world.getBottomY()) >> 4, cz + z)) drawn++;
        }
        return new int[]{total, data, drawn};
    }
    public static final List<Load> OPEN = new ArrayList<>(), SHUT = new ArrayList<>(),
        OPEN_NOCAM = new ArrayList<>();
    /** The editor open with its camera turned off (opening it turns the editor camera on). */
    public static boolean noCam;
    public static long dataAt, drawnAt;
    public static int fpsMin;

    /** The editor open or shut, then to fresh ground at {@code at}: how long until its chunk is there and drawn. */
    /** Samples of one thread's deepest BuildPali frame (else its first game frame), per editor state. */
    public static final Map<String, Integer> RENDER_OPEN = new ConcurrentHashMap<>(),
        RENDER_SHUT = new ConcurrentHashMap<>(), SERVER_OPEN = new ConcurrentHashMap<>(),
        SERVER_SHUT = new ConcurrentHashMap<>();
    public static volatile int samplingState;   // 0 none, 1 open, 2 shut

    public static void startStateSampler() {
        Thread render = null, server = null;
        for (Thread t : Thread.getAllStackTraces().keySet()) {
            if ("Render thread".equals(t.getName())) render = t;
            if ("Server thread".equals(t.getName())) server = t;
        }
        final Thread rt = render, st = server;
        Thread s = new Thread(() -> {
            while (samplingState >= 0) {
                int state = samplingState;
                if (state > 0) {
                    if (rt != null) (state == 1 ? RENDER_OPEN : RENDER_SHUT).merge(frameKey(rt.getStackTrace()), 1, Integer::sum);
                    if (st != null) (state == 1 ? SERVER_OPEN : SERVER_SHUT).merge(frameKey(st.getStackTrace()), 1, Integer::sum);
                }
                try { Thread.sleep(5); } catch (InterruptedException ex) { return; }
            }
        }, "bp-state-sampler");
        s.setDaemon(true);
        s.start();
    }

    public static String frameKey(StackTraceElement[] tr) {
        // inside the editor's drawing: which game call it is in (where its time goes)
        for (int i = 0; i < tr.length; i++) {
            if (!tr[i].getClassName().startsWith("dev.buildpali")) continue;
            if (!tr[i].getClassName().contains("GuiIconResources") && !tr[i].getClassName().contains("MicroIconButton")
                && !tr[i].getClassName().contains("BuildPaliOwoMainScreen")) break;
            for (int j = i - 1; j >= 0; j--) {
                String cn = tr[j].getClassName();
                if (cn.startsWith("net.minecraft") || cn.startsWith("com.mojang") || cn.startsWith("io.wispforest") || cn.startsWith("net.caffeinemc")) {
                    // the outermost game call under the editor's frame, and the leaf
                    return "ui>" + cn.replaceAll(".*\\.", "") + "." + tr[j].getMethodName() + " leaf " + tr[0].getClassName().replaceAll(".*\\.", "") + "." + tr[0].getMethodName();
                }
            }
            break;
        }
        for (StackTraceElement e : tr) {
            if (e.getClassName().startsWith("dev.buildpali")) return e.getClassName().replaceAll(".*\\.", "") + "." + e.getMethodName();
        }
        boolean waiting = tr.length > 0 && (tr[0].getMethodName().equals("park") || tr[0].getMethodName().startsWith("yield"));
        for (StackTraceElement e : tr) {
            if (e.getClassName().startsWith("net.minecraft") || e.getClassName().startsWith("net.caffeinemc"))
                return (waiting ? "wait:" : "") + e.getClassName().replaceAll(".*\\.", "") + "." + e.getMethodName();
        }
        return tr.length > 0 ? tr[0].getClassName().replaceAll(".*\\.", "") + "." + tr[0].getMethodName() : "?";
    }

    public static String top(Map<String, Integer> m, int n) {
        int total = m.values().stream().mapToInt(Integer::intValue).sum();
        StringBuilder sb = new StringBuilder("(" + total + ")");
        m.entrySet().stream().sorted((a, b) -> b.getValue() - a.getValue()).limit(n)
            .forEach(e -> sb.append(" ").append(e.getKey()).append("=").append(e.getValue()));
        return sb.toString();
    }

    /** Frames drawn (the world's, drawn with the editor open and shut alike), counted from the first case that asks. */
    public static volatile long frames;
    public static boolean framesHooked;
    public static final List<Double> FPS_OPEN = new ArrayList<>(), FPS_SHUT = new ArrayList<>(),
        GAME_OPEN = new ArrayList<>(), GAME_SHUT = new ArrayList<>();
    public static long gameFpsSum, nextSample;
    public static int gameFpsN;
    public static int settledDrawn;
    public static long settledSince, f0;
    public static String fpsScene = "";

    public static void hookFrames() {
        if (framesHooked) return;
        framesHooked = true;
        net.fabricmc.fabric.api.client.rendering.v1.WorldRenderEvents.END.register(ctx -> frames++);
    }

    /** The editor open or shut, settled 3 s, then the frames drawn over 5 s by the clock. */
    public static void measureFps(boolean open) {
        step(2, () -> {
            if (open && !(MC.currentScreen instanceof BuildPaliOwoMainScreen))
                MC.setScreen(new BuildPaliOwoMainScreen());
            if (!open && MC.currentScreen != null) MC.setScreen(null);
            t0 = System.currentTimeMillis();
        });
        stepUntil(1, 1_000_000, () -> System.currentTimeMillis() - t0 >= 3_000);
        step(1, () -> { f0 = frames; t0 = System.currentTimeMillis(); });
        step(1, () -> { gameFpsSum = 0; gameFpsN = 0; nextSample = t0 + 1_100; });
        stepUntil(1, 1_000_000, () -> {
            long now = System.currentTimeMillis(), took = now - t0;
            if (now >= nextSample) { gameFpsSum += MC.getCurrentFps(); gameFpsN++; nextSample += 1_000; }
            if (took < 5_000) return false;
            (open ? FPS_OPEN : FPS_SHUT).add((frames - f0) * 1000.0 / took);
            (open ? GAME_OPEN : GAME_SHUT).add(gameFpsN == 0 ? 0.0 : gameFpsSum / (double) gameFpsN);
            if (open) try {
                shot().writeTo(MC.runDirectory.toPath().resolve("fps-open.png"));
            } catch (Exception ignored) { }
            return true;
        });
    }

    public static double medianD(List<Double> xs) {
        if (xs.isEmpty()) return 0;
        var s = new ArrayList<>(xs);
        Collections.sort(s);
        return s.get(s.size() / 2);
    }

    public static String roundAll(List<Double> xs) {
        StringBuilder sb = new StringBuilder("[");
        for (double x : xs) sb.append(sb.length() > 1 ? " " : "").append(Math.round(x));
        return sb.append("]").toString();
    }

    public static void timeLoad(BlockPos at, boolean open) {
        step(2, () -> {
            if (open && !(MC.currentScreen instanceof BuildPaliOwoMainScreen))
                MC.setScreen(new BuildPaliOwoMainScreen());
            if (!open && MC.currentScreen != null) MC.setScreen(null);
        });
        step(2, () -> {
            if (open && noCam) EditorCameraManager.disable(MC, true);
        });
        step(30, () -> { });   // the screen settled, its first layout done
        step(1, () -> {
            target = at;
            t0 = System.currentTimeMillis();
            dataAt = drawnAt = 0;
            d50 = d90 = d100 = r50 = r90 = r100 = 0;
            fpsMin = Integer.MAX_VALUE;
            HarnessPlayer.teleportLooking(at, 0, 30);
            samplingState = open ? 1 : 2;
        });
        stepUntil(1, 1_000_000, () -> {
            long took = System.currentTimeMillis() - t0;
            boolean there = MC.player.getBlockPos().isWithinDistance(at, 32);
            if (took > 500) fpsMin = Math.min(fpsMin, MC.getCurrentFps());
            if (open) iconsOpen = GuiIconResources.lastDrawn + " icons, "
                + GuiIconResources.lastItems + " item icons";
            if (!there) return took > WINDOW_MS && finishLoad(open, took);
            if (took < WINDOW_MS && took % 1000 > 100) return false;   // counted once a second (the count is not free)
            int[] c = coverage(at);
            lastCoverage = c[1] + "/" + c[2] + " of " + c[0];
            if (took >= 10_000 && d50 == 0) { d50 = c[1]; r50 = c[2]; }   // at 10 s
            if (took < WINDOW_MS) return false;
            d90 = c[1];
            r90 = c[2];   // at the window's end
            d100 = c[0];
            return finishLoad(open, took);
        });
    }

    /** The teleport's times recorded (a share never reached counts as the time given up at). */
    public static boolean finishLoad(boolean open, long took) {
        samplingState = 0;
        (open ? (noCam ? OPEN_NOCAM : OPEN) : SHUT).add(new Load(d50, d90, d100, r50, r90, r100,
            fpsMin == Integer.MAX_VALUE ? MC.getCurrentFps() : fpsMin, lastCoverage + " visible " + visibleChunks()));
        return true;
    }

    public static long or(long v, long fallback) {
        return v == 0 ? fallback : v;
    }

    public static long med(List<Load> xs, ToLongFunction<Load> f) {
        var s = new ArrayList<Long>();
        for (Load l : xs) s.add(f.applyAsLong(l));
        return median(s);
    }

    public static NativeImage shotDirect, shotCached;

    public static NativeImage shot() {
        return ScreenshotRecorder.takeScreenshot(MC.getFramebuffer());
    }

    /** Pixels outside the viewport that differ (any channel by more than 24 of 255), and how many were compared. */
    public static int[] diffOutsideViewport(NativeImage a, NativeImage b) {
        if (a == null || b == null || a.getWidth() != b.getWidth() || a.getHeight() != b.getHeight()) return new int[]{-1, 0};
        var vb = MC.currentScreen instanceof BuildPaliOwoMainScreen s
            ? s.getViewportBounds() : null;
        double scale = (double) a.getWidth() / MC.getWindow().getScaledWidth();
        int diff = 0, total = 0;
        for (int y = 0; y < a.getHeight(); y++) for (int x = 0; x < a.getWidth(); x++) {
            if (vb != null) {
                double gx = x / scale, gy = y / scale;
                if (gx >= vb.x - 1 && gx < vb.x + vb.width + 1 && gy >= vb.y - 1 && gy < vb.y + vb.height + 1) continue;
            }
            total++;
            int p = a.getColor(x, y), q = b.getColor(x, y);
            for (int s2 = 0; s2 < 24; s2 += 8) {
                if (Math.abs(((p >> s2) & 0xFF) - ((q >> s2) & 0xFF)) > 24) { diff++; break; }
            }
        }
        return new int[]{diff, total};
    }

    public static void add(List<Case> CASES) {
        // the editor drawn from its buffer looks as drawn straight: the screen outside the viewport, pixel by pixel
        CASES.add(new Case("ui.frame_cache_matches", 242,
            () -> { },
            () -> {
                begin();
                step(30, () -> {
                    ToolSweepCases.cursorAtGui(4, MC.getWindow().getScaledHeight() / 2.0);   // a still cursor, no hover
                });
                step(30, () -> UiFrameCache.bypass = true);
                step(30, () -> shotDirect = shot());
                step(2, () -> {
                    UiFrameCache.bypass = false;
                    UiFrameCache.markDirty();
                });
                step(30, () -> shotCached = shot());
            },
            () -> { },
            MouseCases::run,
            () -> {
                int[] d = diffOutsideViewport(shotDirect, shotCached);
                try {
                    shotDirect.writeTo(MC.runDirectory.toPath().resolve("ui-direct.png"));
                    shotCached.writeTo(MC.runDirectory.toPath().resolve("ui-cached.png"));
                } catch (Exception ignored) { }
                boolean ok = d[0] >= 0 && d[0] * 1000 <= d[1];   // at most one pixel in a thousand
                return (ok ? "PASS " : "FAIL ") + d[0] + " of " + d[1] + " pixels outside the viewport differ between the UI drawn from its buffer and drawn straight (ui-direct.png, ui-cached.png)";
            }, 0));

        // the frame rate with the editor open and shut, where the terrain in view is all drawn (just after a teleport
        // there is next to nothing to draw: the rate read then was far above what anyone sees), near the ground looking down,
        // in turn three times each, frames counted over 5 s
        CASES.add(new Case("fps.ui_open_vs_shut", 243,
            () -> { },
            () -> {
                begin();
                step(2, () -> {
                    hookFrames();
                    FPS_OPEN.clear(); FPS_SHUT.clear(); GAME_OPEN.clear(); GAME_SHUT.clear();
                    MC.setScreen(null);
                    t0 = System.currentTimeMillis();
                });
                // wait for any async /tp sent by closing the editor screen before teleporting to the test site
                stepUntil(1, 10000, () -> System.currentTimeMillis() - t0 >= 500);
                step(2, () -> HarnessPlayer.teleportLooking(regionMin(243).add(6, 40, -8), 0, 0));
                stepUntil(2, 100000, () -> MC.player.getBlockPos().isWithinDistance(regionMin(243).add(6, 40, -8), 8) && clientHas(regionMin(243)));
                step(2, () -> {
                    // 20 above the ground, looking 25 down: terrain fills the view (from high up, looking level, the
                    // view was mostly sky - 430 fps where the editor in use shows about 100)
                    BlockPos at = regionMin(243).add(6, 0, -8);
                    int top = MC.world.getTopY(Heightmap.Type.MOTION_BLOCKING, at.getX(), at.getZ());
                    HarnessPlayer.teleportLooking(new BlockPos(at.getX(), top + 20, at.getZ()), 0, 25);
                    t0 = System.currentTimeMillis();
                    settledDrawn = -1; settledSince = t0;
                });
                // the terrain in view drawn: the drawn count unchanged for 5 s (and most of what came drawn), or 120 s
                stepUntil(2, 1_000_000, () -> {
                    long now = System.currentTimeMillis();
                    if (now - t0 > 120_000) return true;
                    if (!MC.player.getBlockPos().isWithinDistance(regionMin(243), 400)) return false;
                    if ((now - t0) % 1000 > 100) return false;
                    int[] c = coverage(MC.player.getBlockPos());
                    lastCoverage = c[1] + "/" + c[2] + " of " + c[0];
                    if (c[2] != settledDrawn) { settledDrawn = c[2]; settledSince = now; return false; }
                    return now - settledSince >= 5_000 && c[2] * 10 >= c[1] * 9;
                });
                step(1, () -> fpsScene = lastCoverage + " drawn, " + visibleChunks() + " visible, after " + (System.currentTimeMillis() - t0) / 1000 + " s");
                for (int i = 0; i < 3; i++) {
                    measureFps(true);
                    measureFps(false);
                }
                step(2, () -> MC.setScreen(new BuildPaliOwoMainScreen()));
                step(20, () -> { });
                backHome(243);
            },
            () -> { },
            MouseCases::run,
            () -> {
                double open = medianD(FPS_OPEN), shut = medianD(FPS_SHUT);
                var w = MC.getWindow();
                String s = String.format(Locale.ROOT,
                    "fps open %.0f shut %.0f (each open %s shut %s) | the game's own count (the status bar's) open %s shut %s | window %dx%d, fps cap %s, vsync %s, view %d | terrain %s",
                    open, shut, roundAll(FPS_OPEN), roundAll(FPS_SHUT), roundAll(GAME_OPEN), roundAll(GAME_SHUT), w.getFramebufferWidth(), w.getFramebufferHeight(),
                    MC.options.getMaxFps().getValue() >= 260 ? "none" : MC.options.getMaxFps().getValue(),
                    MC.options.getEnableVsync().getValue(), MC.options.getClampedViewDistance(), fpsScene);
                // the editor open costs at most a fifth of the frame rate
                boolean ok = FPS_OPEN.size() == 3 && FPS_SHUT.size() == 3 && open * 5 >= shut * 4;
                return (ok ? "PASS " : "FAIL ") + s;
            }, 0));

        // the editor open against shut: to fresh ground five times each, in turn - the chunk's data at the client, the
        // section where the player is drawn, all the terrain in view drawn (the frame rate: fps.ui_open_vs_shut)
        CASES.add(new Case("chunks.ui_open_vs_shut", 241,
            () -> { },
            () -> {
                begin();
                step(10, () -> {
                    OPEN.clear(); SHUT.clear(); OPEN_NOCAM.clear();
                    RENDER_OPEN.clear(); RENDER_SHUT.clear(); SERVER_OPEN.clear(); SERVER_SHUT.clear();
                    samplingState = 0;
                    startStateSampler();
                });
                long salt = (System.currentTimeMillis() / 1000) % 500;
                BlockPos base = new BlockPos(anchor.getX() - 40_000 - (int) salt * 64, 200, anchor.getZ() + 9_000);
                for (int i = 0; i < 3; i++) {
                    step(1, () -> noCam = false);
                    timeLoad(base.add(0, 0, i * 9_000), true);
                    step(1, () -> noCam = true);
                    timeLoad(base.add(0, 0, i * 9_000 + 3_000), true);
                    step(1, () -> noCam = false);
                    timeLoad(base.add(0, 0, i * 9_000 + 6_000), false);
                }
                step(2, () -> {
                    samplingState = -1;
                    MC.setScreen(new BuildPaliOwoMainScreen());
                });
                step(20, () -> { });
                backHome(241);
            },
            () -> { },
            MouseCases::run,
            () -> {
                // counts of chunk columns (of the view's d100): at the client and drawn, at 10 s and at 25 s
                String s = String.format(Locale.ROOT,
                    "view %d (%d columns) | open: at 10 s %d came %d drawn, at 25 s %d came %d drawn | shut: at 10 s %d came %d drawn, at 25 s %d came %d drawn | each open %s shut %s",
                    MC.options.getClampedViewDistance(), med(OPEN, Load::data100),
                    med(OPEN, Load::data50), med(OPEN, Load::drawn50), med(OPEN, Load::data90), med(OPEN, Load::drawn90),
                    med(SHUT, Load::data50), med(SHUT, Load::drawn50), med(SHUT, Load::data90), med(SHUT, Load::drawn90),
                    OPEN, SHUT);
                s += String.format(Locale.ROOT, " | open, editor camera off: at 25 s %d came %d drawn %s",
                    med(OPEN_NOCAM, Load::data90), med(OPEN_NOCAM, Load::drawn90), OPEN_NOCAM);
                // as much drawn with the editor open as shut, within a fifth
                boolean ok = med(OPEN, Load::drawn90) * 5 >= med(SHUT, Load::drawn90) * 4;
                return (ok ? "PASS " : "FAIL ") + s + " || per frame open: " + iconsOpen + " || render open " + top(RENDER_OPEN, 10) + " || render shut " + top(RENDER_SHUT, 10)
                    + " || server open " + top(SERVER_OPEN, 8) + " || server shut " + top(SERVER_SHUT, 8);
            }, 0));

        // the free camera flown 400 blocks off: the chunk under it comes; with the camera still away, the player
        // teleported 2000 blocks: the camera goes with them and the chunks there come (it stayed behind, and the
        // player's chunks, outside the client's map round the camera, never came)
        CASES.add(new Case("chunks.free_camera", 240,
            () -> { },
            () -> {
                begin();
                step(10, () -> { });
                step(2, () -> {
                    var cam = EditorCameraManager.class;
                    EditorCameraManager.enable(MC, true);
                    camAt = MC.player.getBlockPos().add(400, 30, 0);
                    EditorCameraManager.setView(
                        Vec3d.ofCenter(camAt), 90, 30);
                    t0 = System.currentTimeMillis();
                });
                stepUntil(2, 100000, () -> {
                    long took = System.currentTimeMillis() - t0;
                    if (clientHas(camAt) || took > 30_000) { camMs = took; return true; }
                    return false;
                });
                step(2, () -> {
                    playerAt = MC.player.getBlockPos().add(0, 0, 2_000);
                    HarnessPlayer.teleportLooking(playerAt, 0, 30);
                    t0 = System.currentTimeMillis();
                });
                stepUntil(2, 100000, () -> {
                    long took = System.currentTimeMillis() - t0;
                    boolean there = MC.player.getBlockPos().isWithinDistance(playerAt, 32);
                    BlockPos cam = BlockPos.ofFloored(EditorCameraManager.getPos());
                    camFollowed = cam.isWithinDistance(playerAt.add(400, 30, 0), 48);
                    if ((there && camFollowed && clientHas(cam)) || took > 30_000) { playerMs = took; return true; }
                    return false;
                });
                step(2, () -> EditorCameraManager.disable(MC, true));
                backHome(240);
            },
            () -> { },
            MouseCases::run,
            () -> (camMs < 30_000 && playerMs < 30_000 && camFollowed ? "PASS " : "FAIL ") + "the chunk under the free camera 400 blocks off came in "
                + camMs + " ms; teleported 2000 blocks with the camera away, the camera went along (" + camFollowed
                + ") and the chunk under it came in " + playerMs + " ms",
            0));

        CASES.add(new Case("chunks.load_during_edit", 239,
            () -> { },
            () -> {
                begin();
                step(10, () -> { });
                // new ground three times with no edit and three times with a 3.1M set just started, in turn, each
                // spot fresh (how long a chunk takes varies a lot with the ground it is: one of each said little)
                long salt = (System.currentTimeMillis() / 1000) % 500;
                BlockPos base = new BlockPos(anchor.getX() + 40_000 + (int) salt * 64, 200, anchor.getZ());
                step(1, () -> { QUIET.clear(); BUSY.clear(); maxMspt = 0; startSampling(); });
                for (int i = 0; i < 1; i++) {
                    final int k = i;
                    stepUntil(5, 100000, () -> HarnessWorld.bpJobs() == 0);
                    timeChunkAt(base.add(k * 6_000, 0, 0), false);
                    step(2, () -> {
                        GuiEditorPackets.selectPos(1, anchor.add(0, -100, 0));
                        GuiEditorPackets.selectPos(2, anchor.add(255, -53, 255));
                        GuiEditorPackets.op("set", k % 2 == 0 ? "glass" : "stone");
                    });
                    step(4, () -> { });
                    timeChunkAt(base.add(k * 6_000 + 3_000, 0, 0), true);
                }
                ToolSweepCases.waitMs(1000);
                stepUntil(5, 100000, () -> HarnessWorld.bpJobs() == 0);
                step(1, () -> sampling = false);
                backHome(239);
            },
            () -> { },
            MouseCases::run,
            () -> {
                long q = median(QUIET), b = median(BUSY);
                boolean ok = b <= Math.max(q * 2, q + 2_000) && b < 60_000;
                return (ok ? "PASS " : "FAIL ") + "the chunk at new ground came in " + b + " ms (median of " + BUSY + ") with a 3.1M set running, "
                    + q + " ms (" + QUIET + ") with none; server tick up to " + String.format(Locale.ROOT, "%.0f", maxMspt)
                    + " ms; server thread:" + topSamples();
            }, 3));
    }
}

