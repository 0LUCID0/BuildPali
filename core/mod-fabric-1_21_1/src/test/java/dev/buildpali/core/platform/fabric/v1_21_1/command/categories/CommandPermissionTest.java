package dev.buildpali.core.platform.fabric.v1_21_1.command.categories;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.tree.CommandNode;
import net.minecraft.server.command.CommandOutput;
import net.minecraft.server.command.ServerCommandSource;
import net.minecraft.text.Text;
import net.minecraft.util.math.Vec2f;
import net.minecraft.util.math.Vec3d;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Who may run each /bp command, read off the tree the game registers: a source with no permission and no operator
 * level reaches only the commands listed here, each with the reason it is harmless. A new command without a
 * permission check fails here.
 */
class CommandPermissionTest {

    /** Commands (with everything below them) anybody may run: they only show something or change the player's own state. */
    private static final Set<String> OPEN = Set.of(
        "bp help", "bp system tips", "bp system info", "bp system threads", "bp system bridge status",
        "bp system calculate", "bp system searchitem",
        "bp system gui",             // opens the player's own screen; what it sends is checked packet by packet
        "bp system trace",           // messages about the player's own clicks
        "bp system job",             // the player's own edits
        "bp system configuration",   // shows them, and sets the player's own; one of the server's asks for buildpali.config
        "bp <alias_name>");          // runs a stored line as the player: each command in it asks again

    /** What only somebody who manages the server may do: an operator who builds (level 2) is not enough. */
    private static final Set<String> MANAGES = Set.of("bp system reload", "bp system report", "bp system bridge connect",
        "bp system bridge connect <url>", "bp system bridge disconnect");

    @Test
    void withoutPermissionOnlyHarmlessCommandsRun() {
        Set<String> open = new TreeSet<>();
        for (String path : runnable(0)) {
            if (Set.of("bp", "bp system", "bp system bridge").contains(path)) continue;   // their help page, the status; not all below
            if (OPEN.stream().noneMatch(o -> path.equals(o) || path.startsWith(o + " "))) open.add(path);
        }
        assertEquals(Set.of(), open, "commands anybody may run");
    }

    @Test
    void buildingRightsDoNotManageTheServer() {
        Set<String> four = new TreeSet<>(runnable(4));
        four.removeAll(runnable(2));
        assertEquals(new TreeSet<>(MANAGES), four);
    }

    /** The commands a source of operator level {@code level}, with no permission mod, can run. */
    private static List<String> runnable(int level) {
        CommandDispatcher<ServerCommandSource> dispatcher = new CommandDispatcher<>();
        ModCommandRegister.register(dispatcher);
        ServerCommandSource source = new ServerCommandSource(CommandOutput.DUMMY, Vec3d.ZERO, Vec2f.ZERO, null, level,
            "nobody", Text.literal("nobody"), null, null);
        List<String> out = new ArrayList<>();
        walk(dispatcher.getRoot().getChild("bp"), "", source, out);
        assertTrue(out.size() > 5, "the tree was not walked");
        return out;
    }

    private static void walk(CommandNode<ServerCommandSource> node, String before, ServerCommandSource source, List<String> out) {
        if (!node.canUse(source)) return;
        String path = before.isEmpty() ? node.getName() : before + " " + node.getUsageText();
        if (node.getCommand() != null) out.add(path);
        for (CommandNode<ServerCommandSource> child : node.getChildren()) walk(child, path, source, out);
    }
}
