package dev.buildpali.gui.platform.fabric.v1_21_1.client.util;

import dev.buildpali.gui.integration.GuiEditorPackets;
import net.minecraft.util.math.BlockPos;

import java.util.List;

import static dev.buildpali.gui.platform.fabric.v1_21_1.client.util.EditorInteractionTestHarness.*;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.util.MouseCases.*;

/**
 * Chunks while an edit runs: the player teleported to ground never visited gets its chunk about as soon with a big
 * edit running as with none (the edit's writes took the whole tick, and the server's chunk work between ticks waited
 * for the edit to end).
 */
final class ChunkLoadCases {

    private ChunkLoadCases() {}

    static long t0;
    static final java.util.List<Long> QUIET = new java.util.ArrayList<>(), BUSY = new java.util.ArrayList<>();

    static long median(java.util.List<Long> xs) {
        if (xs.isEmpty()) return 60_000;
        var s = new java.util.ArrayList<>(xs);
        java.util.Collections.sort(s);
        return s.get(s.size() / 2);
    }

    /** Server-thread samples while the edit runs: the deepest BuildPali frame (else the top frame) of each, counted. */
    static final java.util.Map<String, Integer> SAMPLES = new java.util.concurrent.ConcurrentHashMap<>();
    static volatile boolean sampling;

    static void startSampling() {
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

    static String topSamples() {
        StringBuilder sb = new StringBuilder();
        SAMPLES.entrySet().stream().sorted((a, b) -> b.getValue() - a.getValue()).limit(12)
            .forEach(e -> sb.append(" ").append(e.getKey()).append("=").append(e.getValue()));
        return sb.toString();
    }
    static float maxMspt;
    static BlockPos target;

    /** Teleports to {@code at} (in the air, flying) and times until the client holds the chunk there. */
    static void timeChunkAt(BlockPos at, boolean busy) {
        step(1, () -> {
            target = at;
            t0 = System.currentTimeMillis();
            HarnessPlayer.teleportLooking(at, 0, 30);
        });
        stepUntil(2, 100000, () -> {
            if (busy && MC.getServer() != null) maxMspt = Math.max(maxMspt, MC.getServer().getAverageTickTime());
            boolean has = MC.world != null && !(MC.world.getChunkManager().getChunk(at.getX() >> 4, at.getZ() >> 4,
                net.minecraft.world.chunk.ChunkStatus.FULL, false) == null)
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

    static long camMs, playerMs;
    static boolean camFollowed;
    static BlockPos camAt, playerAt;

    /** Back by the case's region, its chunks loaded again (the undo check reads them). */
    static void backHome(int idx) {
        step(1, () -> HarnessPlayer.teleportLooking(regionMin(idx).add(6, 8, -8), 0, 30));
        stepUntil(2, 100000, () -> MC.player.getBlockPos().isWithinDistance(regionMin(idx), 40) && clientHas(regionMin(idx)));
        step(10, () -> { });
    }

    static boolean clientHas(BlockPos at) {
        return MC.world != null && MC.world.getChunkManager().getChunk(at.getX() >> 4, at.getZ() >> 4,
            net.minecraft.world.chunk.ChunkStatus.FULL, false) != null;
    }

    static void add(List<Case> CASES) {
        // the free camera flown 400 blocks off: the chunk under it comes; with the camera still away, the player
        // teleported 2000 blocks: the camera goes with them and the chunks there come (it stayed behind, and the
        // player's chunks, outside the client's map round the camera, never came)
        CASES.add(new Case("chunks.free_camera", 240,
            () -> { },
            () -> {
                begin();
                step(10, () -> { });
                step(2, () -> {
                    var cam = dev.buildpali.gui.platform.fabric.v1_21_1.client.camera.EditorCameraManager.class;
                    dev.buildpali.gui.platform.fabric.v1_21_1.client.camera.EditorCameraManager.enable(MC, true);
                    camAt = MC.player.getBlockPos().add(400, 30, 0);
                    dev.buildpali.gui.platform.fabric.v1_21_1.client.camera.EditorCameraManager.setView(
                        net.minecraft.util.math.Vec3d.ofCenter(camAt), 90, 30);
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
                    BlockPos cam = BlockPos.ofFloored(dev.buildpali.gui.platform.fabric.v1_21_1.client.camera.EditorCameraManager.getPos());
                    camFollowed = cam.isWithinDistance(playerAt.add(400, 30, 0), 48);
                    if ((there && camFollowed && clientHas(cam)) || took > 30_000) { playerMs = took; return true; }
                    return false;
                });
                step(2, () -> dev.buildpali.gui.platform.fabric.v1_21_1.client.camera.EditorCameraManager.disable(MC, true));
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
                for (int i = 0; i < 3; i++) {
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
                    + q + " ms (" + QUIET + ") with none; server tick up to " + String.format(java.util.Locale.ROOT, "%.0f", maxMspt)
                    + " ms; server thread:" + topSamples();
            }, 3));
    }
}
