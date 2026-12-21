package dev.buildpali.gui.platform.fabric.v1_21_1.client.util.testing.cases.system;

import dev.buildpali.gui.platform.fabric.v1_21_1.client.util.testing.cases.ui.MouseCases;
import net.minecraft.block.Blocks;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.util.math.BlockPos;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import static dev.buildpali.gui.platform.fabric.v1_21_1.client.util.testing.EditorInteractionTestHarness.*;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.util.testing.HarnessWorld.*;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.util.testing.cases.ui.MouseCases.*;

/**
 * The AI command runner, fed commands without a model, reports a failed command as failed and waits for its edits.
 */
public final class AiRunnerCases {

    private AiRunnerCases() {}

    private static final int REGION = 368;
    private static final List<String> problems = new ArrayList<>();
    private static final StringBuilder seen = new StringBuilder();
    private static volatile String note;

    private static String xyz(BlockPos p) {
        return p.getX() + " " + p.getY() + " " + p.getZ();
    }

    /** Runs commands through the AI runner as the AI would (ai mod by reflection; gui does not depend on it). */
    private static void runAsAi(List<String> cmds) {
        MC.getServer().submitAndJoin(() -> {
            try {
                ServerPlayerEntity player = MC.getServer().getPlayerManager().getPlayer(MC.player.getUuid());
                Object rt = Class.forName("dev.buildpali.ai.platform.fabric.v1_21_1.BuildPaliAiFabricMod")
                    .getMethod("getRuntime").invoke(null);
                Object session = rt.getClass().getMethod("getSession", String.class).invoke(rt, player.getUuidAsString());
                session.getClass().getMethod("noteForNextTurn", String.class).invoke(session, (Object) null);
                Class<?> runner = Class.forName("dev.buildpali.ai.platform.fabric.v1_21_1.command.support.AiCommandRunner");
                runner.getMethod("executeCommandsSequentially", net.minecraft.server.command.ServerCommandSource.class,
                        List.class, String.class, rt.getClass(), boolean.class)
                    .invoke(null, player.getCommandSource(), cmds, player.getUuidAsString(), rt, true);
            } catch (ReflectiveOperationException e) {
                problems.add("! " + e);
            }
        });
    }

    /** The note the runner leaves for the model's next turn, or null while the run is still going. */
    private static String readNote() {
        return onServer(server -> {
            try {
                Object rt = Class.forName("dev.buildpali.ai.platform.fabric.v1_21_1.BuildPaliAiFabricMod")
                    .getMethod("getRuntime").invoke(null);
                Object session = rt.getClass().getMethod("getSession", String.class).invoke(rt, MC.player.getUuidAsString());
                return (String) session.getClass().getMethod("pendingNote").invoke(session);
            } catch (ReflectiveOperationException e) {
                return "! " + e;
            }
        }, "! query failed");
    }

    /** Back to air: the gold the run placed (its compound history is left alone). */
    private static void clearGold() {
        MC.getServer().submitAndJoin(() -> {
            var w = MC.getServer().getOverworld();
            BlockPos min = regionMin(REGION);
            for (BlockPos p : BlockPos.iterate(min, min.add(8, 8, 8))) {
                if (w.getBlockState(p).isOf(Blocks.GOLD_BLOCK)) w.setBlockState(p, Blocks.AIR.getDefaultState());
            }
        });
    }

    public static void add(List<Case> CASES) {
        CASES.add(new Case("ai.runner_reports_failures", REGION,
            () -> { },
            () -> {
                begin();
                problems.clear();
                seen.setLength(0);
                note = null;
                BlockPos a = regionMin(REGION).add(2, 1, 2), b = a.add(3, 2, 3);
                // one command that works through a job, one the dispatcher refuses, one BP refuses (no such block)
                step(2, () -> runAsAi(Arrays.asList(
                    "/bp selection pos1 " + xyz(a),
                    "/bp selection pos2 " + xyz(b),
                    "/bp edit set gold_block",
                    "setblock " + xyz(a.up(5)) + " minecraft:no_such_block_zz",
                    "/bp edit set no_such_block_zz")));
                stepUntil(10, 1200, () -> (note = readNote()) != null);
                step(2, () -> {
                    int gold = countIn(new BlockPos[]{a, b}, "minecraft:gold_block");
                    seen.append(" gold=").append(gold).append(" note=").append(note);
                    if (gold != 48) problems.add("the set did not land before the run ended: gold=" + gold);
                    if (note == null || !note.contains("3/5 succeeded")) problems.add("expected 3/5 succeeded: " + note);
                    else {
                        if (!note.contains("setblock")) problems.add("the refused setblock is not named: " + note);
                        if (!note.contains("edit set no_such_block_zz")) problems.add("the refused set is not named: " + note);
                    }
                    seen.append(" done");
                });
            },
            () -> { },
            MouseCases::run,
            () -> {
                clearGold();
                if (!net.fabricmc.loader.api.FabricLoader.getInstance().isModLoaded("buildpali-ai")) return "SOFT the AI mod is not in this run";
                String steps = MouseCases.seen.toString();
                if (steps.contains("threw")) problems.add("a step threw:" + steps);
                if (!seen.toString().contains(" done")) problems.add("the checks did not all run");
                return (problems.isEmpty() ? "PASS" : "FAIL " + problems) + " ||" + seen;
            }, 0));
    }
}
