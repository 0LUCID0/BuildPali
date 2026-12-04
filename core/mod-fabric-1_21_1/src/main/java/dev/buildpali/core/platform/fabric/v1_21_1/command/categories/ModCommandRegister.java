package dev.buildpali.core.platform.fabric.v1_21_1.command.categories;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.tree.CommandNode;
import net.minecraft.server.command.CommandManager;
import net.minecraft.server.command.ServerCommandSource;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Builds the whole /bp command tree by asking each category (sel, edit, clip, tool, sys, util, ...) to register under it.
 */
public final class ModCommandRegister {

    private static final Logger LOG = LoggerFactory.getLogger("buildpali-command");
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

        // World Objectification commands (/bp object scan, analyze, reverse)
        ObjectCommands.register(bp, dispatcher);

        // Creative
        GenCommands.register(bp, dispatcher);
        SchemCommands.register(bp, dispatcher);

        // Unified Tool commands (brush, tool)
        LiteralArgumentBuilder<ServerCommandSource> tool = CommandManager.literal("tool")
            .executes(ctx -> HelpCommands.showCategoryPage(ctx.getSource(), "tool"));
        ToolCommands.register(tool, dispatcher);
        BrushCommands.register(tool, dispatcher);
        bp.then(tool);
        // /bp brush ... — the documented path, and what //brush and //none map to in the
        // WorldEdit preset; /bp tool brush stays as an alias
        BrushCommands.register(bp, dispatcher);

        // Unified System commands (sys, jobs, macro, args, alias)
        LiteralArgumentBuilder<ServerCommandSource> sys = CommandManager.literal("sys")
            .executes(ctx -> HelpCommands.showCategoryPage(ctx.getSource(), "sys"));
        SysCommands.register(sys, dispatcher);
        JobControlCommands.register(sys, dispatcher);
        MacroCommands.register(sys, dispatcher);
        ArgsCommands.register(sys, dispatcher);
        AliasCommands.register(sys, dispatcher);
        PresetCommands.register(sys, dispatcher);
        bp.then(sys);

        // Non-selection utilities & Navigation
        UtilCommands.register(bp, dispatcher);
        NavCommands.register(bp, dispatcher);

        // Dynamic Fallback Router for user/global aliases: /bp <alias> [args...]
        AliasCommands.registerDynamicAliasRouter(bp);

        // Finally attach /bp to dispatcher
        dispatcher.register(bp);

        // root-level aliases (/alias): mounted in a later phase, after every mod's commands (CoreLifecycleBootstrap)

        // the bp command tree, for tab-completion issues (debug)
        if (LOG.isDebugEnabled()) try {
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
                LOG.debug("{}", sb);
            } else {
                LOG.warn("/bp node not found after registration");
            }
        } catch (Throwable t) {
            LOG.debug("Failed to dump the /bp command tree", t);
        }

        // Legacy aliases registration removed - now handled by AliasCommands
    }
}
