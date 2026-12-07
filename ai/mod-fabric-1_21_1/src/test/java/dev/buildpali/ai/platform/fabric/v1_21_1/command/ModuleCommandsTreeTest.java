package dev.buildpali.ai.platform.fabric.v1_21_1.command;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.ParseResults;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.context.ParsedArgument;
import net.minecraft.server.command.ServerCommandSource;
import org.junit.jupiter.api.Test;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;
import java.util.List;

/**
 * The /bp ai module, pipeline and prompts paths as the dispatcher reads them. They had handlers but were never
 * attached; run-until hung under "run" (a bracket short), and its greedy goal sat before maxCycles, so "3 build ..."
 * was read as the goal.
 */
class ModuleCommandsTreeTest {

    private static CommandDispatcher<ServerCommandSource> dispatcher() {
        CommandDispatcher<ServerCommandSource> d = new CommandDispatcher<>();
        LiteralArgumentBuilder<ServerCommandSource> ai = LiteralArgumentBuilder.literal("ai");
        ModuleCommands.attach(ai);
        d.register(ai);
        return d;
    }

    private static ParseResults<ServerCommandSource> parse(String line) {
        ParseResults<ServerCommandSource> r = dispatcher().parse(line, null);
        assertFalse(r.getReader().canRead(), line + ": not read to the end at " + r.getReader().getCursor()
            + " (read: " + r.getContext().getNodes().stream().map(n -> n.getNode().getName()).toList() + ")");
        assertTrue(r.getExceptions().isEmpty(), line + ": " + r.getExceptions());
        assertNotNull(r.getContext().getCommand(), line + ": no command at the end");
        return r;
    }

    private static Map<String, ParsedArgument<ServerCommandSource, ?>> args(String line) {
        return parse(line).getContext().getArguments();
    }

    @Test
    void everyPathRuns() {
        for (String line : new String[]{
            "ai module", "ai module list", "ai module info building", "ai module run building a stone cottage",
            "ai pipeline", "ai pipeline list", "ai pipeline run house a small farmhouse",
            "ai pipeline define mine terrain,building,decoration",
            "ai prompts", "ai prompts list", "ai prompts reload", "ai prompts show building", "ai prompts reset building"}) {
            parse(line);
        }
    }

    @Test
    void runUntilSitsBesideRunNotUnderIt() {
        var d = dispatcher();
        assertNotNull(d.findNode(List.of("ai", "module", "rununtil")));
        assertNotNull(d.findNode(List.of("ai", "pipeline", "rununtil")));
        assertNull(d.findNode(List.of("ai", "module", "run-until")));
        assertNull(d.findNode(List.of("ai", "pipeline", "run-until")));
        assertNull(d.findNode(List.of("ai", "module", "run", "rununtil")));
        assertNull(d.findNode(List.of("ai", "pipeline", "run", "rununtil")));
    }

    @Test
    void runUntilReadsMaxCyclesWhenGiven() {
        var a = args("ai module rununtil building 3 make a hut");
        assertEquals(3, a.get("maxCycles").getResult());
        assertEquals("make a hut", a.get("goal").getResult());

        var p = args("ai pipeline rununtil house 7 a small farmhouse");
        assertEquals(7, p.get("maxCycles").getResult());
        assertEquals("a small farmhouse", p.get("goal").getResult());
    }

    @Test
    void runUntilWithoutMaxCyclesTakesTheWholeGoal() {
        var a = args("ai module rununtil building make a hut");
        assertNull(a.get("maxCycles"));
        assertEquals("make a hut", a.get("goal").getResult());

        // a number out of range is not a cycle count: the line is the goal
        var b = args("ai module rununtil building 99 bottles");
        assertNull(b.get("maxCycles"));
        assertEquals("99 bottles", b.get("goal").getResult());
    }
}
