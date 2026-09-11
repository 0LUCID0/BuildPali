package dev.buildpali.core.platform.fabric.v1_21_1.command.categories;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.tree.CommandNode;
import net.minecraft.server.command.CommandManager;
import net.minecraft.server.command.ServerCommandSource;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.logging.Logger;

/**
 * WorldEdit/FAWE style compatibility aliases using leading "//" commands.
 * These forward to the existing /bp implementations while keeping familiar syntax.
 */
public final class LegacyAliasCommands {
    private LegacyAliasCommands() {}

    private static final Logger LOGGER = Logger.getLogger(LegacyAliasCommands.class.getName());
    private static final java.util.regex.Pattern SPACE_PATTERN = java.util.regex.Pattern.compile(" ");

    private record AliasMapping(String aliasLiteral, String targetPrefix) {}

    private static final Map<String, AliasMapping> ALIASES = new LinkedHashMap<>();

    static {
        // Selection
        add("/wand", "bp sel wand");
        add("/pos1", "bp sel pos1");
        add("/pos2", "bp sel pos2");
        add("/hpos1", "bp sel hpos1");
        add("/hpos2", "bp sel hpos2");
        add("/chunk", "bp sel chunk");
        add("/expand", "bp sel expand");
        add("/contract", "bp sel contract");
        add("/shift", "bp sel shift");

        // Edit
        add("/set", "bp edit set");
        add("/replace", "bp edit replace");
        add("/walls", "bp edit walls");
        add("/outline", "bp edit outline");
        add("/center", "bp edit center");
        add("/line", "bp edit line");
        add("/hollow", "bp edit hollow");
        add("/stack", "bp edit stack");
        add("/move", "bp edit move");
        add("/naturalize", "bp edit naturalize");
        add("/overlay", "bp edit overlay");
        add("/green", "bp edit green");
        add("/snow", "bp edit snow");
        add("/thaw", "bp edit thaw");
        add("/smooth", "bp edit smooth");

        // Shapes
        add("/sphere", "bp shape sphere");
        add("/hsphere", "bp shape hsphere");
        add("/cyl", "bp shape cyl");
        add("/hcyl", "bp shape hcyl");
        add("/cylinder", "bp shape cylinder");
        add("/hcylinder", "bp shape hcylinder");
        add("/pyramid", "bp shape pyramid");
        add("/cone", "bp shape cone");
        add("/torus", "bp shape torus");
        add("/dome", "bp shape dome");
        add("/ellipsoid", "bp shape ellipsoid");

        // Clipboard
        add("/copy", "bp clip copy");
        add("/cut", "bp clip cut");
        add("/paste", "bp clip paste");
        add("/rotate", "bp clip rotate");
        add("/flip", "bp clip flip");
        add("/clearclipboard", "bp clip clear");

        // History
        add("/undo", "bp history undo");
        add("/redo", "bp history redo");

        // Brush (basic parity)
        add("/brush", "bp brush");
        add("/none", "bp brush none");

        // Utility
        add("/drain", "bp util drain");
        add("/fixwater", "bp util fixwater");
        add("/fixlava", "bp util fixlava");
        add("/butcher", "bp util butcher");
        add("/remove", "bp util remove");
        add("/replacenear", "bp util replacenear");
        add("/setbiome", "bp util setbiome");
        add("/biomelist", "bp util biomelist");

        // Navigation
        add("/jumpto", "bp nav jumpto");
        add("/thru", "bp nav thru");
        add("/up", "bp nav up");
        add("/ascend", "bp nav ascend");
        add("/descend", "bp nav descend");
        add("/unstuck", "bp nav unstuck");

        // Clipboard/Schem extras
        add("/schemload", "bp schem load");
        add("/schemsave", "bp schem save");
        add("/schemdelete", "bp schem delete");
        add("/schemlist", "bp schem list");
    }

    private static void add(String aliasLiteral, String targetPrefix) {
        ALIASES.put(aliasLiteral, new AliasMapping(aliasLiteral, targetPrefix));
    }

