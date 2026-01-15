package dev.buildpali.core.platform.fabric.v1_21_1.command.categories;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.tree.CommandNode;
import net.minecraft.server.command.CommandManager;
import net.minecraft.server.command.ServerCommandSource;

public final class ModCommandRegister {
    private ModCommandRegister() {}

    public static void register(CommandDispatcher<ServerCommandSource> dispatcher) {
        LiteralArgumentBuilder<ServerCommandSource> bp = CommandManager.literal("bp");

        // Help system (register first so /bp shows help)
        HelpCommands.register(bp, dispatcher);

        // Register categories under /bp
        SelCommands.register(bp, dispatcher);
        // Core edit commands (set/replace/walls/floor/ceil/outline/line/...)
        EditCommands.register(bp, dispatcher);
        ClipCommands.register(bp, dispatcher);
        HistoryCommands.register(bp, dispatcher);

        // Shape commands (sphere/cylinder/pyramid/...)
        ShapeCommands.register(bp, dispatcher);

        // Creative
        GenCommands.register(bp, dispatcher);
        BrushCommands.register(bp, dispatcher);
        ToolCommands.register(bp, dispatcher);
        SchemCommands.register(bp, dispatcher);

        // System
        UtilCommands.register(bp, dispatcher);
        MacroCommands.register(bp, dispatcher);
        ArgsCommands.register(bp, dispatcher);
        NavCommands.register(bp, dispatcher);
        SysCommands.register(bp, dispatcher);
        JobControlCommands.register(bp, dispatcher);

        // Alias commands
        AliasCommands.register(bp, dispatcher);

        // Finally attach /bp to dispatcher
        dispatcher.register(bp);

        // WorldEdit/FAWE-style compatibility aliases (//set, //sphere, ...)
        // Must run after /bp is attached so redirects can find the target nodes.
        LegacyAliasCommands.register(dispatcher);

        // Log the bp command tree for debugging tab-completion / suggestion issues
        try {
            CommandNode<ServerCommandSource> bpNode = dispatcher.getRoot().getChildren().stream()
                .filter(n -> "bp".equalsIgnoreCase(n.getName())).findFirst().orElse(null);
            if (bpNode != null) {
                StringBuilder sb = new StringBuilder();
                sb.append("Registered /bp categories and subcommands:\n");
                for (CommandNode<ServerCommandSource> cat : bpNode.getChildren()) {
                    sb.append(" - ").append(cat.getName()).append(":");
                    boolean first = true;
                    for (CommandNode<ServerCommandSource> sub : cat.getChildren()) {
                        if (!first) sb.append(",");
                        sb.append(sub.getName());
                        first = false;
                    }
                    sb.append("\n");
                }
                System.out.println(sb);
            } else {
                System.out.println("/bp node not found after registration");
            }
        } catch (Throwable t) {
            System.out.println("Failed to dump /bp command tree: " + t.getMessage());
        }

        // Legacy aliases registration removed - now handled by AliasCommands
    }
}
