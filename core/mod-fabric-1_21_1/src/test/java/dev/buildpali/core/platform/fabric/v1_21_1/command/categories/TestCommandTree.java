package dev.buildpali.core.platform.fabric.v1_21_1.command.categories;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.builder.ArgumentBuilder;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.tree.CommandNode;
import com.mojang.brigadier.tree.LiteralCommandNode;
import net.minecraft.server.command.CommandManager;
import net.minecraft.server.command.ServerCommandSource;

/**
 * The /bp command tree the command tests parse against, built once from the category registrations with every
 * permission check opened, so tests see the shape of the tree, not who may run it.
 */
public final class TestCommandTree {

    private TestCommandTree() {}

    private static CommandDispatcher<ServerCommandSource> dispatcher;

    /** The dispatcher holding the open {@code bp} tree. */
    public static synchronized CommandDispatcher<ServerCommandSource> open() {
        if (dispatcher != null) return dispatcher;
        CommandDispatcher<ServerCommandSource> raw = new CommandDispatcher<>();
        LiteralArgumentBuilder<ServerCommandSource> bpRoot = CommandManager.literal("bp");
        HelpCommands.register(bpRoot, raw);
        EditCommands.register(bpRoot, raw);
        UtilCommands.register(bpRoot, raw);
        GenCommands.register(bpRoot, raw);
        SelCommands.register(bpRoot, raw);
        HistoryCommands.register(bpRoot, raw);
        ClipCommands.register(bpRoot, raw);
        ObjectCommands.register(bpRoot, raw);
        EntityCommands.register(bpRoot);
        SchemCommands.register(bpRoot, raw);
        NavCommands.register(bpRoot, raw);
        LiteralArgumentBuilder<ServerCommandSource> custom = CommandManager.literal("custom");
        MacroCommands.register(custom, raw);
        ArgsCommands.register(custom, raw);
        FlagCommands.register(custom, raw);
        PresetCommands.register(custom, raw);
        AliasCommands.register(custom, raw);
        BrushAdvancedCommands.registerCustom(custom);
        bpRoot.then(custom);

        LiteralArgumentBuilder<ServerCommandSource> sys = CommandManager.literal("system");
        SysCommands.register(sys, raw);
        JobControlCommands.register(sys, raw);
        bpRoot.then(sys);
    
        LiteralArgumentBuilder<ServerCommandSource> tool = CommandManager.literal("tool");
        ToolCommands.register(tool, raw);
        BrushCommands.register(tool, raw);
        bpRoot.then(tool);
        LiteralCommandNode<ServerCommandSource> builtBp = bpRoot.build();
    
        dispatcher = new CommandDispatcher<>();
        CommandNode<ServerCommandSource> openBp = cloneOpen(builtBp);
        dispatcher.getRoot().addChild(openBp);
        return dispatcher;
    }

    private static CommandNode<ServerCommandSource> cloneOpen(CommandNode<ServerCommandSource> node) {
        @SuppressWarnings({"rawtypes", "unchecked"}) ArgumentBuilder builder = node.createBuilder();
        builder.requires(s -> true);
        CommandNode<ServerCommandSource> copy = builder.build();
        for (CommandNode<ServerCommandSource> child : node.getChildren()) {
            copy.addChild(cloneOpen(child));
        }
        return copy;
    }
}
