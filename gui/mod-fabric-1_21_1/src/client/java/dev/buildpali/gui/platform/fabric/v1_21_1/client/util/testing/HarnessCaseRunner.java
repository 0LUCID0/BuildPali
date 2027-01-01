package dev.buildpali.gui.platform.fabric.v1_21_1.client.util.testing;

import dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.BuildPaliEditorScreen;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.util.testing.EditorInteractionTestHarness.Case;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.util.testing.EditorInteractionTestHarness.Phase;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.util.testing.EditorInteractionTestHarness.Result;
import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.client.MinecraftClient;
import net.minecraft.registry.Registries;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.util.math.BlockPos;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.TreeMap;
import java.util.concurrent.Future;

import static dev.buildpali.gui.platform.fabric.v1_21_1.client.util.testing.EditorInteractionTestHarness.*;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.util.testing.HarnessPlayer.teleportLooking;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.util.testing.HarnessPlayer.xyz;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.util.testing.HarnessWorld.onServer;

/**
 * Steps through queued editor harness cases with chunk readiness checks, snapshots, server barriers, diffs, and undo.
 * <p>Parts: 5-step case execution state machine · server work barrier · leftover clearing · region snapshot, diff, and undo
 */
final class HarnessCaseRunner {

    /** A no-op queued on the server after the case's act: done once everything queued before it has run. */
    static Future<?> serverBarrier;
    static long barrierSince;
    static final long BARRIER_TIMEOUT_MS = 60_000;

    /** Regions a case has run in during this run. */
    static final Set<Integer> USED_REGIONS = new HashSet<>();

    /** What the last clearLeftovers found (block@y offset -> count), for its log line. */
    static final Map<String, Integer> LEFTOVER_KINDS = new TreeMap<>();

    /** The editor was opened again before this case already. */
    static boolean editorReopened = false;

    /** Solid blocks already present before a case ran (terrain, not our edits). */
    static int pendingBaseline = 0;
    /** Every block state in the case's region before it ran — the exact-restore baseline. */
    static BlockState[] pendingSnapshot = null;
    static String pendingDetail = "";
    static boolean pendingApplied = false;

    private HarnessCaseRunner() {}

