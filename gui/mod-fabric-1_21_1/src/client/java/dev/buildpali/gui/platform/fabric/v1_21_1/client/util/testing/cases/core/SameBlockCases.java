package dev.buildpali.gui.platform.fabric.v1_21_1.client.util.testing.cases.core;

import dev.buildpali.api.history.ChangeSet;
import dev.buildpali.core.platform.fabric.v1_21_1.command.CommandServices;
import dev.buildpali.gui.integration.GuiEditorPackets;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.util.testing.cases.ui.MouseCases;
import net.minecraft.block.Blocks;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.BlockPos;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import static dev.buildpali.gui.platform.fabric.v1_21_1.client.util.testing.EditorInteractionTestHarness.*;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.util.testing.HarnessPlayer.*;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.util.testing.cases.ui.MouseCases.*;

/**
 * Editor harness case: cells written again with the block another builder had put there stay when that one undoes, by every route an edit is written.
 */
public final class SameBlockCases {

    private SameBlockCases() {}

    private static final int SIDE = 40;   // holds whole sections, wherever it starts
    private static final List<String> problems = new ArrayList<>();
    private static final StringBuilder saw = new StringBuilder();
    private static Set<Long> covered = Set.of();
    private static int steps;

    /** The console: a builder of its own with its own history, the other one of the two. */
    private static void console(String command) {
        MC.getServer().execute(() -> MC.getServer().getCommandManager()
            .executeWithPrefix(MC.getServer().getCommandSource().withSilent(), "/bp " + command));
    }

    private static Set<Long> gold(BlockPos lo) {
        Set<Long> found = new HashSet<>();
        MC.getServer().submitAndJoin(() -> {
            ServerWorld w = MC.getServer().getOverworld();
            for (BlockPos p : BlockPos.iterate(lo, lo.add(SIDE - 1, SIDE - 1, SIDE - 1))) {
                if (w.getBlockState(p).isOf(Blocks.GOLD_BLOCK)) found.add(p.asLong());
            }
        });
        return found;
    }

    private static List<ChangeSet> mine() {
        return CommandServices.getHistoryService().undoList(MC.player.getUuidAsString(), 1000);
    }

    /** Waits until the player's edit is a history step, or 5 s. */
    private static void recorded() {
        stepUntil(4, 75, () -> mine().size() > steps);
        step(4, () -> { });
    }

    private static void consoleFills(BlockPos lo) {
        BlockPos hi = lo.add(SIDE - 1, SIDE - 1, SIDE - 1);
        step(2, () -> {
            console("selection pos1 " + xyz(lo).replace(',', ' '));
            console("selection pos2 " + xyz(hi).replace(',', ' '));
            console("edit set gold_block");
        });
        stepUntil(4, 100, () -> gold(lo).size() == SIDE * SIDE * SIDE);
        step(20, () -> { });
    }

    /** {@code edit} alone in the air shows the cells it covers; over the other's gold the same ones must stay. */
    private static void route(String name, BlockPos lo, Runnable edit) {
        step(2, () -> {
            steps = mine().size();
            edit.run();
        });
        recorded();
        step(2, () -> {
            covered = gold(lo);
            if (covered.isEmpty()) problems.add(name + " wrote nothing");
            runCommand("history undo block");
        });
        over(name, lo, edit);
    }

    private static void over(String name, BlockPos lo, Runnable edit) {
        stepUntil(4, 75, () -> gold(lo).isEmpty());
        consoleFills(lo);
        step(2, () -> {
            steps = mine().size();
            edit.run();
        });
        recorded();
        step(2, () -> {
            if (mine().size() > steps && mine().get(0).size() != 0) problems.add(name + " counts " + mine().get(0).size() + " unchanged cells as changed");
            console("history undo block");
        });
        stepUntil(4, 30, () -> gold(lo).equals(covered));
        step(2, () -> {
            Set<Long> left = gold(lo);
            saw.append(' ').append(name).append('=').append(left.size()).append('/').append(covered.size());
            if (!left.equals(covered)) problems.add(name + " kept " + left.size() + " of " + covered.size());
            runCommand("history undo block");
        });
        stepUntil(4, 30, () -> gold(lo).isEmpty());
        step(2, () -> {
            if (!gold(lo).isEmpty()) {
                problems.add(name + ": its own undo left " + gold(lo).size());
                runCommand("edit set air box=" + xyz(lo) + ".." + xyz(lo.add(SIDE - 1, SIDE - 1, SIDE - 1)));
            }
        });
    }

