package dev.buildpali.ai.platform.fabric.v1_21_1.ai;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.tree.CommandNode;
import net.minecraft.server.command.ServerCommandSource;

import java.util.Locale;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * The live set of top-level {@code bp} subcommand names, learned from the command dispatcher at runtime
 * (server start and after {@code /reload}) rather than hard-coded, so it never drifts from the real command set.
 *
 * <p>Used to filter AI-generated lines so prose/hallucinations don't become failing commands. Fails open
 * (allows everything) until it has been learned, so a cold start never silently drops valid commands.</p>
 */
public final class BpCommandSet {

    private static volatile Set<String> subcommands = Set.of();

    private BpCommandSet() {}

    /** Learn the children of the {@code bp} root node from a live dispatcher (idempotent; keeps the old set if empty). */
    public static void learnFrom(CommandDispatcher<ServerCommandSource> dispatcher) {
        if (dispatcher == null) return;
        CommandNode<ServerCommandSource> bp = dispatcher.getRoot().getChild("bp");
        if (bp == null) return;
        Set<String> names = bp.getChildren().stream()
                .map(CommandNode::getName)
                .map(s -> s.toLowerCase(Locale.ROOT))
                .collect(Collectors.toUnmodifiableSet());
        if (!names.isEmpty()) subcommands = names;
    }

    /** @return true if {@code sub} is a known {@code bp} subcommand, or if the set hasn't been learned yet (fail open). */
    public static boolean isKnown(String sub) {
        Set<String> s = subcommands;
        return s.isEmpty() || s.contains(sub == null ? "" : sub.toLowerCase(Locale.ROOT));
    }

    public static Set<String> snapshot() {
        return subcommands;
    }
}
