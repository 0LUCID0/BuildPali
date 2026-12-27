package dev.buildpali.gui.platform.fabric.v1_21_1.client.util.testing;

import net.minecraft.block.Block;
import net.minecraft.block.Blocks;
import net.minecraft.client.MinecraftClient;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.util.math.BlockPos;

import java.util.ArrayList;
import java.util.List;

import static dev.buildpali.gui.platform.fabric.v1_21_1.client.util.testing.EditorInteractionTestHarness.LOGGER;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.util.testing.EditorInteractionTestHarness.REGION;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.util.testing.EditorInteractionTestHarness.anchor;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.util.testing.EditorInteractionTestHarness.phase;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.util.testing.EditorInteractionTestHarness.waitTicks;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.util.testing.HarnessPlayer.runCommand;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.util.testing.HarnessPlayer.teleportTo;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.util.testing.HarnessPlayer.xyz;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.util.testing.HarnessWorld.bpJobs;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.util.testing.HarnessWorld.onServer;

/**
 * Runs every {@code /bp} command family once in an isolated spot west of the case grid
 * and clears its blocks afterwards.
 */
public final class HarnessCommandAudit {
    private HarnessCommandAudit() {}

    static final String[] AUDIT_COMMANDS = {
        // clipboard family
        "clipboard copy", "clipboard cut", "clipboard paste", "clipboard clear", "clipboard info",
        "clipboard rotate 90", "clipboard flip x",
        // util / fluid
        "near drain 4", "near fix water 4", "near fix lava 4", "near fix liquid 4",
        "near remove above 4", "near remove below 4", "near remove block stone 4",
        "near fill stone 4 recursive", "edit biome set plains",
        // edit
        "edit regenerate", "edit light relight", "edit naturalize", "edit smooth 1", "edit update",
        "tool bind stacker 3 air", "tool unbind", "tool range 256", "tool tracemask", "world chunk info", "selection chunks",
        "system configuration placement", "system configuration placement toggle", "system configuration placement toggle", "history snapshot list", "history timezone",
        "system trace", "system trace", "system report", "selection wand off", "selection wand on", "system reload", "near extinguish 3",
        "system configuration timeout", "system configuration timeout 0", "edit update shapes", "tool bind feature minecraft:oak", "tool unbind",
        "tool target block 0", "system threads", "history distribution",
        // history / selection
        "history undo all 1", "selection expand 1 up", "selection contract 1 up",
        // families the full-tree scan surfaced after the first 22-command sample
        "near replace stone dirt 4",
        "clipboard apply hollow 1",
        "system job status", "system job list", "system info", "tool info",
        // routed to engine commands that never existed (cliphistory, queue, sys, flora)
        "history clipboard list", "history undo clipboard", "system job pause 1", "system configuration", "system configuration includeFluids",
        "system configuration limit", "help edit", "edit flora 0.05", "near flora 3 0.05",
        "tool brush catenary stone 1.3 1 -h style=chain", "tool brush surfacespline stone 1 0.5", "tool brush sweep 5", "tool brush cliff 4", "tool brush image bp_test_colour 3", "tool unbind",
        // were "requires 3DIO" stubs in dev runs; save/load are driven by schem.cli_roundtrip
        "schematic list", "schematic formats", "schematic loadall bp_no_such_folder", "schematic unload",
        "system configuration physics off",
        "system configuration performance", "system configuration performance.lighting",
        "history list", "history find 3",
        "custom brush list",
    };

    static int auditIndex = 0;
    static final List<String> AUDIT_RESULTS = new ArrayList<>();
    static int auditWait = 0;

    /** How far around the audit's spot its commands can reach (radius-4 fills, a 64-block paste, radius-5 brushes). */
    static final int AUDIT_CLEAR = 16;

    /** Where the command audit runs: in the lane, 48 blocks west of the case grid, clear of every region. */
    static BlockPos auditSpot() {
        return anchor.add(-48, 0, REGION);
    }

    /** Sets every non-air cell in a box to air on the server (no drops, no neighbour updates); how many there were. */
    public static int clearBox(BlockPos min, BlockPos max) {
        return onServer(sv -> {
            var w = sv.getOverworld();
            int n = 0;
            for (BlockPos p : BlockPos.iterate(min, max)) {
                if (!w.getBlockState(p).isAir()) {
                    w.setBlockState(p, Blocks.AIR.getDefaultState(),
                        Block.NOTIFY_LISTENERS | Block.FORCE_STATE | Block.SKIP_DROPS);
                    n++;
                }
            }
            return n;
        }, 0);
    }

    static void run(MinecraftClient client) {
        if (auditIndex == 0 && auditWait == 0) {
            LOGGER.info("[EditorTest] === command audit: {} commands ===", AUDIT_COMMANDS.length);
            BlockPos spot = auditSpot();
            teleportTo(spot.add(2, 6, 2));
            runCommand("selection pos1 " + xyz(spot.add(1, 1, 1)).replace(',', ' '));
            runCommand("selection pos2 " + xyz(spot.add(3, 3, 3)).replace(',', ' '));
            auditWait = 1;
            waitTicks = 40;
            return;
        }
        if (auditIndex >= AUDIT_COMMANDS.length) {
            if (++auditWait < 40 || (bpJobs() > 0 && auditWait < 400)) {
                waitTicks = 1;
                return;
            }
            int cleared = clearBox(
                auditSpot().add(-AUDIT_CLEAR, -AUDIT_CLEAR, -AUDIT_CLEAR),
                auditSpot().add(AUDIT_CLEAR, AUDIT_CLEAR, AUDIT_CLEAR));
            LOGGER.info("[EditorTest] command audit done: cleared {} blocks its commands left at its spot", cleared);
            phase = EditorInteractionTestHarness.Phase.REPORT;
            return;
        }
        String cmd = AUDIT_COMMANDS[auditIndex++];
        MinecraftServer server = client.getServer();
        if (server != null) {
            server.execute(() -> {
                try {
                    ServerPlayerEntity sp = server.getPlayerManager().getPlayer(client.player.getUuid());
                    var src = sp != null ? sp.getCommandSource() : server.getCommandSource();
                    LOGGER.info("[EditorTest] [AUDIT] >>> /bp {}", cmd);
                    server.getCommandManager().executeWithPrefix(src, "/bp " + cmd);
                } catch (Throwable t) {
                    LOGGER.warn("[EditorTest] [AUDIT] {} threw {}", cmd, t.toString());
                }
            });
        }
        waitTicks = 12;
    }
}