    private static void select(BlockPos a, BlockPos b) {
        runCommand("selection pos1 " + xyz(a).replace(',', ' '));
        runCommand("selection pos2 " + xyz(b).replace(',', ' '));
    }

    private static void command(String name, BlockPos lo, BlockPos a, BlockPos b, String line) {
        route(name, lo, () -> {
            select(a, b);
            runCommand(line);
        });
    }

    public static void add(List<Case> CASES) {
        CASES.add(new Case("history.same_block_routes", 462,
            () -> teleportTo(regionMin(462).add(6, 12, 6)),
            () -> {
                BlockPos lo = regionMin(462).add(-14, 24, -14), mid = lo.add(20, 20, 20), all = lo.add(SIDE - 1, SIDE - 1, SIDE - 1);
                begin();
                step(1, () -> {
                    problems.clear();
                    saw.setLength(0);
                });
                command("set_few", lo, mid, mid.add(2, 1, 2), "edit set gold_block");
                command("set_large", lo, lo.add(1, 1, 1), all.add(-1, -1, -1), "edit set gold_block");
                command("pattern", lo, lo.add(1, 1, 1), all.add(-1, -1, -1), "edit set gold_block,weight(2,gold_block)");
                command("masked", lo, lo.add(3, 3, 3), all.add(-3, -3, -3), "edit set gold_block mask=!bedrock");
                command("walls", lo, lo.add(2, 2, 2), all.add(-2, -2, -2), "edit walls gold_block");
                command("faces", lo, lo.add(2, 2, 2), all.add(-2, -2, -2), "edit faces gold_block");
                command("cylinder", lo, mid, mid, "generate cylinder gold_block 6 9 at=" + xyz(mid.down(4)));
                route("sphere_few", lo, () -> GuiEditorPackets.applyShape("sphere", "gold_block", 2, 1, mid));
                route("sphere_large", lo, () -> GuiEditorPackets.applyShape("sphere", "gold_block", 17, 1, mid));
                route("brush", lo, () -> {
                    GuiEditorPackets.configureBrush("sphere", "gold_block", 4, 1, "");
                    GuiEditorPackets.applyBrush(mid, "");
                });
                // something to paste: a copied block of gold, in the clipboard and in a file
                step(2, () -> {
                    steps = mine().size();
                    select(lo.add(2, 2, 2), lo.add(24, 24, 24));
                    runCommand("edit set gold_block");
                });
                recorded();
                step(10, () -> runCommand("clipboard copy"));
                step(10, () -> runCommand("schematic save harness_same_block"));
                step(2, () -> runCommand("history undo block"));
                stepUntil(4, 75, () -> gold(lo).isEmpty());
                route("paste", lo, () -> runCommand("clipboard paste -o"));
                route("schematic", lo, () -> {
                    runCommand("schematic load harness_same_block");
                    runCommand("clipboard paste corner=true at=" + xyz(lo.add(5, 5, 5)));
                });
                // a kind replaced by itself covers what is there: nothing of it stands in the air
                step(2, () -> {
                    covered = new HashSet<>();
                    for (BlockPos p : BlockPos.iterate(lo.add(1, 1, 1), all.add(-3, -3, -3))) covered.add(p.asLong());
                });
                over("replace", lo, () -> {
                    select(lo.add(1, 1, 1), all.add(-3, -3, -3));
                    runCommand("edit replace gold_block gold_block");
                });
                step(5, () -> {
                    runCommand("schematic delete harness_same_block");
                    saw.append(" end=yes");
                });
            },
            () -> { },
            MouseCases::run,
            () -> {
                String ran = MouseCases.seen.toString();
                if (ran.contains("threw")) problems.add("a step threw:" + ran);
                if (!saw.toString().contains("end=")) problems.add("the checks did not all run");
                return (problems.isEmpty() ? "PASS" : "FAIL " + problems) + " ||" + saw;
            }, 0));
    }
}
