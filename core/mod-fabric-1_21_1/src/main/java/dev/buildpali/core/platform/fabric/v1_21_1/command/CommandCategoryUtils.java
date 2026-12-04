package dev.buildpali.core.platform.fabric.v1_21_1.command;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.tree.CommandNode;
import com.mojang.brigadier.suggestion.Suggestions;
import net.minecraft.server.command.ServerCommandSource;

import java.util.concurrent.CompletableFuture;

/**
 * Finds the /bp node and its children in the command tree and forwards tab completion to it without looping.
 */
public final class CommandCategoryUtils {
    private CommandCategoryUtils() {}

    private static final ThreadLocal<Boolean> DELEGATING = ThreadLocal.withInitial(() -> Boolean.FALSE);

    public static CommandNode<ServerCommandSource> findRootBp(CommandDispatcher<ServerCommandSource> dispatcher) {
        if (dispatcher == null) return null;
        for (CommandNode<ServerCommandSource> n : dispatcher.getRoot().getChildren()) {
            if ("bp".equalsIgnoreCase(n.getName())) return n;
        }
        return null;
    }

    public static CommandNode<ServerCommandSource> findChild(CommandNode<ServerCommandSource> parent, String name) {
        if (parent == null) return null;
        for (CommandNode<ServerCommandSource> n : parent.getChildren()) {
            if (name.equalsIgnoreCase(n.getName())) return n;
        }
        return null;
    }

    public static CompletableFuture<Suggestions> delegateSuggestions(CommandDispatcher<ServerCommandSource> dispatcher, String fullInput, ServerCommandSource source, int cursor) {
        if (dispatcher == null) return Suggestions.empty();
        if (Boolean.TRUE.equals(DELEGATING.get())) {
            // Prevent recursion by returning empty suggestions when already delegating
            return Suggestions.empty();
        }
        DELEGATING.set(Boolean.TRUE);
        try {
            return dispatcher.getCompletionSuggestions(dispatcher.parse(fullInput, source), cursor);
        } catch (Throwable t) {
            return Suggestions.empty();
        } finally {
            DELEGATING.set(Boolean.FALSE);
        }
    }
}
