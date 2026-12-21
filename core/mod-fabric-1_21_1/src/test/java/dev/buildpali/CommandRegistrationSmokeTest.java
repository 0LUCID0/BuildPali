package dev.buildpali;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.tree.ArgumentCommandNode;
import com.mojang.brigadier.tree.CommandNode;
import dev.buildpali.core.platform.fabric.v1_21_1.command.argument.OptionsArgument;
import dev.buildpali.core.platform.fabric.v1_21_1.command.categories.ModCommandRegister;
import net.minecraft.server.command.ServerCommandSource;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Registering the command tree needs no game: it must not throw, must add root commands, and must parse positionals. */
class CommandRegistrationSmokeTest {
    @Test
    void registersRootCommands() {
        CommandDispatcher<ServerCommandSource> dispatcher = new CommandDispatcher<>();
        ModCommandRegister.register(dispatcher);
        assertFalse(dispatcher.getRoot().getChildren().isEmpty(), "no root commands registered");
    }

    /**
     * The options slot reads the rest of the line, so it parses whatever an argument sibling would; Brigadier then
     * takes the child added first. A slot added before a positional sibling swallows it ("0.5 is not an option" for
     * {@code generate path line stone 0.5 1}): every positional sibling must come first.
     */
    @Test
    void optionsSlotComesAfterPositionalSiblings() {
        CommandDispatcher<ServerCommandSource> dispatcher = new CommandDispatcher<>();
        ModCommandRegister.register(dispatcher);
        List<String> wrong = new ArrayList<>();
        walk(dispatcher.getRoot(), "", wrong, new IdentityHashMap<>());
        assertTrue(wrong.isEmpty(), "options slot before a positional sibling at: " + wrong);
    }

    private static void walk(CommandNode<ServerCommandSource> node, String path, List<String> wrong,
                             Map<CommandNode<ServerCommandSource>, Boolean> seen) {
        if (seen.put(node, Boolean.TRUE) != null) return;
        boolean slotSeen = false;
        for (CommandNode<ServerCommandSource> child : node.getChildren()) {
            if (!(child instanceof ArgumentCommandNode<?, ?>)) continue;
            if (OptionsArgument.NAME.equals(child.getName())) slotSeen = true;
            else if (slotSeen) wrong.add((path + " <" + child.getName() + ">").trim());
        }
        for (CommandNode<ServerCommandSource> child : node.getChildren()) {
            String part = child instanceof ArgumentCommandNode<?, ?> ? "<" + child.getName() + ">" : child.getName();
            walk(child, path + " " + part, wrong, seen);
        }
    }
}
