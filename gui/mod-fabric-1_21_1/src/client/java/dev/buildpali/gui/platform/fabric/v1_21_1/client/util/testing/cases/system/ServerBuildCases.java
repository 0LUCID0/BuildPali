package dev.buildpali.gui.platform.fabric.v1_21_1.client.util.testing.cases.system;

import dev.buildpali.gui.platform.fabric.v1_21_1.client.util.testing.cases.ui.MouseCases;
import net.minecraft.scoreboard.ScoreHolder;
import net.minecraft.server.command.ServerCommandSource;
import net.minecraft.server.function.CommandFunction;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.BlockPos;

import java.util.ArrayList;
import java.util.List;

import static dev.buildpali.gui.platform.fabric.v1_21_1.client.util.testing.EditorInteractionTestHarness.*;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.util.testing.HarnessWorld.*;

/** Editor harness cases: a command block's and a function's {@code /bp} builds without a player, and its count reaches a score. */
public final class ServerBuildCases {

    private ServerBuildCases() {}

    private static final int REGION = 413;
    private static final List<String> problems = new ArrayList<>();

    public static void add(List<Case> cases) {
        cases.add(new Case("commands.without_player", REGION, () -> { }, () -> {
            MouseCases.begin();
            problems.clear();
            BlockPos r = regionMin(REGION), a = r.add(1, 1, 1), b = r.add(3, 2, 3), copy = r.add(6, 1, 6), one = r.add(9, 1, 1);
            MouseCases.step(4, () -> onServer(sv -> {
                as(sv.getCommandSource(), "scoreboard objectives add bpt dummy");
                as(sv.getCommandSource(), "scoreboard players set #bp bpt -1");
                as(sv.getCommandSource(), "scoreboard players set #bad bpt -1");
                // as a command block runs them: level 2, no entity
                var block = sv.getCommandSource().withLevel(2);
                as(block, "bp selection pos1 " + at(a));
                as(block, "bp selection pos2 " + at(b));
                as(block, "execute store result score #bp bpt run bp edit set stone");
                return null;
            }, null));
            MouseCases.stepUntil(2, 60, () -> score("#bp") == 18);
            MouseCases.step(2, () -> {
                check("the count: " + score("#bp"), score("#bp") == 18 && serverHas(b, "minecraft:stone"));
                onServer(sv -> {
                    var block = sv.getCommandSource().withLevel(2);
                    as(block, "execute store result score #bad bpt run bp edit set no_such_block");
                    // a function reads its lines once, without a player
                    var function = CommandFunction.create(Identifier.of("bpt", "build"), sv.getCommandManager().getDispatcher(), block, List.of(
                        "bp clipboard copy",
                        "bp clipboard paste at=" + at(copy).replace(' ', ','),
                        "execute positioned " + at(one) + " run bp edit set gold_block at=" + at(one).replace(' ', ',')));
                    sv.getCommandFunctionManager().execute(function, block);
                    return null;
                }, null);
            });
            MouseCases.stepUntil(2, 60, () -> serverHas(one, "minecraft:gold_block"));
            MouseCases.step(4, () -> {
                check("the function's edit", serverHas(one, "minecraft:gold_block"));
                check("a refusal is no success: " + score("#bad"), score("#bad") == 0);
                check("the function's paste", onServer(sv -> {
                    for (BlockPos p : BlockPos.iterate(copy.add(-3, -1, -3), copy.add(3, 2, 3))) {
                        if (sv.getOverworld().getBlockState(p).isOf(net.minecraft.block.Blocks.STONE) && !(p.getX() <= b.getX() && p.getZ() <= b.getZ())) return true;
                    }
                    return false;
                }, false));
                // a source that may not edit still may not
                onServer(sv -> {
                    as(sv.getCommandSource().withLevel(0), "bp edit set diamond_block at=" + at(one).replace(' ', ','));
                    return null;
                }, null);
            });
            MouseCases.step(10, () -> {
                check("level 0 edited", serverHas(one, "minecraft:gold_block"));
                onServer(sv -> {
                    as(sv.getCommandSource(), "bp history undo 1");
                    return null;
                }, null);
            });
            MouseCases.stepUntil(2, 60, () -> serverHas(one, "minecraft:air"));
            MouseCases.step(2, () -> {
                check("the console took the last edit back", serverHas(one, "minecraft:air"));
                onServer(sv -> {
                    as(sv.getCommandSource(), "fill " + at(r.add(1, 1, 1)) + " " + at(r.add(12, 5, 12)) + " air");
                    as(sv.getCommandSource(), "scoreboard objectives remove bpt");
                    return null;
                }, null);
            });
        }, () -> { }, MouseCases::run, () -> problems.isEmpty()
            ? "PASS /bp edits, copies and undoes for a command block, a function and the console, and the count reaches a score" : "FAIL " + problems, 0));
    }

    private static void as(ServerCommandSource source, String line) {
        source.getServer().getCommandManager().executeWithPrefix(source, line);
    }

    private static int score(String holder) {
        return onServer(sv -> {
            var board = sv.getScoreboard();
            var objective = board.getNullableObjective("bpt");
            var score = objective == null ? null : board.getScore(ScoreHolder.fromName(holder), objective);
            return score == null ? Integer.MIN_VALUE : score.getScore();
        }, Integer.MIN_VALUE);
    }

    private static void check(String what, boolean right) {
        if (!right) problems.add(what);
    }

    private static String at(BlockPos p) {
        return p.getX() + " " + p.getY() + " " + p.getZ();
    }
}