    public static void register(CommandDispatcher<ServerCommandSource> dispatcher) {
        // "//" is WorldEdit's namespace. With WorldEdit installed, registering the same
        // literals merges both trees and whichever mod registers last owns the command —
        // so WorldEdit's "//pos1 x,y,z" worked in one launch and hit "/bp sel pos1" in the next.
        if (net.fabricmc.loader.api.FabricLoader.getInstance().isModLoaded("worldedit")) {
            LOGGER.info("WorldEdit is installed; leaving // commands to it (BuildPali stays under /bp)");
            return;
        }
        CommandNode<ServerCommandSource> root = dispatcher.getRoot();
        for (AliasMapping mapping : ALIASES.values()) {
            if (root.getChild(mapping.aliasLiteral()) != null) {
                continue;   // another mod already owns this literal
            }
            CommandNode<ServerCommandSource> target = resolveTarget(root, mapping.targetPrefix());
            // If exact target not found, fall back to the deepest matching parent so suggestions still work
            CommandNode<ServerCommandSource> fallback = target != null ? target : resolveDeepest(root, mapping.targetPrefix());

            LiteralArgumentBuilder<ServerCommandSource> literal = CommandManager.literal(mapping.aliasLiteral());
            if (target != null) {
                // Exact match: mirror requirement, execute via dispatcher so zero-arg works
                literal.requires(target.getRequirement());
                literal.executes(ctx -> executeAlias(ctx, mapping.targetPrefix(), null))
                    .then(CommandManager.argument("args", StringArgumentType.greedyString())
                        .executes(ctx -> executeAlias(ctx, mapping.targetPrefix(), StringArgumentType.getString(ctx, "args"))));
                LOGGER.fine(() -> "[LegacyAlias] exact redirect: " + mapping.aliasLiteral() + " -> " + mapping.targetPrefix());
            } else if (fallback != null) {
                // Partial match: mirror requirement of deepest node, execute via dispatcher
                literal.requires(fallback.getRequirement());
                literal.executes(ctx -> executeAlias(ctx, mapping.targetPrefix(), null))
                    .then(CommandManager.argument("args", StringArgumentType.greedyString())
                        .executes(ctx -> executeAlias(ctx, mapping.targetPrefix(), StringArgumentType.getString(ctx, "args"))));
                LOGGER.warning("Legacy alias '" + mapping.aliasLiteral() + "' partially matched '" + mapping.targetPrefix() + "', redirecting to deepest node '" + fallback.getName() + "'.");
            } else {
                // No match: simple forwarder with greedy args (no rich suggestions)
                literal.executes(ctx -> executeAlias(ctx, mapping.targetPrefix(), null))
                    .then(CommandManager.argument("args", StringArgumentType.greedyString())
                        .executes(ctx -> executeAlias(ctx, mapping.targetPrefix(), StringArgumentType.getString(ctx, "args"))));
                LOGGER.warning("Legacy alias '" + mapping.aliasLiteral() + "' could not resolve target '" + mapping.targetPrefix() + "', using fallback.");
            }

            dispatcher.register(literal);
        }
    }

    private static CommandNode<ServerCommandSource> resolveTarget(CommandNode<ServerCommandSource> root, String targetPrefix) {
        CommandNode<ServerCommandSource> node = root;
        for (String part : SPACE_PATTERN.split(targetPrefix)) {
            if (node == null) return null;
            node = node.getChild(part);
        }
        return node;
    }

    /**
     * Return the deepest node we can walk down for the target path.
     * Helps keep tab-completion working even if the final subcommand name changed.
     */
    private static CommandNode<ServerCommandSource> resolveDeepest(CommandNode<ServerCommandSource> root, String targetPrefix) {
        CommandNode<ServerCommandSource> node = root;
        CommandNode<ServerCommandSource> last = root;
        for (String part : SPACE_PATTERN.split(targetPrefix)) {
            if (node == null) break;
            last = node;
            node = node.getChild(part);
        }
        return node != null ? node : last;
    }

    private static int executeAlias(CommandContext<ServerCommandSource> ctx, String targetPrefix, String args) {
        String full = (args == null || args.isEmpty()) ? targetPrefix : targetPrefix + " " + args;
        try {
            return ctx.getSource().getServer().getCommandManager().getDispatcher().execute(full, ctx.getSource());
        } catch (Exception e) {
            LOGGER.warning("Failed to execute legacy alias '" + full + "': " + e.getMessage());
            return 0;
        }
    }
}
