package dev.buildpali.ai.platform.fabric.v1_21_1.command.support;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.StringArgumentType;
import net.minecraft.server.command.CommandManager;
import net.minecraft.server.command.CommandOutput;
import net.minecraft.server.command.ServerCommandSource;
import net.minecraft.text.Text;
import net.minecraft.util.math.Vec2f;
import net.minecraft.util.math.Vec3d;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

/** What a model's answer may run: building commands, not the server's own, however the line wraps them. */
class AiCommandPolicyTest {

    private final CommandDispatcher<ServerCommandSource> tree = new CommandDispatcher<>();
    private final ServerCommandSource operator = new ServerCommandSource(CommandOutput.DUMMY, Vec3d.ZERO, Vec2f.ZERO, null, 4,
        "op", Text.literal("op"), null, null);

    @BeforeEach
    void setUp() {
        for (String game : new String[]{"setblock", "op", "stop", "tellraw", "summon", "function"}) tree.register(CommandManager.literal(game)
            .then(CommandManager.argument("rest", StringArgumentType.greedyString()).executes(c -> 1)).executes(c -> 1));
        var execute = tree.register(CommandManager.literal("execute"));
        tree.register(CommandManager.literal("execute")
            .then(CommandManager.literal("run").redirect(tree.getRoot()))
            .then(CommandManager.literal("as").then(CommandManager.argument("who", StringArgumentType.word()).redirect(execute))));
        var bp = CommandManager.literal("bp");
        for (String c : new String[]{"edit", "custom", "ai", "run"}) bp.then(CommandManager.literal(c)
            .then(CommandManager.argument("rest", StringArgumentType.greedyString()).executes(x -> 1)));
        for (String s : new String[]{"info", "reload", "configuration", "bridge", "report"}) bp.then(CommandManager.literal("system")
            .then(CommandManager.literal(s).executes(x -> 1)));
        bp.then(CommandManager.argument("alias_name", StringArgumentType.word()).executes(x -> 1));
        tree.register(bp);
    }

    private String refused(String line) {
        return AiCommandPolicy.refused(tree, operator, line);
    }

    @Test
    void buildingCommandsRun() {
        for (String line : new String[]{"/setblock 1 2 3 stone", "bp edit set stone", "execute as a run bp edit set stone",
                "bp system info", "tellraw @s \"done\""}) assertNull(refused(line), line);
    }

    @Test
    void theServersOwnCommandsDoNot() {
        assertEquals("op", refused("/op somebody"));
        assertEquals("stop", refused("stop"));
        assertEquals("op", refused("execute as a run execute as b run op somebody"));
        assertEquals("function", refused("execute run function x"));
        for (String s : new String[]{"reload", "configuration", "bridge", "report"}) assertEquals("bp system " + s, refused("bp system " + s));
        assertEquals("bp custom", refused("execute run bp custom alias add x op me"));
        assertEquals("bp ai", refused("bp ai mcp start"));
        assertEquals("bp run", refused("bp run somebody op me"));
        assertEquals("bp alias_name", refused("bp stored"));
    }

    @Test
    void norWhatRunsACommandLater() {
        assertEquals("command_block", refused("setblock 1 2 3 command_block{Command:\"op me\",auto:1b}"));
        assertEquals("command_block", refused("summon command_block_minecart ~ ~ ~"));
        assertEquals("run_command", refused("tellraw @a {\"clickEvent\":{\"action\":\"run_command\"}}"));
        assertEquals("\\u", refused("tellraw @a {\"clickEvent\":{\"action\":\"run\\u005fcommand\"}}"));
    }
}
