package dev.buildpali.ai.platform.fabric.v1_21_1.command.support;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.context.CommandContextBuilder;
import com.mojang.brigadier.context.ParsedCommandNode;
import com.mojang.brigadier.tree.RootCommandNode;
import dev.buildpali.api.command.syntax.CommandValidation;
import net.minecraft.server.command.ServerCommandSource;

import java.util.List;
import java.util.Locale;
import java.util.Set;

/**
 * Which commands a model's answer may run: building ones, never the server's own. The lines run as the player, so without
 * this an operator's AI could run {@code /op} or change server settings because a sign or a file it read told it to.
 */
public final class AiCommandPolicy {

    private static final Set<String> GAME = Set.of(
        "setblock", "fill", "clone", "execute", "summon", "particle", "playsound", "say", "tellraw");

    /** The /bp categories that build or look; a new one is refused until it is listed here. */
    private static final Set<String> BP = Set.of(
        "clipboard", "edit", "entity", "generate", "help", "history", "mask", "navigate", "near", "object", "schematic",
        "selection", "tool", "world", "terrain", "brush", "util", "3d");

    private static final Set<String> SYSTEM = Set.of("info", "calculate", "searchitem", "job", "tips");

    /** What makes a block, an entity or a chat line run a command later, past this check. */
    private static final List<String> RUNS_LATER = List.of("command_block", "commandblock", "run_command", "\\u");

    private AiCommandPolicy() {}

    /** The command in {@code line} (with or without its slash) that the AI may not run, or null when it may run all of it. */
    public static String refused(CommandDispatcher<ServerCommandSource> dispatcher, ServerCommandSource source, String line) {
        for (String each : CommandValidation.lines(source, line)) {
            String clean = each.trim();
            if (clean.startsWith("/")) clean = clean.substring(1).trim();
            String lower = clean.toLowerCase(Locale.ROOT);
            for (String later : RUNS_LATER) if (lower.contains(later)) return later;
            // every command of the line, those after "execute ... run" too
            for (CommandContextBuilder<ServerCommandSource> c = dispatcher.parse(clean, source).getContext(); c != null; c = c.getChild()) {
                if (!(c.getRootNode() instanceof RootCommandNode) || c.getNodes().isEmpty()) continue;
                String why = refused(c.getNodes());
                if (why != null) return why;
            }
        }
        return null;
    }

    private static String refused(List<ParsedCommandNode<ServerCommandSource>> nodes) {
        String first = name(nodes, 0);
        if (GAME.contains(first)) return null;
        if (!first.equals("bp")) return first;
        String category = name(nodes, 1);
        if (category.isEmpty() || BP.contains(category)) return null;
        if (!category.equals("system")) return "bp " + category;   // a stored command (alias) is one of these too
        String sub = name(nodes, 2);
        return sub.isEmpty() || SYSTEM.contains(sub) ? null : "bp system " + sub;
    }

    private static String name(List<ParsedCommandNode<ServerCommandSource>> nodes, int i) {
        return i < nodes.size() ? nodes.get(i).getNode().getName() : "";
    }
}