    static void runCases(MinecraftClient client) {
        if (caseIndex >= CASES.size()) {
            phase = runAudit ? Phase.AUDIT : Phase.REPORT;
            waitTicks = 20;
            return;
        }
        Case c = CASES.get(caseIndex);

        switch (step) {
            case 0 -> {
                // The baseline must see the real blocks: a chunk the client hasn't loaded yet reads
                // as void_air and "changes" to air once it arrives (a filtered run's first case, far
                // from the player, reported all 1728 cells as not restored).
                if (chunkWaitSince == 0) chunkWaitSince = System.currentTimeMillis();
                cameraBackToPlayer(client, c.name());
                boolean chunkWaitOver = System.currentTimeMillis() - chunkWaitSince > CHUNK_WAIT_TIMEOUT_MS;
                if (!regionLoaded(client, c.region()) && !chunkWaitOver) {
                    // a far region never loads by waiting: in a full run earlier cases happen to walk
                    // the player near it, a filtered run starting there doesn't. Go and stand by it,
                    // above and in front, clear of the box.
                    if (++chunkWaitTicks == 1) teleportLooking(regionMin(c.region()).add(REGION / 2, REGION + 2, -4), 0f, 30f);
                    waitTicks = 5;
                    return;
                }
                // "loaded" can come before the blocks do: a cell still reading void_air means the
                // region isn't really there yet (roughen's first-case run still saw 1728 of them)
                if (hasVoidAir(snapshot(client, c.region())) && !chunkWaitOver) {
                    waitTicks = 5;
                    return;
                }
                if (chunkWaitOver) {
                    LOGGER.warn("[EditorTest]   {}: region chunks still not loaded — snapshotting anyway; {}", c.name(), chunkDiagnosis(client, c.region()));
                }
                chunkWaitTicks = 0;
                chunkWaitSince = 0;
                // Cases start in the editor. One that closed it and did not open it again failed the 30 after it.
                if (client.currentScreen == null && !editorReopened) {
                    LOGGER.warn("[EditorTest]   {}: the editor was closed by {}, opened again", c.name(),
                        caseIndex > 0 ? CASES.get(caseIndex - 1).name() : "the start");
                    editorReopened = true;   // once: a case may have made it impossible to open
                    client.setScreen(new BuildPaliEditorScreen());
                    waitTicks = 20;
                    return;
                }
                editorReopened = false;
                // Terrain never reaches the grid (every first run on a lane found all regions empty), so blocks in a
                // region no case has used yet this run were left by an earlier run - an aborted case, or one whose
                // undo missed cells - and they skew this case's baseline (light.fast_matches_vanilla built on its own
                // leftovers and saw "0 changed"). Clear them first; a region used earlier this run is left alone
                // (edit.section_fill_undo takes what edit.section_fill leaves).
                if (USED_REGIONS.add(c.region())) {
                    LEFTOVER_KINDS.clear();
                    int cleared = clearLeftovers(client, c.region());
                    if (cleared > 0) {
                        LOGGER.warn("[EditorTest]   {}: cleared {} blocks an earlier run left in region {}: {}", c.name(), cleared, c.region(), LEFTOVER_KINDS);
                        waitTicks = 10;   // let the client see it before the snapshot
                        return;
                    }
                }
                LOGGER.info("[EditorTest] === case {}/{}: {} ===", caseIndex + 1, CASES.size(), c.name());
                clearCaseErrors();
                pendingBaseline = solidCount(client, c.region());
                pendingSnapshot = snapshot(client, c.region());
                if (pendingBaseline > 0) {
                    LOGGER.info("[EditorTest]   baseline: {} pre-existing solid blocks (terrain)", pendingBaseline);
                }
                safe(c.prep(), c.name() + ".prep");
                step = 1;
                waitTicks = 20;
            }
            case 1 -> {
                safe(c.act(), c.name() + ".act");
                if (c.act2() == null) startBarrier(client);
                step = 2;
                waitTicks = c.act2() != null ? 20 : 35;
            }
            case 2 -> {
                // 비동기 워크큐를 기다려야 하는 2단계 동작 (예: copy 완료 후 save)
                if (c.act2() != null) {
                    if (c.act2Ready() != null && !safeReady(c)) {
                        if (++gateTicks < act2GateTimeout) {
                            waitTicks = 1;
                            return;
                        }
                        LOGGER.warn("[EditorTest]   {}: act2 gate not ready after {} ticks — running anyway",
                                c.name(), act2GateTimeout);
                    }
                    gateTicks = 0;
                    act2GateTimeout = ACT2_GATE_TIMEOUT;
                    safe(c.act2(), c.name() + ".act2");
                    startBarrier(client);
                    step = 3;
                    waitTicks = 35;
                    return;
                }
                step = 3;
            }
            case 3 -> {
                // the commands the case sent have run on the server (a stalled server ran them after the fixed delay:
                // shape.dir_and_scale was checked before either shape was made)
                if (serverBarrier != null && !serverBarrier.isDone()
                        && System.currentTimeMillis() - barrierSince < BARRIER_TIMEOUT_MS) {
                    waitTicks = 1;
                    return;
                }
                serverBarrier = null;
                String detail;
                boolean applied;
                try {
                    detail = c.verify().get();
                } catch (Throwable t) {
                    detail = "ERROR " + t;
                }
                List<String> errors = snapshotCaseErrors();
                if (!errors.isEmpty()) {
                    detail = "FAIL threw " + errors + "; " + detail;
                }
                applied = detail.startsWith("PASS") || detail.startsWith("SOFT");
                LOGGER.info("[EditorTest]   apply  : {}", detail);
                // undo
                MinecraftServer server = client.getServer();
                if (server != null && c.undoTimes() > 0) {
                    server.execute(() -> runUndo(server, client, c.undoTimes()));
                }
                pendingDetail = detail;
                pendingApplied = applied;
                step = 4;
                waitTicks = 35;
            }
            case 4 -> {
                int solid = solidCount(client, c.region());
                // Restored means every cell is back to the exact state it had before —
                // not "same number of solid blocks" (regions overlap terrain, and a count
                // can't see stone left where dirt was, or a stair put back facing north).
                List<String> diffs = diffCells(client, c.region(), pendingSnapshot);
                // Poll rather than trust the fixed delay: the first undo of a run is cold
                // (class loading, JIT) and once took 1.98 s, landing after the check.
                if (!diffs.isEmpty() && ++restoreWaitTicks < RESTORE_TIMEOUT_TICKS) {
                    waitTicks = 2;
                    return;
                }
                restoreWaitTicks = 0;
                boolean restored = diffs.isEmpty();
                LOGGER.info("[EditorTest]   undo   : region solid={} (baseline {}), {} cells differ -> {}",
                        solid, pendingBaseline, diffs.size(), restored ? "restored" : "NOT restored");
                for (int k = 0; k < Math.min(3, diffs.size()); k++) {
                    LOGGER.info("[EditorTest]     diff {}", diffs.get(k));
                }
                RESULTS.add(new Result(c.name(), pendingApplied, restored, pendingDetail));
                caseIndex++;
                step = 0;
                waitTicks = 10;
            }
        }
    }

