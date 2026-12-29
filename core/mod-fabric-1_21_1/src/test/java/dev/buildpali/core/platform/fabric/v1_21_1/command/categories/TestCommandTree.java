package dev.buildpali.core.platform.fabric.v1_21_1.command.categories;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.builder.ArgumentBuilder;
import com.mojang.brigadier.tree.CommandNode;
import com.mojang.brigadier.tree.LiteralCommandNode;
import net.minecraft.server.command.ServerCommandSource;

/**
 * The /bp command tree the command tests parse against, built once from the registration the game uses with every
 * permission check opened, so tests see the shape of the tree, not who may run it.
 */
public final class TestCommandTree {

    private TestCommandTree() {}

    private static CommandDispatcher<ServerCommandSource> dispatcher;

    /** The dispatcher holding the open {@code bp} tree. */
    public static synchronized CommandDispatcher<ServerCommandSource> open() {
        if (dispatcher != null) return dispatcher;
        CommandDispatcher<ServerCommandSource> raw = new CommandDispatcher<>();
        ModCommandRegister.register(raw);
        CommandNode<ServerCommandSource> openBp = cloneOpen(raw.getRoot().getChild("bp"), true);
        dispatcher = new CommandDispatcher<>();
        dispatcher.getRoot().addChild(openBp);
        return dispatcher;
    }

    private static CommandNode<ServerCommandSource> cloneOpen(CommandNode<ServerCommandSource> node, boolean root) {
        @SuppressWarnings({"rawtypes", "unchecked"}) ArgumentBuilder builder = node.createBuilder();
        builder.requires(s -> true);
        CommandNode<ServerCommandSource> copy = builder.build();
        for (CommandNode<ServerCommandSource> child : node.getChildren()) {
            // under /bp itself, the alias router takes any word: with it no wrong command would be found
            if (root && !(child instanceof LiteralCommandNode)) continue;
            copy.addChild(cloneOpen(child, false));
        }
        return copy;
    }
}