    static void startBarrier(MinecraftClient client) {
        MinecraftServer server = client.getServer();
        serverBarrier = server == null ? null : server.submit(() -> { });
        barrierSince = System.currentTimeMillis();
    }

    /** Sets every non-air cell of a region to air on the server (no drops, no neighbour updates); how many there were. */
    static int clearLeftovers(MinecraftClient client, int idx) {
        BlockPos min = regionMin(idx);
        return onServer(sv -> {
            var w = sv.getOverworld();
            int n = 0;
            BlockPos.Mutable p = new BlockPos.Mutable();
            for (int x = 0; x < REGION; x++)
                for (int y = 0; y < REGION; y++)
                    for (int z = 0; z < REGION; z++) {
                        p.set(min.getX() + x, min.getY() + y, min.getZ() + z);
                        if (!w.getBlockState(p).isAir()) {
                            LEFTOVER_KINDS.merge(Registries.BLOCK.getId(w.getBlockState(p).getBlock()).getPath() + "@y" + y, 1, Integer::sum);
                            w.setBlockState(p, Blocks.AIR.getDefaultState(),
                                Block.NOTIFY_LISTENERS | Block.FORCE_STATE | Block.SKIP_DROPS);
                            n++;
                        }
                    }
            return n;
        }, 0);
    }

    static boolean hasVoidAir(BlockState[] cells) {
        for (BlockState s : cells) {
            if (s == null || s.isOf(Blocks.VOID_AIR)) return true;
        }
        return false;
    }

    static BlockState[] snapshot(MinecraftClient client, int idx) {
        BlockPos min = regionMin(idx);
        BlockState[] out = new BlockState[REGION * REGION * REGION];
        int i = 0;
        for (int dx = 0; dx < REGION; dx++)
            for (int dy = 0; dy < REGION; dy++)
                for (int dz = 0; dz < REGION; dz++)
                    out[i++] = client.world != null ? client.world.getBlockState(min.add(dx, dy, dz)) : null;
        return out;
    }

    /** "x,y,z before -> after" for each cell whose state differs from {@code before}. */
    static List<String> diffCells(MinecraftClient client, int idx, BlockState[] before) {
        List<String> out = new ArrayList<>();
        if (before == null) return out;
        BlockState[] now = snapshot(client, idx);
        BlockPos min = regionMin(idx);
        int i = 0;
        for (int dx = 0; dx < REGION; dx++)
            for (int dy = 0; dy < REGION; dy++)
                for (int dz = 0; dz < REGION; dz++, i++)
                    if (!Objects.equals(before[i], now[i])) {
                        out.add("+(" + dx + "," + dy + "," + dz + ") " + before[i] + " -> " + now[i]
                                + " @" + xyz(min.add(dx, dy, dz)));
                    }
        return out;
    }

    static void runUndo(MinecraftServer server, MinecraftClient client, int times) {
        try {
            ServerPlayerEntity sp = server.getPlayerManager().getPlayer(client.player.getUuid());
            var source = sp != null ? sp.getCommandSource() : server.getCommandSource();
            server.getCommandManager().executeWithPrefix(source, "/bp history undo all " + Math.max(1, times + 2));
        } catch (Throwable t) {
            LOGGER.warn("[EditorTest] undo failed: {}", t.toString());
        }
    }

    static void safe(Runnable r, String label) {
        try {
            if (r != null) r.run();
        } catch (Throwable t) {
            caseError(label, t);
        }
    }

    static boolean safeReady(Case c) {
        try {
            return c.act2Ready().getAsBoolean();
        } catch (Throwable t) {
            return false;
        }
    }
}
